<img src="docs/wristbridge.svg" width="96" height="96" alt="Biểu tượng WristBridge" />

# WristBridge 0.4.4

WristBridge kết nối với Xiaomi Watch S5 46 mm Bluetooth Global để xem ứng dụng và cài RPK từ Android. Xác nhận tệp **trước khi kết nối** một lần. Nếu đường truyền bị ngắt sớm, WristBridge có thể tự mở lại kênh và tiếp tục cùng tệp trên cùng đồng hồ.

**Giữ khóa đã lưu.** Hãy cài đè lên Build 20 cùng chữ ký. Đọc danh sách và cài RPK cần AuthKey đã lưu trong WristBridge cho đúng đồng hồ. Từ bản 0.4.3, ứng dụng không còn nhập thủ công, liên kết chia sẻ hoặc đăng nhập Xiaomi. ZIP Mi Fitness chỉ dùng để đối chiếu thiết bị. Khi cài mới hoặc khi mất khóa, bạn chỉ có thể thử Bluetooth, SPP và L1.

**Mức kiểm chứng.** Watch S5 Global `miwear.watch.p62g` firmware `3.222.007` đã xác thực qua SPP v3, L1 với MPS 32768 và cửa sổ 3. Build 19 mất kênh lúc chờ sau khi đọc danh sách. Build 20 đã được chấp nhận truyền MASS rồi mất kênh khi chưa nhận ACK cho 5 phần của RPK. Hai lần mất kênh xảy ra ở +2506 ms và +2507 ms kể từ khi bắt đầu thử kết nối. Chưa xác định được nguyên nhân. Đã thử khôi phục với đồng hồ mô phỏng. Cần kiểm chứng độ ổn định trên S5 thật.

## Cài trên điện thoại

