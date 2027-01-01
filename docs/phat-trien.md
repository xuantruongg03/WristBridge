# WristBridge cho nhà phát triển

[Quay lại trang tải và hướng dẫn sử dụng](../README.md) · [Thiết lập chữ ký](signing.md) · [Zepp OS](../cheetah/README.md)

## Đóng gói mặt số

APK chứa hai mặt số trong `app/src/main/assets/faces`. Khi cập nhật, đối chiếu mã mặt và SHA-256 trong `Mochi.kt`, phiên bản trong `BundledFace.kt`, kiểm thử và kiểm tra APK trong CI. Giữ các mã băm cũ để nhận đúng tệp đã phát hành. Video mẫu trong `docs` chỉ đi kèm bản phát hành trên GitHub. Tệp mặt số rời trùng từng byte với bản trong APK.

## Kiến trúc và giới hạn

- `:app` dùng Jetpack Compose và một dịch vụ tiền cảnh để giữ socket khi mở trình chọn tệp hoặc xoay màn hình. Chỉ dùng thiết bị đã ghép đôi. APK dùng quyền Internet cho OpenStreetMap, tỷ giá trên phiên bản WristKit cũ và ACCESS_NETWORK_STATE cho loại mạng. Không sửa dữ liệu của ứng dụng khác.
- AuthKey của từng thiết bị được mã hóa AES-256-GCM bằng khóa trong Android Keystore, lưu riêng tại `noBackupFilesDir`. **Xóa** chỉ tác động đến khóa của đồng hồ đang chọn trong WristBridge. Thao tác này không thể hoàn tác. Không đưa khóa vào báo cáo hoặc GitHub.
- `:protocol:xiaomi` xử lý SPP v2/v3, CRC-16/ARC, trao đổi nonce và HMAC, xác nhận AES-CCM và lệnh protobuf dùng AES-CTR theo giao thức Xiaomi. AuthKey không được gửi trực tiếp. Kênh RFCOMM tương thích không yêu cầu xác thực ở tầng Bluetooth và dữ liệu RPK trên kênh MASS không được mã hóa ở tầng ứng dụng.
- Tệp được sao vào bộ nhớ đệm riêng, dọn khi nhập tệp mới. Giới hạn 32 MiB cho RPK, 96 MiB khi giải nén, 4.096 mục và 256 KiB cho `manifest.json` ở thư mục gốc. Kiểm tra đường dẫn, kích thước, CRC, `package`, `versionCode` và đối chiếu lại SHA-256 trước khi gửi. Không xác minh danh tính nhà phát hành hay sửa chữ ký RPK.
- Sau khi đồng hồ chấp nhận yêu cầu cài và đề nghị truyền MASS loại 64, ứng dụng kiểm tra mã nhận diện MD5, vị trí tiếp tục và kích thước phần. Mỗi lần ghi socket tối đa 512 byte, giữ nguyên ranh giới khung L1 và kích thước phần MASS đã thỏa thuận. Ứng dụng đọc ACK và NACK đang chờ trước khi ghi khung tiếp theo, dùng cửa sổ có giới hạn và CRC-32. Không hỗ trợ chế độ nén bổ sung hoặc quá 65.535 phần.
- WristBridge nhận mã cài thành công kèm đúng gói hoặc xác nhận thay đổi qua danh sách sau khi mất kết quả như mô tả ở trên. Nếu phản hồi thiếu tên gói, WristBridge đọc lại danh sách để đối chiếu cả tên gói và mã phiên bản. Phản hồi truyền đủ dữ liệu riêng lẻ chưa xác nhận kết quả cài.

## Build và kiểm thử

Cần JDK 17, Android SDK Platform 36, Build Tools 35.0.0 và Gradle Wrapper đi kèm.

```sh
./gradlew :protocol:xiaomi:test :app:testDebugUnitTest :app:assemblePoc :app:lintDebug
```

