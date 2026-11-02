package com.example.mobilebanking.domain.repository.officer;

import com.example.mobilebanking.domain.model.officer.AuditLog;
import com.example.mobilebanking.domain.model.officer.Customer;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import java.util.List;

/**
 * Hồ sơ khách hàng (collection users có role CUSTOMER). Các hàm đọc/ghi đồng bộ được gọi từ use case chạy ở luồng
 * nền; {@link #customersLive()} cho màn hình quan sát thay đổi. Có bản mock trong bộ nhớ, bản Firestore sẽ thay sau.
 */
public interface CustomerRepository {

    /** Danh sách khách hàng, mới tạo nhất trước; phát lại mỗi khi có thay đổi. */
    @NonNull
    LiveData<List<Customer>> customersLive();

    @NonNull
    List<Customer> getCustomers();

    @Nullable
    Customer findByUid(@NonNull String uid);

    @Nullable
    Customer findByPhone(@NonNull String phone);

    @Nullable
    Customer findByNationalId(@NonNull String nationalId);

    /** Cấp mã CIF kế tiếp (7 chữ số, tăng dần, không trùng). */
    @NonNull
    String nextCif();

    /**
     * Lưu khách mới cùng mật khẩu tạm để khách đăng nhập lần đầu. Bản Firebase sẽ tạo tài khoản Auth thay vì giữ
     * mật khẩu ở đây.
     */
    void create(@NonNull Customer customer, @NonNull String tempPassword);

    /**
     * Như {@link #create} nhưng trả hồ sơ đã lưu. Bản Firebase đổi {@code uid} thành uid thật do Firebase Auth cấp
     * (use case không tự chọn được uid), nên use case phải dùng hồ sơ trả về cho các bước sau.
     */
    @NonNull
    default Customer register(@NonNull Customer customer, @NonNull String tempPassword) {
        create(customer, tempPassword);
        return customer;
    }

    /**
     * Mở khóa khách bị khóa vì sai PIN/OTP: status về ACTIVE và đặt lại bộ đếm sai (failedAuthCount, lockedUntil).
     * false nếu không có khách này.
     */
    boolean unlock(@NonNull String uid);

    /** Khóa khách (status LOCKED): không đăng nhập, không xác thực giao dịch được. false nếu không có khách này. */
    boolean lock(@NonNull String uid);

    /** Cập nhật số điện thoại, email và địa chỉ (cán bộ sửa); false nếu không có khách này. */
    boolean updateContact(@NonNull String uid, @NonNull String phone, @NonNull String email,
                          @NonNull String address);

    /**
     * Khách tự cập nhật email và địa chỉ của chính mình. Hồ sơ và {@code audit} (CUSTOMER_SELF_EDIT) được ghi cùng một
     * lần để Security Rules đối chiếu được hai bên; số điện thoại và các trường khác không bao giờ bị đụng tới.
     * false nếu không có khách này.
     */
    boolean updateOwnContact(@NonNull String uid, @NonNull String email, @NonNull String address,
                             @NonNull AuditLog audit);
}
