# Mặt số, ví cá nhân và các tiện ích trên S5

[Tải và cài trên Android](../README.md) · [Xiaomi Watch S5](xiaomi.md) · [Amazfit Cheetah Round](../cheetah/README.md)

## Mặt đồng hồ hệ thống Mochi · bản thử S5 46 mm

Chọn Xiaomi Watch S5 46 mm Bluetooth Global đã ghép đôi ở tab **Đồng hồ**. Mở **Mặt số** để xem và cài các mặt trong APK ngay cả khi điện thoại không có Internet. Chạm ảnh hoặc tên để mở album và đọc hướng dẫn từng ảnh. Dùng **Xem AOD** để xem trước chế độ màn hình luôn bật. AOD 2.5 dùng trắng dịu cho hai kim, bốn số và 12 vạch giờ. Thứ, ngày/tháng và phần trăm pin mờ hơn kim.

| Mặt số | Bản | Mã mặt | Tương tác |
| --- | --- | --- | --- |
| 12 con giáp | Mochi 2.5 | 562081741 | Thú đổi mỗi ngày. Chạm trán để xoa đầu. |
| Gấu trúc | Mochi 1.10 | 562081735 | Chạm má trái để vẫy tay, má phải để đuổi đom đóm. |

Bấm **Cài lên đồng hồ**, đối chiếu thiết bị và phiên bản rồi chọn **Kết nối và gửi** hoặc **Cài đặt** nếu đã kết nối. Theo dõi tiến độ ở tab **Đồng hồ**. Nếu bạn hủy trước khi gửi, tệp đã chọn ở tab đầu được giữ nguyên.

Tab **Đồng hồ → Chọn tệp** vẫn nhận tệp .rpk hoặc .face từ điện thoại. Với ZIP tải từ GitHub Actions, giải nén trước khi chọn. Xác minh SHA-256 và yêu cầu xác nhận áp dụng cho cả hai cách cài.

