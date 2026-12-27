# WristBridge · Amazfit Cheetah Round

Bản thử Zepp OS cho màn hình tròn 454 px, hai mã thiết bị 8192256 và 8192257. Gói ZAB dùng cho phát triển, mã ứng dụng trong dự án chỉ dùng để thử cục bộ. Đây chưa phải ứng dụng phát hành trên Zepp App Store. Android không cài ZAB qua Mi Fitness.

## Chạy thử

1. Cài Node.js 22.12+ và chạy `npm install`, `npm test`, `npm run build` trong thư mục này.
2. Khi thử trên đồng hồ, dùng mã ứng dụng đã đăng ký của bạn trong app.json, đăng nhập công cụ Zeus bằng tài khoản Zepp của bạn. Chạy `npx zeus preview` rồi quét mã trong chế độ nhà phát triển của Zepp. Chỉ thực hiện khi bạn đồng ý tải gói thử lên dịch vụ Zepp.
3. Trong WristBridge Android, chọn điểm đến rồi mở **Đồng hồ → Amazfit Cheetah Round → Sao chép mã tuyến WB1**. Trong Zepp, dán vào ô **Mã tuyến WB1** của ứng dụng WristBridge. Mở lại ứng dụng đồng hồ khi điện thoại còn kết nối. Cấp quyền định vị để theo dõi chấm xanh.
4. Khi cần xóa tọa độ, dùng **Xóa tuyến** trong cài đặt Zepp và xóa mã trong khay nhớ tạm điện thoại.

Nét xanh ngọc biểu thị đường đi, điểm cam là đích. Hướng bắc ở trên. Góc trên và dưới chừa khoảng trống cho trạng thái GPS và quãng đường ước tính. Dữ liệu đã giản lược tối đa 112 điểm nên có thể sai lệch ở đường dài, giao cắt hoặc nhiều khúc cua. Cần mở lại để nhận tuyến mới. Ứng dụng chỉ dùng GPS khi mở, không tải nền đường phố và không tự định tuyến. Bản đồ đường phố và điều hướng gốc vẫn dùng GPX qua Zepp. Để nhận chỉ dẫn rẽ từ Android, bật thông báo ứng dụng WristBridge trong Zepp.
