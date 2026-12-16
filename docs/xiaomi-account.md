# Tài khoản Xiaomi và AuthKey trên WristBridge 0.4.1

## Khả năng của bản thử nghiệm

| Thao tác | Kết quả |
| --- | --- |
| **Tài khoản Xiaomi** trong APK mặc định | Giải thích giới hạn. Chưa có App ID, callback HTTPS và dịch vụ đã đăng ký cho WristBridge. |
| Đăng nhập khi cấu hình máy chủ riêng | Trang Xiaomi xin quyền đọc thiết bị. Trình duyệt hiển thị số thiết bị, số đồng hồ và số vòng đeo tay nếu gọi API thành công. Không chuyển phiên hoặc khóa vào APK. |
| **Nhập từ OronBox** | Đọc một liên kết chia sẻ do chủ thiết bị tự sao chép, chỉ khi bấm **Dán và kiểm tra**. Cần một bản xuất đã có AuthKey. |
| **Nhập AuthKey** | Nhập thủ công khóa đã biết của đúng đồng hồ. |
| **Kết nối và đọc ứng dụng** | Dùng khóa đã lưu để xác thực với đồng hồ đã ghép đôi và đọc danh sách ứng dụng. |

Chưa có đường đồng bộ AuthKey trực tiếp từ tài khoản Xiaomi trong bản này. Tài liệu công khai về quyền `200012` và mô hình `BindInfo` mô tả thông tin thiết bị. Không có trường AuthKey cho S5. Khóa `mac_key` trong phản hồi OAuth dùng cho xác thực API. Nó không dùng được để xác thực với đồng hồ. Chỉ đăng ký App ID sẽ không giải quyết được phần này.

## Dùng liên kết đã xuất

1. Trong OronBox, chỉ dùng mục thiết bị đã có khóa của bạn. Chọn **Share QR → Copy**. Nếu chưa có thiết bị hoặc không có khóa, dừng tại đây. Không chọn ghép đôi mới, kết nối lại, đặt lại đồng hồ hoặc xóa dữ liệu Mi Fitness.
2. Trong WristBridge, chọn đúng đồng hồ đã ghép đôi. Bấm **Nhập từ OronBox → Dán và kiểm tra**. Ứng dụng không truy cập trang web trong liên kết. Tên hiển thị lấy từ Bluetooth trên điện thoại.
3. Đối chiếu đúng thiết bị rồi bấm **Lưu khóa**. Nếu đã có khóa, **Thay khóa** sẽ ghi đè bản lưu nội bộ. Bấm **Hủy** nếu chưa chắc chắn. Liên kết có thể bị giả mạo. Địa chỉ khớp chỉ xác định thiết bị được ghi trên liên kết.
4. Xóa liên kết khỏi lịch sử sao chép cả trên bàn phím hoặc các thiết bị được đồng bộ. Tránh mở liên kết trong trình duyệt, gửi qua tin nhắn hay đính kèm vào báo cáo. WristBridge không tự xóa nội dung clipboard.
5. Bấm **Kết nối và đọc ứng dụng**. Nếu chỉ thấy **Thử kết nối**, chưa có khóa đọc được trên máy. Nếu lỗi RFCOMM xảy ra trước Hello, phiên đó chưa kiểm tra AuthKey.

Chỉ nhận liên kết **Share QR** theo định dạng OronBox, bao gồm chế độ tương thích AstroBox. Yêu cầu đúng nguồn, địa chỉ Bluetooth đầy đủ trùng khớp và khóa 32 ký tự hex. Địa chỉ BLE khác địa chỉ Classic có thể khiến bản xuất bị từ chối. Không tự suy diễn từ tên, số cuối hoặc mã sản phẩm. Không tự thử khóa trên đồng hồ khác. Khóa đã xác nhận được mã hóa bằng Android Keystore theo từng thiết bị và loại khỏi bản sao lưu. Bản nhập chưa lưu được bỏ khi đóng hộp thoại hoặc đưa ứng dụng ra nền.

## Đăng nhập qua trình duyệt cho nhà phát triển

Phần này chỉ phục vụ thử quyền đọc danh sách thiết bị. Không cần máy chủ để nhập khóa hoặc cài RPK. Chưa triển khai dịch vụ công khai và chưa xác minh với tài khoản Global thật.

1. Đăng ký ứng dụng và quyền đọc thiết bị Xiaomi Health `200012`. Đăng ký chính xác callback `https://<tên-miền>/xiaomi/callback` trên tên miền do bạn kiểm soát.
2. Dùng Node.js 22 trở lên. Đặt `WB_HOST` (chỉ tên miền viết thường), `XIAOMI_CLIENT_ID`, `XIAOMI_CLIENT_SECRET` trong môi trường riêng của tiến trình máy chủ. Không lưu App Secret trong Git, Gradle, APK hoặc mã JavaScript phía trình duyệt.
3. Chạy `node account/xiaomi.mjs` sau reverse proxy HTTPS cùng máy. Chuyển tiếp hai đường dẫn GET `/xiaomi/login` và `/xiaomi/callback` tới `127.0.0.1:8787`, giữ nguyên Host. Tắt ghi log URL, tham số, cookie, header và nội dung cho các đường dẫn này. Giới hạn tần suất tại proxy. Chạy một tiến trình vì trạng thái dùng một lần nằm trong bộ nhớ.
4. Build với `-PxiaomiLoginHost=<tên-miền>`. Nếu cần cấu hình cho Actions, thuộc tính Gradle chỉ chứa tên miền công khai đã kiểm tra. APK mặc định không mở trình duyệt khi thiếu cấu hình.
5. Chọn **Tài khoản Xiaomi → Đăng nhập Xiaomi**. Xác nhận đúng `account.xiaomi.com` trước khi đăng nhập. Quyền truy cập được cấp cho ứng dụng trên Xiaomi có thể tồn tại sau khi đóng thẻ. Dịch vụ này không lưu mã truy cập hoặc làm mới phiên.

Máy chủ ràng buộc từng yêu cầu với cookie bảo mật và `state` ngẫu nhiên trong 5 phút. Chỉ đổi mã một lần và chỉ gọi GET danh sách thiết bị sau khi kiểm tra quyền. Không yêu cầu dữ liệu sức khỏe, gửi địa chỉ Bluetooth, sửa ghép đôi hoặc nhận kết quả đăng nhập qua intent của Android. Mục 6.1 trong tài liệu Xiaomi viết khác nhau giữa URL mô tả và ví dụ. Mã dùng đường dẫn `/healthkit/deviceList` của ví dụ và không tự thử địa chỉ khác nếu bị lỗi. Cần kiểm tra với cấu hình thực khi được cấp quyền.

Chạy `node --test account/xiaomi.test.mjs` để kiểm tra bằng phản hồi mô phỏng cục bộ. Dùng lệnh kiểm thử Android trong [README](../README.md) để kiểm tra các trường hợp nhập liên kết và lưu khóa.

## Tài liệu đối chiếu

- [Xiaomi OAuth, cấp mã ủy quyền](https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1708)
- [Xiaomi Health, quyền và thông tin thiết bị](https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2333)
- [Xiaomi Health, mục 6.1 về thiết bị đang liên kết](https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2328)
- [OronBox v1.3.0, định dạng chia sẻ thiết bị](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/features/devices/services/device_share_link.dart#L6-L38) và [hộp thoại Share QR](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/features/devices/pages/switch/device_switch_page.dart#L1825-L1884)
