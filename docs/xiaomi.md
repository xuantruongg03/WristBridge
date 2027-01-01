# Xiaomi Watch S5 · Cài WristKit và mở bản đồ

[Trang tải APK](../README.md) · [Mi Fitness trên Google Play](https://play.google.com/store/apps/details?id=com.xiaomi.wearable) · [Tải riêng WristKit.rpk](https://github.com/xuantruongg03/WristBridge/releases/latest/download/WristKit.rpk) · [Hướng dẫn tìm đường](dan-duong.md) · [Zalo, Messenger và cuộc gọi](thong-bao.md)

Hướng dẫn này áp dụng cho **Xiaomi Watch S5 46 mm Bluetooth Global** (`miwear.watch.p62g`). Firmware, thị trường và phiên bản Mi Fitness có thể ảnh hưởng đến khả năng cài ứng dụng. Với đồng hồ Xiaomi hoặc Redmi khác, hãy kiểm tra khả năng nhận thông báo trong Mi Fitness. Chưa xác nhận hỗ trợ RPK, XMS hoặc mặt số S5 trên các mẫu đó.

| Tình trạng | Việc cần làm |
| --- | --- |
| Lần đầu dùng S5 với WristBridge | Làm các bước 1 đến 3 bên dưới |
| Chỉ cần thao tác ngay trên thông báo | Cập nhật APK 1.2.2. [Thử trả lời và thử nút gọi](thong-bao.md). Không cần mở WristKit hay cập nhật RPK |
| Đang dùng WristKit 1.2.0 | Giữ nguyên nếu đã dùng được Hộp thư |
| Đang dùng WristKit cũ hơn 1.2.0 | Chỉ làm bước 2 nếu muốn dùng Hộp thư trong WristKit hoặc cập nhật tính năng khác trên đồng hồ |
| Đã có WristKit 1.2.1, mã 37 | Kiểm tra WristBridge 1.2.1 trở lên trên điện thoại. [Bật thông báo và Hộp thư](thong-bao.md) hoặc đến bước 3 để dẫn đường |
| Vẫn thấy ô Học N5 trên S5 hoặc thiếu nút zoom | Kiểm tra gói trên đồng hồ, cập nhật theo bước 2 rồi đóng và mở lại WristKit |
| Đã có bản mới hơn | Giữ nguyên. Tránh gỡ ứng dụng để bảo toàn dữ liệu |

Để khỏi chỉnh lại sau mỗi lần đi, vào **Bản đồ → Đồng hồ → Thu phóng mặc định** trên điện thoại. Thử **1,4×** rồi bấm **Lưu mặc định**. Chọn **1×** và lưu để trở về tự động. [So sánh các mức trên cùng giao lộ](dan-duong.md#thu-phóng-mặc-định).

## 1. Chuẩn bị điện thoại và đồng hồ

1. Cài hoặc cập nhật WristBridge trên Android 8 trở lên. Mở **Tiện ích → Hướng dẫn cài đồng hồ → Đổi → Xiaomi Watch S5** để đọc các bước ngay trong app.
2. Ghép S5 với Mi Fitness và đợi đồng bộ. Nếu đã dùng Mi Fitness, giữ nguyên liên kết. Bật Bluetooth và cấp quyền **Thiết bị ở gần** cho WristBridge nếu Android hỏi.
3. Trong tab **Đồng hồ**, chọn đúng S5 theo tên và đuôi địa chỉ Bluetooth. Nếu chưa lưu khóa của thiết bị, chạm **Nhập AuthKey** và mở hướng dẫn trong hộp thoại. Chỉ dùng khóa của chính đồng hồ đó. Xem [cách nhập khóa](ket-noi-s5.md#nhập-và-thay-authkey) nếu cần. Không gửi khóa hoặc nhật ký cho người khác.

## 2. Cài lần đầu hoặc cập nhật RPK

1. Mở **Đồng hồ → WristKit → Cài / cập nhật WristKit**. Tệp RPK đã có sẵn trong APK. Xác nhận đúng thiết bị rồi bấm **Kiểm tra và cài**.
2. WristBridge dùng Bluetooth trực tiếp để kiểm tra phiên bản, cài nếu thiếu hoặc cập nhật tại chỗ. Bản bằng hoặc mới hơn sẽ được giữ lại. Chờ thông báo kết quả, kể cả khi tiến độ truyền đã đạt 100%. Nếu S5 hỏi, kiểm tra tên ứng dụng rồi xác nhận.
3. Nếu báo kênh Bluetooth bận, dừng phiên truyền khác trước khi thử lại. Chỉ tạm ngắt kết nối Mi Fitness nếu có xung đột. Giữ nguyên ghép đôi. Xem [xử lý xung đột kết nối](ket-noi-s5.md#nếu-mi-fitness-và-wristbridge-cùng-kết-nối-s5).
4. Khi xong, kết thúc phiên Bluetooth trực tiếp nếu còn mở. Nếu từng tắt quyền Bluetooth của Mi Fitness, cấp lại quyền rồi mở Mi Fitness và đợi S5 kết nối.

**Cài thủ công khi thật sự cần**. Dùng liên kết RPK ở đầu trang hoặc vào **Tiện ích → WristKit → Tải WristKit mới nhất từ GitHub**. Sau khi chọn S5, bấm **Chọn tệp RPK đã tải**, kiểm tra phiên bản, tên gói và mã băm rồi thực hiện [quy trình gửi tệp](ket-noi-s5.md#gửi-và-cài-rpk). Bản XMS dùng gói `io.github.xuantruongg03.wristbridge` cùng chứng thư với APK. Bản thử `vn.wristkit.preview` và các bản cũ `vn.wristkit.tools` có vùng dữ liệu riêng.

## 3. Mở bản đồ hằng ngày

1. Giữ Mi Fitness kết nối. Trong WristBridge chọn **Đồng hồ → Mở bản đồ trên đồng hồ**. Lần đầu chọn đúng S5 và chấp nhận quyền quản lý thiết bị khi được hỏi. Lần sau, nếu chỉ có đúng đồng hồ đã chọn, WristBridge sẽ yêu cầu mở bản đồ trực tiếp.
2. Nếu đồng hồ vẫn ở mặt chính, mở **WristKit → Bản đồ** trên S5. Trên điện thoại vào **Bản đồ → Đồng hồ → Xiaomi Watch S5** và chọn **Mở trên đồng hồ qua Mi Fitness** nếu chưa kết nối. Khi đã kết nối, chọn **3 s**, **5 s** hoặc **10 s**. Mục **Tắt** dừng truyền ảnh.
3. Để kiểm tra tại chỗ, đóng bảng Đồng hồ và chạm **Thử tuyến TP.HCM · Không cần GPS** khi chưa chọn điểm đi hoặc đích. Cần mạng để lấy tuyến. Khi đã xác định hướng đi, mũi tên trắng chỉ lên và bản đồ xoay phía dưới. Bảng dưới có dòng chữ xanh cho thao tác, biểu tượng vàng và khoảng cách lớn. Biểu tượng trắng cạnh chữ “rồi” báo lần rẽ kế tiếp. Khi có số lối ra vòng xuyến, đồng hồ ghi rõ **LỐI RA 2** hoặc số tương ứng. Mô phỏng luôn im lặng.
4. Chạm bản đồ trên S5 để mở **+ / −** và chế độ hướng. Chạm hệ số để về **Tự động**. Chạm **Theo hướng đi** để tạm xem theo hướng Bắc. Điện thoại dựng lại ảnh nên cần chờ một lượt truyền qua Mi Fitness. Khi đóng bằng cách chạm vùng trống hoặc khi xuất hiện chỉ dẫn mới, đồng hồ trở về hướng di chuyển.
5. Khi đi thật, thoát mô phỏng, chọn đích, phương tiện và bấm **Bắt đầu**. Cấp vị trí chính xác và bật thông báo. Chờ GPS cập nhật trên S5 trước khi khóa điện thoại. Giữ trang bản đồ trên S5 và ứng dụng Mi Fitness hoạt động. Bấm **Dừng** khi kết thúc.

| Dẫn đường | Chạm bản đồ để chỉnh |
| --- | --- |
| <img src="setup/s5-turn.png" width="280" alt="Mô phỏng S5 hiển thị lối ra 2 sau 130 m" /> | <img src="setup/s5-zoom.png" width="280" alt="Mô phỏng các nút thu phóng và đổi hướng" /> |

*Ảnh minh họa từ giao diện mô phỏng. Số liệu tốc độ và giới hạn trong hình chỉ dùng để thử bố cục.*

## Rẽ phải trên S5

<img src="setup/s5-right.png" width="260" alt="Mô phỏng mũi tên rẽ phải màu vàng cạnh số 475 m và tên đường phía dưới" />

Trên WristKit 1.1.3, mũi tên vàng chỉ thao tác sắp tới. Mũi tên trắng ở tâm chỉ hướng đi hiện tại. Ảnh minh họa dựng từ giao diện RPK đã ký với chỉ dẫn và nền bản đồ mẫu. Đây là kiểm tra bố cục, chưa đo trên thiết bị thật.

Nếu mũi tên vàng vẫn bị cắt, kiểm tra **WristKit 1.1.3, mã 35 trở lên** ngay trên S5. Chỉ cập nhật APK sẽ giữ giao diện cũ trên đồng hồ. Xem [cách thêm camera và kiểm tra chạy nền](dan-duong.md#camera-và-chạy-nền).

## Kiểm tra hướng di chuyển

| Đang chờ ảnh mới | Ảnh mới khớp hướng |
| --- | --- |
| <img src="setup/s5-wait.png" width="300" alt="Mũi tên thẳng đứng trên tuyến khi đang đợi ảnh" /> | <img src="setup/s5-le-duan.png" width="300" alt="Mũi tên và đường cùng hướng lên" /> |

Hai ảnh mô phỏng cùng một vị trí, còn 291 m đến chỗ rẽ vào Lê Duẩn. Bên trái, đồng hồ vẫn đang dùng ảnh nhận trước khi đổi hướng. Bên phải, ảnh mới đã tới. Trong cả hai trường hợp, tâm mũi tên trắng trùng với tâm màn hình, đầu mũi tên hướng lên trên tuyến xanh. Mũi tên vàng báo thao tác sắp tới.

| Còn 477 m | Còn 214 m, vẫn dùng ảnh cũ | Còn 214 m, nhận ảnh mới |
| --- | --- | --- |
| <img src="setup/pasteur-477.png" width="250" alt="Mũi tên giữa đường Lý Tự Trọng" /> | <img src="setup/pasteur-214.png" width="250" alt="Khung đã xoay 12 độ, không lộ mép trên" /> | <img src="setup/pasteur-fresh.png" width="250" alt="Cùng vị trí trên ảnh vừa cập nhật" /> |

Mô phỏng ở 5×, tuyến từ Chợ Bến Thành tới Thảo Cầm Viên. Ở hai mốc đầu, ứng dụng dùng lại cùng một ảnh. Kiểm tra nét xanh đi qua mũi tên trắng ngay cả khi chuyển hướng. Thời gian giữ ảnh trong bài thử được đặt trước, không đo trên đồng hồ thật. Tuyến mẫu có thể thay đổi theo nguồn tìm đường.

**Khi truyền chậm** · Từ 1.1.2, S5 dịch ảnh để vị trí nằm giữa khung, rồi xoay khung quanh tâm cố định. Gần mép, đồng hồ phóng tạm ảnh đang có nên ảnh có thể hơi mềm. Nếu ảnh quá cũ, S5 ghi **Chờ nền** và chỉ vẽ phần tuyến trước mặt khi còn dữ liệu dẫn đường đáng tin cậy. Hết vùng ảnh hoặc thiếu hướng, ứng dụng không tự kéo vị trí về tuyến. Nếu thiếu hướng, vị trí là chấm xanh. Nếu thiếu vị trí mới trong 12 giây, dấu vị trí biến mất.

**Đo thời gian thực tế** · Trong mô phỏng hoặc dẫn đường, mở **Bản đồ → Đồng hồ** trên Android sau khi nhận ảnh chi tiết. Xem dòng **Ảnh gần nhất** dưới trạng thái kết nối.

- **Dựng** đo từ lúc yêu cầu ảnh đến khi nén xong, gồm cả chờ dữ liệu bản đồ.
- **Gửi** đo từ lúc bắt đầu truyền đến khi WristKit xác nhận đã ghi xong ảnh qua Mi Fitness. Khoảng này gồm cả chờ phản hồi từng gói và không đo lúc màn hình vẽ xong.
- **Đã bỏ ảnh cũ** xuất hiện khi ảnh không còn khớp vùng nhìn, mức zoom hoặc thời hạn sử dụng. **Chưa xác nhận** hiển thị thời gian chờ nếu chưa có phản hồi cuối cùng.

Chu kỳ 3 giây là nhịp yêu cầu, không bảo đảm mỗi ảnh mất đúng 3 giây. Điện thoại điều chỉnh vùng ảnh kế tiếp theo tốc độ di chuyển và thời gian truyền gần đây. Trên tuyến có mạng yếu, thử tải trước bản đồ EOX trước khi đi.

Ảnh mô phỏng dùng nguồn EOX. [Cách chọn và giữ tuyến Google Routes](dan-duong.md#google-routes).

Khi dùng **Bắt đầu**, có thể khóa màn hình sau khi thấy thông báo **WristBridge · GPS → Xiaomi** và vị trí trên đồng hồ. Cho phép WristBridge và Mi Fitness chạy nền, giữ Internet cùng Bluetooth và tránh vuốt bỏ WristBridge khỏi danh sách ứng dụng gần đây. Mô phỏng trên Android dừng khi rời màn hình thử. Việc duy trì màn hình đồng hồ khi ngủ còn tùy firmware.

## Thử Xiaomi khác

1. Ghép thiết bị trong **Mi Fitness**. Mở **Bản đồ → Đồng hồ → Đổi**, chọn Watch S4, S4 41 mm, S4 Sport, S3, Redmi Watch 5 hoặc Xiaomi Vela khác. Tên mẫu dùng để chọn hướng dẫn và thao tác. Luôn xác nhận đúng thiết bị trong danh sách của Mi Fitness.
2. Nếu đã có WristKit tương thích, chạm **Kiểm tra XMS và mở bản đồ**. Cấp quyền khi được hỏi. WristBridge kiểm tra ứng dụng trên thiết bị và chờ trang bản đồ trả lời. Nếu chưa phản hồi, mở Bản đồ trong WristKit rồi thử lại. Thử nhận ảnh với **Mô phỏng** trước khi đi thật.
3. Nếu không có XMS hoặc không có WristKit phù hợp, bật thông báo WristBridge trong Mi Fitness và bấm **Thử thông báo đồng hồ**. Không chọn giả S5, không dùng mặt số hay bộ cài Bluetooth S5. Khả năng cài ứng dụng phụ thuộc firmware, khu vực và mẫu.
4. Muốn hạn chế truyền ảnh, để **Tiết kiệm pin đồng hồ** bật. Tùy chọn này cũng áp dụng cho S5. [Chi tiết về chu kỳ ảnh và hoạt động khi ẩn trang](lo-trinh.md#tiết-kiệm-pin).

## Xử lý nhanh

| Hiện tượng | Kiểm tra |
| --- | --- |
| Không nhìn rõ ngã ba, ngã tư hoặc khúc cua | Trên điện thoại chọn [Đường phố sáng hoặc tối](dan-duong.md#nền-bản-đồ) và **Gọn**. Trên S5, chạm bản đồ rồi chạm hệ số giữa **−** và **+** để khôi phục mức tự động. Nhấn **+** nếu muốn xem gần hơn. |
| Ảnh chỉ còn một dải ở trên hoặc mũi tên lệch xa tuyến | Cập nhật APK và WristKit lên 1.2.0 hoặc mới hơn. Đóng trang Bản đồ trên S5 rồi mở lại, chạy thử tuyến mẫu ở chu kỳ 3 giây. Kiểm tra đã đóng bảng thu phóng, nhất là khi vừa bật Cố định Bắc. |
| Tên đường, quãng đường hoặc số phút quá tối | Cài lại từ APK 1.1.5 và kiểm tra WristKit mã 35. Nếu nguồn không có tên đường, S5 chỉ hiển thị chỉ dẫn có sẵn. |
| Chỉ thấy nền tối khi xuất phát | Mở Bản đồ trong WristKit và kiểm tra chu kỳ ảnh 3, 5 hoặc 10 giây. Khi có vị trí, S5 nhận sơ đồ trước rồi đến ảnh chi tiết. Nếu chỉ dẫn cũng không xuất hiện, kiểm tra kết nối Mi Fitness. Thử mô phỏng để tách lỗi GPS khỏi lỗi truyền. |
| Vẫn thấy giao diện cũ hoặc khoảng cách bị cắt | Kiểm tra phiên bản trên **đồng hồ**. Làm bước 2, đợi xác nhận cài thành công, sau đó đóng và mở lại WristKit. Không cần gỡ ứng dụng. |
| Không thấy S5 trong WristBridge | Xác nhận đúng thiết bị đã ghép, bật Bluetooth, cấp quyền Thiết bị ở gần và làm mới danh sách. |
| Kết nối trực tiếp bị lỗi trước khi xác thực | Kiểm tra kênh Bluetooth đang bận. Lỗi trước bước xác thực chưa chứng minh khóa sai. |
| Đã cài nhưng Mi Fitness không thấy ứng dụng | Kiểm tra Mi Fitness đang đồng bộ, đúng bản WristKit đã ký, đúng S5 và đã đóng kết nối trực tiếp. |
| Chỉ thấy thông báo, thiếu nền bản đồ | Kiểm tra chế độ **Theo chỉ dẫn Google Maps**, chu kỳ gửi ảnh, mạng và màn hình WristKit. Muốn xem ảnh trực tiếp, dùng tuyến trong WristBridge. |
| Khóa điện thoại thì mô phỏng ngừng | Mô phỏng chỉ chạy khi màn hình thử đang mở. Với dẫn đường thật, kiểm tra GPS, thông báo đang dẫn đường và giới hạn pin cho cả WristBridge lẫn Mi Fitness. |
| Không rung | Vào **Bản đồ → Đồng hồ → Xiaomi Watch S5**, bật **Rung theo hướng rẽ**. Dừng mô phỏng hoặc dẫn đường trước khi chọn **Thử từng kiểu rung trên S5**. Kiểm tra chế độ im lặng của đồng hồ. |

**Vì sao chỉ lúc cài mới có thể phải ngắt Mi Fitness?** SDK XMS hiện tại kiểm tra và mở ứng dụng đã cài, đồng thời chuyển ảnh và chỉ dẫn. Gửi gói cài dùng kênh Bluetooth trực tiếp khác. Sau khi cài xong, các lần đi đường bình thường chỉ cần Mi Fitness.

[Tra lỗi nâng cao và AuthKey](ket-noi-s5.md) · [Mặt số và ví cá nhân](tien-ich.md) · [Hướng dẫn Amazfit](../cheetah/README.md)
