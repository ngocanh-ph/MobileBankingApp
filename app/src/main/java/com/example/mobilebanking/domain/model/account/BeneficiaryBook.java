package com.example.mobilebanking.domain.model.account;

import androidx.annotation.NonNull;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Danh bạ người nhận của một khách (Java thuần): thêm, xóa, không trùng cặp bankCode + accountNumber. Đây là danh bạ
 * dùng ở "Chọn người nhận" của luồng chuyển tiền. Tên chủ tài khoản bắt buộc phải do tra cứu (AccountDirectory) trả về
 * nên không thể lưu một người nhận chưa xác minh.
 */
public final class BeneficiaryBook {

    public enum AddResult { ADDED, DUPLICATE, INVALID }

    private final List<Beneficiary> items = new ArrayList<>();
    private int nextId = 1;

    public BeneficiaryBook(@NonNull Collection<Beneficiary> initial) {
        items.addAll(initial);
        for (Beneficiary beneficiary : initial) {
            String id = beneficiary.getId();
            if (id.startsWith("b")) {
                try {
                    nextId = Math.max(nextId, Integer.parseInt(id.substring(1)) + 1);
                } catch (NumberFormatException ignored) {
                    // id không theo dạng b<số>: bỏ qua
                }
            }
        }
    }

    @NonNull
    public List<Beneficiary> list() {
        return new ArrayList<>(items);
    }

    /** Kết quả thêm; người nhận mới nằm ở {@link #lastAdded} khi ADDED. */
    private Beneficiary lastAdded;

    @NonNull
    public AddResult add(@NonNull String bankCode, @NonNull String accountNumber, @NonNull String verifiedName,
                         @NonNull String alias, @NonNull Instant now) {
        if (bankCode.trim().isEmpty() || accountNumber.trim().isEmpty() || verifiedName.trim().isEmpty()
                || !accountNumber.matches("\\d{6,20}")) {
            return AddResult.INVALID;
        }
        for (Beneficiary item : items) {
            if (item.isSameAccount(bankCode, accountNumber)) {
                return AddResult.DUPLICATE;
            }
        }
        lastAdded = new Beneficiary("b" + nextId++, bankCode, accountNumber, verifiedName.trim(), now, alias);
        items.add(lastAdded);
        return AddResult.ADDED;
    }

    /** Người nhận vừa thêm thành công gần nhất. */
    @NonNull
    public Beneficiary lastAdded() {
        return lastAdded;
    }

    public boolean remove(@NonNull String id) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(id)) {
                items.remove(i);
                return true;
            }
        }
        return false;
    }
}
