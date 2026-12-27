<img src="docs/wristbridge.svg" width="96" height="96" alt="Biểu tượng WristBridge" />

# WristBridge 0.21.0

WristBridge kết nối với Xiaomi Watch S5 46 mm Bluetooth Global để xem ứng dụng và cài RPK từ Android. Xác nhận tệp **trước khi kết nối** một lần. Nếu đường truyền bị ngắt sớm, WristBridge có thể tự mở lại kênh và tiếp tục cùng tệp trên cùng đồng hồ.

## Tìm đường

Chạm **Bản đồ** ở giữa thanh điều hướng để mở màn hình riêng. Nhập tên hoặc dán tọa độ, chọn kết quả để tự lấy vị trí và tính tuyến. Chạm **Bắt đầu** sau khi xem quãng đường, thời gian và giờ đến. Lần đầu mặc định là xe máy, lần sau dùng phương tiện đã chọn gần nhất. Chạm điểm đi để dùng vị trí khác, nhấn giữ bản đồ để chọn điểm đến. Hai mũi tên đảo chiều tuyến. Mở danh sách chặng để kiểm tra từng lần rẽ.

**Ưu tiên ngắn** được chọn ban đầu. **Ưu tiên nhanh** so sánh thời gian dự kiến trước khi làm tròn số phút. Với Valhalla cho xe máy và OSRM cho các chế độ còn lại, ứng dụng yêu cầu thêm tối đa hai phương án, loại tuyến không phù hợp rồi so sánh. Có thể chuyển tiêu chí trước khi bắt đầu mà không tải lại cùng hành trình. Ứng dụng ghi nhớ lựa chọn khi tính lại tuyến. Nếu máy chủ từ chối yêu cầu nhiều phương án, ứng dụng thử lại với một tuyến. VIETMAP vẫn dùng kết quả mặc định. Dữ liệu đường, hạn chế xe và thời gian ước tính có thể khác Google Maps.

Trên đồng hồ tròn Amazfit, dùng **Đồng hồ → Amazfit Cheetah Round** trong bản đồ để chia sẻ tuyến GPX hoặc thử [ứng dụng Zepp OS riêng](cheetah/README.md). Phần xem tuyến thử nghiệm hiển thị nét tuyến và GPS trên mặt 454 px, không thay đổi giao diện bản đồ do Zepp quản lý.

### Thử tuyến không cần GPS

1. Chạm **Thử tuyến TP.HCM · Không cần GPS** để lấy tuyến Chợ Bến Thành → Thảo Cầm Viên theo phương tiện đã chọn. Để thử nơi khác, chọn điểm đi thủ công trước rồi chọn đích và chạm **Mô phỏng**. Cần Internet để tính tuyến và lấy nền.
2. Muốn xem trên S5, trước tiên mở WristKit → Bản đồ, kết nối qua Mi Fitness trong **Đồng hồ** trên màn hình bản đồ và bật gửi ảnh 3, 5 hoặc 10 giây. Tốc độ phát nhanh có thể khiến ảnh nền theo sau mũi tên.
3. Dùng thanh tua, **Tạm dừng**, **Tới chỗ rẽ** hoặc chọn 1×, 2×, 5×, 10×. Hệ số chỉ thay đổi tốc độ phát. Vận tốc hiển thị được ước tính theo độ dài và thời lượng tuyến. Bản thử không rung, không ghi vị trí, không chạy dẫn đường nền và không tự tính lại tuyến. Khi tới đích có thể **Phát lại**.
4. Chạm **Thoát** hoặc rời màn hình để dừng mô phỏng. Muốn đi thực tế, kiểm tra điểm đi và bấm **Bắt đầu** để dùng GPS. Phiên GPS và phiên chuyển thông báo Google Maps không phát mô phỏng đồng thời.

## Vệ tinh Google Maps cho điện thoại và Xiaomi Watch S5

