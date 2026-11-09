package com.example.mobilebanking.domain.model.customer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Hồ sơ khách hàng do cán bộ tạo ở quầy (khách không tự đăng ký). Bất biến. {@code uid} trùng với uid đăng nhập
 * ({@link User#getId()}); {@code cif} là mã khách hàng 7 chữ số hiển thị ở màn Cá nhân.
 */
public final class Customer {

    private final String uid;
    private final String cif;
    private final String fullName;
    private final String nationalId;
    private final String phone;
    private final LocalDate dateOfBirth;
    private final String address;
    private final String email;
    private final CustomerStatus status;
    private final KycStatus kycStatus;
    private final Instant createdAt;
    private final String createdBy;

    public Customer(@NonNull String uid, @NonNull String cif, @NonNull String fullName, @NonNull String nationalId,
                    @NonNull String phone, @NonNull LocalDate dateOfBirth, @Nullable String address,
                    @Nullable String email, @NonNull CustomerStatus status, @NonNull KycStatus kycStatus,
                    @NonNull Instant createdAt, @NonNull String createdBy) {
        this.uid = uid;
        this.cif = cif;
        this.fullName = fullName;
        this.nationalId = nationalId;
        this.phone = phone;
        this.dateOfBirth = dateOfBirth;
        this.address = address == null ? "" : address;
        this.email = email == null ? "" : email;
        this.status = status;
        this.kycStatus = kycStatus;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
    }

    /** Hồ sơ với số điện thoại, email, địa chỉ mới; họ tên, CCCD, ngày sinh giữ nguyên (khớp eKYC, không sửa). */
    @NonNull
    public Customer withContact(@NonNull String newPhone, @Nullable String newEmail, @Nullable String newAddress) {
        return new Customer(uid, cif, fullName, nationalId, newPhone, dateOfBirth, newAddress, newEmail, status,
                kycStatus, createdAt, createdBy);
    }

    /** Hồ sơ với trạng thái mới (khóa / mở khóa); mọi trường khác giữ nguyên. */
    @NonNull
    public Customer withStatus(@NonNull CustomerStatus newStatus) {
        return new Customer(uid, cif, fullName, nationalId, phone, dateOfBirth, address, email, newStatus,
                kycStatus, createdAt, createdBy);
    }

    @NonNull
    public String getUid() {
        return uid;
    }

    @NonNull
    public String getCif() {
        return cif;
    }

    @NonNull
    public String getFullName() {
        return fullName;
    }

    @NonNull
    public String getNationalId() {
        return nationalId;
    }

    @NonNull
    public String getPhone() {
        return phone;
    }

    @NonNull
    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    /** Địa chỉ; chuỗi rỗng nếu chưa nhập. */
    @NonNull
    public String getAddress() {
        return address;
    }

    /** Email; chuỗi rỗng nếu chưa nhập. */
    @NonNull
    public String getEmail() {
        return email;
    }

    @NonNull
    public CustomerStatus getStatus() {
        return status;
    }

    @NonNull
    public KycStatus getKycStatus() {
        return kycStatus;
    }

    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Uid của cán bộ tạo hồ sơ. */
    @NonNull
    public String getCreatedBy() {
        return createdBy;
    }

    /**
     * Khách đang hoạt động: điều kiện để mở tài khoản và lập khoản vay. Chỉ cần CCCD đã xác minh lúc tạo khách; khuôn
     * mặt do khách tự đăng ký sau nên không còn là điều kiện (trước đây đòi kycStatus ENROLLED làm danh sách chọn khách rỗng).
     */
    public boolean isEligibleForAccounts() {
        return status == CustomerStatus.ACTIVE;
    }

    /** Chữ cái viết hoa của tên (từ cuối họ tên) để làm avatar. */
    @NonNull
    public String getInitial() {
        String name = fullName.trim();
        if (name.isEmpty()) {
            return "?";
        }
        return name.substring(name.lastIndexOf(' ') + 1).substring(0, 1).toUpperCase(java.util.Locale.ROOT);
    }
}
