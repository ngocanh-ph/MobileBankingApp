package com.example.mobilebanking.data.identity;

import com.example.mobilebanking.data.firebase.FirebaseDataException;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.repository.identity.CredentialStore;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.Collections;

/**
 * Mật khẩu nằm ở Firebase Auth (băm phía Google); cờ phải đổi mật khẩu nằm ở users/{uid}.mustChangePassword. Mọi hàm
 * chờ mạng nên chỉ gọi từ luồng nền, và chỉ áp dụng cho người đang đăng nhập (client không đổi được mật khẩu người khác).
 */
public class FirebaseCredentialStore implements CredentialStore {

    private final FirebaseAuth auth;
    private final FirebaseFirestore db;

    public FirebaseCredentialStore(@NonNull FirebaseAuth auth, @NonNull FirebaseFirestore db) {
        this.auth = auth;
        this.db = db;
    }

    @Override
    public boolean hasCredentials(@NonNull String userId) {
        FirebaseUser current = auth.getCurrentUser();
        return current != null && current.getUid().equals(userId);
    }

    /** Xác thực lại bằng mật khẩu hiện tại; sai mật khẩu trả false, lỗi mạng ném {@link FirebaseDataException}. */
    @Override
    public boolean verify(@NonNull String userId, @NonNull String password) {
        FirebaseUser current = auth.getCurrentUser();
        if (current == null || !current.getUid().equals(userId) || current.getEmail() == null) {
            return false;
        }
        AuthCredential credential = EmailAuthProvider.getCredential(current.getEmail(), password);
        try {
            FirebaseEnv.await(current.reauthenticate(credential));
            return true;
        } catch (FirebaseDataException e) {
            if (e.getCause() instanceof FirebaseAuthInvalidCredentialsException
                    || e.getCause() instanceof FirebaseAuthInvalidUserException) {
                return false;
            }
            throw e;
        }
    }

    @Override
    public boolean mustChangePassword(@NonNull String userId) {
        DocumentSnapshot doc = FirebaseEnv.await(db.collection(FirestoreMappers.USERS).document(userId).get());
        return Boolean.TRUE.equals(doc.get("mustChangePassword"));
    }

    /** Chỉ ghi cờ phải đổi mật khẩu; mật khẩu thật của user khác do cán bộ đặt lúc tạo (FirebaseCustomerRepository). */
    @Override
    public void register(@NonNull String userId, @NonNull String password, boolean mustChange) {
        FirebaseEnv.await(db.collection(FirestoreMappers.USERS).document(userId)
                .set(Collections.singletonMap("mustChangePassword", mustChange), SetOptions.merge()));
    }

    @Override
    public void setPassword(@NonNull String userId, @NonNull String newPassword) {
        FirebaseUser current = auth.getCurrentUser();
        if (current == null || !current.getUid().equals(userId)) {
            throw new IllegalStateException("Chỉ đổi được mật khẩu của người đang đăng nhập");
        }
        FirebaseEnv.await(current.updatePassword(newPassword));
        // Chỉ ghi khi cờ đang bật: đổi mật khẩu thường không cần chạm vào users/{uid}
        if (mustChangePassword(userId)) {
            FirebaseEnv.await(db.collection(FirestoreMappers.USERS).document(userId)
                    .update("mustChangePassword", false));
        }
    }
}
