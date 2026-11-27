package com.example.mobilebanking.presentation.feature.utilities.vnpay;

import android.annotation.SuppressLint;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.data.mock.MockPaymentGateway;
import com.example.mobilebanking.data.payment.VnPaySandboxGateway;
import com.example.mobilebanking.databinding.FragmentVnpayWebBinding;
import com.example.mobilebanking.domain.port.DeclineReason;
import com.example.mobilebanking.domain.usecase.transaction.GatewayDepositUseCase;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.utilities.UtilitiesViewModel;
import com.example.mobilebanking.presentation.feature.utilities.UtilityFragment;

import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Trang cổng thanh toán (WebView): VNPay sandbox thật hoặc trang giả trong assets (dự phòng), rồi nhận kết quả qua
 * return URL (https://mavbank.app/vnpay-return cho sandbox, mavbank://vnpay/return cho mock) được chặn ở
 * shouldOverrideUrlLoading nên không tải trang thật. Chỉ điều hướng tới trang giả hoặc host vnpayment.vn qua https,
 * tắt truy cập file ngoài và content provider, không có cầu nối JavaScript. Tham số kết quả đưa cho cổng kiểm tra chữ
 * ký; chỉ khi hợp lệ mới cộng tiền, kết quả hiện ở bảng trạng thái phủ lên WebView. Có FLAG_SECURE vì trang nhập thông
 * tin thanh toán.
 */
public class VnPayWebFragment extends UtilityFragment {

    private static final String PAGE_PREFIX = MockPaymentGateway.PAYMENT_PAGE;
    private static final String SANDBOX_HOST_SUFFIX = "vnpayment.vn";
    private static final String RETURN_SCHEME = "mavbank";
    private static final String RETURN_HOST = "vnpay";
    private static final String RETURN_PATH = "/return";

    private FragmentVnpayWebBinding binding;
    private UtilitiesViewModel viewModel;
    private long amount;
    private boolean returned;
    private boolean sandboxSession;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentVnpayWebBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        NavController nav = NavHostFragment.findNavController(this);
        GatewayDepositUseCase.Pending pending = viewModel.getPendingTopUp();
        UtilitiesViewModel.TopUpState entry = viewModel.getTopUpState().getValue();
        boolean authFailed = entry != null && entry.status == UtilitiesViewModel.TopUpState.Status.FAILED
                && entry.error == GatewayDepositUseCase.Error.AUTH_FAILED;
        String url = pending == null ? null : pending.getPaymentUrl();
        amount = pending == null ? 0 : pending.getAmount();
        sandboxSession = url != null && isSandboxPage(Uri.parse(url));
        // Chưa qua Smart OTP thì không bao giờ mở cổng (vào thẳng màn này sẽ bị đẩy lại)
        boolean authorized = pending != null && pending.getAuthMethod() != null;
        if (!authFailed && (url == null || !authorized || !isAllowedPage(url))) {
            view.post(() -> nav.popBackStack());
            return;
        }

        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        // Đóng cổng khi chưa trả kết quả thì coi như hủy, không cộng tiền
                        if (!returned) {
                            viewModel.onGatewayCancelled(amount);
                        }
                        setEnabled(false);
                        requireActivity().getOnBackPressedDispatcher().onBackPressed();
                    }
                });

        configure(binding.webView);
        binding.btnHome.setOnClickListener(v -> {
            if (!nav.popBackStack(R.id.homeFragment, false)) {
                nav.navigate(R.id.tab_home);
            }
        });
        binding.btnRetry.setOnClickListener(v -> {
            viewModel.resetTopUp();
            nav.popBackStack();
        });
        viewModel.getTopUpState().observe(getViewLifecycleOwner(), this::renderStatus);

        if (authFailed) {
            returned = true; // không tải cổng: chỉ hiện bảng kết quả xác thực thất bại
        } else if (savedInstanceState != null) {
            binding.webView.restoreState(savedInstanceState);
        } else if (!returned) {
            binding.webView.loadUrl(url);
        }
    }

    /** Cấu hình WebView tối thiểu: chỉ bật JavaScript cho trang giả, tắt mọi truy cập ngoài, không cầu nối JS. */
    @SuppressLint("SetJavaScriptEnabled")
    private void configure(@NonNull WebView web) {
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        // Trang VNPay sandbox cần DOM storage; trang giả thì không
        settings.setDomStorageEnabled(sandboxSession);
        settings.setDatabaseEnabled(false);
        settings.setGeolocationEnabled(false);
        settings.setSaveFormData(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.setWebViewClient(new GatewayClient());
    }

    private static boolean isMockPage(@NonNull String url) {
        return url.equals(PAGE_PREFIX) || url.startsWith(PAGE_PREFIX + "?");
    }

    /** Trang VNPay thật: https và host thuộc vnpayment.vn (sandbox.vnpayment.vn...). */
    private static boolean isSandboxPage(@NonNull Uri uri) {
        String host = uri.getHost();
        return "https".equals(uri.getScheme()) && host != null
                && (host.equals(SANDBOX_HOST_SUFFIX) || host.endsWith("." + SANDBOX_HOST_SUFFIX));
    }

    private static boolean isAllowedPage(@NonNull String url) {
        return isMockPage(url) || isSandboxPage(Uri.parse(url));
    }

    private static boolean isReturnUrl(@NonNull Uri uri) {
        Uri sandboxReturn = Uri.parse(VnPaySandboxGateway.RETURN_URL);
        if ("https".equals(uri.getScheme())) {
            return sandboxReturn.getHost().equals(uri.getHost()) && sandboxReturn.getPath().equals(uri.getPath());
        }
        return RETURN_SCHEME.equals(uri.getScheme()) && RETURN_HOST.equals(uri.getHost())
                && RETURN_PATH.equals(uri.getPath());
    }

    /** Chặn mọi thứ ngoài trang giả; return URL được bắt lại thay vì mở. */
    private final class GatewayClient extends WebViewClient {

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (isReturnUrl(uri)) {
                onReturn(uri);
                return true;
            }
            return !isAllowedPage(uri.toString());
        }

        @Nullable
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (isReturnUrl(uri)) {
                // Return URL là địa chỉ giả: không để WebView gọi ra mạng thật
                return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
            }
            if (isAllowedPage(uri.toString())) {
                return null;
            }
            // Phiên sandbox: trang VNPay nạp thêm script, ảnh, font qua https; mọi thứ không phải https bị chặn
            if (sandboxSession && "https".equals(uri.getScheme())) {
                return null;
            }
            // Mọi tài nguyên khác (ảnh, script, kết nối ngoài) trả rỗng
            return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
        }
    }

    /** Cổng trả kết quả: gom tham số rồi để ViewModel ký, kiểm tra chữ ký và cộng tiền khi hợp lệ. */
    private void onReturn(@NonNull Uri uri) {
        if (returned || binding == null) {
            return;
        }
        returned = true;
        Map<String, String> raw = new HashMap<>();
        for (String name : uri.getQueryParameterNames()) {
            String value = uri.getQueryParameter(name);
            if (value != null) {
                raw.put(name, value);
            }
        }
        binding.webView.stopLoading();
        viewModel.onGatewayReturn(raw, amount);
    }

    private void renderStatus(@NonNull UtilitiesViewModel.TopUpState state) {
        if (binding == null) {
            return;
        }
        boolean active = returned || state.status == UtilitiesViewModel.TopUpState.Status.FAILED
                || state.status == UtilitiesViewModel.TopUpState.Status.SUCCESS;
        binding.statusPanel.setVisibility(active ? View.VISIBLE : View.GONE);
        binding.webView.setVisibility(active ? View.INVISIBLE : View.VISIBLE);
        boolean processing = state.status == UtilitiesViewModel.TopUpState.Status.PROCESSING;
        binding.progress.setVisibility(processing ? View.VISIBLE : View.GONE);
        binding.resultIcon.setVisibility(processing ? View.GONE : View.VISIBLE);
        binding.btnHome.setVisibility(processing ? View.GONE : View.VISIBLE);
        switch (state.status) {
            case SUCCESS:
                binding.resultIcon.setBackgroundResource(R.drawable.bg_circle_state_success);
                binding.ivResult.setImageResource(R.drawable.ic_check);
                binding.tvStatusTitle.setText(R.string.vnpay_web_success_title);
                binding.tvStatusBody.setText(getString(R.string.vnpay_web_success_body, Money.format(state.amount),
                        state.balanceAfter == null ? "" : Money.format(state.balanceAfter),
                        state.refCode == null ? "" : state.refCode));
                binding.btnRetry.setVisibility(View.GONE);
                break;
            case FAILED:
                binding.resultIcon.setBackgroundResource(R.drawable.bg_circle_state_danger);
                binding.ivResult.setImageResource(R.drawable.ic_x);
                binding.tvStatusTitle.setText(R.string.vnpay_web_failed_title);
                binding.tvStatusBody.setText(failureMessage(state.error, state.declineReason));
                binding.btnRetry.setVisibility(View.VISIBLE);
                break;
            case PROCESSING:
                binding.tvStatusTitle.setText(R.string.vnpay_web_processing);
                binding.tvStatusBody.setText("");
                binding.btnRetry.setVisibility(View.GONE);
                break;
            default:
                break;
        }
    }

    @NonNull
    private String failureMessage(@Nullable GatewayDepositUseCase.Error error,
                                  @Nullable DeclineReason declineReason) {
        if (error == null) {
            return getString(R.string.vnpay_web_fail_other);
        }
        switch (error) {
            case SIGNATURE_INVALID:
                return getString(R.string.vnpay_web_fail_signature);
            case PAYMENT_DECLINED:
                return declineMessage(declineReason);
            case MISMATCH:
                return getString(R.string.vnpay_web_fail_mismatch);
            case UNKNOWN_TRANSACTION:
                return getString(R.string.vnpay_web_fail_unknown);
            case NOT_CONFIGURED:
                return getString(R.string.vnpay_error_not_configured);
            case AUTH_FAILED:
                return getString(R.string.vnpay_web_fail_auth);
            case AUTH_REQUIRED:
                return getString(R.string.vnpay_web_fail_auth_required);
            default:
                return getString(R.string.vnpay_web_fail_other);
        }
    }

    @NonNull
    private String declineMessage(@Nullable DeclineReason reason) {
        if (reason == null) {
            return getString(R.string.vnpay_web_fail_declined);
        }
        switch (reason) {
            case CANCELLED:
                return getString(R.string.vnpay_decline_cancelled);
            case INSUFFICIENT_FUNDS:
                return getString(R.string.vnpay_decline_insufficient_funds);
            case LIMIT_EXCEEDED:
                return getString(R.string.vnpay_decline_limit_exceeded);
            case EXPIRED:
                return getString(R.string.vnpay_decline_expired);
            case WRONG_OTP:
                return getString(R.string.vnpay_decline_wrong_otp);
            case AUTH_FAILED:
                return getString(R.string.vnpay_decline_auth_failed);
            case ACCOUNT_LOCKED:
                return getString(R.string.vnpay_decline_account_locked);
            case NOT_REGISTERED:
                return getString(R.string.vnpay_decline_not_registered);
            case BANK_MAINTENANCE:
                return getString(R.string.vnpay_decline_bank_maintenance);
            case SUSPICIOUS:
                return getString(R.string.vnpay_decline_suspicious);
            default:
                return getString(R.string.vnpay_web_fail_declined);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (binding != null && !returned) {
            binding.webView.saveState(outState);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        SecureWindow.enable(requireActivity());
    }

    @Override
    public void onStop() {
        super.onStop();
        SecureWindow.disable(requireActivity());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (binding != null) {
            WebView web = binding.webView;
            ViewGroup parent = (ViewGroup) web.getParent();
            if (parent != null) {
                parent.removeView(web);
            }
            web.stopLoading();
            web.destroy();
        }
        binding = null;
    }
}
