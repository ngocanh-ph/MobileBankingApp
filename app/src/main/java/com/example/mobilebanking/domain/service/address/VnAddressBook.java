package com.example.mobilebanking.domain.service.address;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.rules.TextNormalizer;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Danh bạ hành chính Việt Nam (tỉnh/thành và phường/xã) đọc từ file asset {@code vn_address.json} (dữ liệu công khai
 * provinces.open-api.vn, bản 34 tỉnh/thành, đã rút gọn). Chạy offline. Mỗi tỉnh gồm tên hiển thị ("TP. Hồ Chí Minh",
 * "Hà Nội") và danh sách phường/xã đã sắp xếp ("P. Bến Nghé").
 */
public final class VnAddressBook {

    private final Map<String, List<String>> wardsByProvince;

    private VnAddressBook(@NonNull Map<String, List<String>> wardsByProvince) {
        this.wardsByProvince = wardsByProvince;
    }

    /** Đọc từ nội dung JSON dạng {@code [{"n":"Tên tỉnh","w":["Phường 1", ...]}, ...]}. */
    @NonNull
    public static VnAddressBook parse(@NonNull String json) throws JSONException {
        JSONArray array = new JSONArray(json);
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject province = array.getJSONObject(i);
            JSONArray wards = province.getJSONArray("w");
            List<String> list = new ArrayList<>(wards.length());
            for (int j = 0; j < wards.length(); j++) {
                list.add(wards.getString(j));
            }
            map.put(province.getString("n"), Collections.unmodifiableList(list));
        }
        return new VnAddressBook(Collections.unmodifiableMap(map));
    }

    /** Tên các tỉnh/thành theo thứ tự hiển thị (thành phố lớn trước, còn lại theo chữ cái). */
    @NonNull
    public List<String> provinces() {
        return new ArrayList<>(wardsByProvince.keySet());
    }

    /** Phường/xã của một tỉnh; rỗng nếu tên tỉnh không có trong danh bạ. */
    @NonNull
    public List<String> wardsOf(@NonNull String province) {
        List<String> wards = wardsByProvince.get(province);
        return wards == null ? Collections.<String>emptyList() : wards;
    }

    /** Lọc theo từ khóa không phân biệt dấu và hoa thường; từ khóa rỗng trả nguyên danh sách. */
    @NonNull
    public static List<String> filter(@NonNull List<String> names, @NonNull String query) {
        String needle = TextNormalizer.forSearch(query);
        if (needle.isEmpty()) {
            return names;
        }
        List<String> result = new ArrayList<>();
        for (String name : names) {
            if (TextNormalizer.forSearch(name).contains(needle)) {
                result.add(name);
            }
        }
        return result;
    }

    /** Ghép địa chỉ hiển thị: "Số nhà, tên đường, Phường, Tỉnh"; bỏ phần trống. */
    @NonNull
    public static String compose(@NonNull String street, @NonNull String ward, @NonNull String province) {
        StringBuilder out = new StringBuilder();
        for (String part : new String[]{street.trim(), ward.trim(), province.trim()}) {
            if (part.isEmpty()) {
                continue;
            }
            if (out.length() > 0) {
                out.append(", ");
            }
            out.append(part);
        }
        return out.toString();
    }
}
