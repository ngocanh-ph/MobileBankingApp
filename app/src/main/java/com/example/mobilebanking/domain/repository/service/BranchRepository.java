package com.example.mobilebanking.domain.repository.service;

import com.example.mobilebanking.domain.model.service.Branch;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;

import java.util.List;

/** Danh sách chi nhánh và ATM (branches). Mock trong bộ nhớ, sau này đọc từ Firestore. */
public interface BranchRepository {

    @NonNull
    LiveData<Resource<List<Branch>>> getBranches();

    /** Ảnh chụp hiện tại, dùng ở luồng nền hoặc cho chatbot. */
    @NonNull
    List<Branch> getBranchesNow();
}
