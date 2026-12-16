# Thiết lập ký APK bằng trình duyệt

**Chỉ làm một lần cho repo xuantruongg03/WristBridge.** Không dùng AuthKey, mật khẩu Xiaomi, mật khẩu GitHub hay token để tạo khóa ký. Người giữ khóa riêng có thể ký bản cập nhật ứng dụng, vì vậy chỉ dùng thiết bị tin cậy.

## Tạo và lưu khóa

1. Mở [tools/signing.html](https://github.com/xuantruongg03/WristBridge/blob/main/tools/signing.html), chọn **Download raw file** (biểu tượng tải) và mở tệp HTML vừa tải bằng trình duyệt. Trên điện thoại, dùng mục **Tệp đã tải xuống**. Nếu trình xem tệp không chạy được Web Crypto, mở bằng Chrome hoặc Edge trên máy tính. Không dán mã vào console hay trang web bên thứ ba.
2. Đặt mật khẩu riêng đủ mạnh, tối thiểu 14 ký tự, rồi chọn **Tạo khóa và tải bản sao mã hóa**. Kiểm tra đã có tệp `.wbsign`, lưu bản sao ngoại tuyến an toàn và cất mật khẩu riêng trong trình quản lý mật khẩu. Có thể kiểm tra bằng cách mở lại công cụ ở tab khác, chọn **Đã có khóa?** và đối chiếu dấu vân tay. Chỉ tải bản sao mã hóa xuống thiết bị của bạn, không đẩy vào repo.
3. Mở [New repository secret](https://github.com/xuantruongg03/WristBridge/settings/secrets/actions/new). Điền tên `WRISTBRIDGE_SIGNING`, quay lại công cụ bấm **Sao chép giá trị bí mật**, dán vào **Secret** và chọn **Add secret**. Không dán giá trị này vào Variables, mã nguồn, báo cáo hay chat.
4. Mở [New repository variable](https://github.com/xuantruongg03/WristBridge/settings/variables/actions/new). Điền tên `WRISTBRIDGE_CERT_SHA256`, dán **SHA-256 công khai** gồm 64 ký tự vào **Value** và chọn **Add variable**. Nếu trình duyệt chặn sao chép, chọn văn bản trong ô vừa hiện rồi sao chép thủ công. Xóa khóa bí mật khỏi lịch sử clipboard và đóng trang tạo khóa sau khi lưu.
5. Vào [Actions → Android APK](https://github.com/xuantruongg03/WristBridge/actions/workflows/android.yml) → **Run workflow** → **main** → **Run workflow**. Kiểm tra **SHA-256 chứng chỉ ký** ở Summary trùng với công cụ, tải APK từ liên kết ở đó. SHA-256 của *tệp APK* thay đổi theo bản build. Có thể chạy thêm một lần để kiểm tra Android hiện **Cập nhật**.

Nếu GitHub thay đổi đường dẫn, các mục nằm trong **Settings → Secrets and variables → Actions → Secrets / Variables** của repo. Chỉ chủ repo hoặc người được cấp quyền quản lý tương ứng mới lưu được. Nếu đã có khóa, hãy khôi phục từ bản sao, đừng tạo khóa mới để thay thế.

## Chuyển từ APK cũ

Các APK thử nghiệm đến lần chạy [0.3.1 số 6](https://github.com/xuantruongg03/WristBridge/actions/runs/49768865218) dùng khóa debug tạm thời của từng máy build. Workflow cũ chỉ lưu APK, không lưu khóa riêng. Android không chấp nhận cài đè bằng khóa khác.

- **Chưa gỡ bản cũ** cho đến khi có APK ký cố định và chắc chắn có thể nhập lại AuthKey nếu đã lưu. Không cần AuthKey để thử Hello. Bản 0.4.0 cần AuthKey để mở phiên cài RPK. Khi chuyển sang khóa mới, chỉ gỡ WristBridge một lần và cài bản mới. Gỡ app sẽ xóa dữ liệu riêng cùng khóa Android Keystore của WristBridge.
- Các lần sau, chọn **Cập nhật** trên cùng điện thoại, cùng hồ sơ Android. Ứng dụng giữ nguyên package và nơi lưu AuthKey. Không xóa dữ liệu, không gỡ Mi Fitness hay Notify, không hủy ghép đôi đồng hồ.
- Nếu một bản sau yêu cầu gỡ ứng dụng, dừng lại. Kiểm tra đúng APK của `main`, so sánh dấu vân tay **chứng chỉ ký** với lần cài trước và kiểm tra số build. Không đổi dấu vân tay chỉ để vượt qua lỗi.

## Kiểm soát trên CI và khôi phục

- `applicationId` giữ nguyên `io.github.xuantruongg03.wristbridge`. CI dùng `versionCode = 5 + GITHUB_RUN_NUMBER`. Chạy mới tăng số, chạy lại cùng lần bằng **Re-run jobs** giữ nguyên số. Nếu thay hoặc đặt lại workflow, cần đảm bảo số mới không thấp hơn bản đã phát hành.
- Kiểm tra package, versionCode, zipalign, cờ debug, quyền Internet và thử ký bằng khóa tạm trong thư mục riêng. Không phát hành kết quả ký thử. Chỉ bước ký trên `main` đọc secret, không truyền cho Gradle. Thiếu cả hai giá trị thì có cảnh báo, không có APK. Thiếu một giá trị, khóa không khớp hoặc xác minh thất bại thì dừng với lỗi. Chỉ APK đã được `apksigner verify` xác nhận có duy nhất chứng chỉ đã ghim mới được tải lên.
- Công cụ ngoại tuyến dùng Web Crypto tạo RSA-3072 và chứng chỉ X.509 tự ký. Secret chứa khóa PKCS#8 DER và chứng chỉ DER, mỗi phần mã hóa Base64, nối bằng dấu chấm. Tệp dự phòng sử dụng PBKDF2-HMAC-SHA256 (600.000 vòng) và AES-256-GCM. GitHub không cần mật khẩu bản sao. Giới hạn quyền ghi repo và rà soát mọi thay đổi có thể chạy trong Actions.
- Nếu mất cấu hình, mở tệp HTML → **Đã có khóa?** → nhập mật khẩu và chọn đúng tệp `.wbsign`. Kiểm tra SHA-256 khớp với bản đã phát hành, rồi khôi phục hai giá trị ở trên. GitHub không cho đọc lại giá trị Secret. Mất cả khóa lẫn bản sao sẽ làm gián đoạn khả năng cập nhật.
