package com.example.mobilebanking.data;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Notification;
import com.example.mobilebanking.domain.repository.NotificationRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Thông báo mock khớp Figma: 2 chưa đọc (nhận tiền, đăng nhập thiết bị mới) và 3 đã đọc.
 * Hai thông báo đầu lấy mốc "hôm nay 09:05" và "hôm qua" theo ngày hiện tại để nhãn thời gian đúng.
 * Danh sách giữ trong bộ nhớ và phát lại mỗi khi đổi.
 */
public class MockNotificationRepository implements NotificationRepository {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final MutableLiveData<Resource<List<Notification>>> live = new MutableLiveData<>(Resource.loading());
    private List<Notification> items;

    public MockNotificationRepository() {
        LocalDate today = LocalDate.now(DateUtils.VIETNAM);
        items = new ArrayList<>(Arrays.asList(
                new Notification("n1", Notification.Type.TRANSFER_RECEIVED, "Nhận tiền thành công",
                        "Tài khoản 3344 ••• 433 +5.500.000 ₫ từ Lê Thu Hà.",
                        at(today, 9, 5), false, "account/334434533433"),
                new Notification("n2", Notification.Type.SECURITY_ALERT, "Đăng nhập thiết bị mới",
                        "Tài khoản được đăng nhập trên Samsung A54. Nếu không phải bạn, hãy khóa ngay.",
                        at(today.minusDays(1), 20, 30), false, null),
                new Notification("n3", Notification.Type.TRANSFER_SENT, "Chuyển tiền thành công",
                        "Bạn đã chuyển 2.000.000 ₫ cho Trần Minh Khoa.",
                        vn(2026, 10, 8, 14, 20), true, "account/334434533433"),
                new Notification("n4", Notification.Type.SAVING_MATURED, "Tiết kiệm sắp đến hạn",
                        "Khoản tiết kiệm 6 tháng đáo hạn ngày 15/10/2026.",
                        vn(2026, 10, 5, 8, 0), true, "account/556600112233"),
                new Notification("n5", Notification.Type.LOAN_DUE_SOON, "Nhắc kỳ trả nợ vay",
                        "Kỳ thanh toán tiếp theo vào 15/11/2026, số tiền 9.820.000 ₫.",
                        vn(2026, 10, 3, 8, 0), true, "account/990011223344")));
        handler.postDelayed(() -> live.setValue(Resource.success(new ArrayList<>(items))), MockAsync.LATENCY_MS);
    }

    private static Instant at(LocalDate date, int hour, int minute) {
        return LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(DateUtils.VIETNAM).toInstant();
    }

    private static Instant vn(int year, int month, int day, int hour, int minute) {
        return at(LocalDate.of(year, month, day), hour, minute);
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Notification>>> getNotifications(@NonNull String ownerUid) {
        if (!MockAuthRepository.CUSTOMER_UID.equals(ownerUid)) {
            return MockAsync.run(() -> Resource.success(new ArrayList<>()));
        }
        return live;
    }

    @NonNull
    @Override
    public LiveData<Resource<Boolean>> markAsRead(@NonNull String ownerUid, @NonNull String notificationId) {
        return MockAsync.run(() -> {
            boolean found = false;
            List<Notification> updated = new ArrayList<>();
            for (Notification item : items) {
                if (item.getId().equals(notificationId)) {
                    found = true;
                    updated.add(item.asRead());
                } else {
                    updated.add(item);
                }
            }
            if (!found) {
                return Resource.error("Không tìm thấy thông báo.");
            }
            items = updated;
            live.setValue(Resource.success(new ArrayList<>(items)));
            return Resource.success(true);
        });
    }
}
