# Tìm đường, mô phỏng và dẫn đường

[Tải và cài trên Android](../README.md) · [Xiaomi Watch S5](xiaomi.md) · [Amazfit và Zepp OS](../cheetah/README.md)

## Tìm đường

Chạm **Bản đồ** ở giữa thanh điều hướng để mở màn hình riêng. Nhập tên hoặc dán tọa độ, chọn kết quả để tự lấy vị trí và tính tuyến. Chạm **Bắt đầu** sau khi xem quãng đường, thời gian và giờ đến. Lần đầu mặc định là xe máy, lần sau dùng phương tiện đã chọn gần nhất. Chạm điểm đi để dùng vị trí khác, nhấn giữ bản đồ để chọn điểm đến. Hai mũi tên đảo chiều tuyến. Mở danh sách chặng để kiểm tra từng lần rẽ.

### Chọn đường và giữ tuyến

1. Tìm theo tên địa điểm, địa chỉ hoặc tọa độ. Gợi ý Photon ưu tiên gần điểm đi hoặc tâm bản đồ. Bấm **Tìm thêm ở Việt Nam · Nominatim** để tra cứu thủ công. Mục đã lưu và tối đa sáu kết quả gần đây hỗ trợ tìm không dấu. Dùng **Xóa lịch sử** để xóa danh sách gần đây.
2. Mở **⋮ → Ưu tiên và tránh đường** hoặc chạm tiêu chí trên bảng tuyến. Chọn **Ngắn nhất**, **Nhanh nhất**, **Dễ đi** hoặc **Ít rẽ**. Ứng dụng xếp hạng các tuyến tìm được, loại đường gần trùng và hiển thị tối đa bốn lựa chọn. Dễ đi ưu tiên ít thao tác và tính thêm chi phí cho đường nhỏ khi có dữ liệu. Thời gian là ước tính, không có giao thông trực tiếp.
3. Chạm một thẻ hoặc nét xám để chọn đường xanh. Chọn thủ công sẽ khóa tuyến. **Kéo chỉnh tuyến** mở dấu cộng, kéo bản đồ đến vị trí cần đi qua, sau đó bấm **Đi qua tâm bản đồ**. Có thể thêm tối đa ba điểm trước khi chạy. Sửa điểm hoặc bộ lọc sẽ tính lại, hãy kiểm tra đường và trạng thái khóa lần cuối.
4. Khi **Đã khóa tuyến**, S5 vẫn báo đi lệch. Muốn tự tìm đường mới khi đi sai, tắt khóa trước khi bắt đầu. Google Routes và ngoại tuyến luôn giữ tuyến. Các điểm dừng chưa đi qua được giữ khi tự tính lại.
5. Xe máy dùng Valhalla với cấu hình motorcycle, thử cả chi phí quãng đường và thời gian. Ô tô so sánh OSRM và Valhalla. Xe đạp và đi bộ dùng OSRM. Các bộ lọc phí, mặt đường, cao tốc và ưu tiên hẻm phụ thuộc dữ liệu và khả năng của từng nguồn. Không có bảo đảm tránh hết đường cấm hay tìm được đường ngắn nhất tuyệt đối. Luôn kiểm tra biển báo.
6. Nếu tự vận hành GraphHopper, vào **⋮ → GraphHopper · Máy chủ riêng**, nhập địa chỉ gốc HTTPS có cấu hình `motorcycle`. Máy chủ này nhận điểm đi và đích khi chọn xe máy, không có điểm dừng và không bật bộ lọc tránh đường. Chọn **Tắt** để xóa địa chỉ. VIETMAP và Google Routes vẫn là nguồn riêng.

### Bản đồ ngoại tuyến

1. Khi còn mạng, đưa tâm bản đồ đến nơi sắp đi rồi mở **⋮ → Bản đồ ngoại tuyến → Tải quanh tâm bản đồ**. Có thể chọn theo điểm đi, đích hoặc một trong ba vùng mẫu. Kiểm tra dung lượng rồi tải. Mỗi lần chọn phủ vùng khoảng 18 × 18 km và có thể gồm cả các ô lân cận.
2. Khi tải xong, ứng dụng chuyển sang chế độ ngoại tuyến. Thử **xe máy** hoặc **ô tô**, nhập hai tọa độ trong vùng rồi chọn **Mô phỏng**. Có thể tra tên đường gần điểm đi hoặc tâm bản đồ. Kết quả tên đường là vị trí gần nhất trên đường có tên, không tra số nhà. Điểm đầu và cuối cần ở trong vòng 140 m từ nút đường phù hợp. Nếu khoảng cách vượt 35 m, hãy kiểm tra cảnh báo trước khi đi. Chọn lại điểm đến khi nằm xa đường, chẳng hạn giữa sông.
3. Điện thoại tính đường và vẽ đường bộ cho cả hai màn hình. S5 vẫn cần kết nối với điện thoại qua Mi Fitness. Không có ảnh vệ tinh mới, cảnh báo giao thông trực tiếp hay tra cứu liên kết trong chế độ này. Tải thêm vùng liên tiếp nếu hai điểm cách xa. Giới hạn bộ nhớ phù hợp hành trình nội đô, khu vực quá rộng hoặc quá dày đường có thể phải chia chặng.
4. Mở **⋮ → Bản đồ ngoại tuyến** để xem dung lượng, xóa các vùng đã tải hoặc trở về trực tuyến. Gói đã tải nằm trên điện thoại đến khi bạn xóa. S5 chỉ nhận ảnh và chỉ dẫn của phiên hiện tại.

