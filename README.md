# WristBridge

Ứng dụng Android viết bằng Kotlin để làm việc với đồng hồ Xiaomi. Thiết bị mục tiêu đầu tiên là Xiaomi Watch S5 46 mm Bluetooth bản Global.

## Mục tiêu PoC 0.1 và 0.2

- Xem các thiết bị đã ghép đôi trên điện thoại.
- Mở kết nối Bluetooth Classic RFCOMM, gửi yêu cầu đọc phiên bản SPP và hiển thị phản hồi.
- Tự đóng kết nối sau phép thử hoặc khi người dùng hủy. Giữ nguyên ghép đôi và dữ liệu Mi Fitness.
- Xem và sao chép báo cáo chẩn đoán đã lược bỏ thông tin nhận dạng.

Bản thử này chưa xác thực tài khoản, đọc firmware hoặc cài ứng dụng RPK. Không cần cung cấp AuthKey.

## Cài và thử trên điện thoại

1. Đăng nhập GitHub bằng tài khoản có quyền đọc repo. Mở [Android APK](https://github.com/xuantruongg03/WristBridge/actions/workflows/android.yml), chọn lần chạy thành công trên `main` rồi tải **WristBridge-debug.apk** trong phần Artifacts. APK lưu 30 ngày, tùy chính sách của repo.
2. Cài trên Android 8.0 trở lên. Đây là bản debug. Mỗi runner mới có thể ký bằng một khóa khác. Nếu Android báo xung đột chữ ký khi cập nhật, chỉ gỡ **WristBridge** rồi cài lại. Giữ nguyên Mi Fitness và Notify.
3. Bật Bluetooth. Trên Android 12 trở lên, cấp quyền **Thiết bị ở gần**. App chỉ đọc danh sách đã ghép đôi, không quét tìm thiết bị mới.
4. Đặt đồng hồ gần điện thoại, giữ Mi Fitness hoạt động cho lần thử đầu. Chọn đúng **Watch S5 46mm** và nhấn **Thử kết nối**. App hỏi xác nhận nếu tên thiết bị không khớp.
5. Chờ tối đa 12 giây khi mở socket và 8 giây ở bước gửi/nhận phiên bản. Có thể hủy hoặc chuyển app sang nền để đóng kết nối. Kết quả mong đợi là **SPP v2**, chưa được kiểm chứng trên mọi firmware Global.
6. Sau khi phiên thử kết thúc, kiểm tra đồng bộ trong Mi Fitness. Nếu không mở được RFCOMM, thử tạm dừng kết nối Notify rồi thử lại. Chỉ tạm dừng Mi Fitness nếu cần, mở lại để đồng bộ sau khi thử. Không xóa dữ liệu, không chọn quên thiết bị, không ghép đôi lại.
7. Dùng **Nhật ký → Sao chép báo cáo** để chia sẻ kết quả. Ghi thêm có tạm dừng ứng dụng nào hay không. Không gửi khóa, địa chỉ Bluetooth hay nhật ký Mi Fitness.

## Phạm vi kỹ thuật

- `:app` chứa giao diện Compose tiếng Việt, lựa chọn thiết bị, RFCOMM qua UUID SPP chuẩn và quản lý phiên thử. Chỉ dùng API công khai của Android. Không đăng nhập, không chạy nền và không yêu cầu quyền Internet.
- `:protocol:xiaomi` là thư viện Kotlin/JVM cho tên thiết bị và khung hỏi phiên bản trước khi xác thực. Giới hạn đọc 8 KiB, báo lỗi nếu chỉ nhận echo hoặc gói thiếu. Tên chỉ là gợi ý, phiên bản tới từ đồng hồ.
- Báo cáo chỉ gồm phiên bản app, API Android, trạng thái Bluetooth, thời gian tương đối và các sự kiện định sẵn. Tên và phần cuối địa chỉ chỉ hiển thị trên màn hình chọn thiết bị.

## Build

Dùng JDK 17, Android SDK Platform 36, Build Tools 35.0.0 và Gradle Wrapper đi kèm.

```sh
./gradlew :protocol:xiaomi:test :app:testDebugUnitTest :app:assembleDebug
```

APK nằm ở `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions chạy khi push vào `main`, mở PR vào `main` hoặc chọn **Run workflow**. Workflow kiểm tra chữ ký và ghi SHA-256 vào phần tóm tắt.

## Tài liệu giao thức

Tham khảo [OronBox v1.3.0](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/xiaomi_device_component.dart#L61-L73) và [Gadgetbridge](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppSupport.java#L263-L285). Bộ kiểm thử sử dụng phản hồi mô phỏng. WristBridge chỉ gửi một yêu cầu đọc phiên bản qua socket đã chọn. Không có lệnh xác thực, thay đổi ghép đôi hoặc truyền file trong bản này.
