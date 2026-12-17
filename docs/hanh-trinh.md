# Hành trình trên WristBridge 0.6.0

**Nguồn hiện tại là GPS của điện thoại.** Đường đi thể hiện vị trí điện thoại, kể cả khi bạn để điện thoại ở nhà và mang đồng hồ ra ngoài. Chức năng này chạy độc lập với Bluetooth, Mi Fitness, WristKit và AuthKey. Ghi mặc định tắt. Lịch sử bắt đầu từ lúc bạn chủ động bật.

## Cách dùng

1. Mở **Hành trình**. Khi chưa có dữ liệu, bản đồ mở ở Việt Nam. Chạm ghim xanh để xem vị trí một lần, cấp vị trí chính xác khi dùng ứng dụng. Lần định vị này không thêm điểm vào lịch sử. Nếu mất tín hiệu, thử ở ngoài trời.
2. Để ghi liên tục, bấm **Bắt đầu ghi → Cho phép và ghi** khi đang mở ứng dụng. Bật GPS, vị trí chính xác và thông báo. Bạn có thể chuyển tab, tắt màn hình hoặc vuốt ứng dụng khỏi đa nhiệm. Thông báo có nút **Dừng ghi** và mở lại bản đồ. Ghi liên tục tốn pin. Android và trình quản lý pin của hãng có thể ngắt dịch vụ. Buộc dừng, khởi động lại điện thoại hoặc tắt GPS có thể kết thúc phiên. Kiểm tra thông báo và thời điểm đo gần nhất khi dùng lâu.
3. Kéo bản đồ, chụm hai ngón hoặc dùng nút thu phóng. Chạm mũi tên góc trái để mở rộng. **Toàn tuyến** đưa các đoạn trong ngày vào khung nhìn. Chấm xanh dương là vị trí mới đo, đường xanh lục là hành trình ước tính. Chọn điểm dừng được đánh số trên bản đồ hoặc trong danh sách để xem giờ đến, giờ rời đi và thời lượng ước tính.
4. Dùng hai mũi tên bên cạnh ngày hoặc bấm vào ngày để mở lịch. **Về hôm nay** đưa bạn trở lại ngày hiện tại. Thống kê tính trong từng ngày theo múi giờ hiện tại của điện thoại. Đoạn qua nửa đêm được chia giữa hai ngày.
5. Muốn xóa, dừng ghi nếu đang xem ngày hiện tại, bấm biểu tượng thùng rác ở hàng **Điểm dừng** và xác nhận. Thao tác này xóa toàn bộ các lần đo của ngày đã chọn. Lịch sử được giữ cho đến khi xóa. Tránh xóa dữ liệu ứng dụng vì sẽ mất cả khóa kết nối S5.

## Dữ liệu và quyền riêng tư

