# WristBridge · Amazfit Cheetah Round

Bản thử Zepp OS cho màn hình tròn 454 px, hai mã thiết bị 8192256 và 8192257. Gói ZAB dùng cho phát triển, mã ứng dụng trong dự án chỉ dùng để thử cục bộ. Đây chưa phải ứng dụng phát hành trên Zepp App Store. Android không cài ZAB qua Mi Fitness.

## Chạy thử

1. Cài Node.js 22.12+ và chạy `npm install`, `npm test`, `npm run build` trong thư mục này.
2. Khi thử trên đồng hồ, dùng mã ứng dụng đã đăng ký của bạn trong app.json, đăng nhập công cụ Zeus bằng tài khoản Zepp của bạn. Chạy `npx zeus preview` rồi quét mã trong chế độ nhà phát triển của Zepp. Chỉ thực hiện khi bạn đồng ý tải gói thử lên dịch vụ Zepp.
3. Trong WristBridge Android, chọn điểm đến rồi mở **Đồng hồ → Amazfit Cheetah Round → Sao chép WB2 và mở Zepp**. Trong Zepp, dán vào ô **Mã tuyến WB2 hoặc WB1** của ứng dụng WristBridge. Mở lại ứng dụng đồng hồ khi điện thoại còn kết nối. Cấp quyền định vị để theo dõi chấm xanh.
4. Khi cần xóa tọa độ, dùng **Xóa tuyến** trong cài đặt Zepp và xóa mã trong khay nhớ tạm điện thoại.

Nét xanh ngọc biểu thị đường đi, điểm cam là đích. Trong chế độ xem toàn tuyến, hướng Bắc ở trên. Góc trên và dưới chừa khoảng trống cho trạng thái GPS và quãng đường ước tính. Dữ liệu đã giản lược tối đa 112 điểm nên có thể sai lệch ở đường dài, giao cắt hoặc nhiều khúc cua. Cần mở lại để nhận tuyến mới. Ứng dụng chỉ dùng GPS khi mở, không tải nền đường phố và không tự định tuyến. Bản đồ đường phố và điều hướng gốc vẫn dùng GPX qua Zepp. Để nhận chỉ dẫn rẽ từ Android, bật thông báo ứng dụng WristBridge trong Zepp.

## Bản thử 0.21.0

Khi GPS bám tuyến, bản đồ xoay theo hướng di chuyển sau khi đủ dữ liệu. Chạm thanh trên để cố định hướng Bắc hoặc theo hướng đi. Dùng + và − ở hai cạnh để thay đổi tỉ lệ từ 0,5× tới 2×. Chạm hệ số để khôi phục tự động. Mất GPS hoặc lệch quá 50 m sẽ trở lại toàn tuyến. Mặt tròn dành hai vùng riêng cho tốc độ ước tính và thao tác tiếp theo. Chấm xanh phản ánh GPS của đồng hồ. Tốc độ có dấu ~ được tính từ hai lần đo, có thể nhiễu khi đứng yên.

Mã WB2 thêm vị trí tương đối của các chỗ rẽ và cảnh báo trong giới hạn 2.047 ký tự. Tuyến nhiều chặng có thể thiếu các cảnh báo cuối. Không dùng mã này để xác định chính xác biển báo. Ứng dụng vẫn nhận WB1. Muốn cập nhật sau khi đi sai đường, hãy dùng thông báo WristBridge trong Zepp hoặc chuyển lại mã mới. Với Google Maps, bật thông báo của chính Google Maps trong Zepp. Để tránh báo trùng, chọn một nguồn thông báo dẫn đường tại một thời điểm.
