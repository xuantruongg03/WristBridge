<img src="docs/wristbridge.svg" width="96" height="96" alt="Biểu tượng WristBridge" />

# WristBridge 0.4.2

Ứng dụng Android viết bằng Kotlin để kết nối Xiaomi Watch S5 46 mm Bluetooth Global, xem ứng dụng trên đồng hồ và cài tệp RPK từ điện thoại. Phiên bản thử nghiệm này dùng ghép đôi hiện có và AuthKey do chủ đồng hồ cung cấp.

**Nhật ký Mi Fitness** · Bản 0.4.2 có thể đối chiếu Watch S5 Global với ZIP và thử SPP + L1 trên điện thoại mà không cần đăng nhập Xiaomi. ZIP chỉ cung cấp thông tin nhận diện trong WristBridge. Ứng dụng không tìm hoặc nhập AuthKey từ nhật ký. Để đọc ứng dụng và cài RPK, cần khóa đã lưu, nhập thủ công hoặc [liên kết chia sẻ thiết bị](docs/xiaomi-account.md).

**Mức kiểm chứng** · Trên Watch S5 thật, 0.4.0 Build 17 nhận SPP v3 rồi mất kết nối sau khoảng 3,4 giây theo dõi thụ động. Đã thử nhập khóa, xác thực và cài RPK trên đồng hồ mô phỏng. Cần xác nhận trên S5 Global `miwear.watch.p62g` firmware `3.222.007`.

## Cài trên điện thoại

