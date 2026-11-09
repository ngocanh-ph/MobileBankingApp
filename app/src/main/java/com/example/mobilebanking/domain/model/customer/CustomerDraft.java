package com.example.mobilebanking.domain.model.customer;

import androidx.annotation.NonNull;

import java.time.LocalDate;

/** Thông tin khách hàng cán bộ đã nhập và kiểm tra hợp lệ, chờ eKYC xong mới lưu thành {@link Customer}. */
public final class CustomerDraft {

    private final String fullName;
    private final String nationalId;
    private final String phone;
    private final LocalDate dateOfBirth;
    private final String address;
    private final String email;

    public CustomerDraft(@NonNull String fullName, @NonNull String nationalId, @NonNull String phone,
                         @NonNull LocalDate dateOfBirth, @NonNull String address, @NonNull String email) {
        this.fullName = fullName;
        this.nationalId = nationalId;
        this.phone = phone;
        this.dateOfBirth = dateOfBirth;
        this.address = address;
        this.email = email;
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

    @NonNull
    public String getAddress() {
        return address;
    }

    @NonNull
    public String getEmail() {
        return email;
    }
}
