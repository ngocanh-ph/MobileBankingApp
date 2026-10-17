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

- Các khóa được đưa vào `BuildConfig` lúc build; sửa `local.properties` thì build lại.
- Chạy kiểm tra: `.\gradlew.bat assembleDebug`, `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat lintDebug`.
