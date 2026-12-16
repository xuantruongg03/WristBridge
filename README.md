<img src="docs/wristbridge.svg" width="96" height="96" alt="Biểu tượng WristBridge" />

# WristBridge

Ứng dụng Android viết bằng Kotlin cho Xiaomi Watch S5 46 mm Bluetooth bản Global.

## PoC 0.3.1

WristBridge ưu tiên **RFCOMM tương thích** trên đồng hồ đã ghép đôi. Phép thử giữ nguyên một kênh qua các bước đọc phiên bản, thiết lập L1 nếu được chọn và theo dõi trong **30 hoặc 60 giây**. Bản này chưa xác thực đồng hồ hay cài RPK.

## Cài trên điện thoại

1. Chủ repo [thiết lập khóa ký APK một lần bằng trình duyệt](docs/signing.md). Khi chưa cấu hình khóa, CI chỉ kiểm thử, không xuất APK.
2. Trên Android 8+, tải `WristBridge-<phiên bản>-build<số>.apk` từ lần chạy mới nhất trên `main` có liên kết trong phần Summary của [Android APK](https://github.com/xuantruongg03/WristBridge/actions/workflows/android.yml). Artifacts được lưu 30 ngày, tùy chính sách repo. Từ bản ký cố định đầu tiên, chọn **Cập nhật**, không gỡ app hay xóa dữ liệu. Xem [lưu ý khi chuyển từ 0.3.1 cũ](docs/signing.md#chuyển-từ-apk-cũ) trước khi cài.
3. Bật Bluetooth. Trên Android 12 trở lên, cấp quyền **Thiết bị ở gần**. Chọn đúng đồng hồ đã ghép đôi, đối chiếu phần cuối địa chỉ nếu có nhiều thiết bị cùng tên. Không chọn quên thiết bị, không ghép đôi lại, không xóa dữ liệu của Mi Fitness hay Notify.

## Thử trên Watch S5

1. Giữ Mi Fitness hoạt động. Chọn Watch S5, để mặc định **30 giây** và **Chỉ Hello**, bấm **Thử kết nối**. Không cần nhập AuthKey.
2. Đồng hồ trả lời Hello thì màn hình hiện phiên bản SPP. Khi thấy **Đang giữ kênh**, chuyển sang Mi Fitness, thực hiện đồng bộ thủ công rồi quay lại WristBridge. Không vuốt bỏ WristBridge khỏi danh sách ứng dụng gần đây.
3. Khi hết giờ, mở **Nhật ký → Sao chép báo cáo**. Ghi thêm đồng bộ trong Mi Fitness có hoàn thành ngay trong khoảng theo dõi không. Chỉ mở được Mi Fitness chưa chứng minh hai ứng dụng có thể đồng bộ đồng thời. Nếu cần thêm thời gian, chọn **60 giây** trước khi thử.
4. Để kiểm tra thiết lập phiên, mở **Tùy chọn → Thử thiết lập L1 → Áp dụng**, giữ nguyên các điều kiện khác rồi thử lại. Bước này tự nguyện và chỉ chạy khi Hello trả về 2 hoặc 3. Tìm dòng **Đã nhận L1 Start Response**. Nếu không có phản hồi L1, ghi nhận lỗi rồi tắt tùy chọn để đối chiếu.
5. **Dùng RFCOMM chuẩn** chỉ dành cho so sánh thủ công. Mỗi lần bấm chỉ mở một socket ở chế độ đã chọn. Không có vòng lặp tự kết nối lại. Cấu hình thử được giữ trong bộ nhớ đến khi đổi thiết bị hoặc tiến trình kết thúc.

### Cách đọc kết quả

| Dấu hiệu | Điều đã kiểm tra được |
| --- | --- |
| Chưa kết nối RFCOMM | Android chưa mở được kênh nên chưa gửi Hello, chưa thử L1 và chưa tính giờ. SPP trong bộ nhớ đệm chỉ là thông tin dịch vụ đã được lưu. |
| SPP v3 | Đồng hồ gửi giá trị 3 trong phản hồi phiên bản. |
| Đã nhận L1 Start Response | Thiết bị phản hồi yêu cầu tham số phiên, qua kiểm tra khung và CRC. Chưa xác thực danh tính. |
| Đã theo dõi đủ thời gian | Trong thời gian quan sát, Android không báo đóng hoặc lỗi đọc. WristBridge chủ động đóng khi hết giờ. |
| Kênh ngắt trước thời hạn | Luồng đọc kết thúc hoặc gặp lỗi. Xem thời gian thực tế trong nhật ký. Cần thêm dữ liệu để xác định nguyên nhân. |
| Đã dừng phép thử | Người dùng hoặc Android kết thúc phiên sớm. |

Nếu lỗi khi mở RFCOMM, giữ nguyên **RFCOMM tương thích · Chỉ Hello** để so sánh. Thử buộc dừng tạm thời Notify và Mi Fitness trong Cài đặt Android, chờ khoảng 10 giây rồi thử một lần. Không xóa dữ liệu hay hủy ghép đôi. Nếu mở được, thử lại với riêng Mi Fitness rồi thêm Notify để kiểm tra khả năng tranh chấp kênh. Mở lại các ứng dụng sau khi thử. Nếu vẫn lỗi, lưu báo cáo đã ẩn danh ngay trước lần thử tiếp theo. API 34 trở lên có thể cung cấp mã lỗi socket, còn một số lỗi I/O không có mã.

Theo dõi là phép thử thụ động. Phần mềm đọc để nhận biết mất kết nối, không gửi lặp Hello hay tự phát gói giữ kết nối. Một kênh im lặng chưa chứng minh đồng hồ vẫn xử lý lệnh. Đồng hồ cũng có thể yêu cầu xác thực ngay sau L1.

### Điều khiển phiên

- Mở socket tối đa 12 giây. Mỗi bước Hello và L1 có giới hạn riêng 8 giây. Bộ đếm 30 hoặc 60 giây bắt đầu sau bước đã chọn cuối cùng. Bấm **Dừng và ngắt kết nối** để dừng sớm.
- Dịch vụ Android loại `connectedDevice` chỉ chạy trong phiên do bạn khởi động. Có thể dừng từ thông báo nếu hệ thống hiển thị thông báo. Trên Android 13 trở lên, thông báo có thể chỉ hiện trong danh sách ứng dụng đang hoạt động. Ứng dụng không yêu cầu quyền đọc thông báo hoặc dữ liệu của Mi Fitness.
- Nhật ký chỉ ghi phiên bản, số build, API, thời gian, chế độ, mã lỗi socket nếu có, các bước, thông số giao thức dạng số và lần đầu WristBridge ra nền/trở lại khi giữ kênh. Không ghi danh tính ứng dụng khác, địa chỉ, tên thiết bị, khóa hay nội dung gói. Tránh gửi nhật ký riêng của Mi Fitness.

## Kiểm tra lưu khóa

1. Dưới đồng hồ đang chọn, bấm **Nhập AuthKey**. Nhập 32 ký tự hex (0–9, a–f, A–F), có thể thêm tiền tố `0x`. Nếu chỉ thử giao diện và lưu trữ, có thể dùng 32 ký tự hex giả rồi xóa sau. Khóa đúng định dạng vẫn có thể sai với đồng hồ.
2. Nhấn **Lưu khóa**. Chờ trạng thái **Đã lưu trên máy** rồi đóng và mở lại ứng dụng để kiểm tra. Đổi thiết bị sẽ đổi trạng thái khóa tương ứng.
3. **Đổi khóa** mở ô trống. **Xóa** yêu cầu xác nhận và chỉ tác động đến khóa của thiết bị đang chọn trong WristBridge. Nếu không đọc được khóa, hãy thử mở lại ứng dụng trước khi quyết định thay hoặc xóa.
4. Không gửi AuthKey cho người khác, đưa vào GitHub hoặc ghi trong báo cáo. Nếu dán khóa từ clipboard, hãy xóa khỏi lịch sử clipboard sau khi dùng.

## Bảo mật và kiến trúc

- `:app` dùng Compose, API Bluetooth công khai và Android Keystore. Ô nhập ẩn toàn bộ ký tự, chặn chụp màn hình trong hộp thoại và không lưu nội dung khi tạo lại giao diện. Không hiển thị lại khóa đã lưu.
- Mỗi thiết bị có một khóa AES-256 riêng trong Android Keystore. Bản ghi AES-GCM có IV ngẫu nhiên và thẻ xác thực 128 bit, gắn với thiết bị bằng dữ liệu xác thực bổ sung. Tệp mã hóa được thay thế nguyên tử trong thư mục riêng `noBackupFilesDir`. Ứng dụng tắt sao lưu, không đăng nhập Xiaomi và không yêu cầu quyền Internet.
- Quyền Bluetooth dùng để đọc thiết bị đã ghép đôi, dừng quá trình dò tìm đang diễn ra trước khi kết nối nếu có quyền và mở RFCOMM. Ứng dụng không bắt đầu quét, sửa ghép đôi hay can thiệp vào ứng dụng khác.
- RFCOMM tương thích không yêu cầu xác thực kênh Bluetooth. Chỉ sử dụng các yêu cầu thăm dò công khai. Phần thử kênh không có quyền truy cập kho AuthKey qua giao diện giao thức.
- `:protocol:xiaomi` xử lý Hello, mã hóa khung yêu cầu cấu hình L1 và kiểm tra phản hồi. Giới hạn tìm Hello là 8 KiB. Giai đoạn quan sát dừng khi đạt ngưỡng 256 KiB để tránh xử lý lưu lượng ngoài dự kiến.

## Build

Dùng JDK 17, Android SDK Platform 36, Build Tools 35.0.0 và Gradle Wrapper đi kèm.

```sh
./gradlew :protocol:xiaomi:test :app:testDebugUnitTest :app:assemblePoc
```

Gradle tạo tệp chưa ký `app/build/outputs/apk/poc/app-poc-unsigned.apk`. GitHub Actions kiểm tra APK khi push hoặc mở PR vào `main`. Chỉ push vào `main` hoặc **Run workflow** trên `main` mới ký và phát hành APK đã đối chiếu chứng chỉ. Xem [quy trình ký và khôi phục](docs/signing.md).

Kiểm thử JVM dùng khóa AES tạm với bộ cung cấp khóa mô phỏng và phản hồi SPP giả lập. Cần kiểm tra Android Keystore và kết nối với đồng hồ trên điện thoại thật.

## Cơ sở thử nghiệm và hướng truyền RPK

Kết quả ban đầu trên Watch S5 46 mm Bluetooth Global cho thấy kênh chuẩn đóng trước Hello, còn kênh tương thích trả về SPP 3. Đây là lý do chọn mặc định hiện tại. Chưa có đủ bằng chứng rằng mọi firmware đều xử lý phiên tiếp theo giống nhau.

- [Gadgetbridge, chọn giao thức sau Hello](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppSupport.java#L263-L285) chọn bộ xử lý V2 cho giá trị từ 2 trở lên. [Cấu trúc tham số phiên](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppPacketV2.java#L112-L184) có phiên bản, kích thước gói, cửa sổ gửi và thời gian chờ.
- [OronBox v1.3.0, khởi tạo phiên](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/xiaomi_device_component.dart#L103-L115) và [thiết lập L1](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/protocol/transport/xiaomi_sar_controller.dart#L111-L154) cho thấy bước trao đổi cấu hình sau Hello. Khung L1 dùng tiêu đề 8 byte, thứ tự byte nhỏ trước và CRC-16/ARC trên phần tải. Cấu hình dùng các trường kiểu, độ dài và giá trị.
- Đối với RPK, bước tiếp theo là kiểm tra phản hồi L1 trên máy thật rồi xác thực bằng khóa do người dùng cung cấp, xác minh kênh được bảo vệ và thử một lệnh chỉ đọc. Phiên truyền sau này sẽ gửi từng phần theo giới hạn đã thương lượng và chờ xác nhận từng bước tới khi có kết quả cài đặt. Bộ đếm 30/60 giây chỉ áp dụng cho phép thử hiện tại. Nếu mất kết nối cần thiết lập và xác thực lại, chỉ tiếp tục từ vị trí đã xác nhận nếu giao thức hỗ trợ.