Mặc định vẫn dùng EOX. Tùy chọn Google Maps dùng [Map Tiles API](https://developers.google.com/maps/documentation/tile/satellite) trực tuyến, có thể phát sinh phí. Độ nét phụ thuộc vùng phủ ảnh của Google, mức zoom, kích thước mặt đồng hồ và thời gian truyền. Nền vệ tinh này độc lập với việc chuyển thông báo chỉ đường Google Maps. Tuyến do WristBridge tính bằng nguồn định tuyến bạn chọn.

1. Cài APK và cập nhật **WristKit 0.21.0** trong tab Đồng hồ. Mở **Bản đồ** trên S5 rồi kết nối qua Mi Fitness. Chọn chu kỳ ảnh 3, 5 hoặc 10 giây để nhận bản đồ trực tiếp.
2. Trên [Google Cloud Console](https://console.cloud.google.com/), dùng dự án của bạn đã bật tài khoản thanh toán và Map Tiles API. Đọc [giá và hạn mức](https://developers.google.com/maps/documentation/tile/usage-and-billing). Đặt hạn mức trước khi bật, đặc biệt khi di chuyển liên tục hoặc phát thử nhanh. Giới hạn khóa cho Map Tiles API. Ứng dụng gửi tên gói `io.github.xuantruongg03.wristbridge` và SHA-1 chứng thư đang ký theo các yêu cầu tới Google. Không gửi khóa cho người khác hoặc đưa khóa vào mã nguồn.
3. Trong **Bản đồ → ⋮ → Nền vệ tinh → Google Maps · Dùng khóa riêng**, nhập khóa và chọn **Bật Google Maps cho phiên này**. Cả hai màn hình cần mạng từ điện thoại. Google nhận vùng bản đồ, có thể gồm vị trí của bạn ngay cả khi màn hình điện thoại khóa trong lúc chỉ đường. Chỉ giữ khóa trong bộ nhớ dịch vụ. Chạm **Tắt Google** để trở về nền trước và kết thúc phiên.
4. **Google Maps · Nguồn ảnh** hiển thị bản quyền theo vùng ảnh. Chạm bản đồ S5 rồi chọn **Xem nguồn ảnh**. Quyền sử dụng và lưu ảnh theo [chính sách của Google](https://developers.google.com/maps/documentation/tile/policies). Không hỗ trợ tải trước, lưu ảnh thủ công hoặc bản đồ ngoại tuyến cho nền này. Ảnh S5 chỉ được gửi khi đã nhận xác nhận phiên bản, nguồn và thời hạn lưu tạm hợp lệ. Khi thiếu dữ liệu, S5 có thể chỉ hiển thị nét tuyến. Kiểm tra khóa, hạn mức, mạng và phiên bản nếu không thấy ảnh.

## Hướng bản đồ và thu phóng trên S5

- Mặc định **Theo hướng đi**. Khi có hướng GPS, mũi tên trắng hướng lên. Ảnh, vị trí và cảnh báo cùng xoay ngay cả giữa hai lần nhận ảnh. Dừng đèn đỏ giữ hướng gần nhất khi GPS còn hợp lệ. Mũi tên vàng ở dải dưới chỉ thao tác sắp tới.
- Chạm vùng bản đồ rồi chạm **Theo hướng đi** để chuyển sang **Cố định Bắc** hoặc chạm lại để đổi về. Điện thoại ghi nhớ chế độ này. Khi cố định Bắc, mũi tên trắng xoay theo hướng đi.
- Chạm **+** hoặc **−** trên S5 để đổi tỉ lệ so với mức tự động. Chạm hệ số giữa hai nút để trở lại **Tự động**. Chạm vùng trống để đóng. Thay đổi này chỉ áp dụng cho ảnh S5 trong phiên hiện tại. Đợi điện thoại gửi ảnh mới qua Mi Fitness. Đổi mức khi đang dùng ảnh tải trước sẽ chuyển sang truyền trực tiếp.
- Cần cập nhật cả APK và RPK 0.21.0 rồi chạy dẫn đường hoặc mô phỏng. Chế độ chỉ nhận thông báo Google Maps và ảnh tĩnh không có các nút này.

## Chỉ dẫn và rung trên S5

Mở **Bản đồ → Đồng hồ → Xiaomi Watch S5 → Rung theo hướng rẽ**. Tùy chọn được lưu trên điện thoại, mặc định bật. Dùng **Thử từng kiểu rung trên S5** khi đã kết nối và chưa bắt đầu dẫn đường.

| Số nhịp | Hướng |
| --- | --- |
| 1 | Rẽ trái hoặc chếch trái |
| 2 | Rẽ phải hoặc chếch phải |
| 3 | Vào vòng xuyến |
| 4 | Quay đầu |

Nhịp báo sớm và nhịp nhắc gần có cùng ý nghĩa. Cảnh báo đường rung dài riêng. Công tắc chỉ điều khiển rung rẽ từ WristKit qua XMS, kể cả khi chuyển chỉ dẫn Google Maps. Tắt phản chiếu thông báo của WristBridge trong Mi Fitness nếu vẫn có rung do thông báo điện thoại. Mô phỏng luôn im lặng. Hãy dừng xe khi thử.

Số mét trắng trên nền đen chuyển vàng khi tới mốc gần. Mỗi ảnh trực tiếp có tên tệp riêng. S5 chờ điện thoại gửi vị trí khớp mã ảnh trước khi đổi nền, bỏ qua gói trễ và dọn tệp cũ. Đường chậm có thể làm ảnh cập nhật chậm hơn chu kỳ đã chọn. Mũi tên có thể trở về gần tâm khi nền dịch chuyển theo bạn.

## Chọn cách dẫn đường

**A · Nhận điểm đến từ Google Maps.** Trong Google Maps, chọn địa điểm → Chia sẻ → WristBridge. Cũng có thể dán liên kết HTTPS vào ô tìm kiếm. WristBridge theo tối đa ba chuyển hướng qua tên miền chia sẻ Google Maps, lấy đích từ tọa độ hoặc tìm tên qua Photon. Kiểm tra đúng địa điểm trước khi chọn. Ứng dụng tính tuyến mới bằng nguồn đã chọn nên có thể khác tuyến Google, đặc biệt khi Google Maps có điểm dừng trung gian. Khi liên kết không cung cấp đích, hãy chia sẻ từng địa điểm hoặc dán tọa độ.

**B · Đi theo chỉ dẫn của Google Maps.** Mở Bản đồ trên S5, kết nối XMS và chọn **Theo chỉ dẫn Google Maps** trong mục Đồng hồ trên điện thoại. Cấp quyền đọc thông báo của Android, quay lại bật phiên và bắt đầu dẫn đường trong Google Maps. Trình chuyển chỉ dẫn chỉ nhận thông báo Google Maps đang chạy hoặc thuộc nhóm chỉ đường của hồ sơ hiện tại, bỏ thông báo bí mật và thông báo nhóm. Ứng dụng gửi chữ, khoảng cách và hướng nhận diện được bằng tiếng Việt hoặc tiếng Anh cho S5. Thẻ riêng biến mất khi thông báo bị xóa hoặc sau 30 giây không cập nhật. Không lưu lịch sử chỉ dẫn Google. Dừng bằng thông báo WristBridge hoặc bắt đầu một tuyến trong ứng dụng. Chế độ này phụ thuộc nội dung thông báo của phiên bản Google Maps trên điện thoại. Không có ảnh nền, hình học tuyến hay cảnh báo OSM trong chế độ B. Với Cheetah Round, bật thông báo Google Maps trong Zepp.

**Chọn nguồn cho phương án A hoặc tuyến tạo trong ứng dụng.** Mở **⋮ → Nguồn tuyến xe máy và ô tô**. Nguồn mặc định là Valhalla cho xe máy và OSRM cho ô tô. Tùy chọn thử nghiệm [VIETMAP Route v4](https://maps.vietmap.vn/docs/map-api/route-version/route-v4/) cần khóa cá nhân có quyền truy cập. Khóa chỉ ở bộ nhớ cho phiên bản đồ, gửi qua HTTPS đến VIETMAP cùng hai tọa độ, chế độ xe và thời điểm xuất phát cho cả lần tìm đầu và các lần tính lại. Chi phí tùy gói VIETMAP. Chuyển về Mặc định để bỏ khóa. Đi bộ và xe đạp luôn dùng OSRM. Lớp đường phố dùng OpenFreeMap. Không có dữ liệu camera thương mại kèm khóa định tuyến.

## Bản đồ và cảnh báo 0.21

- Chạm **Vệ tinh** hoặc **Đường phố** trên bản đồ để đổi nền cho điện thoại và S5. Mặc định dùng ảnh ghép Sentinel-2 năm 2025, độ phân giải khoảng 10 m, phủ thêm đường và tên phố. Phóng to không tạo thêm chi tiết. Đây là ảnh theo năm. Nếu tải chậm, có thể chuyển về đường phố.
- EOxCloudless https://cloudless.eox.at by EOX IT Services GmbH (Contains modified Copernicus Sentinel data 2025). [EOX Maps](https://maps.eox.at), ảnh có thêm lớp tuyến và đường phố, [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/), chỉ dùng phi thương mại. © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), OpenMapTiles, OpenFreeMap.
- Mặt tròn S5 có mũi tên hướng đi, hướng la bàn, khoảng cách tới lần rẽ, tên đường và thời gian còn lại ước tính. Khi có dữ liệu, đồng hồ hiển thị giới hạn tốc độ và tối đa ba điểm cảnh báo trong khung ảnh. Mất hướng đáng tin cậy thì vị trí trở về chấm tròn.

- Trong chế độ đường phố, S5 có nền sáng gọn hoặc đầy đủ, nền tối, hoặc chỉ nét tuyến. Tùy chọn tự động chuyển tối từ 18 giờ đến trước 6 giờ theo điện thoại. Gần thao tác tiếp theo, bản đồ phóng to ở 140 m và 55 m, tùy chu kỳ truyền ảnh và chất lượng kết nối.
- Trên nền EOX hoặc đường phố, chọn **Tải trước bản đồ lên S5** khi đã có tuyến. Chờ xác nhận rồi bắt đầu. Ứng dụng gửi tối đa 6 ảnh hướng Bắc, sau đó cập nhật chấm GPS và chọn ảnh theo tiến độ. Tuyến dài có ít chi tiết hơn. Nếu thiếu ảnh, mất dấu hoặc đổi tuyến, ứng dụng quay lại truyền trực tiếp. Đổi kiểu hoặc chu kỳ để hủy tải trước. Vẫn cần điện thoại, GPS và XMS, cùng mạng khi tìm lại tuyến. Thoát trang trên S5 sẽ kết thúc phiên ảnh.
- Khi dừng dẫn đường hoặc mô phỏng, điện thoại gửi lệnh dọn ảnh tạm qua XMS. WristKit cũng dọn khi ngắt kết nối hoặc đóng trang và thử lại khi mở trang. Giới hạn 14 tệp tạm cho ảnh trực tiếp và tải trước, tối đa 588 KiB JPEG. Ảnh lưu thủ công và dữ liệu cá nhân được giữ riêng.
- Tốc độ GPS hiển thị khi có số đo đủ mới và chính xác. Xe máy và ô tô được đối chiếu với tốc độ có số cụ thể theo đoạn đường, hướng và loại xe. Không suy đoán giới hạn ở nơi thiếu dữ liệu. S5 đổi màu và phát rung khi vượt mức, báo điểm gần nhất trong 250 m hoặc 400 m khi đi từ 60 km/h. Android cũng tạo thông báo để Zepp có thể chuyển tiếp. GPS, hướng camera, đường song song hoặc thay đổi biển báo đều có thể gây sai số. Luôn theo biển thực địa.
- Dữ liệu Việt Nam trong bản này gồm 449.824 đoạn đường có ít nhất một giới hạn, 67 điểm camera tốc độ, 6.278 điểm đường sắt, 767 gờ và 11 biển dừng. Không có điểm được xác định riêng là camera đèn đỏ. Dữ liệu thiếu nhiều nơi và không phải danh sách phạt nguội chính thức. Khi đang dừng xe, nhấn giữ vị trí để đặt đích rồi vào **⋮ → Ghi hoặc xóa cảnh báo tại đích**. Có thể lưu tối đa 300 điểm cá nhân trên máy, kể cả camera đèn đỏ, cho lần tính tuyến sau. Mục xóa chỉ tác động tới điểm cá nhân gần nhất trong phạm vi 30 m. Mã WB2 có thể chứa cảnh báo dọc tuyến.
- Tệp `app/src/main/assets/roads.pack` là cơ sở dữ liệu dẫn xuất © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), phân phối theo [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Dữ liệu gốc từ [Geofabrik Việt Nam](https://download.geofabrik.de/asia/vietnam.html), bản `vietnam-261226.osm.pbf`. Chạy `python -m pip install osmium==4.4.0` rồi `python tools/roads.py vietnam-261226.osm.pbf app/src/main/assets/roads.pack` để tái tạo. Đổi bản dữ liệu cần cập nhật thống kê và mẫu kiểm thử tương ứng.

## Một APK cho điện thoại và Xiaomi Watch S5

1. Cập nhật WristBridge trên điện thoại bằng APK chính đã ký. Giữ dữ liệu ứng dụng và liên kết Mi Fitness. Trong **Đồng hồ**, chọn S5 đã ghép đôi, cấp quyền Bluetooth và nhập AuthKey của chính đồng hồ nếu chưa lưu.
2. Chọn **WristKit → Cài / cập nhật → Kiểm tra và cài**. Ứng dụng kiểm tra bản ký đi kèm, kết nối trực tiếp, đọc danh sách và cài nếu thiếu hoặc cập nhật tại chỗ khi bản cũ hơn. Nếu đang có bản 0.21.0 (mã 24) hoặc mới hơn, WristBridge giữ nguyên. Nếu thông tin không rõ hoặc cài lỗi, quy trình dừng để tránh mất dữ liệu. Không tự gỡ bất kỳ ứng dụng nào. Có thể cần xác nhận hệ thống trên S5.
3. Sau khi xác nhận thành công, WristBridge đóng kết nối trực tiếp. Chờ S5 kết nối lại với Mi Fitness. Chạm **Đồng hồ → Mở bản đồ S5 qua Mi Fitness**. Lần đầu chọn thiết bị. Khi chỉ có đúng đồng hồ đã chọn trước đó, WristBridge mở thẳng bản đồ. SDK XMS hiện chỉ kiểm tra và mở ứng dụng đã cài. Cài đặt hoặc cập nhật RPK vẫn cần Bluetooth trực tiếp. Trên S5 mở WristKit và chạm **Bản đồ** cạnh **Lịch âm**, hoặc chọn **Mở bản đồ trên S5** từ menu Đồng hồ trong bản đồ điện thoại.
4. Để thử trước chuyến đi, chọn **Thử từng kiểu rung trên S5**. Chọn chu kỳ ảnh 3, 5 hoặc 10 giây. Chọn điểm đến và nhấn **Bắt đầu**. Giữ WristKit mở ở trang bản đồ, chờ chấm GPS trước khi khóa màn hình điện thoại. Chọn **Dừng** trên thông báo để kết thúc.

WristKit dùng cùng mã gói và chứng thư với WristBridge. WristNova độc lập có mã gói khác, dữ liệu và địa điểm đã lưu vẫn nằm trong ứng dụng cũ. Bản hợp nhất không gỡ hoặc tự chuyển dữ liệu của WristNova. Các chức năng cài RPK thủ công, mặt số, học N5, ví và thông báo vẫn có trong các tab cũ. Khi chuyển kênh nhận XMS giữa bản đồ và đồng bộ WristKit, kết nối đang lắng nghe sẽ nhường kênh. Hãy đồng bộ xong trước khi đổi kênh.

### Dẫn đường và quyền riêng tư

- Dịch vụ vị trí tiền cảnh yêu cầu GPS khoảng 2 giây một lần. Ảnh tự xoay theo hướng đi. Tốc độ gửi phụ thuộc GPS, mạng, Mi Fitness và S5. Khi dữ liệu cũ quá 12 giây, đồng hồ ẩn chấm hoặc chỉ dẫn tương ứng. Khi thiếu dữ liệu nền, ứng dụng có thể chỉ vẽ tuyến đường. Hãy dừng xe trước khi thao tác.
- Mũi tên và số lớn cho biết khoảng cách đến thao tác kế tiếp. Dải dưới cho biết quãng đường đến đích. Xe máy và ô tô báo trước 200 m và nhắc lại ở 50 m khi tín hiệu đủ tốt. Xe đạp dùng 100/30 m, đi bộ 50/15 m. Rung tùy cài đặt S5. Tắt phản chiếu thông báo WristBridge trong Mi Fitness nếu thấy rung trùng.
- MapLibre dùng dữ liệu theo vùng xem từ EOX cho nền vệ tinh mặc định, OpenFreeMap và OpenMapTiles, © OpenStreetMap contributors. Photon nhận từ khóa. Valhalla nhận tọa độ hai đầu cho xe máy, OSRM nhận tọa độ cho ô tô, xe đạp và đi bộ. Khi xác nhận lệch đường, ứng dụng gửi lại vị trí và điểm đến để tính lại tuyến kể cả khi khóa màn hình. Cần Internet và dữ liệu có thể thiếu biển cấm. Luôn tuân theo biển báo.
- Vào **Đồng hồ** trong bản đồ để lưu GPX hoặc chia sẻ tuyến qua Zepp nếu mẫu Amazfit hỗ trợ. Tệp GPX và mã WB1 hoặc WB2 đều có tọa độ hành trình. Chỉ chia sẻ với ứng dụng bạn tin cậy.

## Mặt đồng hồ hệ thống Mochi · bản thử S5 46 mm

Chọn Xiaomi Watch S5 46 mm Bluetooth Global đã ghép đôi ở tab **Đồng hồ**. Mở **Mặt số** để xem và cài các mặt trong APK ngay cả khi điện thoại không có Internet. Chạm ảnh hoặc tên để mở album và đọc hướng dẫn từng ảnh. Dùng **Xem AOD** để xem trước chế độ màn hình luôn bật. AOD 2.3 dùng trắng dịu cho hai kim, bốn số và 12 vạch giờ. Thứ, ngày/tháng và phần trăm pin mờ hơn kim. Màn hình khi thức giữ nguyên.

| Mặt số | Bản | Mã mặt | Tương tác |
| --- | --- | --- | --- |
| 12 con giáp | Mochi 2.3 | 562081739 | Thú đổi mỗi ngày. Chạm trán để xoa đầu. |
| Gấu trúc | Mochi 1.10 | 562081735 | Chạm má trái để vẫy tay, má phải để đuổi đom đóm. |

Bấm **Cài lên đồng hồ**, đối chiếu thiết bị và phiên bản rồi chọn **Kết nối và gửi** hoặc **Cài đặt** nếu đã kết nối. Theo dõi tiến độ ở tab **Đồng hồ**. Nếu bạn hủy trước khi gửi, tệp đã chọn ở tab đầu được giữ nguyên.

Tab **Đồng hồ → Chọn tệp** vẫn nhận tệp .rpk hoặc .face từ điện thoại. Với ZIP tải từ GitHub Actions, giải nén trước khi chọn. Xác minh SHA-256 và yêu cầu xác nhận áp dụng cho cả hai cách cài.

- [Xem đủ 12 con giáp](https://github.com/xuantruongg03/WristKit/actions/runs/50744091600/artifacts/17412349951) · [Video các chuyển động và AOD](https://github.com/xuantruongg03/WristKit/actions/runs/50744091600/artifacts/17412704826) · [Thử chạm trong trình duyệt](https://github.com/xuantruongg03/WristKit/actions/runs/50744091600/artifacts/17413284698) · [Tài liệu](https://github.com/xuantruongg03/WristKit/tree/main/watchfaces/MochiDaily).
- Nhấn giữ mặt chính, chọn Mochi 2.3 và bật AOD theo mặt chính để dùng đồng hồ kim trắng. Không cần cập nhật RPK WristKit hay bật XMS.
- Bản 2.3 có chuyển động tối đa 60 FPS khi chạm. Mặt số tự giảm nhịp khi pin yếu, ban đêm hoặc khi thú nghỉ. Tốc độ tùy firmware.
- Địa chi của ngày quyết định chân dung, đổi lúc nửa đêm. Pin nằm dưới giờ. Bên dưới lịch dương có ngày âm Việt Nam và can chi ngày. Chạm lịch để xem can chi năm âm.
- Chạm trán để xoa đầu, má trái để chào, má phải để cười và dưới cằm để nhảy. Chạm hai lần để cho ăn, ba lần để chơi bóng. Để dành thao tác vuốt cho hệ thống.
- Thú chớp mắt, ngó quanh, ngủ từ 22 giờ đến trước 6 giờ, gật gù khi pin còn tối đa 15% và phản ứng khi đạt 6.000 bước. Bluetooth, sạc, bước chân và Không làm phiền phụ thuộc firmware. Biểu cảm khi có tin chưa đọc chỉ mô phỏng trong HTML. Chức năng gửi thông báo trực tiếp hoạt động riêng với mặt số.
- Tệp 2.3 mang mã 562081739, SHA-256 `640f7da5bca307f199138c46226bce3d023371ccfa8c4541498d33baea90fcc2`. Có thể giữ cả 2.2 nếu còn chỗ. 12 con giáp dùng chung tiến độ riêng của 2.3. WristBridge kiểm tra toàn bộ tệp trước khi kết nối. Bản dựng khác có thể cùng tên nhưng khác mã băm.
- Hai tệp 1.4 có cùng tên và mã 562081729. Build 34 nhận bản 4.100.244 byte, Build 35 nhận bản 4.100.220 byte. Từ 0.7.6 ứng dụng nhận cả hai bản đã kiểm tra và các bản 1.0–1.3. Danh sách mã băm nằm trong [Mochi.kt](protocol/xiaomi/src/main/kotlin/io/github/xuantruongg03/wristbridge/protocol/Mochi.kt).
- Mỗi mặt có tiến độ riêng. Có thể giữ mặt cũ nếu còn chỗ. Nếu S5 đã có đúng mã mặt đang gửi, ứng dụng dừng để tránh ghi đè. Giới hạn tệp là 4 MiB.
- Cần SPP 3 đã xác thực. Tên Bluetooth chỉ giúp nhận diện. Đồng hồ phải trả được danh sách mặt hợp lệ, chưa có đúng mã mặt cần cài và đồng ý cho cài trước khi truyền MASS loại 16. Nếu có mã từ chối, ứng dụng dừng tại đó. Không tự xóa mặt hoặc can thiệp kiểm tra của firmware.
- WristBridge kiểm tra kết quả cài mặt có đúng ID và mã thành công 2 hoặc 3. Nếu mất phản hồi sau phần cuối, chỉ đọc lại danh sách để xác nhận mặt mới. Việc firmware S5 Global cho phép dùng mặt ngoài và lưu tiến độ cần được kiểm tra trên thiết bị.
- Tham khảo [giao thức WatchFace của OronBox](https://github.com/OronCanopy/OronBox/blob/main/protos/xiaomi/wear_watch_face.proto), [trình cài](https://github.com/OronCanopy/OronBox/blob/main/lib/src/device/xiaomi/systems/install_system.dart) và [Gadgetbridge](https://github.com/pschmitt/Gadgetbridge/blob/master/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/services/XiaomiWatchfaceService.java).

## Bộ sưu tập trên điện thoại và S5

1. Cài [WristKit bản chính 0.9.0](https://github.com/xuantruongg03/WristKit/releases/latest) trở lên. Ngắt RFCOMM rồi kết nối lại S5 trong Mi Fitness. Vào **Tiện ích → WristKit** và chọn đúng S5 để mở XMS.
2. Vào **Tiện ích → Bộ sưu tập**, tạo PIN ngẫu nhiên 10 số. Kho tự khóa khi ra nền hoặc sau 3 phút. Dùng cùng PIN cho mục 2FA trên đồng hồ.
3. **2FA** hỗ trợ tối đa 8 tài khoản TOTP. Quét QR đăng ký bằng máy ảnh hoặc chọn ảnh từ điện thoại. Hỗ trợ SHA-1/256/512, 6 hoặc 8 số, chu kỳ 15–120 giây. HOTP và QR chuyển nhiều tài khoản chưa được hỗ trợ. Kiểm tra mã trên cả hai máy với tài khoản thử trước. Giữ mã khôi phục của dịch vụ.
4. **QR** lưu 8 thẻ, mỗi thẻ tối đa 192 byte UTF-8. Nhập chữ, URL hoặc đọc QR trong ảnh. Ảnh thường cần có liên kết riêng. Ứng dụng không tải ảnh lên mạng. QR và giao diện được lưu không khóa trên đồng hồ, chỉ dùng với nội dung công khai.
5. Trong **Thú cưng**, chọn màu, mèo, thỏ hoặc ẩn, bật giây tùy ý. Đồng hồ này chạy trong WristKit.
6. Bật **Cho S5 đồng bộ qua XMS** sau khi kiểm tra tên đồng hồ và giữ trang này mở. Trên S5, mở biểu tượng ví xanh cạnh N5 hoặc chạm XMS, đợi OK. Nếu thấy Offline, bản cũ vẫn còn. Mở lại ví sau mỗi lần sửa hay xóa. S5 tự tính mã khi ngoại tuyến theo giờ hệ thống và khóa sau 45 giây hoặc khi ẩn trang.

**Sao lưu trước khi cài lại.** Vào **Sao lưu → Tạo tệp**, chọn nơi lưu ngoài dữ liệu ứng dụng, mở lại kho và đặt mật khẩu riêng từ 12 ký tự. Tệp .wbk chứa bộ sưu tập, không chứa AuthKey Bluetooth hay hành trình. Tạo lại sau mỗi lần thay đổi. Sau khi cài lại APK, tạo kho, chọn **Sao lưu → Khôi phục** và xác nhận thay thế trước khi đồng bộ. Nếu gỡ RPK, đồng bộ lại từ điện thoại. Đồng hồ không xuất khóa về Android. Không thể khôi phục khi mất cả bản gốc lẫn tệp hoặc mật khẩu.

**Bảo mật.** Android dùng AES-256-GCM với Android Keystore và lớp PIN cho dữ liệu gốc. Sao lưu dùng PBKDF2-HMAC-SHA256 với 600.000 vòng và AES-GCM. S5 nhận dữ liệu TOTP mã hóa trước khi truyền qua XMS, không nhận PIN. Bản trên đồng hồ dùng 4.096 vòng để phù hợp phần cứng. Nếu tệp trên S5 bị sao chép, PIN vẫn có thể bị dò ngoại tuyến. Tránh PIN dễ đoán, không dùng chung mã mở máy. Tính năng thử nghiệm chưa được kiểm toán bảo mật.

## Điều hướng

<img src="docs/wristbridge-090-faces.png" width="304" alt="Tab Mặt số trong WristBridge 0.9.0, thử trên Android mô phỏng với hai mặt Mochi" />

![Các tab ở WristBridge 0.6.0, ảnh chụp trong môi trường thử nghiệm với lộ trình giả lập ở Hoàn Kiếm](docs/wristbridge-060.jpg)

*Ảnh bản 0.6.0 trước khi thêm tab Mặt số, từ Android mô phỏng với thiết bị và hành trình mẫu. Nền bản đồ [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright).*

| Mục | Thao tác |
| --- | --- |
| **Đồng hồ** | Kết nối S5, xem ứng dụng, gửi RPK và cài mặt Mochi. Chạm **Thiết bị và kết nối** để đổi đồng hồ. |
| **Mặt số** | Xem trước mặt chính, AOD và cài hai bản Mochi có sẵn. |
| **Bản đồ** | Tìm địa điểm, chọn phương tiện, mô phỏng hoặc dẫn đường GPS. Mở **Đồng hồ** trong bản đồ để kết nối S5 và chia sẻ tuyến. |
| **Nhắc N5** | Đặt lịch và thử thông báo. Học trên WristKit. |
| **Tiện ích** | Mở WristKit và XMS, cài đặt kết nối, ZIP Mi Fitness, AuthKey và nhật ký chẩn đoán. |

### Nhập và thay AuthKey

Cài đè bản cùng chữ ký để giữ khóa đã lưu. Nếu chưa có khóa, bật Bluetooth, cấp quyền **Thiết bị ở gần** và chọn đồng hồ đã ghép đôi. Trong **Đồng hồ → Nhập AuthKey**, kiểm tra tên và đuôi địa chỉ, nhập hoặc dán khóa của bạn rồi bấm **Lưu khóa**. Ứng dụng nhận đúng 32 ký tự hex (0–9, A–F), có thể thêm tiền tố `0x` hoặc phân cách các cặp bằng khoảng trắng, dấu gạch ngang hay hai chấm.

Để thay, kết thúc phiên đang mở rồi vào **Tiện ích → Thiết bị và kết nối → Thay AuthKey**. Xác nhận đúng thiết bị trước khi thay. Không cần xóa khóa cũ. Hộp thoại che ký tự, chặn chụp màn hình và xóa bản nháp khi ứng dụng vào nền. ZIP Mi Fitness chỉ dùng để đối chiếu thiết bị.

### Cách lấy AuthKey từ log Xiaomi của chính bạn

Bạn có thể đọc hướng dẫn ngay trong **Đồng hồ → Nhập AuthKey → Cách lấy AuthKey từ log Xiaomi** hoặc trong **Thiết bị và kết nối → AuthKey**.

1. Đồng bộ S5 trong Mi Fitness. Vào **Hồ sơ → Giới thiệu ứng dụng**, chạm logo ít nhất 5 lần. Tùy bản Mi Fitness, tìm ZIP mới nhất trong thư mục **Download/wearablelog** hoặc **wearablelog**. Một số phiên bản có thể không xuất log hoặc ẩn khóa.
2. Giải nén trên máy của bạn. Mở `XiaomiFit.main.log` bằng trình đọc văn bản ngoại tuyến. Tìm `miwear.watch.p62g` cho S5 46 mm Global. Đối chiếu tên và đuôi địa chỉ Bluetooth trong cùng bản ghi `device`. Nếu thiếu bản ghi, kiểm tra `XiaomiFit.device.log` hoặc bản `.bak.1`.
3. Kiểm tra `detail.authKey`. Nếu giá trị là `null`, tên trường tùy bản Mi Fitness. Với dạng log S5 có cả `token` và `encryptKey` trong cùng `detail`, chỉ dùng khi cả hai trùng nhau và đủ 32 ký tự hex. Không dùng `beaconKey` hay `irqKey`. Nếu khóa bị che, các giá trị khác nhau hoặc có nhiều thiết bị cùng đuôi, giữ khóa hiện tại và đồng bộ lại.
4. Chỉ dán giá trị khóa vào ô nhập bảo mật, bỏ dấu ngoặc kép. Lưu và bấm **Kết nối và đọc ứng dụng** để xác thực. Độ dài hợp lệ chưa đảm bảo đúng khóa. ZIP trong phần thiết bị chỉ đối chiếu thông tin, không tự điền ô khóa.
5. Xóa nội dung đã sao chép và bản log sau khi dùng. Không chia sẻ khóa, ảnh có khóa hoặc ZIP. Không cần xóa dữ liệu Mi Fitness hoặc hủy ghép đôi.

Tham khảo [cách xuất ZIP của Notify](https://forum.mibandnotify.com/discussion/20139/how-to-get-your-xiaomi-auth-key-code) và [khác biệt theo phiên bản Mi Fitness trong tài liệu Gadgetbridge](https://gadgetbridge.org/basics/pairing/huami-xiaomi-server/#mi-fitness-mi-health-xiaomi-wear).


**Đã lưu** xác nhận có thể giải mã khóa trên máy. Bấm **Kết nối và đọc ứng dụng** để kiểm tra đồng hồ chấp nhận khóa. Thay khóa không tự kết nối hoặc gửi lại tệp. Giữ nguyên ghép đôi và dữ liệu Mi Fitness.


**Mức kiểm chứng.** Nhật ký Build 21 trên S5 Global `miwear.watch.p62g` cho thấy SPP 3, L1, xác thực, đọc danh sách và cài RPK thành công. Đồng hồ đã giữ 122.776 byte, xác nhận đủ 45 phần còn lại và báo cài thành công sau khoảng 32 giây tính từ khi bắt đầu. Nhật ký này không ghi các lần mở kênh thất bại trước đó. Đã thử tình huống mất kết quả cài đặt với đồng hồ mô phỏng và tệp WristKit 0.7.0. Cần kiểm tra lại trên S5 thật.

## WristKit cho S5

1. Cài đè APK chính, chọn **Cài / cập nhật** trên thẻ WristKit. Bạn cũng có thể chọn tệp từ [WristKit Releases](https://github.com/xuantruongg03/WristKit/releases/latest) nếu cần cài riêng.
2. Gói đã ghép có cùng tên gói Android và cùng chứng thư. Bản WristKit cũ dùng `vn.wristkit.tools` có thể vẫn còn trên đồng hồ. Dùng bản có **N5**. Giữ bản cũ nếu cần dữ liệu cũ. Không gỡ WristBridge hoặc hủy ghép đôi.
3. Sau khi cài, **Ngắt kết nối** RFCOMM, mở lại Mi Fitness và chờ S5 kết nối. Trên điện thoại, mở **Tiện ích → WristKit → Tìm đồng hồ qua XMS**, chọn S5 và cho phép quản lý thiết bị khi Xiaomi hỏi. Khi đã lắng nghe, mở **Pin ĐT** trên WristKit. Giữ màn hình WristBridge mở khi kiểm tra tính năng trả lời pin. Lịch nhắc N5 có dịch vụ riêng.
4. Nút **Tắt XMS** dừng trả lời. Kết nối RFCOMM mới cũng tắt lắng nghe XMS. Mi Fitness phải hỗ trợ XMS và nhận diện ứng dụng. Nếu không tìm được thiết bị, kiểm tra trạng thái Mi Fitness và tên gói WristKit. Tránh xóa dữ liệu.

Khi bật XMS, ứng dụng kiểm tra quyền DEVICE_MANAGER, ứng dụng đã cài và người gửi. Phản hồi gồm mức pin, sạc, nhiệt độ pin nếu có, loại mạng, dung lượng trống và tiết kiệm pin. WristKit từ 0.8.2 đã bỏ tỷ giá. Chỉ khi bản WristKit cũ yêu cầu tỷ giá qua cầu nối thủ công, Android mới gọi HTTPS cố định đến Frankfurter với VND và 8 mã ngoại tệ. Các trường pin, tên thiết bị, ZIP, AuthKey và nội dung học không gửi tới dịch vụ tỷ giá. Không nhận URL từ đồng hồ. Nếu có lỗi, WristKit có thể dùng bảng đã lưu.

## Nhắc N5 trên đồng hồ

**Học trên S5.** Trong WristKit, chạm hình núi **N5** ở hàng dưới, bên phải nút cài đặt. Từ 0.8.2 dùng biểu tượng mắt để lật thẻ, mũi tên vòng để ôn lại, dấu tích nếu đã nhớ. Vào lại bộ thẻ sẽ đổi câu kể cả khi chưa chấm. Bộ thẻ ngoại tuyến có 650 từ, 60 mẫu ngữ pháp, 60 câu và 142 thẻ kana. Bản 0.7.0 đã ký vẫn dùng được với lịch nhắc, nhưng chưa có giao diện thẻ mới. Xem [mô phỏng màn N5](https://github.com/xuantruongg03/WristKit/blob/main/docs/screens/n5.png).

**Đặt lịch trên Android.** Lịch mặc định tắt. Dữ liệu học cũ của điện thoại được giữ nguyên. Lịch xoay vòng độc lập với tiến độ trên S5.

1. Ngắt phiên gửi RPK. Nếu đã tạm thu hồi quyền **Thiết bị ở gần** của Mi Fitness, cấp lại rồi mở Mi Fitness cho S5 kết nối.
2. Chọn **Nhắc N5 → XMS trực tiếp → Tìm đồng hồ**, chọn S5. Dùng **Gửi thử** trước. Nếu cần, bấm **Mở N5 trên S5** để yêu cầu mở trang Study trên bản WristKit ghép đúng chữ ký. Lệnh mở trang chỉ chạy khi bạn chủ động bấm.
3. XMS trực tiếp chỉ gửi từ vựng, với tiêu đề là từ tiếng Nhật, bên dưới là cách đọc (nếu có), nghĩa tiếng Việt và biểu tượng minh họa cho một số từ. Đồng hồ cần hỗ trợ ký tự tương ứng để hiện biểu tượng. Qua Android vẫn chọn được bộ thẻ. Chọn chu kỳ 30, 60, 90 hoặc 120 phút, cùng giờ bắt đầu và kết thúc theo điện thoại. Hỗ trợ lịch qua đêm. Nhấn **Bật lịch**. Cho phép thông báo, Thiết bị ở gần và các quyền XMS thông báo, quản lý thiết bị khi được hỏi. Lịch chỉ gửi cho đồng hồ đã chọn. Gửi thử không làm nhảy thẻ.
4. Bật lịch XMS cũng bật dịch vụ tiền cảnh loại connectedDevice theo dõi trạng thái kết nối S5. Có thể vuốt khỏi đa nhiệm và xem trạng thái trên thông báo thường trực. Dùng **Tắt lịch nhắc** trong thông báo hoặc trong ứng dụng để dừng cả dịch vụ và lịch. Trong phiên Bluetooth trực tiếp, ứng dụng tạm ngưng theo dõi XMS và bỏ qua lượt gửi. Phiên truyền tệp vẫn dừng khi bỏ tác vụ để tránh tự gửi lại.
5. Nếu Mi Fitness Global không hỗ trợ XMS hoặc S5 không nhận, chọn **Qua Android**, bật chuyển tiếp thông báo của WristBridge trong Mi Fitness, **Gửi thử** rồi **Lưu lịch**. Cách này chỉ dùng lịch hệ thống, không mở kênh XMS. Thông báo sẽ hiện cả trên điện thoại. Hai cách không tự gửi song song.

**Giới hạn Android và S5.** Android lưu lịch bằng JobScheduler qua khởi động lại. Dịch vụ XMS có thể được hệ thống khôi phục khi tiến trình bị thu hồi, hoặc khi mở lại WristBridge. Nếu thiết bị giới hạn chạy nền, cho phép tự khởi chạy và chọn pin không hạn chế cho WristBridge nếu có. Buộc dừng, tắt quyền hoặc quản lý pin của nhà sản xuất có thể chặn lịch. Sau khi buộc dừng, hãy mở lại ứng dụng. Android có thể trì hoãn khi ngủ sâu. Trạng thái XMS đã nhận không bảo đảm S5 hiển thị hoặc sáng màn hình. Kiểm tra Không làm phiền và tùy chọn sáng màn hình khi có thông báo. Không tự bật màn hình hoặc mở trang học trong nền.

**Kiểm tra trên điện thoại thật.** Chọn lịch 30 phút trong khung giờ hiện tại, thử gửi, bật lịch rồi vuốt ứng dụng khỏi đa nhiệm. Kiểm tra thông báo thường trực và lượt nhắc kế tiếp. Mở lại Nhắc N5 để xem kết quả lượt gửi gần nhất. XMS cần Mi Fitness hoạt động và ứng dụng có thể không được hỗ trợ trên một số firmware.

## Chuyển thông báo trực tiếp từ Android

1. Chọn đúng S5 đã ghép đôi và lưu AuthKey. Vào **Tiện ích → Thông báo trên S5**. Cấp quyền truy cập thông báo cho WristBridge trong Android nếu đồng ý. Đây là quyền rộng. Mặc định tắt chuyển tiếp và chưa chọn ứng dụng nào.
2. Chọn các ứng dụng có biểu tượng trong trình khởi chạy và mức nội dung hiển thị. Mặc định chỉ có tên ứng dụng. Tránh chọn ngân hàng, quản lý mật khẩu và ứng dụng xác thực. Bộ lọc bỏ qua nhiều dạng mã nhạy cảm nhưng có thể bỏ sót. Bỏ qua hồ sơ công việc, tin ẩn, thông báo liên tục, thông báo nhóm tổng hợp và cập nhật trùng cùng mã.
3. Bấm **Kết nối trực tiếp** nếu chưa kết nối. Bước này dừng XMS. Khi kênh bận, tạm ngắt Mi Fitness và Notify. Không cần xóa dữ liệu, hủy ghép đôi hay cài WristKit. Sau xác thực, chọn **Bật cho phiên này → Gửi thử**. Kiểm tra cả màn hình và danh sách thông báo trên S5. Phản hồi Bluetooth chỉ xác nhận đã nhận khung dữ liệu. Firmware, quyền hiển thị hoặc chế độ Không làm phiền có thể ảnh hưởng kết quả.
4. Khi bật, dịch vụ tiền cảnh giữ kênh qua Bluetooth. Không chuyển trong lúc cài tệp. Chỉ đọc bài đăng mới nằm trong lựa chọn, giữ tối đa 8 tin chờ trong RAM trong 20 giây, không lưu hoặc ghi nội dung vào nhật ký. Tin đã đến đồng hồ có thể còn trên đó. Mất phiên thì phải bật lại. Không tự bật khi khởi động máy.
5. Chọn **Tắt chuyển thông báo** hoặc **Ngắt kết nối**. Có thể thu hồi quyền qua **Đã cấp quyền · Quản lý**. Chưa hỗ trợ trả lời, đồng bộ xóa hoặc bật sáng màn hình bắt buộc.

## Dữ liệu hành trình cũ

Bản 0.19 bỏ giao diện ghi hành trình và dịch vụ ghi GPS trên điện thoại. Cập nhật tại chỗ giữ lại dữ liệu cũ. **Ghi GPS** riêng trong WristKit trên đồng hồ vẫn có thể dùng độc lập.

## Cài trên điện thoại

1. Chủ repo [thiết lập khóa ký APK một lần](docs/signing.md). GitHub Actions chỉ xuất APK khi đã đối chiếu thành công chứng chỉ ký cố định.
2. Trên Android 8 trở lên, mở [Android APK](https://github.com/xuantruongg03/WristBridge/actions/workflows/android.yml) và chọn lần chạy trên `main` có liên kết tải `WristBridge-0.21.0-build<số>.apk` trong **Summary**. Artifacts được lưu tối đa 30 ngày theo workflow.
3. Chọn **Cập nhật** trên cùng điện thoại và hồ sơ Android để giữ AuthKey. Nếu Android đòi gỡ ứng dụng, dừng lại và [kiểm tra chữ ký](docs/signing.md#chuyển-từ-apk-cũ). Gỡ hoặc xóa dữ liệu WristBridge sẽ làm mất khóa.
4. Bật Bluetooth và cấp quyền **Thiết bị ở gần** trên Android 12 trở lên. Chọn đúng Watch S5 đã ghép đôi, đối chiếu phần cuối địa chỉ. Giữ nguyên Mi Fitness, Notify, dữ liệu và ghép đôi hiện tại.

## Kiểm tra Watch S5 từ ZIP

1. Chọn đồng hồ đã ghép đôi, mở **Thiết bị và kết nối → Nhật ký Mi Fitness → Chọn ZIP** và chọn tệp ZIP gốc đã xuất. Không cần giải nén hay cấp quyền truy cập toàn bộ bộ nhớ.
2. Kiểm tra model, firmware và phiên bản Mi Fitness. Nếu chỉ còn hai byte cuối của địa chỉ, WristBridge yêu cầu xác nhận thiết bị. Nếu có nhiều thiết bị cùng đuôi, ứng dụng sẽ báo chưa thể xác định. Bản ghi trong ZIP phản ánh thời điểm ghi log.
3. Để kiểm tra Bluetooth, tạm ngắt phiên đang dùng đồng hồ của Notify và Mi Fitness, giữ nguyên ghép đôi và dữ liệu. Việc chọn ZIP không tự mở kết nối.
4. Nếu chưa có khóa và thông tin khớp, chọn **Kiểm tra SPP và L1**. Ứng dụng kiểm tra phiên bản SPP rồi thương lượng cấu hình L1 ngay trên cùng kênh RFCOMM tương thích. Khi nhận được cấu hình hợp lệ, ứng dụng chủ động đóng kênh. Bước này chưa xác thực và không gửi lệnh cài.
5. Nếu có khóa, **Kết nối và đọc ứng dụng** vẫn dùng khóa đã lưu của thiết bị được chọn. ZIP không ghi đè hay xóa khóa. Dùng **Bỏ kết quả ZIP** để trở về chế độ trước đó.

Ứng dụng đọc ZIP theo luồng, không lưu bản sao, không mở gói lồng nhau và không đưa nội dung log hay địa chỉ vào báo cáo. Chỉ giữ kết quả đối chiếu và phiên bản trong bộ nhớ của tiến trình. Giới hạn 32 MiB cho ZIP, 128 mục, 24 MiB mỗi mục và 96 MiB tổng dữ liệu sau giải nén. Hỗ trợ bản ghi thiết bị của `miwear.watch.p62g` trong các log XiaomiFit device, main, persistent và bản sao lưu của chúng.

## Gửi và cài RPK

1. Chọn đúng đồng hồ và kiểm tra mục **AuthKey** hiển thị **Đã lưu trên máy**. Có thể bỏ qua ZIP nếu đã có khóa. Nếu một ứng dụng khác đang truyền tệp, tạm ngắt phiên đó và giữ nguyên ghép đôi.
2. Bấm **Chọn tệp** khi chưa kết nối. Chọn tệp từ nguồn tin cậy. Nút **Gửi và cài RPK** nằm ở cuối màn hình, kèm trạng thái và điều kiện còn thiếu. Chọn tệp chưa tạo kết nối.
3. Bấm **Gửi và cài RPK**. Kiểm tra đồng hồ, tên gói, phiên bản, kích thước và SHA-256. **Kết nối và gửi** cho phép cài mới hoặc cập nhật ứng dụng cùng tên gói. **Hủy** giữ tệp đã chọn.
4. WristBridge mở RFCOMM tương thích, đọc SPP, thiết lập L1, xác thực hai chiều và đọc danh sách. Nếu tất cả thành công, ứng dụng gửi yêu cầu cài ngay trên cùng kênh. Xác nhận trên đồng hồ nếu được hỏi. Mỗi lần xác nhận chỉ áp dụng cho đúng đồng hồ và bản sao tệp vừa chọn trong phiên này.
5. Theo dõi riêng số phần đã ghi vào Bluetooth và số phần đồng hồ đã xác nhận. Nếu hiện **Đang chờ kết nối lại để gửi tiếp**, giữ đồng hồ gần điện thoại và không cần bấm gửi lần nữa. Chờ **Cài đặt thành công** rồi kiểm tra ứng dụng trên đồng hồ. Khi thấy **Đối chiếu ứng dụng**, cứ để WristBridge kiểm tra, không cần gửi thêm lần nữa. Nếu kênh còn mở khi hoàn tất, bấm **Ngắt kết nối**.

Để chỉ kiểm tra danh sách, dùng **Kết nối và đọc ứng dụng** rồi bấm **Xem**. Kể cả khi đã chọn tệp, thao tác này không tự gửi RPK. Nếu kênh vẫn mở, bạn cũng có thể bấm **Gửi và cài RPK** rồi xác nhận **Cài đặt** hoặc **Cập nhật**. Khi không thao tác trong 10 phút, ứng dụng đóng phiên trừ khi đang chuyển thông báo trực tiếp.

Khi chưa lưu AuthKey và chưa đối chiếu được ZIP, **Thử kết nối** gửi Hello rồi theo dõi thụ động 30 hoặc 60 giây. Đồng hồ có thể đóng phiên thụ động. Phiên có AuthKey đi thẳng từ Hello sang L1 và xác thực, không đợi bộ đếm này.

## Nếu Mi Fitness và WristBridge cùng kết nối S5

Nếu Nhật ký ghi **Chưa gửi Hello**, lỗi xảy ra khi mở Bluetooth Classic, trước khi dùng AuthKey. Một phiên đang mở ở ứng dụng khác có thể ảnh hưởng tới bước này. Chỉ riêng thông báo kênh đóng chưa xác định được nguyên nhân.

1. Để kiểm tra trên Android 12 trở lên, chọn đúng đồng hồ và bấm **Thiết bị và kết nối → Cài đặt Mi Fitness** trong WristBridge. Nút này dừng lắng nghe XMS và mở thông tin ứng dụng trong Android. Chọn **Quyền → Thiết bị ở gần → Không cho phép** cho riêng **Mi Fitness**. Giữ quyền của WristBridge, giữ dữ liệu hai ứng dụng và ghép đôi. Trong thời gian này, đồng bộ và thông báo từ Mi Fitness có thể tạm ngưng.
2. Để Notify đóng trong lần thử này. Quay lại WristBridge, kiểm tra mục **Mi Fitness · Bluetooth**. Nếu kênh cũ chưa đóng, có thể tắt rồi bật Bluetooth một lần trên điện thoại khi không có phiên truyền. Thao tác này ngắt tạm thời cả tai nghe và các thiết bị Bluetooth khác.
3. Chọn **Kết nối và đọc ứng dụng** để kiểm tra mà chưa gửi tệp. Khi kênh ổn định, chọn RPK và xác nhận gửi một lần.
4. Ngắt kết nối trong WristBridge. Nếu đã tạm tắt quyền, vào lại **Cài đặt Mi Fitness → Quyền → Thiết bị ở gần → Cho phép**, rồi mở Mi Fitness để đồng bộ và dùng XMS.

Mục Mi Fitness hiển thị quyền Bluetooth hoặc cờ dừng của gói quốc tế `com.xiaomi.wearable` khi Android cho phép đọc trạng thái. Quyền đã cấp không chứng minh Mi Fitness đang giữ kênh. WristBridge không tự sửa quyền, buộc dừng ứng dụng khác, xóa dữ liệu hay hủy ghép đôi.

## Mở kết nối và khôi phục truyền RPK

- Với khóa đã lưu, lần đầu ưu tiên UUID SPP tương thích. Nếu không mở được hoặc mất kênh ở Hello, WristBridge có thể thử kênh 5 và 1 với thiết bị đã ghép đôi có tên khớp Watch S5. Android có thể không hỗ trợ API mở theo số kênh. Khi đó ứng dụng bỏ qua cách này, yêu cầu cập nhật dịch vụ SDP của đúng thiết bị tối đa một lần trong mỗi đợt kết nối, chờ tối đa 4 giây rồi dùng UUID SPP.
- Chỉ ghi nhớ kênh sau khi đồng hồ phản hồi SPP phù hợp, xác thực và trả danh sách ứng dụng. Gợi ý số kênh được lưu riêng theo mã băm định danh thiết bị trên điện thoại. Khi kênh đã nhớ không còn hoạt động, ứng dụng quay về UUID SPP. Phép thử chưa có khóa vẫn chỉ dùng UUID SPP.
- Với Watch S5 được nhận diện, thử tối đa 5 lần, chờ lần lượt 1, 1, 3 và 6 giây. Với tên thiết bị khác, dùng tối đa 4 lần qua UUID SPP, chờ 1, 4 và 6 giây. Sau khoảng 35 giây không lên lịch thêm lần mở. Có thể bấm dừng bất cứ lúc nào. Bluetooth tắt, mất ghép đôi, sai quyền, gói sai định dạng hay từ chối xác thực sẽ dừng. Lượt mở lại chưa truyền tệp không tiêu hao số lần khôi phục MASS.
- WristBridge tự thử khôi phục tối đa hai lần sau 3 giây và 5 giây trong cùng một yêu cầu đã xác nhận. Có thể dừng trên màn hình hoặc thông báo. Việc chọn tệp hoặc chỉ đọc danh sách không khởi động một lượt cài.
- Mỗi lần khôi phục, ứng dụng đóng socket cũ, dùng lại RFCOMM tương thích, xác thực lại và đọc danh sách. Nếu gói đích xuất hiện, biến mất hoặc đổi mã phiên bản so với lần đọc đầu, ứng dụng dừng để bạn kiểm tra. Tệp được đối chiếu lại SHA-256 trước khi gửi.
- Vị trí tiếp tục do đồng hồ báo trong phản hồi MASS sau khi đối chiếu mã nhận diện tệp. Nếu đồng hồ giữ 0 byte, ứng dụng bắt đầu lại từ đầu. Bộ đếm phần tính riêng cho lượng dữ liệu còn lại ở mỗi lần kết nối.
- Khi có thể đã gửi phần cuối, WristBridge không tự gửi lại RPK. Lệnh từ chối của đồng hồ, khung lỗi hoặc thao tác dừng của bạn kết thúc lượt cài.

### Khi đã truyền xong nhưng mất kết quả cài đặt

Đồng hồ xác nhận đủ các phần chỉ cho biết tệp đã được truyền. S5 cần thêm thời gian kiểm tra và cài gói. Trong lần cài thành công ở Build 21, hai mốc cách nhau khoảng 9 giây.

- Nếu đã nhận được phản hồi cài đặt hợp lệ ngay trước khi kênh đóng, WristBridge giữ kết quả đó kể cả khi không thể gửi ACK trả lời.
- Nếu mất kênh sau khi đã ghi hết tệp, phiên L1 kết thúc hoặc không nhận được kết quả trong 60 giây sau ACK cuối, WristBridge tự kết nối lại, xác thực và **chỉ đọc danh sách**. Ứng dụng chờ 5 giây trước lần đối chiếu đầu. Nếu cần, ứng dụng chờ thêm 6 giây rồi 10 giây cho hai lần tiếp theo. Tổng thời gian kiểm tra lại tối đa 65 giây, kể cả kết nối. Có thể bấm **Dừng kiểm tra**.
- WristBridge chỉ xác nhận qua danh sách khi thấy đúng tên gói và mã phiên bản, đồng thời trước khi gửi chưa có gói này hoặc gói có mã phiên bản khác đã biết. Nếu cùng phiên bản đã có sẵn, danh sách không chứng minh được lần cài lại. Khi chưa xác nhận được, hãy kiểm tra phiên bản trên S5 hoặc dùng **Kết nối và đọc ứng dụng** trước khi quyết định gửi lại.
- Nếu cần báo lỗi, sao chép đoạn **Nhật ký** từ các phần cuối đến khi đóng RFCOMM, gồm cả các lần đối chiếu. Không gửi khóa hay ZIP Mi Fitness.

## Chẩn đoán

Mở **Nhật ký → Sao chép báo cáo** trước lần kết nối kế tiếp. Báo cáo gồm phiên bản, trạng thái Bluetooth, trạng thái quyền Mi Fitness lúc bắt đầu nếu có, kênh được thử, thời điểm, bước xử lý và mã lỗi. Không gửi AuthKey, tệp khóa ký hoặc log Mi Fitness.

| Dấu hiệu | Cách xử lý |
| --- | --- |
| Lỗi mở RFCOMM trước Hello | Chưa sử dụng AuthKey để xác thực. Giữ đồng hồ gần điện thoại, tạm dừng phiên truyền của ứng dụng khác nếu có. Không hủy ghép đôi. |
| Nhận SPP v3 rồi dừng ở L1 | Đã có phản hồi Hello. Xem lỗi cấu hình, CRC hoặc thời gian chờ trong nhật ký. |
| Không xác thực được | Kiểm tra đúng đồng hồ và phần cuối địa chỉ. Giữ khóa đã lưu để kiểm tra tiếp. |
| Đã xác thực nhưng chưa đọc được danh sách | Ghi nhận mã phản hồi. Bản này cần đọc danh sách thành công trước khi cho cài. |
| Ngắt khi chờ sau khi đọc ứng dụng | Dùng **Chọn tệp → Gửi và cài RPK → Kết nối và gửi** khi chưa kết nối. ZIP `PARTIAL` nghĩa là chỉ khớp phần cuối địa chỉ. |
| Bluetooth đã ghi 3/5, đồng hồ xác nhận 0/5 | Điện thoại đã ghi ba phần vào socket. Chưa biết đồng hồ giữ được bao nhiêu. Xem dòng MASS của phiên tiếp theo. |
| Đồng hồ từ chối cài | Kiểm tra mã lỗi, dung lượng, pin, phiên bản và khả năng hỗ trợ RPK của firmware. |
| Đủ 100% rồi ngắt trước khi nhận kết quả | Chờ WristBridge tự đối chiếu. Nếu chưa rõ kết quả, kiểm tra trên S5 trước khi gửi lại. |

Với phiên chỉ đọc bị ngắt khi chờ, WristBridge có thể kết nối lại một lần sau một giây để đọc danh sách. Nhật ký ghi thời gian từ khi mở được socket, lỗi đọc hoặc ghi, kích thước phần, vị trí tiếp tục và hai bộ đếm tiến độ.

## Kiến trúc và giới hạn

- `:app` dùng Jetpack Compose và một dịch vụ tiền cảnh để giữ socket khi mở trình chọn tệp hoặc xoay màn hình. Chỉ dùng thiết bị đã ghép đôi. APK dùng quyền Internet cho OpenStreetMap, tỷ giá trên phiên bản WristKit cũ và ACCESS_NETWORK_STATE cho loại mạng. Không sửa dữ liệu của ứng dụng khác.
- AuthKey của từng thiết bị được mã hóa AES-256-GCM bằng khóa trong Android Keystore, lưu riêng tại `noBackupFilesDir`. **Xóa** chỉ tác động đến khóa của đồng hồ đang chọn trong WristBridge. Thao tác này không thể hoàn tác. Không đưa khóa vào báo cáo hoặc GitHub.
- `:protocol:xiaomi` xử lý SPP v2/v3, CRC-16/ARC, trao đổi nonce và HMAC, xác nhận AES-CCM và lệnh protobuf dùng AES-CTR theo giao thức Xiaomi. AuthKey không được gửi trực tiếp. Kênh RFCOMM tương thích không yêu cầu xác thực ở tầng Bluetooth và dữ liệu RPK trên kênh MASS không được mã hóa ở tầng ứng dụng.
- Tệp được sao vào bộ nhớ đệm riêng, dọn khi nhập tệp mới. Giới hạn 32 MiB cho RPK, 96 MiB khi giải nén, 4.096 mục và 256 KiB cho `manifest.json` ở thư mục gốc. Kiểm tra đường dẫn, kích thước, CRC, `package`, `versionCode` và đối chiếu lại SHA-256 trước khi gửi. Không xác minh danh tính nhà phát hành hay sửa chữ ký RPK.
- Sau khi đồng hồ chấp nhận yêu cầu cài và đề nghị truyền MASS loại 64, ứng dụng kiểm tra mã nhận diện MD5, vị trí tiếp tục và kích thước phần. Mỗi lần ghi socket tối đa 512 byte, giữ nguyên ranh giới khung L1 và kích thước phần MASS đã thỏa thuận. Ứng dụng đọc ACK và NACK đang chờ trước khi ghi khung tiếp theo, dùng cửa sổ có giới hạn và CRC-32. Không hỗ trợ chế độ nén bổ sung hoặc quá 65.535 phần.
- WristBridge nhận mã cài thành công kèm đúng gói hoặc xác nhận thay đổi qua danh sách sau khi mất kết quả như mô tả ở trên. Nếu phản hồi thiếu tên gói, WristBridge đọc lại danh sách để đối chiếu cả tên gói và mã phiên bản. Phản hồi truyền đủ dữ liệu riêng lẻ chưa xác nhận kết quả cài.

## Build và kiểm thử

Cần JDK 17, Android SDK Platform 36, Build Tools 35.0.0 và Gradle Wrapper đi kèm.

```sh
./gradlew :protocol:xiaomi:test :app:testDebugUnitTest :app:assemblePoc :app:lintDebug
```

Gradle tạo APK chưa ký ở `app/build/outputs/apk/poc/app-poc-unsigned.apk`. GitHub Actions chạy kiểm thử, đóng gói và kiểm tra an toàn ký. Chỉ push hoặc **Run workflow** trên `main` mới được ký bằng khóa của repo. Xem [quy trình ký và khôi phục](docs/signing.md).

Các bài kiểm thử JVM dùng khóa giả lập và phản hồi mô phỏng, bao gồm chọn tệp trước khi kết nối, mất kênh khi chờ, hủy kết nối lại, chống gửi lặp, sai khóa, kết nối đóng sớm, gói lỗi, tiếp tục truyền, gửi lại, số thứ tự quay vòng, kết quả đến trước ACK cuối, lỗi ghi ACK trả lời, mất kết nối khi chờ cài và đối chiếu danh sách cập nhật chậm.

## Tham khảo giao thức

- [OronBox trên Android](https://github.com/OronCanopy/OronBox/blob/ca4b604c8a7b211dc53c821e541fb77c550d6842/android/app/src/main/kotlin/org/zxor/oronbox/MainActivity.kt#L1646-L1713) hỗ trợ mở theo số kênh và UUID, cùng với [cập nhật SDP](https://github.com/OronCanopy/OronBox/blob/ca4b604c8a7b211dc53c821e541fb77c550d6842/android/app/src/main/kotlin/org/zxor/oronbox/MainActivity.kt#L2098-L2165). [Cấu hình mặc định của thiết bị](https://github.com/OronCanopy/OronBox/blob/ca4b604c8a7b211dc53c821e541fb77c550d6842/lib/src/device/core/device_profile.dart#L11-L30) có số kênh 5 và 1. Chưa có xác nhận rằng cả hai đều dùng được trên mọi S5 Global.

- [OronBox Android, ghi Bluetooth](https://github.com/OronCanopy/OronBox/blob/v1.3.0/android/app/src/main/kotlin/org/zxor/oronbox/MainActivity.kt#L1776-L1789) chia mỗi khung thành các lần ghi tối đa 512 byte. [Trao đổi MASS](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/protocol/transport/mass_transfer.dart#L310-L331) dùng vị trí do đồng hồ trả về để tiếp tục truyền.
- [Gadgetbridge, chọn giao thức sau Hello](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppSupport.java#L263-L285) chọn bộ xử lý V2 cho giá trị từ 2 trở lên. [Cấu trúc tham số phiên](https://github.com/pschmitt/Gadgetbridge/blob/70b0867aba92c20757b229f30282d81382bdbe73/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/xiaomi/XiaomiSppPacketV2.java#L112-L184) có phiên bản, kích thước gói, cửa sổ gửi và thời gian chờ.
- [OronBox v1.3.0, khởi tạo phiên](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/xiaomi_device_component.dart#L103-L115) và [thiết lập L1](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/protocol/transport/xiaomi_sar_controller.dart#L111-L154) cho thấy bước trao đổi cấu hình sau Hello. Khung L1 dùng tiêu đề 8 byte, thứ tự byte nhỏ trước và CRC-16/ARC trên phần tải. Cấu hình dùng các trường kiểu, độ dài và giá trị.
- [OronBox, xác thực](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/utils/auth_utils.dart) và [cài ứng dụng](https://github.com/OronCanopy/OronBox/blob/v1.3.0/lib/src/device/xiaomi/systems/install_system.dart) mô tả chuỗi yêu cầu và phản hồi của phiên đã ghép đôi.


## Phát hành và đóng gói WristKit

- WristKit phát hành RPK đã ký ở repo riêng. APK WristBridge mang đúng tệp phát hành trong `app/src/main/assets/watch/WristKit.rpk`. Khi nâng bản, kiểm tra chứng thư, đổi phiên bản, mã và SHA-256 trong `BundledKit.kt`, chạy lại kiểm thử. Chỉ đóng gói bản chính XMS. Không dùng bản preview hoặc khóa debug.
- Mã Vela, quy trình build RPK và các bản tải xuống nằm ở [WristKit](https://github.com/xuantruongg03/WristKit). XMS cần tên gói và chứng chỉ ký trùng nhau. Bản RPK hỗ trợ XMS dùng `io.github.xuantruongg03.wristbridge`. Không cần cài lại nếu đã dùng đúng WristKit 0.7.0 từ Build 22.
- XMS 1.4 từ [bộ demo của Xiaomi](https://cdn.cnbj3-fusion.fds.api.mi-img.com/quickapp-vela/interconnect_dev_test_demo.zip) được ghim SHA-256 trong workflow. Đây là SDK nhị phân dùng cho thử nghiệm trong repo riêng. Kiểm tra quyền phân phối trước khi phát hành ra ngoài.