Gradle tạo APK chưa ký ở `app/build/outputs/apk/poc/app-poc-unsigned.apk`. GitHub Actions chạy kiểm thử, đóng gói và kiểm tra an toàn ký. Chỉ push hoặc **Run workflow** trên `main` mới được ký bằng khóa của repo. Xem [quy trình ký và khôi phục](signing.md).

Các bài kiểm thử JVM dùng khóa giả lập và phản hồi mô phỏng, bao gồm chọn tệp trước khi kết nối, mất kênh khi chờ, hủy kết nối lại, chống gửi lặp, sai khóa, kết nối đóng sớm, gói lỗi, tiếp tục truyền, gửi lại, số thứ tự quay vòng, kết quả đến trước ACK cuối, lỗi ghi ACK trả lời, mất kết nối khi chờ cài và đối chiếu danh sách cập nhật chậm.

### Kiểm tra thao tác trên thông báo

Chạy thêm hai bài kiểm tra Android 15 với Robolectric khi sửa thông báo. Lần đầu cần mạng để tải môi trường Android. Bộ kiểm thử này chạy tách khỏi bản phát hành và dùng bộ nhận giả lập, không gửi tin hoặc gọi ra ngoài.

```sh
./gradlew --init-script scripts/test-tray.gradle :app:testDebugUnitTest --tests '*NativeActionsRuntimeTest'
```

