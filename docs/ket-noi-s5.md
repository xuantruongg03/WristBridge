# Kết nối và xử lý sự cố trên Xiaomi Watch S5

[Tải và cài trên Android](../README.md) · [Xiaomi Watch S5](xiaomi.md) · [Amazfit Cheetah Round](../cheetah/README.md)

Để cài lần đầu, hãy làm theo [hướng dẫn nhanh cho S5](xiaomi.md). Các bước dưới đây dành cho kết nối Bluetooth trực tiếp khi cài ứng dụng hoặc mặt số. Khi mở bản đồ hằng ngày, hãy để Mi Fitness kết nối.

## Nhập và thay AuthKey

Cài đè bản cùng chữ ký để giữ khóa đã lưu. Nếu chưa có khóa, bật Bluetooth, cấp quyền **Thiết bị ở gần** và chọn đồng hồ đã ghép đôi. Trong **Đồng hồ → Nhập AuthKey**, kiểm tra tên và đuôi địa chỉ, nhập hoặc dán khóa của bạn rồi bấm **Lưu khóa**. Ứng dụng nhận đúng 32 ký tự hex (0–9, A–F), có thể thêm tiền tố `0x` hoặc phân cách các cặp bằng khoảng trắng, dấu gạch ngang hay hai chấm.

Để thay, kết thúc phiên đang mở rồi vào **Tiện ích → Thiết bị và kết nối → Thay AuthKey**. Xác nhận đúng thiết bị trước khi thay. Không cần xóa khóa cũ. Hộp thoại che ký tự, chặn chụp màn hình và xóa bản nháp khi ứng dụng vào nền. ZIP Mi Fitness chỉ dùng để đối chiếu thiết bị.

## Cách lấy AuthKey từ log Xiaomi của chính bạn

Bạn có thể đọc hướng dẫn ngay trong **Đồng hồ → Nhập AuthKey → Cách lấy AuthKey từ log Xiaomi** hoặc trong **Thiết bị và kết nối → AuthKey**.

1. Đồng bộ S5 trong Mi Fitness. Vào **Hồ sơ → Giới thiệu ứng dụng**, chạm logo ít nhất 5 lần. Tùy bản Mi Fitness, tìm ZIP mới nhất trong thư mục **Download/wearablelog** hoặc **wearablelog**. Một số phiên bản có thể không xuất log hoặc ẩn khóa.
2. Giải nén trên máy của bạn. Mở `XiaomiFit.main.log` bằng trình đọc văn bản ngoại tuyến. Tìm `miwear.watch.p62g` cho S5 46 mm Global. Đối chiếu tên và đuôi địa chỉ Bluetooth trong cùng bản ghi `device`. Nếu thiếu bản ghi, kiểm tra `XiaomiFit.device.log` hoặc bản `.bak.1`.
3. Kiểm tra `detail.authKey`. Nếu giá trị là `null`, tên trường tùy bản Mi Fitness. Với dạng log S5 có cả `token` và `encryptKey` trong cùng `detail`, chỉ dùng khi cả hai trùng nhau và đủ 32 ký tự hex. Không dùng `beaconKey` hay `irqKey`. Nếu khóa bị che, các giá trị khác nhau hoặc có nhiều thiết bị cùng đuôi, giữ khóa hiện tại và đồng bộ lại.
4. Chỉ dán giá trị khóa vào ô nhập bảo mật, bỏ dấu ngoặc kép. Lưu và bấm **Kết nối và đọc ứng dụng** để xác thực. Độ dài hợp lệ chưa đảm bảo đúng khóa. ZIP trong phần thiết bị chỉ đối chiếu thông tin, không tự điền ô khóa.
5. Xóa nội dung đã sao chép và bản log sau khi dùng. Không chia sẻ khóa, ảnh có khóa hoặc ZIP. Không cần xóa dữ liệu Mi Fitness hoặc hủy ghép đôi.

Tham khảo [cách xuất ZIP của Notify](https://forum.mibandnotify.com/discussion/20139/how-to-get-your-xiaomi-auth-key-code) và [khác biệt theo phiên bản Mi Fitness trong tài liệu Gadgetbridge](https://gadgetbridge.org/basics/pairing/huami-xiaomi-server/#mi-fitness-mi-health-xiaomi-wear).


**Đã lưu** xác nhận có thể giải mã khóa trên máy. Bấm **Kết nối và đọc ứng dụng** để kiểm tra đồng hồ chấp nhận khóa. Thay khóa không tự kết nối hoặc gửi lại tệp. Giữ nguyên ghép đôi và dữ liệu Mi Fitness.


**Mức kiểm chứng.** Nhật ký Build 21 trên S5 Global `miwear.watch.p62g` cho thấy SPP 3, L1, xác thực, đọc danh sách và cài RPK thành công. Đồng hồ đã giữ 122.776 byte, xác nhận đủ 45 phần còn lại và báo cài thành công sau khoảng 32 giây tính từ khi bắt đầu. Nhật ký này không ghi các lần mở kênh thất bại trước đó. Đã thử tình huống mất kết quả cài đặt với đồng hồ mô phỏng và tệp WristKit 0.7.0. Cần kiểm tra lại trên S5 thật.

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
