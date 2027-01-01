<img src="docs/wristbridge.svg" width="80" height="80" alt="WristBridge" />

# WristBridge · Dẫn đường trên Android và đồng hồ

Tìm đường trên Android 8 trở lên. Xem bản đồ trên **Xiaomi Watch S5**, thử đồng hồ Xiaomi qua Mi Fitness hoặc chọn một trong **32 mẫu Amazfit** có gói thử Zepp OS. Hãng khác có thể nhận chỉ dẫn qua thông báo nếu ứng dụng ghép đôi hỗ trợ.

**[Tải APK Android](https://github.com/xuantruongg03/WristBridge/releases/latest/download/WristBridge.apk)** · [RPK cho Xiaomi](https://github.com/xuantruongg03/WristBridge/releases/latest/download/WristKit.rpk) · [ZAB cho Amazfit](https://github.com/xuantruongg03/WristBridge/releases/latest/download/WristBridge-Cheetah-Round.zab) · [Xem phiên bản mới nhất](https://github.com/xuantruongg03/WristBridge/releases/latest)

Tải trực tiếp từ GitHub Releases, không cần đăng nhập. Các liên kết luôn trỏ tới bản phát hành mới nhất. Muốn giữ đúng một phiên bản, chọn tệp trong [lịch sử phát hành](https://github.com/xuantruongg03/WristBridge/releases).

> **Bản 1.2.2 · Thao tác ngay trên thông báo**. Chỉ cập nhật APK. Mở **Tiện ích → Thông báo trên đồng hồ** và thử **Thử trả lời** rồi **Thử nút gọi**. Không cần mở WristKit hay cập nhật RPK. Tùy đồng hồ và ứng dụng ghép đôi, bản sao có thể chỉ hiện chữ. [Cách kiểm tra và bật nút cho tin thật](docs/thong-bao.md)
>
> Mở **Mặt số → 12 con giáp → Cài lên đồng hồ** để dùng Mochi 2.5 trên Xiaomi Watch S5 46 mm Global. Thú chớp mắt, nghiêng đầu theo nhịp thở và khép mắt khi được xoa đầu. [Video 12 con giáp](https://github.com/xuantruongg03/WristBridge/releases/latest/download/Mochi.mp4) · [Hướng dẫn cài](docs/tien-ich.md)
>
> Mở **Bản đồ → Đồng hồ → Thu phóng mặc định**. Chạm một trong năm mức từ 0,5× đến 2× để xem thử rồi chọn **Lưu mặc định**. Mỗi mẫu đồng hồ giữ một mức riêng cho các chuyến sau. [So sánh mức thu phóng](docs/dan-duong.md#thu-phóng-mặc-định)
>
> Bản đồ tự phóng gần khi sắp rẽ hoặc vào cua. Mở **Bản đồ → ⋮ → Nền bản đồ** để chọn đường phố sáng, tối, tự động hoặc vệ tinh. [Xem trước trên S5](docs/dan-duong.md#nền-bản-đồ)
>
> **Hộp thư WristKit** là lựa chọn riêng qua XMS trên đồng hồ tương thích. Nếu đã dùng WristKit 1.2.0 hoặc mới hơn, bạn có thể giữ nguyên. APK vẫn chứa WristKit 1.2.1, mã 37. [Cài đặt trên Xiaomi](docs/xiaomi.md) · [Tiết kiệm pin và lộ trình phát triển](docs/lo-trinh.md)

**Tìm đường không dùng Google** · Mở **Bản đồ**, chọn đích rồi chạm một tuyến xám hoặc thẻ quãng đường. Nét xanh là tuyến được chọn. Chọn **Kéo chỉnh tuyến** để đi qua một điểm. Muốn giữ đường vừa chọn, bật **Khóa tuyến** trước khi bắt đầu. Xem [tùy chọn tuyến và bản đồ ngoại tuyến](docs/dan-duong.md#tìm-đường).

**Camera và chạy nền** · Sau khi chọn tuyến, chạm hàng camera để xem cảnh báo và kiểm tra điện thoại trước khi khóa màn hình. Có thể nhập [CSV hoặc GeoJSON chứa camera cố định](docs/dan-duong.md#camera-và-chạy-nền). Dữ liệu chưa đầy đủ. Luôn quan sát biển báo.

## Chọn đúng đồng hồ

| Thiết bị | Ứng dụng ghép đôi | Cách bắt đầu |
| --- | --- | --- |
| [Xiaomi Watch S5 46 mm Bluetooth Global](docs/xiaomi.md) | [Mi Fitness](https://play.google.com/store/apps/details?id=com.xiaomi.wearable) | Cài WristKit từ APK một lần. Sau đó mở bản đồ qua Mi Fitness. |
| [Xiaomi Watch S4, S4 41 mm, S4 Sport, S3, Redmi Watch 5](docs/xiaomi.md#thử-xiaomi-khác) | Mi Fitness | Thử kiểm tra XMS nếu đã có WristKit tương thích. Chưa xác nhận cài đặt trên từng mẫu. Không dùng bộ cài S5. |
| [Amazfit GTR 4, GTS 4, Balance, Active, Cheetah, T-Rex và các mẫu khác](cheetah/README.md#danh-sách-mẫu) | [Zepp](https://play.google.com/store/apps/details?id=com.huami.watch.hmwatchmanager) | Dùng thông báo, nhập GPX nếu hỗ trợ hoặc thử ứng dụng Zepp OS với GPS, mã tuyến và ảnh EOX. |
| Xiaomi Smart Band, Redmi Watch 4, Amazfit khác, Samsung, Google, Garmin, Huawei, HONOR, Polar, COROS, Suunto | Ứng dụng ghép đôi của hãng | Bật chuyển thông báo WristBridge, thử thông báo. Chỉ nhập GPX nếu thiết bị hỗ trợ. |

## Tải đúng tệp

| Tệp | Dùng ở đâu |
| --- | --- |
| [WristBridge.apk](https://github.com/xuantruongg03/WristBridge/releases/latest/download/WristBridge.apk) | Cài trên Android. Đã có sẵn RPK cho S5. |
| [WristKit.rpk](https://github.com/xuantruongg03/WristBridge/releases/latest/download/WristKit.rpk) | Tệp riêng đã ký cho S5, giống hệt bản trong APK. Chỉ tải khi cần cài thủ công qua WristBridge. |
| [WristBridge-Cheetah-Round.zab](https://github.com/xuantruongg03/WristBridge/releases/latest/download/WristBridge-Cheetah-Round.zab) | Bản phát triển cho 32 mẫu Zepp OS, giữ tên tệp cũ để liên kết luôn hoạt động. Xem [cách tạo và quét QR bằng Zeus](cheetah/README.md#cài-thử-bằng-zeus). |

[Đối chiếu SHA-256 của ba tệp](https://github.com/xuantruongg03/WristBridge/releases/latest/download/SHA256SUMS.txt) · [Chữ ký APK và cách cập nhật](docs/signing.md#chuyển-từ-apk-cũ)

## Cài trên Android

1. Mở tệp `WristBridge.apk` trên điện thoại. Nếu Android yêu cầu, cho phép trình duyệt hoặc trình quản lý tệp **Cài ứng dụng không rõ nguồn gốc** với tệp bạn đã kiểm tra. Có thể tắt lại quyền sau khi cài.
2. Chọn **Cài đặt** hoặc **Cập nhật**. Nếu Android yêu cầu gỡ bản đang dùng, hãy dừng và kiểm tra chữ ký trước. Gỡ ứng dụng hoặc xóa dữ liệu có thể làm mất khóa thiết bị và dữ liệu đã lưu.
3. Mở **Tiện ích → Hướng dẫn cài đồng hồ**. Chạm **Đổi** và tìm tên mẫu. Có thể đọc hướng dẫn ngay cả khi chưa ghép đồng hồ và chưa có mạng.
4. Cấp quyền theo tính năng bạn dùng. Bluetooth và **Thiết bị ở gần** phục vụ kết nối trực tiếp với S5. GPS chính xác dùng khi lấy vị trí hoặc dẫn đường thật. Bật thông báo để nhận chỉ dẫn khi điện thoại khóa. Bạn có thể thử một tuyến mẫu mà không cần cấp GPS.

### Xiaomi Watch S5

- **Cài lần đầu**. Ghép S5 trong Mi Fitness. Tại **Đồng hồ**, chọn đúng S5, đọc hướng dẫn trong **Nhập AuthKey** nếu chưa lưu khóa. Chọn **Cài / cập nhật WristKit → Kiểm tra và cài**. Giữ kín khóa và nhật ký. Chờ đồng hồ xác nhận hoàn tất.
- **Dùng hằng ngày**. Khi kết nối trực tiếp đã đóng, chờ Mi Fitness đồng bộ rồi chọn **Đồng hồ → Mở bản đồ trên đồng hồ**. Nếu chưa thấy bảng chỉ dẫn lớn, kiểm tra phiên bản WristKit trên đồng hồ và cập nhật từ APK.
- **Chỉnh bản đồ** · Khi dẫn đường hoặc mô phỏng, mũi tên trắng đứng yên ở tâm và hướng lên. Bản đồ, tuyến xanh và điểm cảnh báo xoay cùng nhau bên dưới. Muốn xem Bắc, chạm bản đồ rồi chọn **Theo hướng đi**. Chạm vùng trống để quay về dẫn đường. Trên Android, kéo bản đồ để xem xung quanh và chạm nút GPS để ghim lại.

[Hướng dẫn S5 từng bước, kèm ảnh và xử lý sự cố](docs/xiaomi.md)

### Dùng ít pin hơn

**Bản đồ → Đồng hồ → Tiết kiệm pin đồng hồ** được bật sẵn cho Xiaomi. Ứng dụng gửi ít ảnh hơn trên đường thẳng, vẫn theo dõi vị trí và báo rẽ. Khi ẩn trang bản đồ, WristKit 1.1 báo về điện thoại để tạm ngừng gửi ảnh mới. Khóa màn hình điện thoại vẫn giữ dẫn đường GPS thật nếu Android cho phép chạy nền. Trên Amazfit, ứng dụng tự giảm vẽ lại khi đứng yên. [Xem cách thử và kết quả mô phỏng](docs/lo-trinh.md#kết-quả-mô-phỏng).

### Amazfit và Zepp OS

- **Nhận chỉ dẫn**. Ghép đồng hồ trong Zepp, bật chuyển thông báo của WristBridge. Vào **Bản đồ → Đồng hồ → Đổi → chọn mẫu Amazfit → Thử thông báo đồng hồ**.
- **Chuyển GPX**. Tìm tuyến bằng nguồn mặc định hoặc VIETMAP, chọn **Chia sẻ tuyến với Zepp** hoặc **Lưu GPX** rồi nhập trong Zepp và gửi sang thiết bị nếu được hỗ trợ.
- **Thử ứng dụng Zepp OS**. Cài bản 1.1.5 bằng Zeus. Chọn **Sao chép WB4 và mở Zepp** (WB3 ở mức tự động), dán mã vào cài đặt WristBridge trong Zepp, chọn **Đường phố sáng**, **Đường phố tối** hoặc **Vệ tinh EOX** rồi mở lại ứng dụng trên đồng hồ. Bật thêm **Mô phỏng** để thử tại chỗ. Mặc định chỉ vẽ tuyến và tắt mô phỏng. Zepp cần Internet và Bluetooth để tải ảnh theo vị trí. Chế độ GPX và thông báo giữ nguyên giao diện của Zepp.

[Hướng dẫn Amazfit và bản thử Zepp OS](cheetah/README.md)

## Giữ tuyến Google trên Xiaomi Watch S5

1. Vào **Bản đồ → ⋮ → Nguồn tuyến → Google Routes**. Nhập khóa Routes API của bạn. Muốn có ảnh vệ tinh, bật thêm Map Tiles API và chọn **Dùng cùng khóa cho ảnh vệ tinh Google Maps** hoặc cấu hình khóa ảnh riêng. Google Cloud có thể tính phí cả hai dịch vụ.
2. Chọn phương tiện và điểm đến. Chạm từng thẻ tuyến để xem đường màu xanh, số phút và quãng đường. Nếu có điểm dừng trung gian, Google chỉ trả một tuyến.
3. Mở **Bản đồ** trên S5 và kết nối qua Mi Fitness. Chọn **Mô phỏng** để thử hoặc **Bắt đầu** để dẫn đường bằng GPS. S5 bám đúng tuyến được chọn trong WristBridge. Khi lệch đường, ứng dụng báo lệch và giữ nguyên tuyến.

[Thiết lập Google Cloud, giới hạn khóa và cách đổi tuyến](docs/dan-duong.md#google-routes)

## Nhập hành trình từ Google Maps

Trong Google Maps, mở tuyến → **Chia sẻ đường đi** → **WristBridge**. Hoặc sao chép liên kết và dán vào ô tìm điểm đến. Kiểm tra điểm đi, tối đa ba điểm dừng và điểm đến. Với điểm chỉ có tên, chọn **Tìm theo tên trên Photon** rồi chọn đúng địa điểm. Nhấn **Tính tuyến** để xem trước.

WristBridge dùng thứ tự các điểm trong liên kết và tự tính đường. Google Maps không chuyển nguyên nét xanh hoặc lựa chọn tránh đường qua cách này. Muốn dùng chính chỉ dẫn Google đang chạy, chọn **Theo chỉ dẫn Google Maps** để xem thẻ rẽ trên S5. [Chi tiết và giới hạn](docs/dan-duong.md#chọn-cách-dẫn-đường).

## Thử tìm đường và bắt đầu

1. Mở **Bản đồ** ở giữa thanh dưới. Nhập tên, tọa độ hoặc chia sẻ một địa điểm từ Google Maps sang WristBridge. Chọn đúng phương tiện. Nếu muốn mô phỏng ngay, để trống cả hai điểm rồi chọn **Thử tuyến TP.HCM · Không cần GPS**.
2. Với Valhalla hoặc OSRM, ứng dụng so sánh tối đa ba tuyến phù hợp khi máy chủ có lựa chọn. Chọn **Ưu tiên ngắn** hoặc **Ưu tiên nhanh**. Tuyến tính từ điểm đến chia sẻ có thể khác Google Maps.
3. Trên S5, chọn chu kỳ gửi ảnh **3 s**, **5 s** hoặc **10 s** trong mục **Đồng hồ**. Dùng **Mô phỏng** để thử khi dừng. Muốn đi thật, chọn điểm xuất phát thực tế và bấm **Bắt đầu**. Đợi GPS cập nhật trước khi khóa điện thoại. Kết thúc bằng **Dừng**.
4. Nếu chỉ muốn đọc các bước rẽ của Google Maps trên S5, dùng **Theo chỉ dẫn Google Maps**. Chế độ này đọc thông báo. Tùy chọn nền vệ tinh Google Maps dùng Map Tiles API riêng và có thể phát sinh chi phí.

| Xiaomi · Hướng rẽ | Xiaomi · Thu phóng | Amazfit · Bản thử |
| --- | --- | --- |
| <img src="docs/setup/s5-turn.png" width="255" alt="S5 báo vòng xuyến sau 130 m và lối ra số 2" /> | <img src="docs/setup/s5-zoom.png" width="255" alt="Đổi hướng và thu phóng trên S5" /> | <img src="docs/setup/cheetah.png" width="255" alt="Cheetah Round mô phỏng vòng xuyến trên nền vệ tinh EOX" /> |

*Hình mô phỏng. Cả hai mẫu dùng nền EOX và dữ liệu đường OpenStreetMap. Xem [nguồn dữ liệu, giới hạn và quyền riêng tư](docs/dan-duong.md). Chưa kiểm chứng đầy đủ các thao tác trên hai đồng hồ thật.*

## Thay đổi gần đây

- **1.2.2** thêm nút trả lời, nhận và từ chối trên bản sao thông báo Android nếu thông báo gốc hỗ trợ. Hai tùy chọn độc lập, mặc định tắt. Có thể thử bằng tin mẫu trước khi bật. RPK và ZAB giữ nguyên.

- **1.2.1** thêm bộ chọn mẫu trong mục thông báo và mở ứng dụng ghép đôi tương ứng. Lối tắt bản đồ giữ mẫu đã chọn. Màn hình chung dùng tên thiết bị, tên mẫu cụ thể chỉ xuất hiện trong danh sách và thông tin tương thích.
- **1.2.0** thêm chuyển thông báo Zalo, Messenger và cuộc gọi đến qua Mi Fitness. WristKit 1.2.0 có Hộp thư, bốn câu trả lời nhanh và xác nhận nhận hoặc từ chối cuộc gọi khi Android hỗ trợ. Mặc định tắt, điều khiển chỉ bật theo phiên. Chưa xác minh trên S5 Global thật. [Thiết lập Hộp thư](docs/thong-bao.md)
- **1.1.6** tích hợp sẵn Mochi 2.5. Nhấn giữ mặt chính trên S5 để chọn sau khi cài. Điểm thân thiết và khẩu phần lưu riêng theo mã mặt số. Giữ nguyên gấu trúc Mochi 1.10, RPK và ZAB.
- **1.1.5** thêm xem trước và lưu mức thu phóng cho từng mẫu đồng hồ trên Android. Xiaomi nhận mức mới khi cập nhật ảnh. Amazfit dùng mã WB4 trên ZAB 1.1.5 để chuyển tuyến và mức đã lưu. Các nút trên đồng hồ chỉ chỉnh tạm thời.
- **1.1.4** tự chỉnh tỉ lệ theo khoảng cách đến giao lộ, vòng xuyến và khúc cua. S5 tính cả độ trễ gửi ảnh. Điện thoại và Xiaomi có nền đường phố sáng, tối và tự động theo giờ. Trên Amazfit, chọn nền sáng, tối hoặc vệ tinh trong Zepp.
- **1.1.3** vẽ lại mũi tên rẽ phải trên S5 và thu gọn bảng tuyến Android. Nhấn **Chỉnh sửa** để đổi điểm đi hoặc phương tiện. Ứng dụng giảm cập nhật giao diện khi ẩn và hỗ trợ nhập camera tốc độ, đèn đỏ theo chiều đi. ZAB Amazfit vẫn là 1.1.1.
- **1.1.2** sửa căn tuyến và che mép ảnh khi xoay trên Xiaomi Watch S5. Mở **Bản đồ → Đồng hồ** để xem thời gian dựng ảnh và gửi qua Mi Fitness. Nếu đã đi ra ngoài vùng ảnh, S5 tạm hiện nét tuyến kèm **Chờ nền**. [Kiểm tra với tình huống rẽ vào Pasteur](docs/xiaomi.md#kiểm-tra-hướng-di-chuyển). Bản Amazfit vẫn là 1.1.1.

- **1.1.1** ghim vị trí vào tâm khi theo hướng đi trên Xiaomi, Amazfit và Android. S5 xoay ảnh đang xem trong lúc chờ ảnh mới, kể cả khi rẽ. [So sánh hai thời điểm](docs/xiaomi.md#kiểm-tra-hướng-di-chuyển).

- **1.1.0** thêm tìm mẫu đồng hồ, kiểm tra phản hồi trang WristKit qua Mi Fitness, tiết kiệm pin Xiaomi và bố cục Zepp OS cho 32 mẫu tròn hoặc chữ nhật. Các mẫu mới chưa được kiểm chứng trên phần cứng. [Xem phạm vi và kế hoạch](docs/lo-trinh.md).

- **1.0.0** gộp các hạng mục 0.26–0.30 cho Android và S5. Tìm tên không dấu trong mục đã lưu và gần đây, so sánh tuyến, thêm điểm đi qua, khóa tuyến, tải đường bộ Việt Nam và dẫn đường ngoại tuyến cho xe máy hoặc ô tô. S5 nhận sơ đồ trước ảnh chi tiết. Bản Zepp OS giữ phiên bản 0.23.0.

- **0.25.0** hỗ trợ chọn và giữ tuyến Google Routes trên S5. Mũi tên xoay theo góc của ảnh đang hiển thị, kể cả lúc truyền ảnh. Bản Cheetah giữ phiên bản 0.23.0.
- **0.24.0** sửa mũi tên lệch đường khi ảnh về chậm trên S5. Điện thoại dùng hướng đoạn đường ngay tại vị trí đã khớp. Bảng chỉ dẫn có dòng riêng cho thao tác và lối ra. Nhập điểm đi, điểm đến và các điểm dừng từ liên kết Google Maps. Bản Cheetah giữ phiên bản 0.23.0.
- **0.23.0** khôi phục khung ảnh cố định và dải chỉ dẫn gọn của S5 0.20.0. Điện thoại xử lý góc xoay trước khi gửi ảnh. Bản thử Cheetah Round có lớp vệ tinh EOX tùy chọn, mô phỏng riêng và mã WB3 cho tên đường, lối ra và thời gian ước tính.
- **0.22.0** phát hành APK, RPK và ZAB cùng nhau trên GitHub Releases. S5 dùng bảng đen cao hơn, tách số khỏi đơn vị, giữ mũi tên hướng lên khi dẫn đường và cập nhật ảnh sớm khi đổi hướng mạnh. Cheetah Round hiển thị chỉ dẫn và khoảng cách trên hai dòng lớn.

- **0.21.2 · Android** thêm hướng dẫn cài ngoại tuyến trong **Tiện ích** và **Bản đồ → Đồng hồ**. Mục **Tiện ích → WristKit** có liên kết tải RPK.
- **0.21.1 · Android và S5** gỡ bài học và lịch nhắc N5. Tab **Cá nhân** mở nhanh bộ sưu tập. Trên đồng hồ, **Điện thoại** nằm ở trang đầu theo bố cục mặc định.
- **0.21.0** thêm so sánh tuyến, mở S5 qua Mi Fitness, đổi hướng và chỉnh zoom ngay trên đồng hồ. Bản thử Cheetah Round 0.21.0 dùng Zepp OS riêng.

<img src="docs/setup/menu-0211.png" width="650" alt="Mô phỏng bố cục menu S5 và thanh điều hướng Android từ 0.21.1" />

*Menu và thanh điều hướng từ 0.21.1.*

## Hướng dẫn theo nhu cầu

- [Tìm đường, mô phỏng, Google Maps, rung và cảnh báo giao thông](docs/dan-duong.md)
- [Kết nối S5, AuthKey, cài RPK thủ công và đọc lỗi](docs/ket-noi-s5.md)
- [Mặt số Mochi, ví cá nhân, thông báo và ghi GPS độc lập trên S5](docs/tien-ich.md)
- [Kiến trúc, cách build, kiểm thử và phát hành](docs/phat-trien.md)
