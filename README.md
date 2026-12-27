<img src="docs/wristbridge.svg" width="80" height="80" alt="WristBridge" />

# WristBridge 0.21.2 · Android 8 trở lên

Tìm đường trên điện thoại, xem bản đồ trên **Xiaomi Watch S5** hoặc nhận chỉ dẫn và chuyển tuyến sang **Amazfit Cheetah Round**. Nếu mới cài, hãy tải APK trước rồi chọn hướng dẫn dành cho đồng hồ của bạn.

**[Tải APK đã ký · Build 55](https://github.com/xuantruongg03/WristBridge/actions/runs/52114429640/artifacts/17977338998)** · [Trang build 55](https://github.com/xuantruongg03/WristBridge/actions/runs/52114429640) · [Các bản Android mới nhất](https://github.com/xuantruongg03/WristBridge/actions/workflows/android.yml)

> GitHub yêu cầu đăng nhập để tải APK từ Actions. Build 55 được lưu đến **26/01/2027** theo hạn hiện tại. Nếu link hết hạn, mở **Các bản Android mới nhất**, chọn lần chạy thành công trên `main` có liên kết **Tải WristBridge…apk** trong **Summary** hoặc **Artifacts**. Nếu chưa có tệp còn hạn, chủ repo có thể chạy lại **Android APK → Run workflow** trên `main`.

## Chọn đúng đồng hồ

| Thiết bị | Ứng dụng ghép đôi | Cách bắt đầu |
| --- | --- | --- |
| [Xiaomi Watch S5 46 mm Bluetooth Global](docs/xiaomi.md) | [Mi Fitness](https://play.google.com/store/apps/details?id=com.xiaomi.wearable) | Cài WristKit từ APK một lần. Sau đó mở bản đồ qua Mi Fitness. |
| [Amazfit Cheetah Round](cheetah/README.md) | [Zepp](https://play.google.com/store/apps/details?id=com.huami.watch.hmwatchmanager) | Bật thông báo hoặc nhập GPX. Có thêm bản thử Zepp OS với nét tuyến và GPS. |
| Mẫu Xiaomi, Redmi hoặc Amazfit khác | Ứng dụng ghép đôi của mẫu đó | Kiểm tra khả năng chuyển thông báo và nhập tuyến trước. Chưa xác nhận gói S5 hoặc Cheetah dùng được trên mẫu khác. |

## Tải đúng tệp

| Tệp | Dùng ở đâu |
| --- | --- |
| [WristBridge 0.21.2 · APK build 55](https://github.com/xuantruongg03/WristBridge/actions/runs/52114429640/artifacts/17977338998) | Cài trên điện thoại Android. Đã có sẵn RPK cho S5. |
| [WristKit 0.21.1 · RPK mã 26](https://raw.githubusercontent.com/xuantruongg03/WristBridge/34ffa3fba777e933054cf1115fdbf35cd347a36d/app/src/main/assets/watch/WristKit.rpk) | Tệp riêng đã ký cho S5. Chỉ cần tải nếu bạn chọn cài thủ công qua WristBridge. |
| [WristBridge Cheetah Round 0.21.0 · ZAB mã 3](https://raw.githubusercontent.com/xuantruongg03/WristBridge/main/cheetah/downloads/WristBridge-Cheetah-Round-0.21.0.zab) | Gói phát triển Zepp OS. Để thử trên đồng hồ, xem [cách tạo và quét QR bằng Zeus](cheetah/README.md#cài-thử-bằng-zeus). |

[Đối chiếu SHA-256 của ba tệp](docs/SHA256SUMS.txt) · [Chữ ký APK và cách cập nhật](docs/signing.md#chuyển-từ-apk-cũ)

## Cài trên Android

1. Mở tệp `WristBridge-0.21.2-build55.apk` trên điện thoại. Nếu Android yêu cầu, cho phép trình duyệt hoặc trình quản lý tệp **Cài ứng dụng không rõ nguồn gốc** với tệp bạn đã kiểm tra. Có thể tắt lại quyền sau khi cài.
2. Chọn **Cài đặt** hoặc **Cập nhật**. Nếu Android yêu cầu gỡ bản đang dùng, hãy dừng và kiểm tra chữ ký trước. Gỡ ứng dụng hoặc xóa dữ liệu có thể làm mất khóa thiết bị và dữ liệu đã lưu.
3. Mở **Tiện ích → Hướng dẫn cài đồng hồ**. Chọn Xiaomi hoặc Amazfit. Có thể đọc hướng dẫn ngay cả khi chưa ghép đồng hồ và chưa có mạng.
4. Cấp quyền theo tính năng bạn dùng. Bluetooth và **Thiết bị ở gần** phục vụ kết nối trực tiếp với S5. GPS chính xác dùng khi lấy vị trí hoặc dẫn đường thật. Bật thông báo để nhận chỉ dẫn khi điện thoại khóa. Bạn có thể thử một tuyến mẫu mà không cần cấp GPS.

### Xiaomi Watch S5

- **Cài lần đầu**. Ghép S5 trong Mi Fitness. Tại **Đồng hồ**, chọn đúng S5, đọc hướng dẫn trong **Nhập AuthKey** nếu chưa lưu khóa. Chọn **Cài / cập nhật WristKit → Kiểm tra và cài**. Giữ kín khóa và nhật ký. Chờ đồng hồ xác nhận hoàn tất.
- **Dùng hằng ngày**. Khi kết nối trực tiếp đã đóng, chờ Mi Fitness đồng bộ rồi chọn **Đồng hồ → Mở bản đồ S5 qua Mi Fitness**. Nếu đã có WristKit 0.21.1 trên S5, bản Android này không yêu cầu cài lại RPK.
- **Chỉnh bản đồ**. Chạm bản đồ trên S5 để đổi giữa **Theo hướng đi** và **Cố định Bắc**. Dùng **+ / −** để chỉnh 0,5× đến 2×. Chạm hệ số để về tự động.

[Hướng dẫn S5 từng bước, kèm ảnh và xử lý sự cố](docs/xiaomi.md)

### Amazfit Cheetah Round

- **Nhận chỉ dẫn**. Ghép đồng hồ trong Zepp, bật chuyển thông báo của WristBridge. Vào **Bản đồ → Đồng hồ → Amazfit Cheetah Round → Thử thông báo đồng hồ**.
- **Chuyển GPX**. Tìm tuyến trước, chọn **Chia sẻ tuyến với Zepp** hoặc **Lưu GPX** rồi nhập trong Zepp và gửi sang thiết bị nếu được hỗ trợ.
- **Thử ứng dụng Zepp OS**. Bản thử có nét tuyến, vị trí GPS, hướng và zoom. Sau khi cài bằng Zeus, chọn **Sao chép WB2 và mở Zepp**, dán mã vào cài đặt WristBridge rồi mở lại ứng dụng trên đồng hồ. Bản thử chưa có nền vệ tinh trực tiếp.

[Hướng dẫn Amazfit và bản thử Zepp OS](cheetah/README.md)

## Thử tìm đường và bắt đầu

1. Mở **Bản đồ** ở giữa thanh dưới. Nhập tên, tọa độ hoặc chia sẻ một địa điểm từ Google Maps sang WristBridge. Chọn đúng phương tiện. Nếu muốn mô phỏng ngay, để trống cả hai điểm rồi chọn **Thử tuyến TP.HCM · Không cần GPS**.
2. Với Valhalla hoặc OSRM, ứng dụng so sánh tối đa ba tuyến phù hợp khi máy chủ có lựa chọn. Chọn **Ưu tiên ngắn** hoặc **Ưu tiên nhanh**. Tuyến tính từ điểm đến chia sẻ có thể khác Google Maps.
3. Trên S5, chọn chu kỳ gửi ảnh **3 s**, **5 s** hoặc **10 s** trong mục **Đồng hồ**. Dùng **Mô phỏng** để thử khi dừng. Muốn đi thật, chọn điểm xuất phát thực tế và bấm **Bắt đầu**. Đợi GPS cập nhật trước khi khóa điện thoại. Kết thúc bằng **Dừng**.
4. Nếu chỉ muốn đọc các bước rẽ của Google Maps trên S5, dùng **Theo chỉ dẫn Google Maps**. Chế độ này đọc thông báo. Tùy chọn nền vệ tinh Google Maps dùng Map Tiles API riêng và có thể phát sinh chi phí.

| Xiaomi · Hướng rẽ | Xiaomi · Thu phóng | Amazfit · Bản thử |
| --- | --- | --- |
| <img src="docs/setup/s5-turn.png" width="255" alt="S5 báo rẽ trái sau 1 km" /> | <img src="docs/setup/s5-zoom.png" width="255" alt="Đổi hướng và thu phóng trên S5" /> | <img src="docs/setup/cheetah.png" width="255" alt="Cheetah Round hiển thị nét tuyến và khoảng cách tới lần rẽ" /> |

*Hình mô phỏng. Mẫu S5 dùng nền EOX và dữ liệu đường OpenStreetMap. Xem [nguồn dữ liệu, giới hạn và quyền riêng tư](docs/dan-duong.md). Chưa kiểm chứng đầy đủ các thao tác trên hai đồng hồ thật.*

## Thay đổi gần đây

- **0.21.2 · Android** thêm hướng dẫn cài ngoại tuyến trong **Tiện ích** và **Bản đồ → Đồng hồ**. Mục **Tiện ích → WristKit** có liên kết công khai tải đúng RPK đi kèm.
- **0.21.1 · Android và S5** gỡ bài học và lịch nhắc N5. Tab **Cá nhân** mở nhanh bộ sưu tập. Trên đồng hồ, **Điện thoại** nằm ở trang đầu theo bố cục mặc định.
- **0.21.0** thêm so sánh tuyến, mở S5 qua Mi Fitness, đổi hướng và chỉnh zoom ngay trên đồng hồ. Bản thử Cheetah Round 0.21.0 dùng Zepp OS riêng.

<img src="docs/setup/menu-0211.png" width="650" alt="Mô phỏng bố cục menu S5 và thanh điều hướng Android từ 0.21.1" />

*Bố cục từ 0.21.1 vẫn được sử dụng trong 0.21.2.*

## Hướng dẫn theo nhu cầu

- [Tìm đường, mô phỏng, Google Maps, rung và cảnh báo giao thông](docs/dan-duong.md)
- [Kết nối S5, AuthKey, cài RPK thủ công và đọc lỗi](docs/ket-noi-s5.md)
- [Mặt số Mochi, ví cá nhân, thông báo và ghi GPS độc lập trên S5](docs/tien-ich.md)
- [Kiến trúc, cách build, kiểm thử và phát hành](docs/phat-trien.md)