- Nhấn giữ mặt chính, chọn Mochi 2.5 và bật AOD theo mặt chính để dùng đồng hồ kim trắng. Không cần cập nhật RPK WristKit hay bật XMS.
- Bản 2.5 có ba nhịp thở, đầu nghiêng nhẹ và dừng trước khi đổi hướng. Mí trên hạ nhanh hơn lúc mở, có cả chớp nhẹ và khép hẳn. Mỗi con có dải mắt cùng màu lông và tâm xoay khớp với đầu. [Xem video](https://github.com/xuantruongg03/WristBridge/releases/latest/download/Mochi.mp4) · [Tải riêng mặt số](https://github.com/xuantruongg03/WristBridge/releases/latest/download/Mochi-S5.face).
- Khi chạm, mặt số có thể lấy mẫu tối đa 60 lần/giây. Khi nghỉ, chỉ tăng nhịp lúc đổi biểu cảm hoặc nghiêng đầu. Khi pin thấp hoặc ngủ, thú nghỉ ở tối đa 4 nhịp/giây. AOD dừng hoạt ảnh. Tốc độ thực phụ thuộc firmware.
- Địa chi của ngày quyết định chân dung, đổi lúc nửa đêm. Pin nằm dưới giờ. Bên dưới lịch dương có ngày âm Việt Nam và can chi ngày. Chạm lịch để xem can chi năm âm.
- Chạm trán để xoa đầu, má trái để chào, má phải để cười và dưới cằm để nhảy. Chạm hai lần để cho ăn, ba lần để chơi bóng. Để dành thao tác vuốt cho hệ thống.
- Thú chớp mắt, ngó quanh, ngủ từ 22 giờ đến trước 6 giờ, gật gù khi pin còn tối đa 15% và phản ứng khi đạt 6.000 bước. Bluetooth, sạc, bước chân và Không làm phiền phụ thuộc firmware. Biểu cảm khi có tin chưa đọc chỉ mô phỏng trong HTML. Chức năng gửi thông báo trực tiếp hoạt động riêng với mặt số.
- Tệp 2.5 mang mã 562081741, SHA-256 `5b7d31c1fe3c07491bfcab04b668f82cf71350808968758c84a23ac03952ccff`. Có thể giữ cả 2.3 nếu còn chỗ. Cả 12 con dùng chung điểm thân thiết và khẩu phần trong 2.5. Tiến độ từ các mã mặt số cũ không tự chuyển sang. WristBridge kiểm tra toàn bộ tệp trước khi kết nối. Bản dựng khác có thể cùng tên nhưng khác mã băm.
- Hai tệp 1.4 có cùng tên và mã 562081729. Build 34 nhận bản 4.100.244 byte, Build 35 nhận bản 4.100.220 byte. Từ 0.7.6 ứng dụng nhận cả hai bản đã kiểm tra và các bản 1.0–1.3. Danh sách mã băm nằm trong [Mochi.kt](../protocol/xiaomi/src/main/kotlin/io/github/xuantruongg03/wristbridge/protocol/Mochi.kt).
- Mỗi mặt có tiến độ riêng. Có thể giữ mặt cũ nếu còn chỗ. Nếu S5 đã có đúng mã mặt đang gửi, ứng dụng dừng để tránh ghi đè. Giới hạn tệp là 4 MiB.
- Cần SPP 3 đã xác thực. Tên Bluetooth chỉ giúp nhận diện. Đồng hồ phải trả được danh sách mặt hợp lệ, chưa có đúng mã mặt cần cài và đồng ý cho cài trước khi truyền MASS loại 16. Nếu có mã từ chối, ứng dụng dừng tại đó. Không tự xóa mặt hoặc can thiệp kiểm tra của firmware.
- WristBridge kiểm tra kết quả cài mặt có đúng ID và mã thành công 2 hoặc 3. Nếu mất phản hồi sau phần cuối, chỉ đọc lại danh sách để xác nhận mặt mới. Việc firmware S5 Global cho phép dùng mặt ngoài và lưu tiến độ cần được kiểm tra trên thiết bị.
- Tham khảo [giao thức WatchFace của OronBox](https://github.com/OronCanopy/OronBox/blob/main/protos/xiaomi/wear_watch_face.proto), [trình cài](https://github.com/OronCanopy/OronBox/blob/main/lib/src/device/xiaomi/systems/install_system.dart) và [Gadgetbridge](https://github.com/pschmitt/Gadgetbridge/blob/master/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/services/XiaomiWatchfaceService.java).

## Bộ sưu tập trên điện thoại và S5

1. Cài [WristKit đi kèm APK](xiaomi.md). Ngắt RFCOMM rồi kết nối lại S5 trong Mi Fitness. Vào **Tiện ích → WristKit** và chọn đúng S5 để mở XMS.
2. Vào tab **Cá nhân** hoặc **Tiện ích → Bộ sưu tập**, tạo PIN ngẫu nhiên 10 số. Kho tự khóa khi ra nền hoặc sau 3 phút. Dùng cùng PIN cho mục 2FA trên đồng hồ.
3. **2FA** hỗ trợ tối đa 8 tài khoản TOTP. Quét QR đăng ký bằng máy ảnh hoặc chọn ảnh từ điện thoại. Hỗ trợ SHA-1/256/512, 6 hoặc 8 số, chu kỳ 15–120 giây. HOTP và QR chuyển nhiều tài khoản chưa được hỗ trợ. Kiểm tra mã trên cả hai máy với tài khoản thử trước. Giữ mã khôi phục của dịch vụ.
4. **QR** lưu 8 thẻ, mỗi thẻ tối đa 192 byte UTF-8. Nhập chữ, URL hoặc đọc QR trong ảnh. Ảnh thường cần có liên kết riêng. Ứng dụng không tải ảnh lên mạng. QR và giao diện được lưu không khóa trên đồng hồ, chỉ dùng với nội dung công khai.
5. Trong **Thú cưng**, chọn màu, mèo, thỏ hoặc ẩn, bật giây tùy ý. Đồng hồ này chạy trong WristKit.
6. Bật **Cho S5 đồng bộ qua XMS** sau khi kiểm tra tên đồng hồ và giữ trang này mở. Trên S5, mở biểu tượng ví xanh ở trang hai hoặc chạm XMS, đợi OK. Nếu thấy Offline, bản cũ vẫn còn. Mở lại ví sau mỗi lần sửa hay xóa. S5 tự tính mã khi ngoại tuyến theo giờ hệ thống và khóa sau 45 giây hoặc khi ẩn trang.

**Sao lưu trước khi cài lại.** Vào **Sao lưu → Tạo tệp**, chọn nơi lưu ngoài dữ liệu ứng dụng, mở lại kho và đặt mật khẩu riêng từ 12 ký tự. Tệp .wbk chứa bộ sưu tập, không chứa AuthKey Bluetooth hay hành trình. Tạo lại sau mỗi lần thay đổi. Sau khi cài lại APK, tạo kho, chọn **Sao lưu → Khôi phục** và xác nhận thay thế trước khi đồng bộ. Nếu gỡ RPK, đồng bộ lại từ điện thoại. Đồng hồ không xuất khóa về Android. Không thể khôi phục khi mất cả bản gốc lẫn tệp hoặc mật khẩu.

**Bảo mật.** Android dùng AES-256-GCM với Android Keystore và lớp PIN cho dữ liệu gốc. Sao lưu dùng PBKDF2-HMAC-SHA256 với 600.000 vòng và AES-GCM. S5 nhận dữ liệu TOTP mã hóa trước khi truyền qua XMS, không nhận PIN. Bản trên đồng hồ dùng 4.096 vòng để phù hợp phần cứng. Nếu tệp trên S5 bị sao chép, PIN vẫn có thể bị dò ngoại tuyến. Tránh PIN dễ đoán, không dùng chung mã mở máy. Tính năng thử nghiệm chưa được kiểm toán bảo mật.

## Xem pin điện thoại qua WristKit

1. Cài đè APK chính, chọn **Cài / cập nhật WristKit** trên thẻ WristKit. Bạn cũng có thể chọn tệp từ [trang tải tệp](../README.md) nếu cần cài riêng.
2. Gói đã ghép có cùng tên gói Android và cùng chứng thư. Bản WristKit cũ dùng `vn.wristkit.tools` có thể vẫn còn trên đồng hồ. Giữ bản cũ nếu cần dữ liệu cũ. Không gỡ WristBridge hoặc hủy ghép đôi.
3. Sau khi cài, **Ngắt kết nối** RFCOMM, mở lại Mi Fitness và chờ S5 kết nối. Trên điện thoại, mở **Tiện ích → WristKit → Tìm đồng hồ qua XMS**, chọn S5 và cho phép quản lý thiết bị khi Xiaomi hỏi. Khi đã lắng nghe, mở **Điện thoại** trên WristKit. Giữ màn hình WristBridge mở khi kiểm tra tính năng trả lời pin.
4. Nút **Tắt XMS** dừng trả lời. Kết nối RFCOMM mới cũng tắt lắng nghe XMS. Mi Fitness phải hỗ trợ XMS và nhận diện ứng dụng. Nếu không tìm được thiết bị, kiểm tra trạng thái Mi Fitness và tên gói WristKit. Tránh xóa dữ liệu.

Khi bật XMS, ứng dụng kiểm tra quyền DEVICE_MANAGER, ứng dụng đã cài và người gửi. Phản hồi gồm mức pin, sạc, nhiệt độ pin nếu có, loại mạng, dung lượng trống và tiết kiệm pin. WristKit từ 0.8.2 đã bỏ tỷ giá. Chỉ khi bản WristKit cũ yêu cầu tỷ giá qua cầu nối thủ công, Android mới gọi HTTPS cố định đến Frankfurter với VND và 8 mã ngoại tệ. Các trường pin, tên thiết bị, ZIP, AuthKey và nội dung học không gửi tới dịch vụ tỷ giá. Không nhận URL từ đồng hồ. Nếu có lỗi, WristKit có thể dùng bảng đã lưu.

## Thông báo qua ứng dụng ghép đôi

Từ bản 1.2.1, vào **Tiện ích → Thông báo trên đồng hồ** để chọn mẫu đồng hồ, nguồn tin nhắn và cuộc gọi. Mở ứng dụng của hãng (Mi Fitness, Zepp hoặc ứng dụng khác), bật thông báo cho WristBridge rồi gửi thử. Muốn trả lời nhanh hoặc thao tác với cuộc gọi, cần WristKit và XMS tương thích. Chỉ có các nút do thông báo gốc hỗ trợ. [Các bước thiết lập và xử lý lỗi](thong-bao.md)

## Chuyển thông báo trực tiếp từ Android

1. Chọn đúng S5 đã ghép đôi và lưu AuthKey. Vào **Tiện ích → Thông báo trên đồng hồ**, chọn đúng mẫu rồi chọn **Bluetooth trực tiếp**. Cấp quyền truy cập thông báo cho WristBridge trong Android nếu đồng ý. Đây là quyền rộng. Mặc định tắt chuyển tiếp và chưa chọn ứng dụng nào.
2. Chọn các ứng dụng có biểu tượng trong trình khởi chạy và mức nội dung hiển thị. Mặc định chỉ có tên ứng dụng. Tránh chọn ngân hàng, quản lý mật khẩu và ứng dụng xác thực. Bộ lọc bỏ qua nhiều dạng mã nhạy cảm nhưng có thể bỏ sót. Bỏ qua hồ sơ công việc, tin ẩn, thông báo liên tục, thông báo nhóm tổng hợp và cập nhật trùng cùng mã.
3. Bấm **Kết nối trực tiếp** nếu chưa kết nối. Bước này dừng XMS. Khi kênh bận, tạm ngắt Mi Fitness và Notify. Không cần xóa dữ liệu, hủy ghép đôi hay cài WristKit. Sau xác thực, chọn **Bật cho phiên này → Gửi thử**. Kiểm tra cả màn hình và danh sách thông báo trên S5. Phản hồi Bluetooth chỉ xác nhận đã nhận khung dữ liệu. Firmware, quyền hiển thị hoặc chế độ Không làm phiền có thể ảnh hưởng kết quả.
4. Khi bật, dịch vụ tiền cảnh giữ kênh qua Bluetooth. Không chuyển trong lúc cài tệp. Chỉ đọc bài đăng mới nằm trong lựa chọn, giữ tối đa 8 tin chờ trong RAM trong 20 giây, không lưu hoặc ghi nội dung vào nhật ký. Tin đã đến đồng hồ có thể còn trên đó. Mất phiên thì phải bật lại. Không tự bật khi khởi động máy.
5. Chọn **Tắt chuyển thông báo** hoặc **Ngắt kết nối**. Có thể thu hồi quyền qua **Đã cấp quyền · Quản lý**. Chế độ Bluetooth trực tiếp chưa hỗ trợ trả lời, đồng bộ xóa hoặc bật sáng màn hình bắt buộc.

## Ghi GPS trên S5 và dữ liệu cũ

Bản 0.19 bỏ giao diện ghi hành trình và dịch vụ ghi GPS trên điện thoại. Cập nhật tại chỗ giữ lại dữ liệu cũ. **Ghi GPS** riêng trong WristKit trên đồng hồ vẫn có thể dùng độc lập.

Sau khi dừng ghi trên S5, mở **Tiện ích → WristKit → Tìm đồng hồ qua XMS** trên điện thoại rồi chọn S5. Trên đồng hồ vào **Ghi GPS → XMS → Xác nhận**. Giữ hai màn hình mở đến khi có xác nhận. Android vẫn có thể nhận các lô điểm từ đồng hồ. Giao diện xem lại lịch sử trên điện thoại đã được gỡ. Hãy cân nhắc trước khi chuyển hoặc xóa bản ghi.
