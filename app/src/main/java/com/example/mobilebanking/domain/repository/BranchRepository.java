package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.branch.Branch;

import java.util.List;

/** Danh sách chi nhánh và ATM (branches). Mock trong bộ nhớ, sau này đọc từ Firestore. */
public interface BranchRepository {

    @NonNull
    LiveData<Resource<List<Branch>>> getBranches();

    /** Ảnh chụp hiện tại, dùng ở luồng nền hoặc cho chatbot. */
    @NonNull
    List<Branch> getBranchesNow();
}