1. Chủ repo [thiết lập khóa ký APK một lần](docs/signing.md). GitHub Actions chỉ xuất APK khi đã đối chiếu thành công chứng chỉ ký cố định.
2. Trên Android 8 trở lên, mở [Android APK](https://github.com/xuantruongg03/WristBridge/actions/workflows/android.yml) và chọn lần chạy trên `main` có liên kết tải `WristBridge-0.4.4-build<số>.apk` trong **Summary**. Artifacts được lưu tối đa 30 ngày theo workflow.
3. Chọn **Cập nhật** trên cùng điện thoại và hồ sơ Android để giữ AuthKey. Nếu Android đòi gỡ ứng dụng, dừng lại và [kiểm tra chữ ký](docs/signing.md#chuyển-từ-apk-cũ). Gỡ hoặc xóa dữ liệu WristBridge sẽ làm mất khóa.
4. Bật Bluetooth và cấp quyền **Thiết bị ở gần** trên Android 12 trở lên. Chọn đúng Watch S5 đã ghép đôi, đối chiếu phần cuối địa chỉ. Giữ nguyên Mi Fitness, Notify, dữ liệu và ghép đôi hiện tại.

## Kiểm tra Watch S5 từ ZIP

1. Chọn đồng hồ đã ghép đôi, mở **Nhật ký Mi Fitness → Chọn ZIP** và chọn tệp ZIP gốc đã xuất. Không cần giải nén hay cấp quyền truy cập toàn bộ bộ nhớ.
2. Kiểm tra model, firmware và phiên bản Mi Fitness. Nếu chỉ còn hai byte cuối của địa chỉ, WristBridge yêu cầu xác nhận thiết bị. Nếu có nhiều thiết bị cùng đuôi, ứng dụng sẽ báo chưa thể xác định. Bản ghi trong ZIP phản ánh thời điểm ghi log.
3. Để kiểm tra Bluetooth, tạm ngắt phiên đang dùng đồng hồ của Notify và Mi Fitness, giữ nguyên ghép đôi và dữ liệu. Việc chọn ZIP không tự mở kết nối.
4. Nếu chưa có khóa và thông tin khớp, chọn **Kiểm tra SPP và L1**. Ứng dụng kiểm tra phiên bản SPP rồi thương lượng cấu hình L1 ngay trên cùng kênh RFCOMM tương thích. Khi nhận được cấu hình hợp lệ, ứng dụng chủ động đóng kênh. Bước này chưa xác thực và không gửi lệnh cài.
5. Nếu có khóa, **Kết nối và đọc ứng dụng** vẫn dùng khóa đã lưu của thiết bị được chọn. ZIP không ghi đè hay xóa khóa. Dùng **Bỏ kết quả ZIP** để trở về chế độ trước đó.

Ứng dụng đọc ZIP theo luồng, không lưu bản sao, không mở gói lồng nhau và không đưa nội dung log hay địa chỉ vào báo cáo. Chỉ giữ kết quả đối chiếu và phiên bản trong bộ nhớ của tiến trình. Giới hạn 32 MiB cho ZIP, 128 mục, 24 MiB mỗi mục và 96 MiB tổng dữ liệu sau giải nén. Hỗ trợ bản ghi thiết bị của `miwear.watch.p62g` trong các log XiaomiFit device, main, persistent và bản sao lưu của chúng.

## Gửi và cài RPK

1. Chọn đúng đồng hồ và kiểm tra mục **AuthKey** hiển thị **Đã lưu trên máy**. Có thể bỏ qua ZIP nếu đã có khóa. Nếu một ứng dụng khác đang truyền tệp, tạm ngắt phiên đó và giữ nguyên ghép đôi.
2. Bấm **Chọn RPK** khi chưa kết nối. Chọn tệp từ nguồn tin cậy. Nút **Gửi và cài RPK** nằm ở cuối màn hình, kèm trạng thái và điều kiện còn thiếu. Chọn tệp chưa tạo kết nối.
3. Bấm **Gửi và cài RPK**. Kiểm tra đồng hồ, tên gói, phiên bản, kích thước và SHA-256. **Kết nối và gửi** cho phép cài mới hoặc cập nhật ứng dụng cùng tên gói. **Hủy** giữ tệp đã chọn.
4. WristBridge mở RFCOMM tương thích, đọc SPP, thiết lập L1, xác thực hai chiều và đọc danh sách. Nếu tất cả thành công, ứng dụng gửi yêu cầu cài ngay trên cùng kênh. Xác nhận trên đồng hồ nếu được hỏi. Mỗi lần xác nhận chỉ áp dụng cho đúng đồng hồ và bản sao tệp vừa chọn trong phiên này.
5. Theo dõi riêng số phần đã ghi vào Bluetooth và số phần đồng hồ đã xác nhận. Nếu hiện **Đang chờ kết nối lại để gửi tiếp**, giữ đồng hồ gần điện thoại và không cần bấm gửi lần nữa. Chờ **Cài đặt thành công** rồi kiểm tra ứng dụng trên đồng hồ. WristBridge tự đọc lại danh sách. Bấm **Ngắt kết nối** khi hoàn tất.

Để chỉ kiểm tra danh sách, dùng **Kết nối và đọc ứng dụng** rồi bấm **Xem**. Kể cả khi đã chọn tệp, thao tác này không tự gửi RPK. Nếu kênh vẫn mở, bạn cũng có thể bấm **Gửi và cài RPK** rồi xác nhận **Cài đặt** hoặc **Cập nhật**. Khi không thao tác trong 10 phút, ứng dụng đóng phiên.

Khi chưa lưu AuthKey và chưa đối chiếu được ZIP, **Thử kết nối** gửi Hello rồi theo dõi thụ động 30 hoặc 60 giây. Đồng hồ có thể đóng phiên thụ động. Phiên có AuthKey đi thẳng từ Hello sang L1 và xác thực, không đợi bộ đếm này.

## Khôi phục truyền RPK

- WristBridge tự thử khôi phục tối đa hai lần sau 3 giây và 5 giây trong cùng một yêu cầu đã xác nhận. Có thể dừng trên màn hình hoặc thông báo. Việc chọn tệp hoặc chỉ đọc danh sách không khởi động một lượt cài.
- Mỗi lần khôi phục, ứng dụng đóng socket cũ, dùng lại RFCOMM tương thích, xác thực lại và đọc danh sách. Nếu gói đích xuất hiện, biến mất hoặc đổi mã phiên bản so với lần đọc đầu, ứng dụng dừng để bạn kiểm tra. Tệp được đối chiếu lại SHA-256 trước khi gửi.
- Vị trí tiếp tục do đồng hồ báo trong phản hồi MASS sau khi đối chiếu mã nhận diện tệp. Nếu đồng hồ giữ 0 byte, ứng dụng bắt đầu lại từ đầu. Bộ đếm phần tính riêng cho lượng dữ liệu còn lại ở mỗi lần kết nối.
- Không khôi phục tự động khi có thể đã gửi phần cuối, khi đang chờ kết quả cài đặt, khi đồng hồ từ chối lệnh hoặc khi người dùng dừng. Nếu chưa nhận kết quả cài, kiểm tra trực tiếp trên đồng hồ trước khi xác nhận lượt mới.

## Chẩn đoán

Mở **Nhật ký → Sao chép báo cáo** trước lần kết nối kế tiếp. Báo cáo gồm phiên bản, trạng thái Bluetooth, thời điểm, bước xử lý và mã lỗi. Không gửi AuthKey, tệp khóa ký hoặc log Mi Fitness.

| Dấu hiệu | Cách xử lý |
| --- | --- |
| Lỗi mở RFCOMM trước Hello | Chưa sử dụng AuthKey để xác thực. Giữ đồng hồ gần điện thoại, tạm dừng phiên truyền của ứng dụng khác nếu có. Không hủy ghép đôi. |
| Nhận SPP v3 rồi dừng ở L1 | Đã có phản hồi Hello. Xem lỗi cấu hình, CRC hoặc thời gian chờ trong nhật ký. |
| Không xác thực được | Kiểm tra đúng đồng hồ và phần cuối địa chỉ. Giữ khóa đã lưu để kiểm tra tiếp. |
| Đã xác thực nhưng chưa đọc được danh sách | Ghi nhận mã phản hồi. Bản này cần đọc danh sách thành công trước khi cho cài. |
| Ngắt khi chờ sau khi đọc ứng dụng | Dùng **Chọn RPK → Gửi và cài RPK → Kết nối và gửi** khi chưa kết nối. ZIP `PARTIAL` nghĩa là chỉ khớp phần cuối địa chỉ. |
| Bluetooth đã ghi 3/5, đồng hồ xác nhận 0/5 | Điện thoại đã ghi ba phần vào socket. Chưa biết đồng hồ giữ được bao nhiêu. Xem dòng MASS của phiên tiếp theo. |
| Đồng hồ từ chối cài | Kiểm tra mã lỗi, dung lượng, pin, phiên bản và khả năng hỗ trợ RPK của firmware. |
| Đủ 100% hoặc đã ngắt trước khi nhận kết quả | Kiểm tra trực tiếp trên đồng hồ và kết nối lại để đọc danh sách trước khi thử lại. Đồng hồ có thể tiếp tục cài sau khi ngắt. |

Nếu Android báo kênh đóng trong hai giây đầu khi mở RFCOMM trước Hello, ứng dụng có thể đóng socket cũ, chờ ba giây rồi thử lại một lần. Đây là khoảng chờ thử nghiệm do hai báo cáo ngắt ở khoảng 2,5 giây. Với phiên chỉ đọc bị ngắt khi chờ, WristBridge có thể kết nối lại một lần sau một giây để đọc danh sách. Nhật ký ghi thời gian từ khi mở được socket, lỗi đọc hoặc ghi, kích thước phần, vị trí tiếp tục và hai bộ đếm tiến độ.

## Kiến trúc và giới hạn

- `:app` dùng Jetpack Compose và một dịch vụ tiền cảnh để giữ socket khi mở trình chọn tệp hoặc xoay màn hình. Chỉ dùng thiết bị đã ghép đôi. APK không yêu cầu quyền Internet, không sửa dữ liệu của ứng dụng khác.
- AuthKey của từng thiết bị được mã hóa AES-256-GCM bằng khóa trong Android Keystore, lưu riêng tại `noBackupFilesDir`. **Xóa** chỉ tác động đến khóa của đồng hồ đang chọn trong WristBridge. Thao tác này không thể hoàn tác. Không đưa khóa vào báo cáo hoặc GitHub.
- `:protocol:xiaomi` xử lý SPP v2/v3, CRC-16/ARC, trao đổi nonce và HMAC, xác nhận AES-CCM và lệnh protobuf dùng AES-CTR theo giao thức Xiaomi. AuthKey không được gửi trực tiếp. Kênh RFCOMM tương thích không yêu cầu xác thực ở tầng Bluetooth và dữ liệu RPK trên kênh MASS không được mã hóa ở tầng ứng dụng.
- Tệp được sao vào bộ nhớ đệm riêng, dọn khi nhập tệp mới. Giới hạn 32 MiB cho RPK, 96 MiB khi giải nén, 4.096 mục và 256 KiB cho `manifest.json` ở thư mục gốc. Kiểm tra đường dẫn, kích thước, CRC, `package`, `versionCode` và đối chiếu lại SHA-256 trước khi gửi. Không xác minh danh tính nhà phát hành hay sửa chữ ký RPK.
- Sau khi đồng hồ chấp nhận yêu cầu cài và đề nghị truyền MASS loại 64, ứng dụng kiểm tra mã nhận diện MD5, vị trí tiếp tục và kích thước phần. Mỗi lần ghi socket tối đa 512 byte, giữ nguyên ranh giới khung L1 và kích thước phần MASS đã thỏa thuận. Ứng dụng đọc ACK và NACK đang chờ trước khi ghi khung tiếp theo, dùng cửa sổ có giới hạn và CRC-32. Không hỗ trợ chế độ nén bổ sung hoặc quá 65.535 phần.
- Chỉ báo thành công khi nhận mã cài thành công kèm đúng gói. Nếu phản hồi thiếu tên gói, WristBridge đọc lại danh sách để đối chiếu cả tên gói và mã phiên bản. Phản hồi truyền đủ dữ liệu riêng lẻ chưa xác nhận kết quả cài.

## Build và kiểm thử

Cần JDK 17, Android SDK Platform 36, Build Tools 35.0.0 và Gradle Wrapper đi kèm.

```sh
./gradlew :protocol:xiaomi:test :app:testDebugUnitTest :app:assemblePoc :app:lintDebug
```

Gradle tạo APK chưa ký ở `app/build/outputs/apk/poc/app-poc-unsigned.apk`. GitHub Actions chạy kiểm thử, đóng gói và kiểm tra an toàn ký. Chỉ push hoặc **Run workflow** trên `main` mới được ký bằng khóa của repo. Xem [quy trình ký và khôi phục](docs/signing.md).

Các bài kiểm thử JVM dùng khóa giả lập và phản hồi mô phỏng, bao gồm chọn tệp trước khi kết nối, mất kênh khi chờ, hủy kết nối lại, chống gửi lặp, sai khóa, kết nối đóng sớm, gói lỗi, tiếp tục truyền, gửi lại, số thứ tự quay vòng, kết quả đến trước ACK cuối và mất kết nối trước khi đồng hồ trả kết quả.

## Tham khảo giao thức

- [OronBox Android, ghi Bluetooth](https://github.com/OronCanopy/OronBox/blob/v1.3.0/android/app/src/main/kotlin/org/zxor/oronbox/MainActivity.kt#L1776-L1789) chia mỗi khung thành các lần ghi tối đa 512 byte. [Trao đổi MASS](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/protocol/transport/mass_transfer.dart#L310-L331) dùng vị trí do đồng hồ trả về để tiếp tục truyền.
- [Gadgetbridge, chọn giao thức sau Hello](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppSupport.java#L263-L285) chọn bộ xử lý V2 cho giá trị từ 2 trở lên. [Cấu trúc tham số phiên](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppPacketV2.java#L112-L184) có phiên bản, kích thước gói, cửa sổ gửi và thời gian chờ.
- [OronBox v1.3.0, khởi tạo phiên](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/xiaomi_device_component.dart#L103-L115) và [thiết lập L1](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/protocol/transport/xiaomi_sar_controller.dart#L111-L154) cho thấy bước trao đổi cấu hình sau Hello. Khung L1 dùng tiêu đề 8 byte, thứ tự byte nhỏ trước và CRC-16/ARC trên phần tải. Cấu hình dùng các trường kiểu, độ dài và giá trị.
- [OronBox, xác thực](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/utils/auth_utils.dart) và [cài ứng dụng](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/install_system.dart) mô tả chuỗi yêu cầu và phản hồi của phiên đã ghép đôi.
