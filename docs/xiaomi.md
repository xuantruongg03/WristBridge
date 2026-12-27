# Xiaomi Watch S5 · Cài WristKit và mở bản đồ

[Trang tải APK](../README.md) · [Mi Fitness trên Google Play](https://play.google.com/store/apps/details?id=com.xiaomi.wearable) · [Tải riêng WristKit 0.21.1](https://raw.githubusercontent.com/xuantruongg03/WristBridge/34ffa3fba777e933054cf1115fdbf35cd347a36d/app/src/main/assets/watch/WristKit.rpk) · [Hướng dẫn tìm đường](dan-duong.md)

Hướng dẫn này áp dụng cho **Xiaomi Watch S5 46 mm Bluetooth Global** (`miwear.watch.p62g`). Firmware, thị trường và phiên bản Mi Fitness có thể ảnh hưởng đến khả năng cài ứng dụng. Với đồng hồ Xiaomi hoặc Redmi khác, hãy kiểm tra khả năng nhận thông báo trong Mi Fitness. Chưa xác nhận hỗ trợ RPK, XMS hoặc mặt số S5 trên các mẫu đó.

| Tình trạng | Việc cần làm |
| --- | --- |
| Lần đầu dùng S5 với WristBridge | Làm các bước 1 đến 3 bên dưới |
| Đã có WristKit 0.21.1, mã 26 | Cập nhật APK trên điện thoại và đến bước 3 |
| Vẫn thấy ô Học N5 trên S5 hoặc thiếu nút zoom | Kiểm tra gói trên đồng hồ, cập nhật theo bước 2 rồi đóng và mở lại WristKit |
| Đã có bản mới hơn | Giữ nguyên. Tránh gỡ ứng dụng để bảo toàn dữ liệu |

## 1. Chuẩn bị điện thoại và đồng hồ

1. Cài hoặc cập nhật WristBridge trên Android 8 trở lên. Mở **Tiện ích → Hướng dẫn cài đồng hồ → Xiaomi** để đọc các bước ngay trong app.
2. Ghép S5 với Mi Fitness và đợi đồng bộ. Nếu đã dùng Mi Fitness, giữ nguyên liên kết. Bật Bluetooth và cấp quyền **Thiết bị ở gần** cho WristBridge nếu Android hỏi.
3. Trong tab **Đồng hồ**, chọn đúng S5 theo tên và đuôi địa chỉ Bluetooth. Nếu chưa lưu khóa của thiết bị, chạm **Nhập AuthKey** và mở hướng dẫn trong hộp thoại. Chỉ dùng khóa của chính đồng hồ đó. Xem [cách nhập khóa](ket-noi-s5.md#nhập-và-thay-authkey) nếu cần. Không gửi khóa hoặc nhật ký cho người khác.

## 2. Cài lần đầu hoặc cập nhật RPK

1. Mở **Đồng hồ → WristKit → Cài / cập nhật WristKit**. Tệp RPK đã có sẵn trong APK. Xác nhận đúng thiết bị rồi bấm **Kiểm tra và cài**.
2. WristBridge dùng Bluetooth trực tiếp để kiểm tra phiên bản, cài nếu thiếu hoặc cập nhật tại chỗ. Bản bằng hoặc mới hơn sẽ được giữ lại. Chờ thông báo kết quả, kể cả khi tiến độ truyền đã đạt 100%. Nếu S5 hỏi, kiểm tra tên ứng dụng rồi xác nhận.
3. Nếu báo kênh Bluetooth bận, dừng phiên truyền khác trước khi thử lại. Chỉ tạm ngắt kết nối Mi Fitness nếu có xung đột. Giữ nguyên ghép đôi. Xem [xử lý xung đột kết nối](ket-noi-s5.md#nếu-mi-fitness-và-wristbridge-cùng-kết-nối-s5).
4. Khi xong, kết thúc phiên Bluetooth trực tiếp nếu còn mở. Nếu từng tắt quyền Bluetooth của Mi Fitness, cấp lại quyền rồi mở Mi Fitness và đợi S5 kết nối.

**Cài thủ công khi thật sự cần**. Dùng liên kết RPK ở đầu trang hoặc vào **Tiện ích → WristKit → Tải riêng WristKit 0.21.1 từ GitHub**. Sau khi chọn S5, bấm **Chọn tệp RPK đã tải**, kiểm tra phiên bản, tên gói và mã băm rồi thực hiện [quy trình gửi tệp](ket-noi-s5.md#gửi-và-cài-rpk). Bản XMS dùng gói `io.github.xuantruongg03.wristbridge` cùng chứng thư với APK. Bản thử `vn.wristkit.preview` và các bản cũ `vn.wristkit.tools` có vùng dữ liệu riêng.

## 3. Mở bản đồ hằng ngày

1. Giữ Mi Fitness kết nối. Trong WristBridge chọn **Đồng hồ → Mở bản đồ S5 qua Mi Fitness**. Lần đầu chọn đúng S5 và chấp nhận quyền quản lý thiết bị khi được hỏi. Lần sau, nếu chỉ có đúng đồng hồ đã chọn, WristBridge sẽ yêu cầu mở bản đồ trực tiếp.
2. Nếu đồng hồ vẫn ở mặt chính, mở **WristKit → Bản đồ** trên S5. Trên điện thoại vào **Bản đồ → Đồng hồ → Xiaomi Watch S5** và chọn **Mở trên S5 qua Mi Fitness** nếu chưa kết nối. Khi đã kết nối, chọn **3 s**, **5 s** hoặc **10 s**. Mục **Tắt** dừng truyền ảnh.
3. Để kiểm tra tại chỗ, đóng bảng Đồng hồ và chạm **Thử tuyến TP.HCM · Không cần GPS** khi chưa chọn điểm đi hoặc đích. Cần mạng để lấy tuyến. Mũi tên trắng chỉ hướng đi, mũi tên vàng và số lớn ở dưới báo lần rẽ tiếp theo. Mô phỏng luôn im lặng.
4. Chạm bản đồ trên S5 để mở **+ / −** và chế độ hướng. Chạm hệ số để về **Tự động**. Chạm **Theo hướng đi** để cố định Bắc, chạm lại để trở về hướng di chuyển. Chạm vùng trống để đóng.
5. Khi đi thật, thoát mô phỏng, chọn đích, phương tiện và bấm **Bắt đầu**. Cấp vị trí chính xác và bật thông báo. Chờ GPS cập nhật trên S5 trước khi khóa điện thoại. Giữ trang bản đồ trên S5 và ứng dụng Mi Fitness hoạt động. Bấm **Dừng** khi kết thúc.

| Dẫn đường | Chạm bản đồ để chỉnh |
| --- | --- |
| <img src="setup/s5-turn.png" width="280" alt="Mô phỏng mũi tên đi thẳng và rẽ trái sau 1 km" /> | <img src="setup/s5-zoom.png" width="280" alt="Mô phỏng các nút thu phóng và đổi hướng" /> |

*Ảnh minh họa từ giao diện mô phỏng. Số liệu tốc độ và giới hạn trong hình chỉ dùng để thử bố cục.*

## Xử lý nhanh

| Hiện tượng | Kiểm tra |
| --- | --- |
| Không thấy S5 trong WristBridge | Xác nhận đúng thiết bị đã ghép, bật Bluetooth, cấp quyền Thiết bị ở gần và làm mới danh sách. |
| Kết nối trực tiếp bị lỗi trước khi xác thực | Kiểm tra kênh Bluetooth đang bận. Lỗi trước bước xác thực chưa chứng minh khóa sai. |
| Đã cài nhưng Mi Fitness không thấy ứng dụng | Kiểm tra Mi Fitness đang đồng bộ, đúng bản WristKit đã ký, đúng S5 và đã đóng kết nối trực tiếp. |
| Chỉ thấy thông báo, thiếu nền bản đồ | Kiểm tra chế độ **Theo chỉ dẫn Google Maps**, chu kỳ gửi ảnh, mạng và màn hình WristKit. Muốn xem ảnh trực tiếp, dùng tuyến trong WristBridge. |
| Khóa điện thoại thì mô phỏng ngừng | Mô phỏng chỉ chạy khi màn hình thử đang mở. Với dẫn đường thật, kiểm tra GPS, thông báo đang dẫn đường và giới hạn pin cho cả WristBridge lẫn Mi Fitness. |
| Không rung | Vào **Bản đồ → Đồng hồ → Xiaomi Watch S5**, bật **Rung theo hướng rẽ**. Dừng mô phỏng hoặc dẫn đường trước khi chọn **Thử từng kiểu rung trên S5**. Kiểm tra chế độ im lặng của đồng hồ. |

**Vì sao chỉ lúc cài mới có thể phải ngắt Mi Fitness?** SDK XMS hiện tại kiểm tra và mở ứng dụng đã cài, đồng thời chuyển ảnh và chỉ dẫn. Gửi gói cài dùng kênh Bluetooth trực tiếp khác. Sau khi cài xong, các lần đi đường bình thường chỉ cần Mi Fitness.

[Tra lỗi nâng cao và AuthKey](ket-noi-s5.md) · [Mặt số và ví cá nhân](tien-ich.md) · [Hướng dẫn Amazfit](../cheetah/README.md)
