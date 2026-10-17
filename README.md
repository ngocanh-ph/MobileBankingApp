# MobileBankingApp

## Thiết lập khóa (không commit)

Thêm vào `local.properties` ở thư mục gốc (file này nằm trong .gitignore):

```
VNPAY_TMN_CODE=MAVSBX01
VNPAY_HASH_SECRET=<chuỗi bí mật bất kỳ cho bản mock, hoặc hashSecret của VNPay sandbox>
```

Thiếu hai khóa này app vẫn chạy nhưng màn Nạp tiền qua VNPay báo chưa được cấu hình.
