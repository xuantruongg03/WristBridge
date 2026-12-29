# Lộ trình WristBridge

[Trang tải và cài đặt](../README.md) · [Xiaomi và Mi Fitness](xiaomi.md) · [Amazfit và Zepp](../cheetah/README.md)

## Dùng ngay trong 1.1.5

Mở **Bản đồ → Đồng hồ → Đổi**, tìm mẫu, kiểm tra dòng mô tả rồi chọn. Bản đồ lưu lựa chọn trên máy. Khi đang truyền qua Xiaomi, ứng dụng hỏi trước khi ngắt kết nối để đổi mẫu. Việc xem mẫu khác trong hướng dẫn không đổi đồng hồ đang dùng.

| Thiết bị | Có thể dùng | Cần kiểm tra |
| --- | --- | --- |
| Xiaomi Watch S5 46 mm Bluetooth Global | Bản đồ WristKit, chỉ dẫn, lưu thu phóng theo mẫu, rung báo rẽ, tải trước | Cập nhật WristKit từ APK, chọn S5 trong Mi Fitness và thử một tuyến. |
| Xiaomi Watch S4, S4 41 mm, S4 Sport, S3, Redmi Watch 5 và mẫu Vela khác | Thử mở trang bản đồ qua Mi Fitness và kiểm tra phản hồi hai chiều | Cần firmware hỗ trợ ứng dụng, XMS và WristKit tương thích đã cài. Chưa xác nhận cài đặt riêng từng mẫu. Không dùng bộ cài Bluetooth hoặc mặt số S5. |
| 32 mẫu Amazfit trong [danh sách Zepp](../cheetah/README.md#danh-sách-mẫu) | Ứng dụng thử Zepp OS, bản đồ WB3 hoặc WB4 kèm mức thu phóng, GPS, nền EOX tùy chọn, phóng to và mô phỏng | 79 mã thiết bị được đóng gói. Cần Zepp OS API 3.0 trở lên, GPS và quyền cài qua Zeus. Chưa thử trên từng đồng hồ thật. |
| Redmi Watch 4, Xiaomi Smart Band, các mẫu Amazfit còn lại và hãng khác | Chuyển thông báo chỉ đường qua ứng dụng ghép đôi. Xuất GPX khi nguồn tuyến cho phép | Quyền đọc thông báo, chế độ Không làm phiền, khả năng nhập tuyến. Chọn tên hãng không cài ứng dụng bản đồ lên đồng hồ. |

### Tiết kiệm pin

- **Xiaomi** · Trong **Bản đồ → Đồng hồ**, bật **Tiết kiệm pin đồng hồ** (mặc định bật). Bắt đầu với chu kỳ 5 giây. Trên đoạn thẳng, nếu ảnh còn đủ chỗ cho vị trí hiện tại, ứng dụng có thể dùng lại ảnh tới 10 giây khi di chuyển. Mũi tên vẫn nhận vị trí. Chế độ này không giãn thêm chu kỳ ảnh trong 140 m cuối trước thao tác, khi đổi mức thu phóng hoặc khi hướng ảnh thay đổi đáng kể.
- **Khi ẩn bản đồ** · WristKit 1.1 báo cho điện thoại tạm ngừng gửi vị trí và ảnh trực tiếp mới. Chỉ dẫn và rung vẫn được gửi khi phiên còn kết nối. Ảnh đang truyền có thể hoàn tất. Khi mở lại, đồng hồ yêu cầu cập nhật. Nếu mất thông báo mở lại, tín hiệu ẩn tự hết hạn sau 45 giây kể từ lần báo ẩn cuối. Khóa màn hình điện thoại không kích hoạt chế độ ẩn. Giữ Bluetooth và quyền chạy nền cho hai ứng dụng.
- **Amazfit** · Khi vị trí dao động dưới 1,5 m và tốc độ cùng hướng giữ nguyên, ứng dụng gom các lần vẽ lại trong 5 giây. Mất GPS, có vị trí trở lại, di chuyển và thao tác thu phóng vẫn được xử lý. Muốn giảm tải thêm, tắt **Vệ tinh EOX** trong Zepp và mở lại ứng dụng. Đóng ứng dụng đồng hồ khi kết thúc để dừng GPS.
- **Chỉ cần báo rẽ** · Trên Xiaomi có thể chọn **Tắt** trong chu kỳ gửi ảnh. Trên các hãng khác, bật chuyển thông báo WristBridge trong ứng dụng ghép đôi và bấm **Thử thông báo đồng hồ** trước khi đi.

### Kết quả mô phỏng

| Kịch bản kiểm tra | Kết quả |
| --- | --- |
| Xiaomi, 60 giây, 5 m/s, một vị trí mỗi giây, chu kỳ ảnh 3 giây, nhận ảnh tức thời | 20 yêu cầu ảnh khi tắt tiết kiệm và 6 khi bật. Vẫn nhận đủ 60 vị trí đầu vào. |
| Giữ khoảng cách đến chỗ rẽ ở ngưỡng 140 m trong cùng bài thử | Cả hai chế độ tạo 20 yêu cầu ảnh. |
| Zepp OS, 60 cập nhật GPS đứng yên trên từng cấu hình | Không quá 14 lần vẽ lại sau ảnh đầu. Đi tiếp, đổi mức thu phóng và khôi phục GPS đều cập nhật bản đồ. |

Đây là phép đo công việc phần mềm. Mức tiêu hao pin thực tế còn phụ thuộc màn hình, GPS, Bluetooth, firmware và nhiệt độ.

## Các mốc đề xuất sau 1.1.0

| Ưu tiên | Mục tiêu | Điều kiện để công bố |
| --- | --- | --- |
| **1.2 · Ghép nhanh và đo pin** | Tự nhận diện mẫu Xiaomi từ Mi Fitness, gợi ý đúng chế độ và cho phép đổi thủ công. Hiển thị thời điểm nhận vị trí, ảnh gần nhất và hướng xử lý nếu mất kết nối. | Đo trên S5, S4, S3 và Redmi Watch 5. Có bảng theo phiên bản firmware, thị trường và trạng thái xác nhận. Không nhận nhầm thiết bị từng ghép. |
| **1.3 · Amazfit dễ cài hơn** | Ưu tiên Balance, GTR 4, GTS 4, Active, T-Rex 3 và hai dạng Cheetah. Thử chuyển tuyến qua ứng dụng đồng hành Zepp theo API hãng cho phép, giảm thao tác sao chép WB3. | Đo thời gian mở tuyến, thử mất mạng, giữ đúng điểm rẽ khi nối lại. Xác nhận trên cả màn hình tròn lẫn chữ nhật trước khi đề xuất phát hành qua Zepp Store. |
| **1.4 · Dẫn đường ngoại tuyến** | Chuẩn bị vùng bản đồ theo tuyến, giới hạn dung lượng, báo vùng thiếu dữ liệu và thêm nút dọn bộ nhớ. Ưu tiên đường xe máy hợp lệ tại Việt Nam. | Chạy khi tắt dữ liệu di động, thử đường cấm, đường một chiều và tính lại khi đi sai. Chỉ lưu dữ liệu được phép lưu ngoại tuyến. |
| **1.5 · Thao tác nhanh** | Phím tắt về nhà, đi làm, gửi tuyến gần đây với một lần chạm. Thử bản Wear OS cho Galaxy Watch và Pixel Watch sau khi ổn định Xiaomi và Amazfit. | Đo số thao tác từ lúc chọn điểm đến tới khi nhận chỉ dẫn đầu. Kiểm tra quyền riêng tư và xóa điểm đã lưu. |

### Cách đối chiếu trên đồng hồ thật

1. Ghi mẫu, firmware, phiên bản APK và ứng dụng đồng hồ. Giữ cùng độ sáng, màn hình luôn bật, chế độ nâng cổ tay, mạng và nguồn bản đồ cho hai lượt.
2. Đi cùng tuyến 60 phút với chế độ tiết kiệm tắt và bật, lặp lại ba cặp và đảo thứ tự. Với Amazfit, so riêng hai lượt có và không có ảnh vệ tinh. Ghi pin điện thoại và đồng hồ đầu, cuối mỗi lượt.
3. Tách đoạn thẳng, lúc dừng, lúc rẽ, ẩn trang đồng hồ, mở lại và lúc khóa điện thoại. Ghi thời gian có ảnh đầu, lần mất vị trí, cảnh báo muộn hoặc bị bỏ lỡ. Chỉ thao tác khi đã dừng an toàn.
4. Công bố trung vị điểm phần trăm pin mỗi giờ kèm khoảng dao động, theo từng mẫu. Nếu bỏ lỡ cảnh báo hoặc mũi tên lùi về vị trí cũ, ưu tiên sửa trước khi giảm thêm số ảnh. Không chia sẻ tọa độ nhà, AuthKey hay nhật ký thô.
