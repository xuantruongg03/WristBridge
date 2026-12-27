# Amazfit Cheetah Round · WristBridge cho Zepp OS

[Quay lại trang tải APK Android](../README.md) · [Cài Zepp trên Google Play](https://play.google.com/store/apps/details?id=com.huami.watch.hmwatchmanager) · [Tải ZAB mới nhất dành cho phát triển](https://github.com/xuantruongg03/WristBridge/releases/latest/download/WristBridge-Cheetah-Round.zab)

**Muốn đồng hồ báo rẽ ngay?** Làm theo cách 1. Để xem đường đi bằng tính năng dẫn tuyến có sẵn trên đồng hồ, thử cách 2. Chỉ cần công cụ phát triển nếu muốn chạy ứng dụng thử ở cách 3.

| Bạn muốn | Cần chuẩn bị | Khi đi lệch tuyến |
| --- | --- | --- |
| 1. Nhận thông báo từ điện thoại | Zepp, Bluetooth và ứng dụng đang chỉ đường | Điện thoại tính lại và gửi chỉ dẫn mới |
| 2. Xem tuyến GPX trong chế độ thể thao | Zepp và mẫu đồng hồ hỗ trợ nhập tuyến | Cần gửi lại nếu thay đổi tuyến trên điện thoại |
| 3. Xem nét tuyến, GPS và cảnh báo WB2 | Bản thử Zepp OS riêng cho Cheetah Round | Ứng dụng trở về toàn tuyến nếu lệch quá 50 m. Gửi lại WB2 để đổi tuyến |

Trên mẫu Amazfit khác, kiểm tra xem Zepp có mục thông báo ứng dụng hoặc nhập tuyến cho thiết bị đó hay không. Phạm vi của gói thử là Cheetah Round 454 × 454, mã thiết bị `8192256` và `8192257`, Zepp OS API 3.0 trở lên. RPK WristKit trong APK chỉ dùng cho Xiaomi.

## 1. Nhận chỉ dẫn qua Zepp

1. Cài WristBridge trên Android. Trong Zepp, đăng nhập, thêm đồng hồ và đợi đồng bộ xong. Nếu đã ghép đôi, dùng luôn kết nối hiện tại.
2. Trong Android, cho phép WristBridge hiển thị thông báo. Mở phần thiết bị của Cheetah Round trong Zepp, vào **Thông báo và nhắc nhở → Thông báo ứng dụng** hoặc **App alerts**. Cho phép Zepp đọc thông báo khi Android yêu cầu, rồi chọn **WristBridge**. Tên mục có thể thay đổi theo phiên bản và ngôn ngữ.
3. Trong WristBridge, vào **Bản đồ → Đồng hồ → Amazfit Cheetah Round → Thử thông báo đồng hồ**. Bạn sẽ thấy chỉ dẫn thử **150 m · Rẽ phải**. Nếu Zepp chỉ chuyển khi điện thoại khóa, tắt màn hình điện thoại ngay sau khi bấm thử.
4. Chọn điểm đến và bấm **Bắt đầu**. Để theo Google Maps, bật chuyển thông báo của **Google Maps** trong Zepp rồi dẫn đường bằng Google Maps. Dùng một nguồn tại một thời điểm để tránh báo trùng.

Nếu điện thoại có thông báo nhưng đồng hồ im lặng, kiểm tra kết nối Zepp, quyền đọc thông báo, chế độ Không làm phiền và giới hạn chạy nền của Zepp. Nội dung và cách rung phụ thuộc Zepp và firmware. Cách này chỉ chuyển chỉ dẫn dạng thông báo.

## 2. Chuyển tuyến GPX

1. Tìm đường trên điện thoại, kiểm tra điểm đi, đích và phương tiện. Khi đã có tuyến, mở **Bản đồ → Đồng hồ → Amazfit Cheetah Round → Chia sẻ tuyến với Zepp**. Chọn Zepp trong bảng chia sẻ của Android nếu có.
2. Nếu Zepp không xuất hiện, chọn **Lưu GPX** trong WristBridge. Mở tệp bằng Zepp hoặc dùng chức năng nhập tuyến trong Zepp nếu phiên bản của bạn hỗ trợ.
3. Trong Zepp, lưu tuyến, mở tuyến vừa nhập và chọn gửi tới thiết bị. Đợi đồng bộ xong, sau đó mở môn thể thao ngoài trời có hỗ trợ **Điều hướng / Tuyến đường** trên đồng hồ và chọn tuyến.
4. Nếu thiếu mục nhập, gửi hoặc dẫn tuyến, dùng cách 1. GPX chứa tọa độ hành trình. Chỉ chia sẻ với ứng dụng hoặc người bạn tin cậy.

Tệp GPX chuyển hình dạng tuyến. Nền bản đồ, cách hiển thị, khả năng dùng ngoại tuyến và các tùy chọn điều hướng do Zepp cùng firmware quản lý. Ảnh vệ tinh trực tiếp của S5 không được gửi qua GPX.

## 3. Bản thử WristBridge cho Zepp OS

<img src="../docs/setup/cheetah.png" width="295" alt="Mô phỏng Cheetah Round với nút thu phóng, hướng đi và rẽ trái sau 71 m" />

*Hình mô phỏng với dữ liệu thử. Chưa xác nhận thao tác trên Cheetah Round thật.*

### Cài thử bằng Zeus

Gói ZAB ở đầu trang là sản phẩm build của dự án dùng để phát triển, chưa phát hành qua Zepp App Store. Không đổi đuôi sang APK hoặc RPK. Để thử trên đồng hồ, tạo mã QR của chính dự án bằng Zeus theo [hướng dẫn chính thức](https://docs.zepp.com/docs/guides/quick-start/preview/).

1. Đăng ký ứng dụng trên [Zepp Open Platform](https://developer.zepp.com/). Mã `appId` trong `app.json` là mã thử cục bộ. Trên bản sao của bạn, thay bằng mã ứng dụng được cấp. Giữ đúng loại thiết bị Cheetah Round.
2. Cài Node.js 22.12 trở lên và npm. Từ thư mục gốc của repo WristBridge, chạy lần lượt các lệnh sau.

   ```sh
   cd cheetah
   npm install
   npm test
   npm run build
   npx zeus login
   npx zeus preview
   ```

3. Chọn Cheetah Round khi Zeus hỏi. `npm run build` tạo gói trong `dist/`. Lệnh `preview` dùng dịch vụ của Zepp để tạo mã QR. Chỉ chạy khi đồng ý gửi bản thử cho Zepp.
4. Trong Zepp, vào **Hồ sơ → Cài đặt → Giới thiệu** và chạm biểu tượng Zepp **7 lần** đến khi có thông báo. Mở **Chế độ nhà phát triển → Scan** trên thiết bị đã ghép đôi, quét mã QR hiển thị trong terminal và xác nhận cài. Xem [chế độ nhà phát triển](https://docs.zepp.com/docs/guides/tools/zepp-app/) và [Zeus CLI](https://docs.zepp.com/docs/guides/tools/cli/).
5. Mở WristBridge trên đồng hồ. Nếu thấy yêu cầu dán mã tuyến, tiếp tục bên dưới. Đồng hồ dùng GPS riêng khi ứng dụng đang mở.

### Chuyển tuyến WB2 và điều khiển

1. Khi đã có tuyến trong WristBridge Android, vào **Bản đồ → Đồng hồ → Amazfit Cheetah Round → Sao chép WB2 và mở Zepp**. Nếu Zepp chưa mở, mở thủ công.
2. Trong Zepp, vào cài đặt ứng dụng WristBridge của đồng hồ, dán mã vào ô **Mã tuyến WB2 hoặc WB1**. Mở lại WristBridge trên đồng hồ khi điện thoại còn kết nối. Cấp quyền GPS và ra nơi thoáng.
3. Nét xanh là tuyến, chấm xanh dương là GPS, chấm cam là đích. Khi có đủ dữ liệu di chuyển, mũi tên trắng chỉ lên theo hướng đi. Với mã WB2, bảng tối hiển thị tên thao tác và khoảng cách trên hai dòng lớn khi tới gần chỗ rẽ hoặc cảnh báo. Chạm thanh trên để cố định Bắc hoặc đổi về hướng đi. Dùng **+ / −** để chỉnh 0,5× đến 2×. Chạm hệ số để về tự động. Khi mất GPS hoặc lệch quá xa, màn hình trở về toàn tuyến, Bắc ở trên.
4. Khi muốn dọn dữ liệu, chọn **Xóa tuyến** trong cài đặt WristBridge trên Zepp rồi mở lại ứng dụng đồng hồ. Xóa mã trong khay nhớ tạm điện thoại nếu cần.

WB2 có tối đa 2.047 ký tự, gồm tuyến giản lược tối đa 112 điểm và vị trí tương đối của các chỗ rẽ, cảnh báo. Tuyến dài có thể thiếu cảnh báo cuối hoặc sai lệch ở giao cắt. WB1 dùng cho bản cũ và chỉ có nét tuyến. Giá trị có dấu ~ là tốc độ ước tính. Hãy tuân thủ biển báo thực tế.
