<img src="docs/wristbridge.svg" width="96" height="96" alt="Biểu tượng WristBridge" />

# WristBridge

Ứng dụng Android viết bằng Kotlin cho Xiaomi Watch S5 46 mm Bluetooth bản Global.

## PoC 0.3.0-icon

Bản này thay biểu tượng ứng dụng, hỗ trợ biểu tượng theo màu hệ thống trên Android 13 trở lên và giữ nguyên chức năng của 0.3.0.

Có thể lưu AuthKey trước khi mở được RFCOMM. **Đã lưu trên máy** nghĩa là ứng dụng đã đọc và giải mã thành công khóa cục bộ. Bản này chưa xác thực khóa với đồng hồ, đọc firmware hay cài RPK. Phép thử Bluetooth chỉ hỏi phiên bản SPP rồi đóng kết nối.

## Cài trên điện thoại

1. Đăng nhập GitHub bằng tài khoản có quyền đọc repo. Mở [Android APK](https://github.com/xuantruongg03/WristBridge/actions/workflows/android.yml), chọn lần chạy thành công trên `main` rồi tải **WristBridge-0.3.0-icon.apk** trong phần Artifacts. Thời hạn lưu là 30 ngày, tùy chính sách repo.
2. Cài trên Android 8 trở lên. APK tắt gỡ lỗi và dùng chứng chỉ thử nghiệm có thể thay đổi giữa các lần build. Nếu gặp xung đột chữ ký, chỉ gỡ **WristBridge** rồi cài lại. Gỡ WristBridge cũng xóa khóa cục bộ của ứng dụng. Hãy đảm bảo có thể nhập lại khóa trước khi gỡ các bản từ 0.3.0.
3. Bật Bluetooth. Trên Android 12 trở lên, cấp quyền **Thiết bị ở gần**. Chọn đúng đồng hồ đã ghép đôi, đối chiếu phần cuối địa chỉ nếu có nhiều thiết bị cùng tên. Không chọn quên thiết bị, không ghép đôi lại, không xóa dữ liệu của Mi Fitness hay Notify.

## Kiểm tra lưu khóa

1. Dưới đồng hồ đang chọn, bấm **Nhập AuthKey**. Nhập 32 ký tự hex (0–9, a–f, A–F), có thể thêm tiền tố `0x`. Nếu chỉ thử giao diện và lưu trữ, có thể dùng 32 ký tự hex giả rồi xóa sau. Khóa đúng định dạng vẫn có thể sai với đồng hồ.
2. Nhấn **Lưu khóa**. Chờ trạng thái **Đã lưu trên máy** rồi đóng và mở lại ứng dụng để kiểm tra. Đổi thiết bị sẽ đổi trạng thái khóa tương ứng.
3. **Đổi khóa** mở ô trống. **Xóa** yêu cầu xác nhận và chỉ tác động đến khóa của thiết bị đang chọn trong WristBridge. Nếu không đọc được khóa, hãy thử mở lại ứng dụng trước khi quyết định thay hoặc xóa.
4. Không gửi AuthKey cho người khác, đưa vào GitHub hoặc ghi trong báo cáo. Nếu dán khóa từ clipboard, hãy xóa khỏi lịch sử clipboard sau khi dùng.

## Kiểm tra RFCOMM

1. Đặt đồng hồ gần điện thoại, bấm **Thử kết nối**. Ứng dụng kiểm tra ghép đôi, ghi nhận loại Bluetooth và dữ liệu dịch vụ Android đã lưu, sau đó mở socket SPP chuẩn. Danh sách dịch vụ có thể chưa đầy đủ. Phép thử chờ tối đa 12 giây khi kết nối và 8 giây để gửi/nhận phiên bản. Hủy hoặc chuyển ứng dụng sang nền sẽ đóng socket.
2. Nếu lỗi khi mở kênh, thử tạm dừng kết nối Notify rồi bấm **Thử lại**. Nếu vẫn lỗi, tạm dừng Mi Fitness và thử lại. Có thể dùng **Buộc dừng** trong Cài đặt Android nếu ứng dụng tự kết nối lại. Giữ nguyên dữ liệu và ghép đôi. Một lần mở kênh thất bại chưa đủ kết luận ứng dụng nào chiếm kênh.
3. Nếu cách chuẩn vẫn không mở được socket, chọn **Thử RFCOMM tương thích**. Chế độ tùy chọn này dùng API RFCOMM không yêu cầu xác thực kênh, chỉ gửi gói hỏi phiên bản công khai. Cả hai chế độ đều không dùng AuthKey. Hai lần thử sẽ xuất hiện cùng nhau trong nhật ký.
4. Ghi nhận phiên bản SPP hoặc chọn **Nhật ký → Sao chép báo cáo** nếu lỗi. Báo cáo chỉ gồm phiên bản app, API Android, trạng thái Bluetooth, thời gian tương đối và sự kiện định sẵn. Ghi thêm ứng dụng nào đang kết nối khi thử. Không cần gửi nhật ký Mi Fitness.
5. Mở lại Mi Fitness và Notify sau khi thử, kiểm tra đồng bộ. Kết nối thực tế còn phụ thuộc điện thoại và firmware đồng hồ.

## Bảo mật và kiến trúc

- `:app` dùng Compose, API Bluetooth công khai và Android Keystore. Ô nhập ẩn toàn bộ ký tự, chặn chụp màn hình trong hộp thoại và không lưu nội dung khi tạo lại giao diện. Không hiển thị lại khóa đã lưu.
- Mỗi thiết bị có một khóa AES-256 riêng trong Android Keystore. Bản ghi AES-GCM có IV ngẫu nhiên và thẻ xác thực 128 bit, gắn với thiết bị bằng dữ liệu xác thực bổ sung. Tệp mã hóa được thay thế nguyên tử trong thư mục riêng `noBackupFilesDir`. Ứng dụng tắt sao lưu, không đăng nhập Xiaomi và không yêu cầu quyền Internet.
- Quyền Bluetooth dùng để đọc thiết bị đã ghép đôi, dừng quá trình dò tìm đang diễn ra trước khi kết nối nếu có quyền và mở RFCOMM. Ứng dụng không bắt đầu quét, sửa ghép đôi hay can thiệp vào ứng dụng khác.
- `:protocol:xiaomi` là thư viện Kotlin/JVM chỉ xử lý tên thiết bị và khung hỏi phiên bản trước khi xác thực. Giới hạn đọc 8 KiB, báo lỗi nếu chỉ nhận echo hoặc gói thiếu.

## Build

Dùng JDK 17, Android SDK Platform 36, Build Tools 35.0.0 và Gradle Wrapper đi kèm.

```sh
./gradlew :protocol:xiaomi:test :app:testDebugUnitTest :app:assemblePoc
```

APK nằm ở `app/build/outputs/apk/poc/app-poc.apk`. GitHub Actions chạy khi push vào `main`, mở PR vào `main` hoặc chọn **Run workflow**. Workflow kiểm tra chữ ký, phiên bản, cờ gỡ lỗi và quyền Internet, sau đó ghi SHA-256 vào phần tóm tắt.

Kiểm thử JVM dùng khóa AES tạm với bộ cung cấp khóa mô phỏng và phản hồi SPP giả lập. Cần kiểm tra Android Keystore và kết nối với đồng hồ trên điện thoại thật.

## Tài liệu giao thức

Tham khảo [OronBox v1.3.0](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/xiaomi_device_component.dart#L61-L73) và [Gadgetbridge](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppSupport.java#L263-L285). Bộ kiểm thử sử dụng phản hồi mô phỏng. WristBridge chỉ gửi một yêu cầu đọc phiên bản qua socket đã chọn. Không có lệnh xác thực, thay đổi ghép đôi hoặc truyền file trong bản này.
