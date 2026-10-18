package com.example.mobilebanking.feature.statement;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountType;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.TransactionRepository;
import com.example.mobilebanking.domain.statement.Statement;
import com.example.mobilebanking.domain.statement.StatementBuilder;

import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Xuất sao kê: giữ tài khoản và kỳ đang chọn, dựng {@link Statement} bằng StatementBuilder rồi ghi PDF cục bộ vào
 * cacheDir/statements ở luồng nền. Gắn với statement_graph để màn "Sao kê sẵn sàng" đọc lại kết quả.
 */
public class StatementViewModel extends ViewModel {

    private static final String DIR = "statements";
    private static final long KEEP_MS = 24L * 60 * 60 * 1000;
    /** Kỳ sao kê dài nhất cho phép (ngày). */
    public static final int MAX_DAYS = 366;

    /** Kết quả đã tạo: tệp PDF và các số để hiển thị. */
    public static final class Ready {
        public final File file;
        public final Statement statement;
        public final int pages;
        public final long sizeBytes;

        Ready(@NonNull File file, @NonNull Statement statement, int pages, long sizeBytes) {
            this.file = file;
            this.statement = statement;
            this.pages = pages;
            this.sizeBytes = sizeBytes;
        }
    }

    private final AuthRepository auth;
    private final TransactionRepository transactions;
    private final Clock clock;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final User user;

    private final MutableLiveData<List<Account>> checkingAccounts = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Account> selected = new MutableLiveData<>();
    private final MutableLiveData<Resource<Ready>> result = new MutableLiveData<>();
    private final MutableLiveData<Ready> ready = new MutableLiveData<>();
    private final LiveData<Resource<List<Account>>> accountsSource;
    private final Observer<Resource<List<Account>>> accountsObserver;

    public StatementViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                              @NonNull TransactionRepository transactions, @NonNull Clock clock) {
        this.auth = auth;
        this.transactions = transactions;
        this.clock = clock;
        this.user = auth.getCurrentUser();
        accountsSource = accounts.getAccounts(user == null ? "" : user.getId());
        accountsObserver = resource -> {
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                List<Account> checking = new ArrayList<>();
                for (Account account : resource.data) {
                    if (account.getType() == AccountType.CHECKING) {
                        checking.add(account);
                    }
                }
                checkingAccounts.setValue(checking);
                Account current = selected.getValue();
                if (current == null && !checking.isEmpty()) {
                    selected.setValue(checking.get(0));
                } else if (current != null) {
                    for (Account account : checking) {
                        if (account.getNumber().equals(current.getNumber())) {
                            selected.setValue(account);
                        }
                    }
                }
            }
        };
        accountsSource.observeForever(accountsObserver);
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
        accountsSource.removeObserver(accountsObserver);
    }

    @NonNull
    public LiveData<List<Account>> getCheckingAccounts() {
        return checkingAccounts;
    }

    @NonNull
    public LiveData<Account> getSelected() {
        return selected;
    }

    public void select(@NonNull Account account) {
        selected.setValue(account);
    }

    @NonNull
    public LiveData<Resource<Ready>> getResult() {
        return result;
    }

    @NonNull
    public LocalDate today() {
        return DateUtils.toLocalDate(clock.instant());
    }

    /** Sao kê vừa tạo gần nhất, để màn "Sao kê sẵn sàng" đọc (giữ qua xoay màn hình). */
    @NonNull
    public LiveData<Ready> getReady() {
        return ready;
    }

    /** Màn xuất đã xử lý kết quả (điều hướng hoặc báo lỗi): xóa để không xử lý lại khi quay về. */
    public void consumeResult() {
        result.setValue(null);
    }

    /** Tạo sao kê PDF cho tài khoản đang chọn và kỳ [from, to] (gồm hai đầu); kết quả qua {@link #getResult()}. */
    public void generate(@NonNull Context context, @NonNull LocalDate from, @NonNull LocalDate to) {
        Account account = selected.getValue();
        if (account == null || user == null || Boolean.TRUE.equals(isLoading())) {
            return;
        }
        result.setValue(Resource.loading());
        final Context app = context.getApplicationContext();
        final String holder = user.getDisplayName();
        executor.execute(() -> {
            try {
                List<Transaction> all = transactions.findTransactionsNow(
                        Collections.singleton(account.getNumber()));
                Account fresh = account;
                Statement statement = StatementBuilder.build(fresh.getNumber(), fresh.getBalance(), all, from, to);
                File dir = new File(app.getCacheDir(), DIR);
                if (!dir.exists() && !dir.mkdirs()) {
                    throw new IOException("Không tạo được thư mục sao kê");
                }
                cleanOld(dir);
                File out = new File(dir, fileName(fresh.getNumber(), from));
                int pages = new StatementPdfWriter(app, statement, holder, fresh.getName(), clock.instant()).write(out);
                Ready done = new Ready(out, statement, pages, out.length());
                ready.postValue(done);
                result.postValue(Resource.success(done));
            } catch (IOException | RuntimeException e) {
                result.postValue(Resource.error("statement-failed"));
            }
        });
    }

    private Boolean isLoading() {
        Resource<Ready> current = result.getValue();
        return current != null && current.status == Resource.Status.LOADING;
    }

    /** "SaoKe_3344_09-2026.pdf": 4 số đầu của tài khoản và tháng-năm bắt đầu kỳ (như Figma). */
    @NonNull
    static String fileName(@NonNull String accountNumber, @NonNull LocalDate from) {
        return String.format(Locale.ROOT, "SaoKe_%s_%02d-%d.pdf", accountNumber.substring(0, 4),
                from.getMonthValue(), from.getYear());
    }

    /** Xóa sao kê cũ (hơn một ngày): tệp chứa thông tin tài chính không nên nằm lại lâu. */
    private void cleanOld(@NonNull File dir) {
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        long now = clock.millis();
        for (File file : files) {
            if (now - file.lastModified() > KEEP_MS) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
    }

    @Nullable
    public User getUser() {
        return auth.getCurrentUser();
    }
}
