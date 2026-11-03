package com.example.mobilebanking.data.banking;

import com.example.mobilebanking.data.simulation.SimulatedVnPayServer;
import com.example.mobilebanking.data.simulation.SimulatedPaymentGateway;
import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.banking.GatewayResult;
import com.example.mobilebanking.domain.rules.banking.GatewayReturnSimulator;
import com.example.mobilebanking.domain.repository.banking.PaymentGateway;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

/**
 * Chọn cổng cho từng khoản nạp: VNPay sandbox thật khi cờ USE_VNPAY_SANDBOX bật, có khóa và đang có mạng; ngược lại
 * dùng {@link SimulatedPaymentGateway}. Mỗi txnId nhớ cổng đã tạo URL để kiểm tra kết quả đúng cổng đó. Cũng đóng vai
 * {@link GatewayReturnSimulator}: khoản nạp qua sandbox KHÔNG bao giờ được ký giùm (kết quả phải do VNPay ký), chỉ khoản
 * mock mới được ký lại bằng {@link SimulatedVnPayServer}.
 */
public class FallbackPaymentGateway implements PaymentGateway, GatewayReturnSimulator {

    private final VnPaySandboxGateway sandbox;
    private final SimulatedPaymentGateway mock;
    private final SimulatedVnPayServer mockServer;
    private final boolean sandboxEnabled;
    private final BooleanSupplier online;
    private final Set<String> sandboxTxns = ConcurrentHashMap.newKeySet();

    public FallbackPaymentGateway(@NonNull VnPaySandboxGateway sandbox, @NonNull SimulatedPaymentGateway mock,
                                  @NonNull SimulatedVnPayServer mockServer, boolean sandboxEnabled,
                                  @NonNull BooleanSupplier online) {
        this.sandbox = sandbox;
        this.mock = mock;
        this.mockServer = mockServer;
        this.sandboxEnabled = sandboxEnabled;
        this.online = online;
    }

    @NonNull
    @Override
    public String createPaymentUrl(long amount, @NonNull String txnId) {
        if (sandboxEnabled && sandbox.isConfigured() && online.getAsBoolean()) {
            String url = sandbox.createPaymentUrl(amount, txnId);
            sandboxTxns.add(txnId);
            return url;
        }
        return mock.createPaymentUrl(amount, txnId);
    }

    @NonNull
    @Override
    public GatewayResult verifyReturn(@NonNull Map<String, String> params) {
        return isSandbox(params) ? sandbox.verifyReturn(params) : mock.verifyReturn(params);
    }

    @NonNull
    @Override
    public Map<String, String> signReturn(@NonNull Map<String, String> params) {
        return isSandbox(params) ? params : mockServer.signReturn(params);
    }

    private boolean isSandbox(@NonNull Map<String, String> params) {
        String txnRef = params.get("vnp_TxnRef");
        return txnRef != null && sandboxTxns.contains(txnRef);
    }
}
