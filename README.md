# MobileBankingApp

Ứng dụng ngân hàng số minh họa (môn Mobile Apps Development, TDTU). Chi tiết thiết kế nằm trong thư mục `docs/`.

## Thiết lập môi trường

- Android Studio mới nhất, JDK 11, Android SDK 26 trở lên (minSdk 26).
- Khóa và secret để trong `local.properties` ở thư mục gốc, file này nằm trong `.gitignore` và **không được commit**.
- Sao chép `local.properties.example` thành `local.properties` rồi điền giá trị (Android Studio tự thêm `sdk.dir`):

| Khóa | Dùng cho | Khi thiếu |
|---|---|---|
| `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET` | Nạp tiền qua VNPay giả lập (ký và kiểm tra HMAC SHA512) | App vẫn chạy, màn Nạp tiền báo chưa được cấu hình |
| `ORS_API_KEY` | Chỉ đường đi bộ qua OpenRouteService | App tự dùng đường thẳng ước tính |
| `USE_FIREBASE` | `true`: dùng Firebase Spark (Auth + Firestore); `false`: dữ liệu mock trong bộ nhớ | Mặc định mock (demo offline, unit test) |

- Các khóa được đưa vào `BuildConfig` lúc build; sửa `local.properties` thì build lại.
- Chạy kiểm tra: `.\gradlew.bat assembleDebug`, `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat lintDebug`.

## Firebase (Spark, 0 đồng)

1. Lấy `google-services.json` của project Firebase từ console (Project settings, app Android `com.example.mobilebanking`) và đặt vào `app/google-services.json`. File này **không được commit**; `app/google-services.json.example` là mẫu giá trị giả. Thiếu file thì app vẫn build và chạy bản mock.
2. Trong console: Authentication, bật **Email/Password**; Firestore Database, tạo database ở **test mode** (chỉ để nạp dữ liệu mẫu lần đầu).
3. Đặt `USE_FIREBASE=true` trong `local.properties`, build bản debug, ở màn Đăng nhập bấm **[Debug] Nạp dữ liệu mẫu lên Firebase**. Tài khoản demo ở đầu `docs/TEST_CHECKLIST.md`.
4. Dán nội dung `firestore.rules` vào Firestore, tab Rules, Publish. Từ Khối 10 dùng **Rules v2** (số dư chỉ đổi kèm document `transactions`). Kiểm Rules bằng Emulator: xem `firebase/rules-test/README.md`.