Các [gói đường bộ Việt Nam](https://github.com/xuantruongg03/WristBridge/tree/vietnam-roads-v1/offline) là cơ sở dữ liệu dẫn xuất © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Nguồn [Geofabrik](https://download.geofabrik.de/asia/vietnam.html) ngày 26/12/2026. GitHub nhận yêu cầu tải gói vùng. Tạo lại bằng `python tools/offline.py vietnam-261226.osm.pbf` với osmium 4.4.0. Ứng dụng đối chiếu kích thước và SHA-256 trước khi dùng. Có xử lý đường một chiều và hạn chế rẽ tại nút giao, chưa xử lý đầy đủ hạn chế theo giờ hoặc qua nhiều đoạn đường.

Trên Amazfit, dùng **Bản đồ → Đồng hồ → Đổi** để chọn đúng mẫu. Có thể chia sẻ GPX hoặc thử [ứng dụng Zepp OS riêng](../cheetah/README.md). Dán mã WB4 hoặc WB3 và chọn nền riêng trong cài đặt WristBridge của Zepp. Mở lại ứng dụng trên đồng hồ để nhận thay đổi. Có thể bật **Mô phỏng** để xem tuyến khi chưa có GPS. Chế độ GPX tích hợp của hãng vẫn dùng giao diện riêng.

Xem [chế độ tiết kiệm pin](lo-trinh.md#tiết-kiệm-pin) cho Xiaomi và Amazfit. Nếu chỉ cần thông báo, chọn hãng và bấm **Thử thông báo đồng hồ** trước khi đi.

## Bắt đầu bằng GPS

1. Khi đã chọn tuyến, kiểm tra lại điểm đi. Dùng vị trí thực nếu muốn dẫn đường từ nơi đang đứng. Nếu dùng đồng hồ, kết nối theo hướng dẫn dành cho thiết bị trước khi đi.
2. Bấm **Bắt đầu** và cho phép định vị chính xác khi ứng dụng hỏi. Bật thông báo để dùng các chỉ dẫn và nút dừng. Đợi giao diện cập nhật vị trí rồi mới khóa điện thoại. Android có thể hạn chế chạy nền nếu bật tiết kiệm pin.
3. Khi đã khóa đường, dùng ngoại tuyến hoặc Google Routes, ứng dụng cảnh báo và giữ tuyến. Khi không khóa đường, khi lệch tuyến đủ lâu và tín hiệu GPS đủ tốt, ứng dụng yêu cầu tính lại tuyến theo tiêu chí đã chọn. Kiểm tra biển báo thực tế và chỉ thao tác khi đã dừng ở nơi an toàn.
4. Khi xong, chọn **Dừng** trong ứng dụng hoặc trên thông báo trên điện thoại. Tệp GPX và mã tuyến đã chia sẻ trước đó không tự đổi khi điện thoại tính lại tuyến.

## Thử tuyến không cần GPS

1. Chạm **Thử tuyến TP.HCM · Không cần GPS** để lấy tuyến Chợ Bến Thành → Thảo Cầm Viên theo phương tiện đã chọn. Để thử nơi khác, chọn điểm đi thủ công trước rồi chọn đích và chạm **Mô phỏng**. Cần Internet để tính tuyến và lấy nền.
2. Muốn xem trên S5, trước tiên mở WristKit → Bản đồ, kết nối qua Mi Fitness trong **Đồng hồ** trên màn hình bản đồ và bật gửi ảnh 3, 5 hoặc 10 giây. Tốc độ phát nhanh có thể khiến ảnh nền theo sau mũi tên.
3. Dùng thanh tua, **Tạm dừng**, **Tới chỗ rẽ** hoặc chọn 1×, 2×, 5×, 10×. Hệ số chỉ thay đổi tốc độ phát. Vận tốc hiển thị được ước tính theo độ dài và thời lượng tuyến. Bản thử không rung, không ghi vị trí, không chạy dẫn đường nền và không tự tính lại tuyến. Khi tới đích có thể **Phát lại**.
4. Chạm **Thoát** hoặc rời màn hình để dừng mô phỏng. Muốn đi thực tế, kiểm tra điểm đi và bấm **Bắt đầu** để dùng GPS. Phiên GPS và phiên chuyển thông báo Google Maps không phát mô phỏng đồng thời.

## Vệ tinh Google Maps cho điện thoại và Xiaomi Watch S5

Mặc định vẫn dùng EOX. Tùy chọn Google Maps dùng [Map Tiles API](https://developers.google.com/maps/documentation/tile/satellite) trực tuyến, có thể phát sinh phí. Độ nét phụ thuộc vùng phủ ảnh của Google, mức zoom, kích thước mặt đồng hồ và thời gian truyền. Nền vệ tinh này độc lập với việc chuyển thông báo chỉ đường Google Maps. Tuyến được tính bằng nguồn bạn chọn. Khi dùng Google Routes, nền EOX tự ẩn.

1. Cài APK mới nhất và cập nhật **WristKit trên S5** trong tab Đồng hồ. Mở **Bản đồ** trên S5 rồi kết nối qua Mi Fitness. Chọn chu kỳ ảnh 3, 5 hoặc 10 giây để nhận bản đồ trực tiếp.
2. Trên [Google Cloud Console](https://console.cloud.google.com/), dùng dự án của bạn đã bật tài khoản thanh toán và Map Tiles API. Đọc [giá và hạn mức](https://developers.google.com/maps/documentation/tile/usage-and-billing). Đặt hạn mức trước khi bật, đặc biệt khi di chuyển liên tục hoặc phát thử nhanh. Giới hạn khóa cho Map Tiles API. Ứng dụng gửi tên gói `io.github.xuantruongg03.wristbridge` và SHA-1 chứng thư đang ký theo các yêu cầu tới Google. Không gửi khóa cho người khác hoặc đưa khóa vào mã nguồn.
3. Trong **Bản đồ → ⋮ → Nền vệ tinh → Google Maps · Dùng khóa riêng**, nhập khóa và chọn **Bật Google Maps cho phiên này**. Cả hai màn hình cần mạng từ điện thoại. Google nhận vùng bản đồ, có thể gồm vị trí của bạn ngay cả khi màn hình điện thoại khóa trong lúc chỉ đường. Chỉ giữ khóa trong bộ nhớ dịch vụ. Chạm **Tắt ảnh** để trở về nền trước và kết thúc phiên.
4. **Google Maps · Nguồn ảnh** hiển thị bản quyền theo vùng ảnh. Chạm bản đồ S5 rồi chọn **Xem nguồn ảnh**. Quyền sử dụng và lưu ảnh theo [chính sách của Google](https://developers.google.com/maps/documentation/tile/policies). Không hỗ trợ tải trước, lưu ảnh thủ công hoặc bản đồ ngoại tuyến cho nền này. Ảnh S5 chỉ được gửi khi đã nhận xác nhận phiên bản, nguồn và thời hạn lưu tạm hợp lệ. Khi thiếu dữ liệu, S5 có thể chỉ hiển thị nét tuyến. Kiểm tra khóa, hạn mức, mạng và phiên bản nếu không thấy ảnh.

## Google Routes

### Cài đặt lần đầu

1. Trong [Google Cloud Console](https://console.cloud.google.com/), chọn dự án có thanh toán và bật [Routes API](https://console.cloud.google.com/apis/library/routes.googleapis.com). Muốn xem ảnh vệ tinh trên cả hai màn hình, bật thêm [Map Tiles API](https://console.cloud.google.com/apis/library/tile.googleapis.com). Kiểm tra [giá Google Maps Platform](https://developers.google.com/maps/billing-and-pricing/pricing) và đặt hạn mức trước khi thử.
2. Tạo khóa trong **APIs & Services → Credentials**. Giới hạn theo Android với gói `io.github.xuantruongg03.wristbridge` và SHA-1 bản phát hành chính thức `A4:A8:5B:C2:24:87:9A:79:15:CE:DB:FE:14:46:D9:4E:75:EA:2A:C7`. Bản tự ký dùng SHA-1 của chứng thư riêng. Chỉ cho phép các API bạn dùng.
3. Trong **Bản đồ → ⋮ → Nguồn tuyến → Google Routes**, nhập khóa. Với riêng Routes API, ứng dụng vẽ sơ đồ trên nền trơn. Nếu đã bật Map Tiles API cho cùng khóa, chọn **Dùng cùng khóa cho ảnh vệ tinh Google Maps**. Có thể dùng khóa ảnh riêng trong **Nền vệ tinh**. Ảnh trên điện thoại và S5 tính phí riêng theo lượt tải, kể cả khi chạy nền.
4. Chạm **Dùng Google Routes** hoặc **Tính tuyến bằng Google Routes**. Nếu đã có điểm đến, ứng dụng gửi yêu cầu ngay. Tìm theo tên vẫn dùng Photon. Google nhận tọa độ, phương tiện và thứ tự các điểm qua HTTPS. Khóa chỉ ở bộ nhớ điện thoại trong phiên. Không gửi khóa lên đồng hồ. Để quên cả hai khóa, chọn lại nguồn **Mặc định** và tắt riêng ảnh Google.

### Chọn và giữ tuyến

- Chọn **Xe máy**, **Ô tô**, **Xe đạp** hoặc **Đi bộ** theo thực tế. Một số phương tiện chỉ hoạt động ở khu vực được hỗ trợ. Tuân thủ biển báo và giới hạn lưu thông thực tế.
- Khi đi thẳng từ A tới B, Google có thể trả về [tối đa ba tuyến thay thế](https://developers.google.com/maps/documentation/routes/alternative-routes) ngoài tuyến chính. Vuốt ngang các thẻ tuyến, chạm từng thẻ để xem nét xanh. Đổi thẻ không phát sinh yêu cầu tính đường mới. Đi qua điểm dừng trung gian sẽ chỉ có một tuyến. Liên kết Google Maps cung cấp các điểm, lựa chọn tuyến thực hiện **trong WristBridge**.
- Trên S5 mở **WristKit → Bản đồ**. Trong mục **Đồng hồ** của bản đồ điện thoại, chọn Xiaomi Watch S5 và **Mở trên đồng hồ qua Mi Fitness**, bật cập nhật ảnh. Bấm **Mô phỏng** để thử hoặc **Bắt đầu** để dùng GPS. Mô phỏng cần giữ màn hình thử mở. Khi dẫn đường thật, đợi vị trí và thông báo GPS rồi khóa điện thoại.
- Khi lệch tuyến, ứng dụng tiếp tục cập nhật vị trí thật và giữ đường đã chọn, không gọi lại Google hay chuyển sang nguồn khác. Muốn đổi đường, dừng chỉ đường rồi chạm nút GPS để tính từ vị trí hiện tại. Chỉ dùng thao tác này khi đã dừng xe. Các nguồn khác vẫn có thể tính lại tự động.
- Chế độ này dùng sơ đồ hoặc nền Google, hỗ trợ xem trực tiếp và không xuất GPX, mã Zepp hoặc tải ảnh trước. Nếu thấy lỗi khóa, kiểm tra đúng API, gói, SHA-1, thanh toán và hạn mức. Nếu chỉ thấy đường màu xanh, kiểm tra Map Tiles API, tùy chọn nền ảnh và mạng.

## Bám vị trí trên Android

Khi bắt đầu dẫn đường hoặc mô phỏng, ứng dụng ghim vị trí giữa vùng bản đồ, xoay tuyến theo hướng đi. Kéo bản đồ hoặc chạm **Xem toàn tuyến** để xem tự do. Chạm nút **GPS** để bám vị trí trở lại. Khi không có hướng đáng tin cậy, ứng dụng dùng chấm xanh.

## Nền bản đồ

Trên Android, mở **Bản đồ**, chạm tên nền ở góc dưới bên trái hoặc mở **⋮ → Nền bản đồ**. Để thấy rõ các đường nhánh, chọn **Đường phố sáng** hoặc **Đường phố tối**. Lựa chọn được lưu và áp dụng cho cả điện thoại lẫn S5. Khi đang dẫn đường, đồng hồ chuyển nền khi nhận được ảnh mới.

| Đường phố sáng | Đường phố tối |
| --- | --- |
| <img src="setup/s5-street-day.png" width="250" alt="S5 nền sáng với các nhánh đường trước khi rẽ trái vào Pasteur" /> | <img src="setup/s5-street-night.png" width="250" alt="S5 nền tối với cùng giao lộ và tuyến màu xanh" /> |

Minh họa mô phỏng giao diện WristKit trên S5 ở cùng vị trí, còn 55 m đến chỗ rẽ. Dữ liệu đường phố © OpenStreetMap · OpenFreeMap. Chưa đo trên đồng hồ thật.

- **Tự động** dùng nền đường phố sáng từ 6 giờ đến trước 18 giờ và nền tối vào các giờ còn lại theo đồng hồ điện thoại.
- **Gọn** làm nổi đường chính và nhánh rẽ. **Đầy đủ** thêm chi tiết như tòa nhà và lối đi. **Chỉ tuyến trên đồng hồ** tắt nền trên S5. Chạm lại tên nền để chỉnh các tùy chọn này sau khi chọn đường phố.
- **Vệ tinh** dùng ảnh EOX theo mặc định. Nền đường phố dùng dữ liệu OpenStreetMap qua OpenFreeMap và cần mạng khi chưa có dữ liệu vùng đó. Nếu dùng Google Routes, chọn nền Google hoặc sơ đồ. Để dùng nền OpenStreetMap, tắt ảnh Google và chọn nguồn tuyến thông thường.
- **Amazfit** dùng cài đặt riêng trong Zepp. Với [ZAB 1.1.5](../cheetah/README.md), dán mã WB4 hoặc WB3, chọn **Đường phố sáng**, **Đường phố tối**, **Vệ tinh EOX** hoặc **Chỉ tuyến** rồi mở lại WristBridge trên đồng hồ. Ảnh đường phố trên Zepp do EOX cung cấp, màu và nhãn có thể khác S5.

## Thu phóng mặc định

1. Mở **Bản đồ → Đồng hồ** trên điện thoại. Nếu cần, bấm **Đổi** để chọn đúng mẫu Xiaomi dùng WristKit hoặc Amazfit dùng ứng dụng Zepp OS. Mục này cũng có trong **Nền bản đồ**.
2. Chạm **Thu phóng mặc định** rồi thử **0,5×**, **0,7×**, **1×**, **1,4×** hoặc **2×**. Mức 1× dùng thu phóng tự động. Thử 1,4× nếu muốn thấy đường nhánh lớn hơn. Chọn 0,7× để nhìn xa hơn trên cùng đoạn đường.
3. Chọn **Lưu mặc định**. Để trở lại mức ban đầu, chọn **1×** và lưu. Bấm **Hủy** hoặc quay lại để giữ mức cũ. Lựa chọn lưu trên điện thoại theo tên mẫu đồng hồ và không thay đổi tỉ lệ bản đồ trên điện thoại.

| 0,5× · Rộng | 1× · Tự động | 2× · Gần |
| --- | --- | --- |
| <img src="../app/src/main/res/drawable-nodpi/zoom_dial_1.webp" width="220" alt="S5 nửa mức tự động" /> | <img src="../app/src/main/res/drawable-nodpi/zoom_dial_3.webp" width="220" alt="S5 tự động" /> | <img src="../app/src/main/res/drawable-nodpi/zoom_dial_5.webp" width="220" alt="S5 gấp đôi" /> |

Ảnh mẫu tại cùng vị trí cách chỗ rẽ vào Pasteur 30 m. Có thể xem thử khi chưa kết nối đồng hồ, chưa chọn tuyến hoặc chưa bật GPS. Ảnh minh họa dùng giao diện S5 hoặc Cheetah Round và nền đường phố. Dữ liệu từ © [OpenStreetMap](https://www.openstreetmap.org/copyright), OpenFreeMap và [EOX](https://maps.eox.at). Các mức là hệ số so với tỉ lệ tự động. Tốc độ, độ trễ gửi ảnh và khoảng cách đến chỗ rẽ có thể làm thay đổi tỉ lệ thực tế.

**Xiaomi** · Nếu đã có WristKit 1.1.3 mã 35, chỉ cần cập nhật APK. Mức mới áp dụng từ ảnh trực tiếp kế tiếp khi có kết nối và bật cập nhật bản đồ, kể cả trong mô phỏng. Ảnh tải trước chỉ là ảnh tổng quan. Các nút trên đồng hồ chỉnh tạm thời. Mở tuyến mới sẽ dùng mức đã lưu. Chế độ chỉ chuyển thông báo Google Maps không có ảnh để thu phóng.

**Amazfit** · Dùng [ZAB 1.1.5](../cheetah/README.md). Khi chọn mức khác 1×, bấm **Sao chép WB4 và mở Zepp**. Dán mã mới vào cài đặt WristBridge trong Zepp, đóng rồi mở lại ứng dụng trên đồng hồ. Mức tự động dùng mã WB3. Nếu chỉ lưu trên Android, tuyến đã dán trong Zepp vẫn giữ mức cũ. Nhập GPX hoặc chuyển thông báo dùng giao diện của hãng.

## Hướng bản đồ và thu phóng trên S5

Khi dẫn đường hoặc mô phỏng trên tuyến đã xác định, S5 tự phóng gần khi sắp rẽ, qua vòng xuyến hoặc vào cua, kể cả chỗ đường cong không có lệnh rẽ. Điện thoại tính tỉ lệ theo tốc độ, khoảng cách và độ trễ gửi ảnh gần đây. Khi xe chạy nhanh hoặc truyền chậm, khung nhìn rộng hơn để giữ tuyến trong ảnh. Nếu đang xem ảnh tải trước quá rộng, ứng dụng tự yêu cầu ảnh trực tiếp chi tiết hơn. Dữ liệu đường nhánh phụ thuộc bản đồ khu vực.

Để thử, chọn **Đường phố sáng → Gọn**, chạy **Mô phỏng** qua vài ngã rẽ và để thu phóng ở **Tự động**. Quan sát các nhánh đường khi còn khoảng 100 m rồi 50 m. Muốn xem gần hơn, chạm bản đồ trên S5 và nhấn **+**.

- Mặc định **Theo hướng đi**. Mũi tên trắng được ghim giữa màn hình S5, chỉ lên khi đã có hướng. Ảnh, tuyến và các điểm cảnh báo dịch chuyển và xoay theo vị trí mới nhất, kể cả khi chờ ảnh chi tiết hoặc dùng ảnh tải trước. Khi dừng, hệ thống giữ hướng gần nhất nếu tín hiệu còn hợp lệ. Mũi tên vàng ở dải dưới chỉ lần rẽ sắp tới.
- Chạm vùng bản đồ rồi chạm **Theo hướng đi** để chuyển sang **Cố định Bắc** hoặc chạm lại để đổi về. Bắc cố định chỉ áp dụng khi xem bảng zoom. Khi đóng hoặc nhận chỉ dẫn mới, bản đồ trở lại **Theo hướng đi**. Khi chưa có hướng GPS đáng tin cậy, vị trí là chấm tròn.
- Chạm **+** hoặc **−** trên S5 để đổi tỉ lệ so với mức tự động. Chạm hệ số giữa hai nút để trở lại **Tự động**. Chạm vùng trống để đóng. Thay đổi này chỉ áp dụng cho ảnh S5 trong phiên hiện tại. Đợi điện thoại gửi ảnh mới qua Mi Fitness. Đổi mức khi đang dùng ảnh tải trước sẽ chuyển sang truyền trực tiếp.
- Để ghim tâm, dùng WristBridge cùng WristKit từ 1.1.2 rồi chạy dẫn đường hoặc mô phỏng. Chế độ chỉ nhận thông báo Google Maps và ảnh tĩnh không có các nút này.

Nếu thấy **Chờ nền**, S5 đang chờ một ảnh đủ rộng cho vị trí mới. Khi đi đúng tuyến, đồng hồ vẫn có thể vẽ đoạn tuyến trước mặt. Mở **Bản đồ → Đồng hồ** trên điện thoại để xem thời gian **Dựng** và **Gửi**. [Đọc số đo và kiểm tra góc rẽ](xiaomi.md#kiểm-tra-hướng-di-chuyển).

## Chỉ dẫn và rung trên S5

Từ bản 1.0.0, sau khi có vị trí, điện thoại gửi sơ đồ nhỏ trước, sau đó gửi ảnh chi tiết. Khi ảnh đang truyền, S5 giữ tên đường, thao tác và khoảng cách trên nền riêng. Nếu dùng Google Routes mà chưa bật nền Google, S5 chỉ nhận sơ đồ. Thời gian thực tế phụ thuộc GPS, mạng, Mi Fitness và mức tiết kiệm pin. Trong lúc chờ, hãy đi theo biển báo thực tế.

| Rẽ sau 3,2 km | Vòng xuyến, lối ra 2 |
| --- | --- |
| <img src="setup/s5-km.png" width="280" alt="Chỉ dẫn rẽ trái sau 3,2 km" /> | <img src="setup/s5-turn.png" width="280" alt="Chỉ dẫn vòng xuyến sau 130 mét" /> |

*Hình mô phỏng giao diện. Số lớn là khoảng cách đến thao tác sắp tới. Dòng xanh phía dưới là quãng đường và thời gian ước tính đến đích. Mũi tên nhỏ cạnh chữ “rồi” báo thao tác sau đó nếu hai lần rẽ cách nhau tối đa 400 m.*

Trong chế độ trực tiếp, khi GPS đủ tin cậy, vị trí cách điểm khớp trên tuyến tối đa 12 m và hướng lệch tối đa 35°, điện thoại đặt mũi tên trên đoạn đường đó. GPS gốc vẫn dùng để phát hiện lệch tuyến. Khi chuyển hướng, đồng hồ bù góc chênh giữa ảnh đang hiển thị và hướng đi. Điện thoại cấp thêm vùng ảnh dự phòng quanh màn hình và có thể yêu cầu ảnh sớm hơn khi sắp ra khỏi phần dự phòng. Chấm xanh chỉ dùng khi thiếu hướng đáng tin cậy. Khi rẽ gấp từ 35°, ứng dụng có thể dừng truyền ảnh cũ. Sau ảnh đầu và lần nâng độ chi tiết, hai lần gửi ảnh tự động cách nhau tối thiểu 2 giây khi rẽ. Độ trễ thực tế phụ thuộc GPS, nguồn ảnh và Mi Fitness.

Mở **Bản đồ → Đồng hồ → Xiaomi Watch S5 → Rung theo hướng rẽ**. Tùy chọn được lưu trên điện thoại, mặc định bật. Dùng **Thử từng kiểu rung trên đồng hồ** khi đã kết nối và chưa bắt đầu dẫn đường.

| Số nhịp | Hướng |
| --- | --- |
| 1 | Rẽ trái hoặc chếch trái |
| 2 | Rẽ phải hoặc chếch phải |
| 3 | Vào vòng xuyến |
| 4 | Quay đầu |

Nhịp báo sớm và nhịp nhắc gần có cùng ý nghĩa. Cảnh báo đường rung dài riêng. Công tắc chỉ điều khiển rung rẽ từ WristKit qua XMS, kể cả khi chuyển chỉ dẫn Google Maps. Tắt phản chiếu thông báo của WristBridge trong Mi Fitness nếu vẫn có rung do thông báo điện thoại. Mô phỏng luôn im lặng. Hãy dừng xe khi thử.

Số mét trắng trên nền đen chuyển vàng khi tới mốc gần. Mỗi ảnh trực tiếp có tên tệp riêng. S5 chờ điện thoại gửi vị trí khớp mã ảnh trước khi đổi nền, bỏ qua gói trễ và dọn tệp cũ. Đường chậm có thể làm ảnh cập nhật chậm hơn chu kỳ đã chọn. Khi có ảnh mới, vị trí vẫn nằm ở tâm màn hình.

## Chọn cách dẫn đường

**A · Nhập các điểm từ Google Maps để hiện bản đồ.**

1. Trong Google Maps mở tuyến và chọn **Chia sẻ đường đi → WristBridge**. Có thể dán liên kết HTTPS vào ô tìm điểm đến. Với liên kết rút gọn, ứng dụng theo tối đa ba lần chuyển hướng trên các tên miền Google Maps được hỗ trợ.
2. Xem bảng **Hành trình từ Google Maps**. Kiểm tra điểm đi, tối đa ba điểm dừng và điểm đến theo thứ tự. Nếu không có điểm đi, ứng dụng dùng GPS. Bấm **Tìm theo tên trên Photon** và chọn kết quả cho từng điểm chỉ có tên. Khi đó tên được gửi tới Photon. Kiểm tra phương tiện, đặc biệt khi liên kết không ghi rõ xe máy hoặc ô tô.
3. Chọn **Tính tuyến**. Nguồn mặc định nhận tọa độ các điểm và tính đường nối chúng. Valhalla dùng cho xe máy, OSRM và Valhalla cho ô tô, OSRM cho xe đạp và đi bộ. Với nhiều chặng, chọn nguồn mặc định hoặc Google Routes. Chấm cam là điểm dừng. Khi tính lại do lệch đường, ứng dụng giữ các điểm dừng chưa qua. Chọn **Bỏ điểm dừng** để tính lại chỉ với hai đầu.
4. Xem trước và chọn **Mô phỏng** hoặc **Bắt đầu**. Nếu muốn giữ điểm xuất phát đang chọn và chỉ nhận đích mới, chọn **Chỉ dùng điểm đến** khi nhập liên kết.

Liên kết phải cung cấp các điểm có thể đọc được, chẳng hạn đường dẫn `/maps/dir/…` hoặc các tham số `origin`, `waypoints`, `destination`. Ứng dụng không lấy tâm khung nhìn làm đích. Liên kết chỉ chứa địa điểm sẽ mở tìm kiếm đích. Với link không đọc được, hãy dán tọa độ. Không thể lấy chính xác toàn bộ nét xanh, tuyến thay thế, tùy chọn tránh đường hoặc giao thông trực tiếp chỉ từ link chia sẻ.

**B · Đi theo chỉ dẫn của Google Maps.** Mở Bản đồ trên S5, kết nối XMS và chọn **Theo chỉ dẫn Google Maps** trong mục Đồng hồ trên điện thoại. Cấp quyền đọc thông báo của Android, quay lại bật phiên và bắt đầu dẫn đường trong Google Maps. Trình chuyển chỉ dẫn chỉ nhận thông báo Google Maps đang chạy hoặc thuộc nhóm chỉ đường của hồ sơ hiện tại, bỏ thông báo bí mật và thông báo nhóm. Ứng dụng gửi chữ, khoảng cách và hướng nhận diện được bằng tiếng Việt hoặc tiếng Anh cho S5. Thẻ riêng biến mất khi thông báo bị xóa hoặc sau 30 giây không cập nhật. Không lưu lịch sử chỉ dẫn Google. Dừng bằng thông báo WristBridge hoặc bắt đầu một tuyến trong ứng dụng. Chế độ này phụ thuộc nội dung thông báo của phiên bản Google Maps trên điện thoại. Không có ảnh nền, hình học tuyến hay cảnh báo OSM trong chế độ B. Với Cheetah Round, bật thông báo Google Maps trong Zepp.

**Chọn nguồn cho phương án A hoặc tuyến tạo trong ứng dụng.** Mở **⋮ → Nguồn tuyến**. Nguồn mặc định là Valhalla cho xe máy, OSRM và Valhalla cho ô tô. Tùy chọn thử nghiệm [VIETMAP Route v4](https://maps.vietmap.vn/docs/map-api/route-version/route-v4/) cần khóa cá nhân có quyền truy cập. Khóa chỉ ở bộ nhớ cho phiên bản đồ, gửi qua HTTPS đến VIETMAP cùng hai tọa độ, chế độ xe và thời điểm xuất phát cho cả lần tìm đầu và các lần tính lại. Chi phí tùy gói VIETMAP. Chuyển về Mặc định để bỏ khóa. Đi bộ và xe đạp dùng OSRM trừ khi chọn Google Routes. Lớp đường phố dùng OpenFreeMap. Không có dữ liệu camera thương mại kèm khóa định tuyến.

## Camera và chạy nền

Khi đã có tuyến, bảng dưới ưu tiên điểm đến, phương tiện, thời gian đi, quãng đường và giờ đến. Chạm **Chỉnh sửa** để sửa điểm đi, đích, điểm dừng hoặc phương tiện. Các nút **Mô phỏng** và **Bắt đầu** nằm dưới cùng.

### Dữ liệu bổ sung

1. Chọn xe máy hoặc ô tô. Vào **Bản đồ → ⋮ → Camera và chạy nền** hoặc chạm hàng camera phía dưới giờ đến.
2. Chọn **Nhập tệp camera** và mở một tệp UTF-8 hợp lệ. Chỉ dùng dữ liệu cố định được phép sử dụng từ đơn vị quản lý đường hoặc nhà cung cấp dữ liệu. Nhà cung cấp cần cho phép chuyển dữ liệu lên đồng hồ. Không nhập thông tin cá nhân.
3. Xem tổng số điểm trùng tuyến và số điểm bổ sung từ tệp. Khi nhập thành công, app giữ nguyên tuyến đã chọn. Kiểm tra bằng **Mô phỏng** trước khi đi. Dừng hành trình để thay hoặc xóa tệp. **Xóa tệp** giữ lại dữ liệu có sẵn và các điểm tự đánh dấu.

Giới hạn mỗi tệp là 2 MiB và 10.000 điểm. Tệp hợp lệ thay toàn bộ lần nhập trước. Tệp hỏng hoặc có dòng sai bị từ chối. Ứng dụng lưu tọa độ, loại và hướng trong thư mục riêng, không giữ quyền đọc tệp gốc. Dữ liệu được lọc tại máy, không gửi tệp cho nhà cung cấp tuyến. Những cảnh báo trùng tuyến có thể được chuyển sang thiết bị ghép đôi hoặc đi kèm mã tuyến Zepp bạn xuất.

- CSV dùng [mẫu tiêu đề](camera-template.csv). Các cột theo thứ tự `lat,lon,type,bearing` hoặc `lat,lon,type`. Dùng dấu chấm thập phân và dấu phẩy hoặc dấu chấm phẩy để phân cách. Mỗi hàng là một điểm. Điền `speed` cho camera tốc độ cố định và `red_light` cho camera đèn đỏ.
- GeoJSON dùng `FeatureCollection` gồm các `Feature` có `geometry.type` là `Point`, tọa độ theo thứ tự **kinh độ rồi vĩ độ**. Đặt loại camera trong `properties.type` và hướng trong `properties.bearing` nếu có.
- `bearing` là hướng **xe đi** chịu giám sát, tính theo độ nguyên từ 0 đến 359 theo chiều kim đồng hồ. Bắc là 0, Đông 90, Nam 180 và Tây 270. Bỏ trống nếu áp dụng cả hai chiều.
- App khớp camera cách nét tuyến dưới 24 m và sai khác hướng tối đa 40° nếu có hướng. Điểm bổ sung cùng loại trong phạm vi 25 m dọc tuyến được gộp. Một con đường song song rất gần vẫn có thể gây báo nhầm. Cảnh báo trước khoảng 250 m, hoặc 400 m từ 60 km/h, khi GPS đủ chính xác. Luôn theo biển báo và quy định thực tế.
- Dữ liệu tệp không tự cập nhật. Đây là thông tin về điểm giám sát cố định. Ứng dụng không tra cứu biên bản phạt, không có dữ liệu chốt di động theo thời gian thực. Chế độ chỉ chuyển thông báo Google Maps không cung cấp hình học tuyến để khớp camera.

### Khi khóa màn hình

1. Mở **Camera và chạy nền** để xem trạng thái GPS, thông báo, giới hạn nền và chế độ tiết kiệm pin. Nút **Mở cài đặt ứng dụng** mở trang WristBridge của Android. Nếu máy thường ngắt dẫn đường, kiểm tra mục **Pin** và quyền hoạt động nền của WristBridge cùng Mi Fitness hoặc Zepp. Tên mục tùy máy.
2. Bắt đầu dẫn đường thật khi ứng dụng đang mở. Cấp vị trí chính xác trong khi dùng app và cho phép thông báo. Chờ có vị trí và thông báo chỉ đường, sau đó khóa màn hình. Chạm thông báo để xem lại, hoặc chọn **Dừng** để kết thúc. Mô phỏng sẽ dừng khi rời màn hình bản đồ.
3. Khi ẩn, điện thoại bỏ qua việc cập nhật vị trí hiển thị sau mỗi mẫu GPS. Dịch vụ tiền cảnh tiếp tục xử lý tuyến, cảnh báo và chuyển chỉ dẫn. Khi mở lại, điện thoại lấy vị trí mới nhất. Không buộc dừng ứng dụng hoặc tắt Bluetooth. Android và các chế độ pin của hãng vẫn có thể ngắt dịch vụ. Kiểm tra trong điều kiện an toàn trước khi sử dụng.

## Bản đồ và cảnh báo

- **Vệ tinh** mặc định dùng ảnh ghép Sentinel-2 năm 2025, độ phân giải khoảng 10 m, phủ thêm đường và tên phố. Phóng to không tạo thêm chi tiết. Để nhìn đường nhánh rõ hơn, [chọn nền đường phố](#nền-bản-đồ).
- EOxCloudless https://cloudless.eox.at by EOX IT Services GmbH (Contains modified Copernicus Sentinel data 2025). [EOX Maps](https://maps.eox.at), ảnh có thêm lớp tuyến và đường phố, [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/), chỉ dùng phi thương mại. © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), OpenMapTiles, OpenFreeMap.
- Mặt tròn S5 có mũi tên hướng đi, hướng la bàn, khoảng cách tới lần rẽ, tên đường và thời gian còn lại ước tính. Khi có dữ liệu, đồng hồ hiển thị giới hạn tốc độ và tối đa ba điểm cảnh báo trong khung ảnh. Mất hướng đáng tin cậy thì vị trí trở về chấm tròn.

- Trên nền EOX hoặc đường phố, chọn **Tải trước bản đồ lên S5** khi đã có tuyến. Chờ xác nhận rồi bắt đầu. Ứng dụng gửi tối đa 6 ảnh hướng Bắc, sau đó cập nhật vị trí và chọn ảnh theo tiến độ. WristKit xoay ảnh tải trước bên dưới mũi tên. Nếu mức chi tiết quá thấp, ứng dụng yêu cầu ảnh trực tiếp. Nếu thiếu ảnh, mất dấu hoặc đổi tuyến, ứng dụng quay lại truyền trực tiếp. Đổi kiểu hoặc chu kỳ để hủy tải trước. Vẫn cần điện thoại, GPS và XMS, cùng mạng khi tìm lại tuyến. Thoát trang trên S5 sẽ kết thúc phiên ảnh.
- Khi dừng dẫn đường hoặc mô phỏng, điện thoại gửi lệnh dọn ảnh tạm qua XMS. WristKit cũng dọn khi ngắt kết nối hoặc đóng trang và thử lại khi mở trang. Giới hạn 14 tệp tạm cho ảnh trực tiếp và tải trước, tối đa 588 KiB JPEG. Ảnh lưu thủ công và dữ liệu cá nhân được giữ riêng.
- Tốc độ GPS hiển thị khi có số đo đủ mới và chính xác. Xe máy và ô tô được đối chiếu với tốc độ có số cụ thể theo đoạn đường, hướng và loại xe. Không suy đoán giới hạn ở nơi thiếu dữ liệu. S5 đổi màu và phát rung khi vượt mức, báo điểm gần nhất trong 250 m hoặc 400 m khi đi từ 60 km/h. Android cũng tạo thông báo để Zepp có thể chuyển tiếp. GPS, hướng camera, đường song song hoặc thay đổi biển báo đều có thể gây sai số. Luôn theo biển thực địa.
- Dữ liệu Việt Nam trong bản này gồm 449.824 đoạn đường có ít nhất một giới hạn, 67 điểm camera tốc độ, 6.278 điểm đường sắt, 767 gờ và 11 biển dừng. Không có điểm được xác định riêng là camera đèn đỏ. Dữ liệu thiếu nhiều nơi và không phải danh sách phạt nguội chính thức. Khi đang dừng xe, nhấn giữ vị trí để đặt đích rồi vào **⋮ → Ghi hoặc xóa cảnh báo tại đích**. Có thể lưu tối đa 300 điểm cá nhân trên máy, kể cả camera đèn đỏ, cho lần tính tuyến sau. Mục xóa chỉ tác động tới điểm cá nhân gần nhất trong phạm vi 30 m. Mã WB2 và WB3 có thể chứa cảnh báo dọc tuyến.
- Tệp `app/src/main/assets/roads.pack` là cơ sở dữ liệu dẫn xuất © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), phân phối theo [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Dữ liệu gốc từ [Geofabrik Việt Nam](https://download.geofabrik.de/asia/vietnam.html), bản `vietnam-261226.osm.pbf`. Chạy `python -m pip install osmium==4.4.0` rồi `python tools/roads.py vietnam-261226.osm.pbf app/src/main/assets/roads.pack` để tái tạo. Đổi bản dữ liệu cần cập nhật thống kê và mẫu kiểm thử tương ứng.

## Dẫn đường và quyền riêng tư

- Dịch vụ vị trí tiền cảnh yêu cầu GPS khoảng 2 giây một lần. Ảnh tự xoay theo hướng đi. Tốc độ gửi phụ thuộc GPS, mạng, Mi Fitness và S5. Khi dữ liệu cũ quá 12 giây, đồng hồ ẩn chấm hoặc chỉ dẫn tương ứng. Khi thiếu dữ liệu nền, ứng dụng có thể chỉ vẽ tuyến đường. Hãy dừng xe trước khi thao tác.
- Mũi tên và số lớn cho biết khoảng cách đến thao tác kế tiếp. Dải dưới cho biết quãng đường đến đích. Xe máy và ô tô báo trước 200 m và nhắc lại ở 50 m khi tín hiệu đủ tốt. Xe đạp dùng 100/30 m, đi bộ 50/15 m. Rung tùy cài đặt S5. Tắt phản chiếu thông báo WristBridge trong Mi Fitness nếu thấy rung trùng.
- MapLibre dùng dữ liệu theo vùng xem từ EOX cho nền vệ tinh mặc định, OpenFreeMap và OpenMapTiles, © OpenStreetMap contributors. Photon nhận từ khóa và điểm đi hoặc tâm bản đồ để ưu tiên tìm gần. Nominatim chỉ nhận truy vấn khi bấm tìm thêm. Các nguồn định tuyến trực tuyến nêu trên nhận các tọa độ theo chế độ đã chọn. Khi không khóa tuyến và đã xác nhận lệch đường, ứng dụng gửi lại vị trí và điểm đến để tính lại tuyến kể cả khi khóa màn hình. Cần Internet và dữ liệu có thể thiếu biển cấm. Luôn tuân theo biển báo.
- Vào **Đồng hồ** trong bản đồ để lưu GPX hoặc chia sẻ tuyến qua Zepp nếu mẫu Amazfit hỗ trợ. Tệp GPX và mã WB1, WB2, WB3 hoặc WB4 đều có tọa độ hành trình. Chỉ chia sẻ với ứng dụng bạn tin cậy.
