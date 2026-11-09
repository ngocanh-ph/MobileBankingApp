package com.example.mobilebanking.domain.model.customer;

import androidx.annotation.NonNull;

/** Hồ sơ của cán bộ (users/{uid} role OFFICER): thông tin ngân hàng quản lý và thông tin liên hệ tự sửa được. */
public final class OfficerProfile {

    private final String uid;
    private final String fullName;
    private final String employeeCode;
    private final String branchName;
    private final String phone;
    private final String email;
    private final String address;

    public OfficerProfile(@NonNull String uid, @NonNull String fullName, @NonNull String employeeCode,
                          @NonNull String branchName, @NonNull String phone, @NonNull String email,
                          @NonNull String address) {
        this.uid = uid;
        this.fullName = fullName;
        this.employeeCode = employeeCode;
        this.branchName = branchName;
        this.phone = phone;
        this.email = email;
        this.address = address;
    }

    @NonNull
    public String getUid() {
        return uid;
    }

    @NonNull
    public String getFullName() {
        return fullName;
    }

    @NonNull
    public String getEmployeeCode() {
        return employeeCode;
    }

    @NonNull
    public String getBranchName() {
        return branchName;
    }

    @NonNull
    public String getPhone() {
        return phone;
    }

    @NonNull
    public String getEmail() {
        return email;
    }

    @NonNull
    public String getAddress() {
        return address;
    }

    @NonNull
    public OfficerProfile withContact(@NonNull String newEmail, @NonNull String newAddress) {
        return new OfficerProfile(uid, fullName, employeeCode, branchName, phone, newEmail, newAddress);
    }
}
