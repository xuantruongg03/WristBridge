# Tài liệu lưu trữ · Hành trình trên WristBridge 0.10.0

> Phiên bản hiện tại đã gỡ giao diện ghi hành trình GPS trên điện thoại từ 0.19. Các bước bên dưới chỉ áp dụng cho bản cũ. Xem [cách dùng Ghi GPS trên S5](tien-ich.md#ghi-gps-trên-s5-và-dữ-liệu-cũ) hoặc [hướng dẫn chỉ đường hiện tại](dan-duong.md).

Lịch sử tách riêng hai nguồn **GPS đồng hồ** và **GPS điện thoại**. Không trộn vị trí điện thoại ở nhà với hành trình của đồng hồ. Mặc định tắt ghi và chỉ có dữ liệu sau khi người dùng chủ động bắt đầu.

## Ghi từ S5 khi đi riêng

1. Cài WristKit 0.10.0 cùng chữ ký APK. Vào **GPS → Bắt đầu ghi → Xác nhận** trên S5, cấp quyền nếu được hỏi. Chờ ngoài trời đến khi có điểm và sai số. Thử tắt Bluetooth điện thoại, tắt màn hình S5 vài phút, đi bộ rồi kiểm tra số điểm. Nếu firmware không hỗ trợ hoặc không cung cấp vị trí, S5 không tự tạo dữ liệu.
2. WristKit yêu cầu định vị ở cấp ứng dụng, lưu khi nhận được mẫu cách nhau ít nhất 30 giây với sai số tối đa 50 m. Không đọc lịch sử GPS đã qua. Ghi GPS tốn pin, firmware có thể dừng xử lý nền. Khi kết thúc, bấm **Dừng ghi**. Trước đồng bộ, tọa độ nằm trong tệp riêng của WristKit trên S5, chưa mã hóa ở cấp ứng dụng. Tối đa 300 tệp gồm tối đa 12 điểm mỗi tệp. Không gỡ WristKit nếu còn dữ liệu cần đồng bộ.
3. Ngắt kết nối trực tiếp ở WristBridge và kết nối lại Mi Fitness. Mở **Hành trình → GPS đồng hồ → Đồng bộ từ đồng hồ → Tìm đồng hồ qua XMS**. Chọn S5 và cấp quyền quản lý thiết bị. Trên S5 chọn **GPS → XMS → Xác nhận**. Nếu XMS mất kết nối, thử lại. Điện thoại chỉ xác nhận sau khi lưu thành công và S5 chỉ xóa lô đã xác nhận. Android từ chối cả lô nếu cùng thời điểm nhưng khác dữ liệu.
4. Xem ngày tương ứng ở **GPS đồng hồ**. Nút ghim lấy vị trí điện thoại tức thời, không thêm điểm vào lịch sử. Nút **Việt Nam** về bản đồ tổng quan, **Toàn tuyến** đưa hành trình vào khung nhìn.

## Bản đồ và GPS điện thoại

Tổng quan ngoại tuyến dùng [Natural Earth 1:50m](https://www.naturalearthdata.com/downloads/50m-cultural-vectors/50m-admin-0-countries-2/) đã giản lược, có nhãn quần đảo Hoàng Sa và Trường Sa. Các chấm đánh dấu vị trí một số đảo, không thể hiện ranh giới biển hoặc danh mục đầy đủ mọi thực thể. Khi phóng to, Android dùng nền đường phố và lớp nhãn đảo.

1. Mở **Hành trình**. Khi chưa có dữ liệu, bản đồ mở ở Việt Nam. Chạm ghim xanh để xem vị trí một lần, cấp vị trí chính xác khi dùng ứng dụng. Lần định vị này không thêm điểm vào lịch sử. Nếu mất tín hiệu, thử ở ngoài trời.
2. Để ghi liên tục, bấm **Bắt đầu ghi → Cho phép và ghi** khi đang mở ứng dụng. Bật GPS, vị trí chính xác và thông báo. Bạn có thể chuyển tab, tắt màn hình hoặc vuốt ứng dụng khỏi đa nhiệm. Thông báo có nút **Dừng ghi** và mở lại bản đồ. Ghi liên tục tốn pin. Android và trình quản lý pin của hãng có thể ngắt dịch vụ. Buộc dừng, khởi động lại điện thoại hoặc tắt GPS có thể kết thúc phiên. Kiểm tra thông báo và thời điểm đo gần nhất khi dùng lâu.
3. Kéo bản đồ, chụm hai ngón hoặc dùng nút thu phóng. Chạm mũi tên góc trái để mở rộng. **Toàn tuyến** đưa các đoạn trong ngày vào khung nhìn. Chấm xanh dương là vị trí mới đo, đường xanh lục là hành trình ước tính. Chọn điểm dừng được đánh số trên bản đồ hoặc trong danh sách để xem giờ đến, giờ rời đi và thời lượng ước tính.
4. Dùng hai mũi tên bên cạnh ngày hoặc bấm vào ngày để mở lịch. **Về hôm nay** đưa bạn trở lại ngày hiện tại. Thống kê tính trong từng ngày theo múi giờ hiện tại của điện thoại. Đoạn qua nửa đêm được chia giữa hai ngày.
5. Muốn xóa, dừng ghi nếu đang xem ngày hiện tại, bấm biểu tượng thùng rác ở hàng **Điểm dừng** và xác nhận. Thao tác này xóa toàn bộ các lần đo của nguồn và ngày đã chọn. Lịch sử được giữ cho đến khi xóa. Tránh xóa dữ liệu ứng dụng vì sẽ mất cả khóa kết nối S5.

## Dữ liệu và quyền riêng tư

- Android dùng dịch vụ tiền cảnh loại location với yêu cầu GPS khoảng 30 giây/lần. Chỉ khởi động từ thao tác của bạn. Không yêu cầu quyền vị trí mọi lúc, không tự bật khi khởi động điện thoại. Chạy độc lập với dịch vụ XMS và phiên cài RPK.
- Vị trí, nguồn, mã phiên và độ chính xác được mã hóa AES-GCM trong SQLite riêng ở thư mục không sao lưu. Android Keystore bảo vệ khóa dữ liệu riêng. Mốc thời gian dùng để truy vấn theo ngày được lưu dưới dạng số và được xác thực cùng tọa độ. Không đưa tọa độ vào nhật ký Bluetooth, thông báo hay bản sao lưu.
- Có thể ghi khi ngoại tuyến nếu GPS bắt được tín hiệu. Khi xem chi tiết, ứng dụng tải các ô bản đồ trong khung hình từ [OpenStreetMap](https://www.openstreetmap.org/copyright) qua HTTPS. Máy chủ có thể suy ra khu vực từ các ô yêu cầu và thấy IP. Ứng dụng không tải tệp hành trình lên máy chủ và không gửi tọa độ để tìm tên địa chỉ. Hình nền bản đồ có bộ nhớ đệm riêng trong cache ứng dụng, khoảng 32 MB. Khi xóa ngày, các ô bản đồ có thể vẫn còn trong cache. Nếu thiếu mạng, có thể xem đường đi trên nền trống và tải lại khi có mạng.
- Chỉ nhận điểm hợp lệ có sai số ước lượng tối đa 50 m. Mỗi cụm nằm trong 60 m từ điểm đầu tiên trong ít nhất 5 phút được tính là một lần dừng. Các điểm trong lần dừng được thay bằng tâm cụm khi tính quãng đường. Tổng thời gian ghi là tổng khoảng thời gian quan sát được, gồm cả thời gian dừng. Các đoạn tách nhau nếu đổi phiên, đổi nguồn, tốc độ nhảy bất thường hoặc mất tín hiệu quá 5 phút. Không nội suy qua khoảng trống. Sai số GPS trong nhà, tốc độ di chuyển và tần suất đo có thể ảnh hưởng đến kết quả.
- Bản đồ dùng phép chiếu Web Mercator và dữ liệu đường phố [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Bản này xem lại đường đã đi, chưa có dẫn đường từng chặng.

## Kiểm tra trên máy thật

Ghi ngoài trời khoảng 15 phút, đứng yên ít nhất 6 phút rồi đi tiếp. Thử tắt màn hình, vuốt khỏi đa nhiệm, mở lại từ thông báo và dừng ghi. Kiểm tra điểm dừng, giờ ghi và mức giảm pin trước khi dùng cả ngày. Dùng hai phiên riêng để kiểm tra khoảng trống giữa hai lần ghi. Không cần gửi tọa độ hay ảnh bản đồ cá nhân để báo lỗi.

## Đã xác minh

| Câu hỏi | Tài liệu và giới hạn |
| --- | --- |
| Có GPS độc lập? | [Thông số Xiaomi](https://www.mi.com/global/product/xiaomi-watch-s5-46mm/specs/) xác nhận GNSS tích hợp. [Xiaomi Việt Nam](https://www.mi.com/vn/product/xiaomi-watch-s5-46mm/) nêu GNSS băng tần kép, 5 hệ thống. Kịch bản pin thông thường chỉ dùng GNSS cho 180 phút tập mỗi tuần. Không thể suy ra thời lượng ghi cả ngày từ con số pin quảng cáo. |
| RPK đọc được gì? | [Vela Geolocation](https://iot.mi.com/vela/quickapp/en/features/system/geolocation.html) liệt kê Xiaomi Watch S5 là thiết bị hỗ trợ. Dùng `getLocation` để kiểm tra, `subscribe` nhận các thay đổi và `unsubscribe` để dừng. Có tọa độ, độ chính xác, tốc độ và độ cao. API không xác nhận nguồn vệ tinh của từng điểm hoặc trả về lịch sử trước khi bật. |
| Tắt màn hình có tiếp tục không? | Theo [chạy nền](https://iot.mi.com/vela/quickapp/en/guide/framework/other/background-running.html) và [manifest](https://iot.mi.com/vela/quickapp/en/guide/framework/manifest.html), khai báo `system.geolocation` ở cả `features` và `config.background.features`, thêm `hapjs.permission.LOCATION` trong `permissions` và giữ đăng ký hoạt động ở `app.ux`. Khả năng chạy nền còn chịu quản lý tài nguyên và xét duyệt của nền tảng. |
| Điện thoại lấy dữ liệu bằng gì? | [XMS và interconnect](https://iot.mi.com/vela/quickapp/en/features/network/interconnect.html) chuyển thông điệp do hai ứng dụng trao đổi. SDK đang dùng không cung cấp sẵn lịch sử vị trí cả ngày qua NodeApi. Không cần đọc dữ liệu riêng của Mi Fitness. |
| Khi S5 bị giới hạn? | Dùng [dịch vụ vị trí Android](https://developer.android.com/develop/background-work/services/fgs/service-types#location) do người dùng khởi động khi ứng dụng đang mở. Hiển thị thông báo liên tục có nút dừng. Nếu định khởi động lại từ nền phải xem xét [các hạn chế riêng](https://developer.android.com/develop/sensors-and-location/location/permissions/background). |

## Thứ tự thử khi có bản ghi trên S5

- Đi bộ ngoài trời 15 phút, xem độ chính xác và số điểm. Thử lại khi ngắt kết nối điện thoại để kiểm tra tính độc lập của S5.
- Tắt màn hình, về mặt đồng hồ, di chuyển rồi dừng 10 phút, tiếp tục đi. Đo trong 30–60 phút, ghi phần trăm pin đầu và cuối, khoảng trống dài nhất và số điểm khi đứng yên.
- Mở lại Mi Fitness và WristBridge. Kiểm tra đồng bộ mất kết nối, lặp lô và xóa lịch sử. So giờ dừng trên bản đồ với giờ tự ghi.
- Thử 8 giờ rồi cả ngày với chế độ tiết kiệm pin bật và tắt. Nếu firmware dừng RPK hoặc pin không đủ, đề xuất chế độ điện thoại có thông báo rõ ràng và dùng dữ liệu đồng hồ khi có. Chỉ cam kết thời lượng sau khi đo.