1. Chủ repo [thiết lập khóa ký APK một lần](docs/signing.md). GitHub Actions chỉ xuất APK khi đã đối chiếu thành công chứng chỉ ký cố định.
2. Trên Android 8 trở lên, mở [Android APK](https://github.com/xuantruongg03/WristBridge/actions/workflows/android.yml) và chọn lần chạy trên `main` có liên kết tải `WristBridge-0.4.2-build<số>.apk` trong **Summary**. Artifacts được lưu tối đa 30 ngày theo workflow.
3. Nếu đang dùng bản ký cố định cùng chứng chỉ, chọn **Cập nhật** để giữ AuthKey. Nếu chuyển từ APK cũ dùng khóa debug tạm thời, [đọc hướng dẫn trước khi gỡ WristBridge](docs/signing.md#chuyển-từ-apk-cũ). Gỡ WristBridge sẽ xóa khóa lưu trong ứng dụng.
4. Bật Bluetooth và cấp quyền **Thiết bị ở gần** trên Android 12 trở lên. Chọn đúng Watch S5 đã ghép đôi, đối chiếu phần cuối địa chỉ. Giữ nguyên Mi Fitness, Notify, dữ liệu và ghép đôi hiện tại.

## Kiểm tra Watch S5 từ ZIP

1. Chọn đồng hồ đã ghép đôi, mở **Nhật ký Mi Fitness → Chọn ZIP** và chọn tệp ZIP gốc đã xuất. Không cần giải nén hay cấp quyền truy cập toàn bộ bộ nhớ.
2. Kiểm tra model, firmware và phiên bản Mi Fitness. Nếu chỉ còn hai byte cuối của địa chỉ, WristBridge yêu cầu xác nhận thiết bị. Nếu có nhiều thiết bị cùng đuôi, ứng dụng sẽ báo chưa thể xác định. Bản ghi trong ZIP phản ánh thời điểm ghi log.
3. Để kiểm tra Bluetooth, tạm ngắt phiên đang dùng đồng hồ của Notify và Mi Fitness, giữ nguyên ghép đôi và dữ liệu. Việc chọn ZIP không tự mở kết nối.
4. Nếu chưa có khóa và thông tin khớp, chọn **Kiểm tra SPP và L1**. Ứng dụng kiểm tra phiên bản SPP rồi thương lượng cấu hình L1 ngay trên cùng kênh RFCOMM tương thích. Khi nhận được cấu hình hợp lệ, ứng dụng chủ động đóng kênh. Bước này chưa xác thực và không gửi lệnh cài.
5. Nếu có khóa, **Kết nối và đọc ứng dụng** vẫn dùng khóa đã lưu của thiết bị được chọn. ZIP không ghi đè hay xóa khóa. Dùng **Bỏ kết quả ZIP** để trở về chế độ trước đó.

Ứng dụng đọc ZIP theo luồng, không lưu bản sao, không mở gói lồng nhau và không đưa nội dung log hay địa chỉ vào báo cáo. Chỉ giữ kết quả đối chiếu và phiên bản trong bộ nhớ của tiến trình. Giới hạn 32 MiB cho ZIP, 128 mục, 24 MiB mỗi mục và 96 MiB tổng dữ liệu sau giải nén. Hỗ trợ bản ghi thiết bị của `miwear.watch.p62g` trong các log XiaomiFit device, main, persistent và bản sao lưu của chúng.

## Thử cài một ứng dụng

1. Nếu chưa có khóa, bấm **Nhập từ OronBox → Dán và kiểm tra** với liên kết **Share QR** của thiết bị đã có khóa. Nếu đã biết khóa, chọn **Nhập AuthKey** và nhập 32 ký tự hex, có thể kèm tiền tố `0x`. Bấm **Lưu khóa**. Trạng thái **Đã lưu trên máy** chỉ xác nhận điện thoại đọc được khóa.
2. Bấm **Kết nối và đọc ứng dụng**. WristBridge mở RFCOMM tương thích, đọc SPP, thiết lập L1, xác thực hai chiều rồi đọc danh sách trên cùng một kết nối. Khi thấy **Đã kết nối**, bấm **Xem** hoặc biểu tượng làm mới để kiểm tra danh sách.
3. Bấm **Chọn tệp RPK** và chọn tệp từ nguồn tin cậy. Cũng có thể chọn trước khi kết nối bằng nút **Chọn RPK**. Tệp chỉ được kiểm tra trên điện thoại ở bước này.
4. Bấm **Cài RPK lên đồng hồ**. Kiểm tra thiết bị, tên gói, phiên bản, kích thước và SHA-256 trước khi xác nhận **Cài đặt** hoặc **Cập nhật**. Nếu đồng hồ hỏi, xác nhận trực tiếp trên đồng hồ. Chọn **Hủy** để quay lại mà chưa gửi yêu cầu cài.
5. Theo dõi tiến độ theo số phần đã được xác nhận. Chờ **Cài đặt thành công** và danh sách tự cập nhật. Mở ứng dụng trên đồng hồ để kiểm tra rồi bấm **Ngắt kết nối**. Khi đang chờ thao tác, phiên tự đóng sau 10 phút.

Khi chưa lưu AuthKey và chưa đối chiếu được ZIP, **Thử kết nối** gửi Hello rồi theo dõi thụ động 30 hoặc 60 giây. Đồng hồ có thể đóng phiên thụ động. Phiên có AuthKey đi thẳng từ Hello sang L1 và xác thực, không đợi bộ đếm này.

## Chẩn đoán

Mở **Nhật ký → Sao chép báo cáo** trước lần kết nối kế tiếp. Báo cáo gồm phiên bản, trạng thái Bluetooth, thời điểm, bước xử lý và mã lỗi. Không gửi AuthKey, tệp khóa ký hoặc log Mi Fitness.

| Dấu hiệu | Cách xử lý |
| --- | --- |
| Lỗi mở RFCOMM trước Hello | Chưa sử dụng AuthKey để xác thực. Giữ đồng hồ gần điện thoại, tạm dừng phiên truyền của ứng dụng khác nếu có. Không hủy ghép đôi. |
| Nhận SPP v3 rồi dừng ở L1 | Đã có phản hồi Hello. Xem lỗi cấu hình, CRC hoặc thời gian chờ trong nhật ký. |
| Không xác thực được | Kiểm tra khóa tương ứng với thiết bị. Chỉ dùng **Đổi khóa** khi đã có khóa đúng. |
| Đã xác thực nhưng chưa đọc được danh sách | Ghi nhận mã phản hồi. Bản này cần đọc danh sách thành công trước khi cho cài. |
| Đồng hồ từ chối cài | Kiểm tra mã lỗi, dung lượng, pin, phiên bản và khả năng hỗ trợ RPK của firmware. |
| Đủ 100% hoặc đã ngắt trước khi nhận kết quả | Kiểm tra trực tiếp trên đồng hồ và kết nối lại để đọc danh sách trước khi thử lại. Đồng hồ có thể tiếp tục cài sau khi ngắt. |

Trong phiên có khóa, nếu Android báo kênh đóng trong hai giây đầu khi mở RFCOMM, ứng dụng đóng socket cũ, chờ một giây và thử lại đúng một lần với cùng phương thức. Không chuyển sang RFCOMM chuẩn. Không tự phát lại yêu cầu cài sau khi đứt kết nối.

## Kiến trúc và giới hạn

- `:app` dùng Jetpack Compose và một dịch vụ tiền cảnh để giữ socket khi mở trình chọn tệp hoặc xoay màn hình. Chỉ dùng thiết bị đã ghép đôi. APK không yêu cầu quyền Internet, không sửa dữ liệu của ứng dụng khác. Phần đăng nhập tùy chọn dùng trình duyệt và máy chủ riêng tại `account/`.
- AuthKey của từng thiết bị được mã hóa AES-256-GCM bằng khóa trong Android Keystore, lưu riêng tại `noBackupFilesDir`. **Đổi khóa** và **Xóa** chỉ tác động đến bản lưu của thiết bị được chọn trong WristBridge. Không đưa khóa vào báo cáo hoặc GitHub. Nếu dán từ clipboard, xóa lịch sử clipboard sau khi dùng.
- `:protocol:xiaomi` xử lý SPP v2/v3, CRC-16/ARC, trao đổi nonce và HMAC, xác nhận AES-CCM và lệnh protobuf dùng AES-CTR theo giao thức Xiaomi. AuthKey không được gửi trực tiếp. Kênh RFCOMM tương thích không yêu cầu xác thực ở tầng Bluetooth và dữ liệu RPK trên kênh MASS không được mã hóa ở tầng ứng dụng.
- Tệp được sao vào bộ nhớ đệm riêng, dọn khi nhập tệp mới. Giới hạn 32 MiB cho RPK, 96 MiB khi giải nén, 4.096 mục và 256 KiB cho `manifest.json` ở thư mục gốc. Kiểm tra đường dẫn, kích thước, CRC, `package`, `versionCode` và đối chiếu lại SHA-256 trước khi gửi. Không xác minh danh tính nhà phát hành hay sửa chữ ký RPK.
- Sau khi đồng hồ chấp nhận yêu cầu cài và đề nghị truyền MASS loại 64, ứng dụng kiểm tra mã nhận diện MD5, vị trí tiếp tục và kích thước phần. Truyền theo cửa sổ có giới hạn, CRC-32, xử lý ACK và NACK. Không hỗ trợ chế độ nén bổ sung hoặc quá 65.535 phần.
- Chỉ báo thành công khi nhận mã cài thành công kèm đúng gói. Nếu phản hồi thiếu tên gói, WristBridge đọc lại danh sách để đối chiếu cả tên gói và mã phiên bản. Phản hồi truyền đủ dữ liệu riêng lẻ chưa xác nhận kết quả cài.

## Build và kiểm thử

Cần JDK 17, Android SDK Platform 36, Build Tools 35.0.0 và Gradle Wrapper đi kèm.

```sh
./gradlew :protocol:xiaomi:test :app:testDebugUnitTest :app:assemblePoc :app:lintDebug
node --test account/xiaomi.test.mjs
```

Gradle tạo APK chưa ký ở `app/build/outputs/apk/poc/app-poc-unsigned.apk`. GitHub Actions chạy kiểm thử, đóng gói và kiểm tra an toàn ký. Chỉ push hoặc **Run workflow** trên `main` mới được ký bằng khóa của repo. Xem [quy trình ký và khôi phục](docs/signing.md).

Các bài kiểm thử JVM dùng khóa giả lập và phản hồi mô phỏng, bao gồm sai khóa, kết nối đóng sớm, gói lỗi, tiếp tục truyền, gửi lại, số thứ tự quay vòng, kết quả đến trước ACK cuối và mất kết nối trước khi đồng hồ trả kết quả.

## Tham khảo giao thức

- [Gadgetbridge, chọn giao thức sau Hello](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppSupport.java#L263-L285) chọn bộ xử lý V2 cho giá trị từ 2 trở lên. [Cấu trúc tham số phiên](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppPacketV2.java#L112-L184) có phiên bản, kích thước gói, cửa sổ gửi và thời gian chờ.
- [OronBox v1.3.0, khởi tạo phiên](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/xiaomi_device_component.dart#L103-L115) và [thiết lập L1](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/protocol/transport/xiaomi_sar_controller.dart#L111-L154) cho thấy bước trao đổi cấu hình sau Hello. Khung L1 dùng tiêu đề 8 byte, thứ tự byte nhỏ trước và CRC-16/ARC trên phần tải. Cấu hình dùng các trường kiểu, độ dài và giá trị.
- [OronBox, xác thực](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/utils/auth_utils.dart) và [cài ứng dụng](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/install_system.dart) mô tả chuỗi yêu cầu và phản hồi của phiên đã ghép đôi.