- Android dùng dịch vụ tiền cảnh loại location với yêu cầu GPS khoảng 30 giây/lần. Chỉ khởi động từ thao tác của bạn. Không yêu cầu quyền vị trí mọi lúc, không tự bật khi khởi động điện thoại. Chạy độc lập với dịch vụ XMS và phiên cài RPK.
- Vị trí, nguồn, mã phiên và độ chính xác được mã hóa AES-GCM trong SQLite riêng ở thư mục không sao lưu. Android Keystore bảo vệ khóa dữ liệu riêng. Mốc thời gian dùng để truy vấn theo ngày được lưu dưới dạng số và được xác thực cùng tọa độ. Không đưa tọa độ vào nhật ký Bluetooth, thông báo hay bản sao lưu.
- Có thể ghi khi ngoại tuyến nếu GPS bắt được tín hiệu. Khi xem, ứng dụng tải các ô bản đồ trong khung hình từ [OpenStreetMap](https://www.openstreetmap.org/copyright) qua HTTPS. Máy chủ có thể suy ra khu vực từ các ô yêu cầu và thấy IP. Ứng dụng không tải tệp hành trình lên máy chủ và không gửi tọa độ để tìm tên địa chỉ. Hình nền bản đồ có bộ nhớ đệm riêng trong cache ứng dụng, khoảng 32 MB. Khi xóa ngày, các ô bản đồ có thể vẫn còn trong cache. Nếu thiếu mạng, có thể xem đường đi trên nền trống và tải lại khi có mạng.
- Chỉ nhận điểm hợp lệ có sai số ước lượng tối đa 50 m. Mỗi cụm nằm trong 60 m từ điểm đầu tiên trong ít nhất 5 phút được tính là một lần dừng. Các điểm trong lần dừng được thay bằng tâm cụm khi tính quãng đường. Tổng thời gian ghi là tổng khoảng thời gian quan sát được, gồm cả thời gian dừng. Các đoạn tách nhau nếu đổi phiên, đổi nguồn, tốc độ nhảy bất thường hoặc mất tín hiệu quá 5 phút. Không nội suy qua khoảng trống. Sai số GPS trong nhà, tốc độ di chuyển và tần suất đo có thể ảnh hưởng đến kết quả.
- Bản đồ dùng phép chiếu Web Mercator và dữ liệu đường phố [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Bản này xem lại đường đã đi, chưa có dẫn đường từng chặng.

## Kiểm tra trên máy thật

Ghi ngoài trời khoảng 15 phút, đứng yên ít nhất 6 phút rồi đi tiếp. Thử tắt màn hình, vuốt khỏi đa nhiệm, mở lại từ thông báo và dừng ghi. Kiểm tra điểm dừng, giờ ghi và mức giảm pin trước khi dùng cả ngày. Dùng hai phiên riêng để kiểm tra khoảng trống giữa hai lần ghi. Không cần gửi tọa độ hay ảnh bản đồ cá nhân để báo lỗi.

## Khả năng mở rộng sang Watch S5

**Kết luận cho S5 46 mm Bluetooth Global, p62g, firmware 3.222.007**

Đồng hồ có bộ thu GNSS. Chưa có cơ sở để coi GPS đang ghi suốt ngày hay có sẵn lịch sử mọi nơi đã đến. Xiaomi có API cho ứng dụng đồng hồ đăng ký nhận vị trí. Cần đo khả năng giữ phiên khi màn hình tắt và mức hao pin trên đúng máy. WristBridge 0.6.0 chưa lấy vị trí trực tiếp từ WristKit.

[**Mở tệp mô phỏng bản đồ**](hanh-trinh.html) bằng cách tải tệp HTML rồi mở trong trình duyệt có mạng. Bản đồ dùng nền OpenStreetMap và một lịch trình giả lập quanh Hồ Hoàn Kiếm. Chọn điểm dừng để phóng đến vị trí, thử lọc phần do đồng hồ và điện thoại ghi. Trang chỉ có tọa độ mẫu, không xin vị trí trình duyệt. Trình duyệt tải Leaflet từ unpkg và bản đồ từ OpenStreetMap, nên các máy chủ này thấy IP và khu vực bản đồ được xem.
![Bản đồ hành trình mẫu với ba điểm dừng quanh Hồ Hoàn Kiếm. Nền bản đồ © OpenStreetMap](hanh-trinh.jpg)


## Đã xác minh

| Câu hỏi | Tài liệu và giới hạn |
| --- | --- |
| Có GPS độc lập? | [Thông số Xiaomi](https://www.mi.com/global/product/xiaomi-watch-s5-46mm/specs/) xác nhận GNSS tích hợp. [Xiaomi Việt Nam](https://www.mi.com/vn/product/xiaomi-watch-s5-46mm/) nêu GNSS băng tần kép, 5 hệ thống. Kịch bản pin thông thường chỉ dùng GNSS cho 180 phút tập mỗi tuần. Không thể suy ra thời lượng ghi cả ngày từ con số pin quảng cáo. |
| RPK đọc được gì? | [Vela Geolocation](https://iot.mi.com/vela/quickapp/en/features/system/geolocation.html) liệt kê Xiaomi Watch S5 là thiết bị hỗ trợ. Dùng `getLocation` để kiểm tra, `subscribe` nhận các thay đổi và `unsubscribe` để dừng. Có tọa độ, độ chính xác, tốc độ và độ cao. API không xác nhận nguồn vệ tinh của từng điểm hoặc trả về lịch sử trước khi bật. |
| Tắt màn hình có tiếp tục không? | Theo [chạy nền](https://iot.mi.com/vela/quickapp/en/guide/framework/other/background-running.html) và [manifest](https://iot.mi.com/vela/quickapp/en/guide/framework/manifest.html), khai báo `system.geolocation` ở cả `features` và `config.background.features`, thêm `hapjs.permission.LOCATION` trong `permissions` và giữ đăng ký hoạt động ở `app.ux`. Khả năng chạy nền còn chịu quản lý tài nguyên và xét duyệt của nền tảng. |
| Điện thoại lấy dữ liệu bằng gì? | [XMS và interconnect](https://iot.mi.com/vela/quickapp/en/features/network/interconnect.html) chuyển thông điệp do hai ứng dụng trao đổi. SDK đang dùng không cung cấp sẵn lịch sử vị trí cả ngày qua NodeApi. Không cần đọc dữ liệu riêng của Mi Fitness. |
| Khi S5 bị giới hạn? | Dùng [dịch vụ vị trí Android](https://developer.android.com/develop/background-work/services/fgs/service-types#location) do người dùng khởi động khi ứng dụng đang mở. Hiển thị thông báo liên tục có nút dừng. Nếu định khởi động lại từ nền phải xem xét [các hạn chế riêng](https://developer.android.com/develop/sensors-and-location/location/permissions/background). |

## Đề xuất đồng bộ S5 trong tương lai

1. **Bắt đầu, tạm dừng, kết thúc** ở WristKit. Mặc định tắt. Hiện thời gian theo dõi, lần lấy vị trí gần nhất, độ chính xác, tình trạng lưu và pin. Quyền bị từ chối, thiết bị không hỗ trợ (203) và hết giờ chờ (204) phải có trạng thái riêng. Dừng là hủy đăng ký ngay.
2. **Lưu ngoại tuyến trên S5.** Gắn mã phiên, số thứ tự, thời gian UTC, độ lệch múi giờ, tọa độ, độ chính xác và nguồn thiết bị cho từng mẫu. Thử giữ một điểm mỗi 10–30 giây khi đang di chuyển nếu API có phát mẫu. Khi đứng yên, thử yêu cầu một điểm mới mỗi 2–3 phút nếu hệ thống cho phép. Thời gian ghi là lúc nhận điểm. Không tạo tọa độ mới từ điểm cũ. Chia tệp nhỏ trong vùng riêng, giới hạn dung lượng và cảnh báo trước khi đầy.
3. **Đồng bộ theo lô** khi Mi Fitness kết nối lại và cầu nối XMS hoạt động. Giữ mỗi thông điệp trong giới hạn 1.024 byte hiện tại của WristBridge. Kiểm tra thiết bị đã chọn, phiên, thứ tự và giới hạn tọa độ. Chỉ xác nhận sau khi lưu thành công trên Android. Khóa duy nhất theo nguồn, phiên và số thứ tự giúp nhận lại mà không trùng. S5 chỉ dọn phần đã xác nhận. Thử mất Bluetooth giữa lô và mở lại ứng dụng.
4. **Dự phòng bằng điện thoại** là tùy chọn riêng, bật từ đầu ngày nếu cần lấp khoảng trống lúc đồng hồ ngoại tuyến. Android cần quyền vị trí phù hợp và dịch vụ tiền cảnh loại `location`. Ưu tiên mẫu S5 đạt chất lượng, sau đồng bộ mới dùng điểm điện thoại cho khoảng thiếu. Giữ rõ nguồn từng đoạn. Điện thoại để ở nhà không chứng minh người đeo đang ở nhà. Cho phép ẩn toàn bộ nguồn điện thoại.
5. **Ước lượng dừng chân.** Thử lọc điểm sai số trên 50 m. Gom điểm trong bán kính khoảng 60 m quanh tâm cụm trong ít nhất 5 phút. Hiển thị giờ đầu và cuối quan sát được cùng thời lượng ước tính. Nếu mất mẫu quá 5 phút, tách đoạn và để trống. Không cộng khoảng mất GPS vào thời gian đứng yên hay nối thẳng qua vùng mất dữ liệu. Hiệu chỉnh các ngưỡng khi có dữ liệu thử thật trong nhà và ngoài trời.
6. **Bản đồ Android** dùng [MapLibre Native](https://maplibre.org/maplibre-native/android/examples/) và nguồn bản đồ có giấy phép phù hợp, có ghi công. Chọn ngày, lọc nguồn, chạm điểm dừng để xem giờ đến, đi, thời lượng và độ tin cậy. Đường liền cho S5, nét đứt cho điện thoại. Không tự gửi điểm cá nhân tới dịch vụ tra tên địa chỉ. Cho phép đặt tên địa điểm ngay trên máy.
7. **Riêng tư.** Lưu trong vùng riêng của ứng dụng, mã hóa lịch sử Android với khóa bảo vệ bằng Keystore. Không đưa tọa độ vào nhật ký, thông báo hoặc bản sao lưu. Cho phép chọn thời hạn lưu và xóa theo ngày trên cả hai thiết bị, đồng bộ cả yêu cầu xóa để dữ liệu cũ không xuất hiện lại.

## Thứ tự thử khi có bản ghi trên S5

- Đi bộ ngoài trời 15 phút, xem độ chính xác và số điểm. Thử lại khi ngắt kết nối điện thoại để kiểm tra tính độc lập của S5.
- Tắt màn hình, về mặt đồng hồ, di chuyển rồi dừng 10 phút, tiếp tục đi. Đo trong 30–60 phút, ghi phần trăm pin đầu và cuối, khoảng trống dài nhất và số điểm khi đứng yên.
- Mở lại Mi Fitness và WristBridge. Kiểm tra đồng bộ mất kết nối, lặp lô và xóa lịch sử. So giờ dừng trên bản đồ với giờ tự ghi.
- Thử 8 giờ rồi cả ngày với chế độ tiết kiệm pin bật và tắt. Nếu firmware dừng RPK hoặc pin không đủ, đề xuất chế độ điện thoại có thông báo rõ ràng và dùng dữ liệu đồng hồ khi có. Chỉ cam kết thời lượng sau khi đo.
