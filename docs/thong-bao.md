# Zalo, Messenger và cuộc gọi trên đồng hồ

[Tải APK có sẵn WristKit](https://github.com/xuantruongg03/WristBridge/releases/latest/download/WristBridge.apk) · [Cách cập nhật trên S5](xiaomi.md#2-cài-lần-đầu-hoặc-cập-nhật-rpk) · [Các tiện ích khác](tien-ich.md)

**Thử nhận thông báo trước.** Trên Android, WristBridge đăng lại tin mới dưới tên WristBridge. Nếu ứng dụng ghép đôi chuyển được thông báo của WristBridge, đồng hồ có thể nhận bản sao ngay cả khi ứng dụng của hãng không liệt kê Zalo hoặc Messenger. Cách này không cần cài RPK hay ZAB.

| Nhóm đồng hồ | Ứng dụng ghép đôi | Khả năng |
| --- | --- | --- |
| Xiaomi và Redmi | Mi Fitness | Xem thông báo. Hộp thư, trả lời và thao tác cuộc gọi cần WristKit và XMS tương thích. Gói RPK đi kèm hướng tới Xiaomi Watch S5 46 mm Global. |
| Amazfit | Zepp | Xem bản sao qua thông báo ứng dụng nếu Zepp cho phép. Chưa có Hộp thư trong ZAB. |
| Samsung, Google, Garmin, Huawei và các hãng khác | Ứng dụng ghép đôi tương ứng | Thử chuyển thông báo của WristBridge nếu hãng hỗ trợ. |

Mẫu được chọn trong mục thông báo quyết định hướng dẫn và nút mở ứng dụng. Thay đổi ở đây được lưu riêng với mẫu dùng cho bản đồ. Ứng dụng ghép đôi quyết định thiết bị nào nhận thông báo. Nếu đã ghép nhiều đồng hồ, hãy kiểm tra danh sách được phép ở từng ứng dụng.

Để xem và thao tác trong WristKit, làm thêm bước 2. Cả hai cách đều cần Android hiển thị thông báo gốc. Chưa xác minh trên thiết bị thật. Khả năng chuyển tin và thao tác phụ thuộc phiên bản ứng dụng, Android và firmware.

## 1. Nhận thông báo khi đang đeo đồng hồ

1. Trên điện thoại, kiểm tra đồng hồ đã kết nối với ứng dụng của hãng. Cho phép Zalo, Messenger và Điện thoại hiển thị thông báo. Kiểm tra cả cài đặt của từng cuộc trò chuyện.
2. Trong WristBridge, mở **Tiện ích → Thông báo trên đồng hồ**. Bấm tên mẫu hoặc **Chọn đồng hồ**, chọn thiết bị của bạn rồi bấm **Cho phép đọc thông báo**, bật quyền cho WristBridge nếu đồng ý. Android cấp quyền đọc rộng, bao gồm cả thông báo từ ứng dụng khác. Trở về và cho phép WristBridge gửi thông báo. Nếu Android yêu cầu xác minh ứng dụng, hãy kiểm tra nguồn cài đặt và chữ ký trước.
3. Chọn **Zalo**, **Messenger** và **Cuộc gọi đến** tùy nhu cầu. Tắt một ứng dụng cũng tắt chuyển cuộc gọi của ứng dụng đó. Mục cuộc gọi còn nhận thông báo tương thích từ ứng dụng Điện thoại mặc định. Chọn **Tên ứng dụng** để ẩn nội dung, **Tên và tiêu đề** để xem tiêu đề gốc hoặc **Cả nội dung** để xem trước tin nhắn. Bấm **Bật chuyển thông báo**.
4. Bấm **Gửi thông báo thử** để tạo thông báo cục bộ. Mở ứng dụng ghép đôi, tìm mục thông báo ứng dụng trên trang thiết bị. Bật chuyển thông báo và chọn **WristBridge** trong danh sách. Ví dụ với Xiaomi, vào **Mi Fitness → Thiết bị → Thông báo ứng dụng**. Tên mục có thể khác theo phiên bản. Nếu có lựa chọn chỉ báo khi điện thoại khóa, hãy khóa máy khi thử.
5. Bấm **Gửi thông báo thử** lần nữa. Kiểm tra khay thông báo trên cả điện thoại và đồng hồ. Tin thử không gửi cho liên hệ nào. Thử tiếp bằng một tin nhắn mới khi đã thoát màn hình trò chuyện. Số đếm trong WristBridge phản ánh sự kiện nhận được trên điện thoại, chưa xác nhận S5 đã hiển thị.

Nếu ứng dụng của hãng vốn đã chuyển một nguồn, có thể tắt nguồn đó trong WristBridge để tránh báo hai lần. Muốn nghe thoại qua đồng hồ, kiểm tra kết nối âm thanh cuộc gọi Bluetooth và tùy chọn cuộc gọi trong Mi Fitness.

## 2. Hộp thư và trả lời trên thiết bị hỗ trợ WristKit

1. Mục này cần đồng hồ Xiaomi tương thích, Mi Fitness có XMS và WristKit 1.2.0 trở lên. Với Xiaomi Watch S5 46 mm Global, chọn **Đồng hồ → Cài / cập nhật WristKit → Kiểm tra và cài** để cập nhật bản 1.2.1, sau đó kết nối lại Mi Fitness. Tránh cài RPK của mẫu này lên thiết bị khác.
2. Trở lại **Tiện ích → Thông báo trên đồng hồ**. Cuộn đến **Hộp thư WristKit**, bấm **Tìm đồng hồ qua Mi Fitness**, chọn đúng đồng hồ và cấp quyền quản lý thiết bị nếu đồng ý. Bật **Chia sẻ Hộp thư trong phiên này**. Hộp thư dùng chung kênh XMS với bản đồ. Chuyển kênh sẽ ngắt phiên trước. Phần đăng lại thông báo Android vẫn hoạt động độc lập.
3. Bấm **Mở Hộp thư** hoặc mở **WristKit → Hộp thư** trên đồng hồ. Bấm **Làm mới** để lấy tin mới nhất. Chạm số thứ tự để xem tiếp. Cuộc gọi đến được xếp trước. Khi đang chia sẻ, tin thử cũng xuất hiện ở đây trong 20 giây. Có thể mở Hộp thư để xem tin ngay cả khi Mi Fitness không hiện bản sao trong khay. Hộp thư không tự mở khi có cuộc gọi.
4. Để thao tác, chọn **Tên và tiêu đề** hoặc **Cả nội dung** rồi bật **Trả lời và điều khiển cuộc gọi** trên điện thoại và xác nhận. Chỉ bật khi bạn đang giữ đồng hồ. Đổi cài đặt nguồn hoặc mức hiển thị sẽ xóa danh sách tạm và tắt điều khiển. Thử bằng tin mới sau khi thay đổi.
5. Trên đồng hồ, kiểm tra người nhận, nhất là với nhóm chat. Chọn **Trả lời nhanh → Đổi câu → Chọn → Gửi**. Bốn câu có sẵn là “Được nhé”, “Đang bận, mình gọi lại sau.”, “Mình đang trên đường.” và “Cảm ơn bạn!”. Có thể bấm **Hủy** trước khi gửi. Với cuộc gọi đang đổ chuông, chọn **Nhận** hoặc **Từ chối** rồi xác nhận lần nữa.

**Chỉ hiện nút tương thích với thông báo gốc.** Tin thử chỉ để xem. Trả lời cần ô nhập trực tiếp của Android. Cuộc gọi cần nút nhận hoặc từ chối có thể dùng mà không phải mở giao diện ứng dụng. Nếu yêu cầu mở khóa hoặc chỉ có nút mở ứng dụng, hãy dùng điện thoại. Lệnh nhận cuộc gọi do ứng dụng điện thoại xử lý. Đường âm thanh do Android, Bluetooth và ứng dụng gọi quyết định. WristKit không truyền giọng nói.

Khi thấy “Đã chuyển yêu cầu” hoặc chưa rõ kết quả, kiểm tra ứng dụng gốc trước khi thử lại. Thông báo đổi, bị đóng hoặc quá hạn sẽ làm mất hiệu lực thao tác. Một xác nhận chỉ dùng được một lần.

## Khi không nhận được

| Hiện tượng | Kiểm tra |
| --- | --- |
| Tin thử không hiện trên Android | Mở cài đặt thông báo WristBridge. Bật quyền gửi và các kênh **Đồng hồ · Tin nhắn**, **Đồng hồ · Cuộc gọi đến**. |
| Có tin thử trên Android nhưng đồng hồ im lặng | Kiểm tra quyền đọc thông báo của ứng dụng ghép đôi, lựa chọn WristBridge, chế độ Không làm phiền và kết nối. Thử Hộp thư ở bước 2. |
| Có tin thử nhưng số đếm không tăng với tin thật | Xem thông báo gốc trong khay Android, quyền đọc của WristBridge, nguồn đã chọn và cài đặt chạy nền của cả hai ứng dụng. Hồ sơ công việc, ứng dụng nhân bản, thông báo bí mật, bản tổng hợp và tin nghi chứa mã xác thực có thể bị bỏ qua. |
| Chỉ lỗi khi khóa điện thoại | Kiểm tra chế độ tiết kiệm pin và quyền chạy nền của ứng dụng ghép đôi, WristBridge và ứng dụng nhắn tin. Mở lại ứng dụng nếu đã buộc dừng. |
| Đồng hồ chỉ có nút xem | Kiểm tra mức hiển thị, công tắc điều khiển, phiên XMS và nút của thông báo gốc. Một số bản Zalo, Messenger và ứng dụng gọi không cung cấp thao tác tương thích. |
| Hộp thư không phản hồi | Kiểm tra WristKit 1.2.0 trở lên, kết nối lại qua Mi Fitness và bật lại chia sẻ nếu phiên đã kết thúc. Tắt Bluetooth trực tiếp trước khi dùng XMS. |

## Quyền riêng tư và cách dừng

- Mặc định tắt chuyển tiếp, chỉ hiện tên ứng dụng khi bật lần đầu. Cấu hình chuyển tiếp lưu trên điện thoại. Điều khiển chỉ bật theo phiên. Người cầm đồng hồ được chọn có thể thao tác cả khi điện thoại khóa nếu ứng dụng cho phép.
- Chỉ xử lý thông báo mới trong hồ sơ Android hiện tại. Hộp thư giữ tối đa 8 mục trong RAM trên điện thoại, tin nhắn tối đa 5 phút và cuộc gọi tối đa 45 giây từ lần cập nhật. Trang Hộp thư xóa nội dung khi ẩn hoặc hết thời gian xem. WristBridge không đọc lịch sử trò chuyện và không lưu nội dung vào tệp hay gửi đến máy chủ riêng.
- Tiêu đề có thể chứa nội dung do ứng dụng gốc đặt. Bộ lọc mã nhạy cảm có thể bỏ sót hoặc lọc nhầm. Bản sao có thể tồn tại trong lịch sử thông báo Android, trong Mi Fitness, trên đồng hồ hoặc thiết bị khác nhận thông báo điện thoại.
- Để dừng, tắt **Chuyển thông báo** và chọn **Ngắt XMS**. Nếu không dùng tính năng nào khác cần quyền đọc, có thể thu hồi quyền trong Android. [Bluetooth trực tiếp](tien-ich.md#chuyển-thông-báo-trực-tiếp-từ-android) là chế độ riêng, cần tắt riêng nếu đang dùng.
