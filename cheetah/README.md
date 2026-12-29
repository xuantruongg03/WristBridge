# Amazfit · WristBridge cho Zepp OS

[Quay lại trang tải APK Android](../README.md) · [Cài Zepp trên Google Play](https://play.google.com/store/apps/details?id=com.huami.watch.hmwatchmanager) · [Tải ZAB mới nhất dành cho phát triển](https://github.com/xuantruongg03/WristBridge/releases/latest/download/WristBridge-Cheetah-Round.zab)

**Muốn đồng hồ báo rẽ ngay?** Làm theo cách 1. Để xem đường đi bằng tính năng dẫn tuyến có sẵn trên đồng hồ, thử cách 2. Chỉ cần công cụ phát triển nếu muốn chạy ứng dụng thử ở cách 3.

| Bạn muốn | Cần chuẩn bị | Khi đi lệch tuyến |
| --- | --- | --- |
| 1. Nhận thông báo từ điện thoại | Zepp, Bluetooth và ứng dụng đang chỉ đường | Điện thoại tính lại và gửi chỉ dẫn mới |
| 2. Xem tuyến GPX trong chế độ thể thao | Zepp và mẫu đồng hồ hỗ trợ nhập tuyến | Cần gửi lại nếu thay đổi tuyến trên điện thoại |
| 3. Xem nền đường phố hoặc vệ tinh, GPS và chỉ dẫn WB3 hoặc WB4 | Bản thử Zepp OS 1.1.5 cho các mẫu bên dưới | Ứng dụng trở về toàn tuyến nếu lệch quá 50 m. Gửi lại WB3 để đổi tuyến |

## Danh sách mẫu

Bản 1.1.5 có 32 mẫu và 79 mã thiết bị trong 11 gói ZPK. Tên tệp tải công khai vẫn là `WristBridge-Cheetah-Round.zab` để giữ liên kết cũ. Mỗi cấu hình lấy theo danh mục thiết bị của Zeus và được thử ở kích thước màn hình tương ứng bằng mô phỏng. Chưa xác nhận trên từng máy thật. Cần firmware hỗ trợ API Zepp OS 3.0 trở lên, GPS và quyền cài thử. Nếu không có mẫu trong bảng hoặc không cài được, dùng thông báo hoặc GPX nếu hỗ trợ.

| Mẫu | Màn hình (px) | Mã thiết bị Zepp |
| --- | --- | --- |
| Amazfit Active | 390 × 450 | 8323328, 8323329 |
| Amazfit Active 2 (Round) | 466 × 466 | 8913155, 8913159, 10092803, 10092807, 10617091 |
| Amazfit Active 2 (Square) | 390 × 450 | 10223875 |
| Amazfit Active 2 NFC (Round) | 466 × 466 | 8913152, 8913153, 10092800, 10092801 |
| Amazfit Active 2 NFC (Square) | 390 × 450 | 10223872, 10223873 |
| Amazfit Active 3 Premium | 466 × 466 | 10944768, 10944769, 10944771, 10948867 |
| Amazfit Active Edge | 360 × 360 | 8388864, 8388865 |
| Amazfit Active Max | 480 × 480 | 10813697, 10813699 |
| Amazfit Balance | 480 × 480 | 8519936, 8519937, 8519939 |
| Amazfit Balance 2 | 480 × 480 | 9568512, 9568513, 9568515 |
| Amazfit Balance 2 XT | 480 × 480 | 10486016, 10486017, 10486019 |
| Amazfit Balance 3 | 480 × 480 | 11141376, 11141377, 11141379 |
| Amazfit Balance 3 Ti | 480 × 480 | 11145472, 11145473, 11145475 |
| Amazfit Balance Ultra | 480 × 480 | 11075840, 11075841, 11092224, 11092225 |
| Amazfit Bip 6 | 390 × 450 | 9765120, 9765121, 10158337 |
| Amazfit Bip Max | 432 × 514 | 11206915 |
| Amazfit Cheetah (Round) | 454 × 454 | 8192256, 8192257 |
| Amazfit Cheetah (Square) | 390 × 450 | 8257793 |
| Amazfit Cheetah 2 Pro | 466 × 466 | 11010304, 11010305, 11010307 |
| Amazfit Cheetah 2 Ultra | 480 × 480 | 9978112, 9978113 |
| Amazfit Cheetah Pro | 480 × 480 | 8126720, 8126721 |
| Amazfit Falcon | 416 × 416 | 414, 415 |
| Amazfit GTR 4 | 466 × 466 | 7930112, 7930113 |
| Amazfit GTR 4 Limited Edition | 466 × 466 | 7864577 |
| Amazfit GTS 4 | 390 × 450 | 7995648, 7995649 |
| Amazfit T-Rex 3 | 480 × 480 | 8716544, 8716545, 8716547 |
| Amazfit T-Rex 3 Pro (44mm) | 466 × 466 | 10682624, 10682625, 10682627 |
| Amazfit T-Rex 3 Pro (48mm) | 480 × 480 | 10551552, 10551553, 10551555 |
| Amazfit T-Rex Dual Solar | 466 × 466 | 11403520, 11403521 |
| Amazfit T-Rex Ultra | 454 × 454 | 6553856, 6553857 |
| Amazfit T-Rex Ultra 2 | 480 × 480 | 10879232, 10879233, 10879235 |
| Cheetah Pro Kelvin Kiptum | 480 × 480 | 8126727 |

Bản đồ dùng cùng tỉ lệ cho ảnh, tuyến, mũi tên và nút chạm, căn giữa trên màn hình chữ nhật. Để tiết kiệm pin, ứng dụng tự giảm vẽ lại khi đứng yên. Có thể tắt nền EOX để giảm truyền ảnh. [Cách đối chiếu mức tiêu hao pin](../docs/lo-trinh.md#tiết-kiệm-pin).

## 1. Nhận chỉ dẫn qua Zepp

1. Cài WristBridge trên Android. Trong Zepp, đăng nhập, thêm đồng hồ và đợi đồng bộ xong. Nếu đã ghép đôi, dùng luôn kết nối hiện tại.
2. Trong Android, cho phép WristBridge hiển thị thông báo. Mở phần thiết bị của đồng hồ trong Zepp, vào **Thông báo và nhắc nhở → Thông báo ứng dụng** hoặc **App alerts**. Cho phép Zepp đọc thông báo khi Android yêu cầu, rồi chọn **WristBridge**. Tên mục có thể thay đổi theo phiên bản và ngôn ngữ.
3. Trong WristBridge, vào **Bản đồ → Đồng hồ → Đổi → chọn mẫu Amazfit → Thử thông báo đồng hồ**. Bạn sẽ thấy chỉ dẫn thử **150 m · Rẽ phải**. Nếu Zepp chỉ chuyển khi điện thoại khóa, tắt màn hình điện thoại ngay sau khi bấm thử.
4. Chọn điểm đến và bấm **Bắt đầu**. Để theo Google Maps, bật chuyển thông báo của **Google Maps** trong Zepp rồi dẫn đường bằng Google Maps. Dùng một nguồn tại một thời điểm để tránh báo trùng.

Nếu điện thoại có thông báo nhưng đồng hồ im lặng, kiểm tra kết nối Zepp, quyền đọc thông báo, chế độ Không làm phiền và giới hạn chạy nền của Zepp. Nội dung và cách rung phụ thuộc Zepp và firmware. Cách này chỉ chuyển chỉ dẫn dạng thông báo.

## 2. Chuyển tuyến GPX

1. Tìm đường trên điện thoại, kiểm tra điểm đi, đích và phương tiện. Khi đã có tuyến, mở **Bản đồ → Đồng hồ → Đổi → chọn mẫu Amazfit → Chia sẻ tuyến với Zepp**. Chọn Zepp trong bảng chia sẻ của Android nếu có.
2. Nếu Zepp không xuất hiện, chọn **Lưu GPX** trong WristBridge. Mở tệp bằng Zepp hoặc dùng chức năng nhập tuyến trong Zepp nếu phiên bản của bạn hỗ trợ.
3. Trong Zepp, lưu tuyến, mở tuyến vừa nhập và chọn gửi tới thiết bị. Đợi đồng bộ xong, sau đó mở môn thể thao ngoài trời có hỗ trợ **Điều hướng / Tuyến đường** trên đồng hồ và chọn tuyến.
4. Nếu thiếu mục nhập, gửi hoặc dẫn tuyến, dùng cách 1. GPX chứa tọa độ hành trình. Chỉ chia sẻ với ứng dụng hoặc người bạn tin cậy.

Tệp GPX chuyển hình dạng tuyến. Nền bản đồ, cách hiển thị, khả năng dùng ngoại tuyến và các tùy chọn điều hướng do Zepp cùng firmware quản lý. Ảnh vệ tinh trực tiếp của S5 không được gửi qua GPX.

## 3. Bản thử WristBridge cho Zepp OS

<img src="../docs/setup/cheetah.png" width="295" alt="Mô phỏng Cheetah Round với nền vệ tinh EOX và lối ra 2 sau 130 m" />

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

3. Chọn đúng mẫu đồng hồ khi Zeus hỏi. `npm run build` tạo gói trong `dist/`. Lệnh `preview` dùng dịch vụ của Zepp để tạo mã QR. Chỉ chạy khi đồng ý gửi bản thử cho Zepp.
4. Trong Zepp, vào **Hồ sơ → Cài đặt → Giới thiệu** và chạm biểu tượng Zepp **7 lần** đến khi có thông báo. Mở **Chế độ nhà phát triển → Scan** trên thiết bị đã ghép đôi, quét mã QR hiển thị trong terminal và xác nhận cài. Xem [chế độ nhà phát triển](https://docs.zepp.com/docs/guides/tools/zepp-app/) và [Zeus CLI](https://docs.zepp.com/docs/guides/tools/cli/).
5. Mở WristBridge trên đồng hồ. Nếu thấy yêu cầu dán mã tuyến, tiếp tục bên dưới. Đồng hồ dùng GPS riêng khi ứng dụng đang mở.

### Chuyển tuyến và mức thu phóng

Để lưu mức xem trên điện thoại, vào **Bản đồ → Đồng hồ → Đổi** và chọn đúng mẫu. Chạm [Thu phóng mặc định](../docs/dan-duong.md#thu-phóng-mặc-định), chọn mức rồi bấm **Lưu mặc định**. Mỗi lần sao chép tuyến sau đó, Android dùng mức đã lưu cho mẫu này. Khi chỉ đổi mức, vẫn cần gửi lại mã nếu muốn áp dụng cho tuyến đang có trong Zepp.

1. Tạo tuyến trong WristBridge 1.1.5 trên Android. Vào **Bản đồ → Đồng hồ**. Chọn **Sao chép WB4 và mở Zepp**. Ở mức tự động 1×, nút hiển thị **Sao chép WB3 và mở Zepp**. Nếu đồng hồ dùng ZAB trước 1.1.5, chọn mã WB3 để giữ thu phóng tự động.
2. Trong Zepp, mở cài đặt ứng dụng WristBridge của đồng hồ. Dán mã vào **Mã tuyến WB4, WB3, WB2 hoặc WB1**. Trong **Nền bản đồ**, chọn **Đường phố sáng**, **Đường phố tối** hoặc **Vệ tinh EOX**. Mặc định **Chỉ tuyến** để tắt tải ảnh. Nền trên Zepp được chọn riêng với điện thoại.
3. Để thử khi đứng yên, bật thêm **Mô phỏng**. Mở lại WristBridge trên đồng hồ trong lúc Zepp kết nối. Dòng **MÔ PHỎNG** cho biết ứng dụng đang chạy theo tuyến mẫu đã dán, không đọc GPS.
4. Trước khi đi thật, tắt **Mô phỏng**, đóng rồi mở lại ứng dụng đồng hồ. Cấp quyền GPS và ra nơi thoáng. Xác nhận không còn dòng mô phỏng. Nền vệ tinh xuất hiện khi có vị trí trên tuyến và ảnh đã truyền xong.
5. Bản đồ tự phóng gần khi sắp rẽ hoặc vào cua. Chạm bản đồ hoặc thanh trên để hiện nút **+ / −**. Chạm hệ số để trở về tự động cho chuyến này. Khi mở lại ứng dụng, đồng hồ đọc lại mức trong mã đã dán. Chạm thanh trên khi đang chỉnh để đổi giữa hướng đi và Bắc. Chọn **Chỉ đường** để đóng. Chỉ dẫn mới cũng đóng bảng zoom.

Khi theo tuyến, mũi tên trắng ghim giữa mặt đồng hồ và hướng lên. Ảnh và đường xanh cùng xoay bên dưới. Mũi tên vàng báo lần rẽ tới. Trong chế độ xem Bắc, mũi tên trắng chỉ hướng đi so với Bắc. Khi lệch tuyến quá 50 m, đồng hồ hiện toàn tuyến để bạn tìm đường trở lại. Số lớn là khoảng cách đến chỗ rẽ. Mũi tên nhỏ cạnh chữ “rồi” báo lần rẽ sau đó nếu cách nhau tối đa 400 m. Khi chưa xác định hướng, đồng hồ dùng chấm tròn. Tốc độ và thời gian còn lại là ước tính. Khi mất GPS hoặc cách tuyến hơn 50 m, ứng dụng hiển thị toàn tuyến theo hướng Bắc.

### Nếu chỉ thấy nét tuyến

- Kiểm tra đang mở **WristBridge 1.1.5** trên đồng hồ. Nhập GPX trong chế độ thể thao hoặc nhận thông báo sẽ dùng giao diện có sẵn của Zepp.
- Kiểm tra đã chọn một nền đường phố hoặc vệ tinh, Internet, Bluetooth và kết nối Zepp. Sau khi thay đổi cài đặt, mở lại ứng dụng trên đồng hồ. Nếu chưa bắt được GPS, dùng mô phỏng để thử riêng.
- Khi thấy **Đang tải ảnh**, chờ Zepp chuyển ảnh. Nếu tải thất bại, tuyến và chỉ dẫn vẫn hoạt động theo dữ liệu đã nhận. Bản thử gửi tối đa một ảnh mỗi lần, dùng lại ảnh khi còn phủ vùng nhìn và thử lại sau lỗi. Độ trễ tùy máy và mạng. Ảnh 240 × 240 được phóng lên mặt 454 px nên có thể mờ khi zoom gần.
- Nếu điện thoại đổi tuyến, sao chép và dán mã mới. Đồng hồ không tự nhận tuyến tính lại qua WB3 hoặc WB4.

### Dữ liệu và giới hạn

WB4 bổ sung mức thu phóng. Cả WB3 và WB4 đều chứa tọa độ, thời gian dự kiến và tối đa 112 điểm. Các chỗ rẽ, cảnh báo và tên đường được thêm trong giới hạn 2.047 byte. Tuyến dài có thể thiếu tên hoặc cảnh báo ở cuối, và vị trí có thể sai ở giao cắt. WB2 giữ các chỉ dẫn cơ bản. WB1 chỉ có hình dạng tuyến. Hãy tuân thủ biển báo thực tế.

Khi dùng nền đường phố hoặc vệ tinh, Zepp gửi vùng bản đồ quanh vị trí GPS hoặc điểm mô phỏng đến máy chủ EOX qua HTTPS. Không cần khóa Google. Giữ Zepp chạy và có mạng để nhận ảnh mới. Chọn **Chỉ tuyến** nếu không muốn chia sẻ vùng vị trí. Ứng dụng dọn ảnh tạm khi thay ảnh và khi thoát bình thường. Nếu bị đóng đột ngột, ứng dụng thử dọn tệp còn lại vào lần mở sau. Mã tuyến trong Zepp được giữ đến khi chọn **Xóa tuyến**. Thao tác này cũng tắt tải ảnh và mô phỏng. Xóa khay nhớ tạm Android riêng nếu cần.

Ảnh [EOxCloudless](https://cloudless.eox.at/) by EOX IT Services GmbH (Contains modified Copernicus Sentinel data 2025) · [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/) · © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Nền EOX trong bản thử dành cho sử dụng phi thương mại.