Các bài kiểm tra mô phỏng ô nhập trả lời, thao tác nhận và từ chối, đóng tin trước khi trả lời và bấm hai lần. Để kiểm tra riêng Mi Fitness, Zepp hoặc firmware đồng hồ, thực hiện [hai phép thử trên thiết bị thật](thong-bao.md#2-thử-ngay-trên-thông-báo).

## Phát hành APK và hai gói đồng hồ

Mỗi lần chạy **Android APK** thành công với chữ ký hợp lệ trên `main` (push hoặc **Run workflow**), job `publish` kiểm tra SHA-256 của APK, đối chiếu RPK nhúng với `BundledKit.kt`, kiểm tra phiên bản và mẫu thiết bị trong ZAB. Job tạo tag `v<versionName>-build<versionCode>` tại commit đã build. Chỉ job phát hành có quyền ghi nội dung repo. Pull request không được ký hoặc phát hành.

- Giữ tên tệp phát hành cố định `WristBridge.apk`, `WristKit.rpk`, `WristBridge-Cheetah-Round.zab` và `SHA256SUMS.txt`. README dùng `releases/latest/download/<tên tệp>` nên tự chuyển đến bản mới mà không cần commit cập nhật link. Link trực tiếp hoạt động khi repo và bản phát hành còn công khai. Tránh sao chép URL tạm sau khi trình duyệt chuyển hướng.
- Khi nâng WristKit, thay RPK đã ký trong `app/src/main/assets/watch/` và cập nhật phiên bản, mã, SHA-256 trong `BundledKit.kt`. Bản tải riêng được lấy từ cùng tệp đã đối chiếu với APK.
- Khi nâng Zepp OS, tăng phiên bản trong `cheetah/app.json` và `package.json`, chạy `npm install` và `npm test` với Node 22.12 trở lên. Build Zeus trong thư mục sạch có `page/`, `shared/`, `setting/`, `app-side/`, `assets/`, `app.js`, `app.json` và `package.json`. Không kèm thư mục `downloads`. Đưa ZAB mới vào `cheetah/downloads/WristBridge-Amazfit-<version>.zab`. Danh sách chung `cheetah/catalog/zepp-models.json` được đóng vào APK. Kiểm tra các mã thiết bị trong danh sách, `app.json` và tất cả gói ZPK trùng khớp. Nếu chỉ nâng Android, bản phát hành tiếp tục dùng hai gói đồng hồ đã ghim.
- Khi cần phát hành lại, chạy **Run workflow** mới trên `main`. Chạy lại cùng lượt giữ nguyên tệp đã công khai. Chọn đúng tag để lấy cả ba tệp và bảng SHA-256 của cùng bản.

## Tham khảo giao thức

- [OronBox trên Android](https://github.com/OronCanopy/OronBox/blob/ca4b604c8a7b211dc53c821e541fb77c550d6842/android/app/src/main/kotlin/org/zxor/oronbox/MainActivity.kt#L1646-L1713) hỗ trợ mở theo số kênh và UUID, cùng với [cập nhật SDP](https://github.com/OronCanopy/OronBox/blob/ca4b604c8a7b211dc53c821e541fb77c550d6842/android/app/src/main/kotlin/org/zxor/oronbox/MainActivity.kt#L2098-L2165). [Cấu hình mặc định của thiết bị](https://github.com/OronCanopy/OronBox/blob/ca4b604c8a7b211dc53c821e541fb77c550d6842/lib/src/device/core/device_profile.dart#L11-L30) có số kênh 5 và 1. Chưa có xác nhận rằng cả hai đều dùng được trên mọi S5 Global.

- [OronBox Android, ghi Bluetooth](https://github.com/OronCanopy/OronBox/blob/v1.3.0/android/app/src/main/kotlin/org/zxor/oronbox/MainActivity.kt#L1776-L1789) chia mỗi khung thành các lần ghi tối đa 512 byte. [Trao đổi MASS](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/protocol/transport/mass_transfer.dart#L310-L331) dùng vị trí do đồng hồ trả về để tiếp tục truyền.
- [Gadgetbridge, chọn giao thức sau Hello](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppSupport.java#L263-L285) chọn bộ xử lý V2 cho giá trị từ 2 trở lên. [Cấu trúc tham số phiên](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppPacketV2.java#L112-L184) có phiên bản, kích thước gói, cửa sổ gửi và thời gian chờ.
- [OronBox v1.3.0, khởi tạo phiên](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/xiaomi_device_component.dart#L103-L115) và [thiết lập L1](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/protocol/transport/xiaomi_sar_controller.dart#L111-L154) cho thấy bước trao đổi cấu hình sau Hello. Khung L1 dùng tiêu đề 8 byte, thứ tự byte nhỏ trước và CRC-16/ARC trên phần tải. Cấu hình dùng các trường kiểu, độ dài và giá trị.
- [OronBox, xác thực](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/utils/auth_utils.dart) và [cài ứng dụng](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/install_system.dart) mô tả chuỗi yêu cầu và phản hồi của phiên đã ghép đôi.


## Phát hành và đóng gói WristKit

- WristKit phát hành RPK đã ký ở repo riêng. APK WristBridge mang đúng tệp phát hành trong `app/src/main/assets/watch/WristKit.rpk`. Khi nâng bản, kiểm tra chứng thư, đổi phiên bản, mã và SHA-256 trong `BundledKit.kt`, chạy lại kiểm thử. Chỉ đóng gói bản chính XMS. Không dùng bản preview hoặc khóa debug.
- Mã Vela, quy trình build RPK và các bản tải xuống nằm ở [repo WristKit riêng tư](https://github.com/xuantruongg03/WristKit) dành cho người có quyền truy cập. XMS cần tên gói và chứng chỉ ký trùng nhau. Bản RPK hỗ trợ XMS dùng `io.github.xuantruongg03.wristbridge`. Không cần cài lại nếu đã dùng đúng WristKit 0.7.0 từ Build 22.
- XMS 1.4 từ [bộ demo của Xiaomi](https://cdn.cnbj3-fusion.fds.api.mi-img.com/quickapp-vela/interconnect_dev_test_demo.zip) được ghim SHA-256 trong workflow. Đây là SDK nhị phân dùng cho thử nghiệm trong dự án. Kiểm tra quyền phân phối trước khi phát hành ra ngoài.
