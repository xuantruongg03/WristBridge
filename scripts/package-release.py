"""Prepare the exact signed APK, its matching RPK, and the selected Zepp build."""

import hashlib
import io
import json
import re
import shutil
import sys
from pathlib import Path
from zipfile import ZipFile


def check(ok, message):
    if not ok:
        raise ValueError(message)


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def companion(apk):
    rpk = Path("app/src/main/assets/watch/WristKit.rpk")
    pins = Path("app/src/main/java/io/github/xuantruongg03/wristbridge/BundledKit.kt").read_text()
    with ZipFile(apk) as package:
        check(package.testzip() is None, "Bad APK")
        catalog = Path("cheetah/catalog/zepp-models.json")
        check(package.read("assets/zepp-models.json") == catalog.read_bytes(), "Wrong watch list")
        check(package.read("assets/watch/WristKit.rpk") == rpk.read_bytes(), "Wrong embedded RPK")
    with ZipFile(rpk) as package:
        check(package.testzip() is None, "Bad RPK")
        check("Inbox/index.js" in package.namelist(), "Missing WristKit Inbox")
        data = json.loads(package.read("manifest.json"))
    version, code = data["versionName"], data["versionCode"]
    check(data["package"] == "io.github.xuantruongg03.wristbridge", "Wrong XMS package")
    for pin in (f'VERSION = "{version}"', f'CODE = {code}L', f'DIGEST = "{sha(rpk)}"'):
        check("const val " + pin in pins, "WristKit pin mismatch")
    return rpk, version, code


def cheetah():
    root = Path("cheetah")
    app = json.loads((root / "app.json").read_text())
    version = app["app"]["version"]
    zab = root / "downloads" / f"WristBridge-Amazfit-{version['name']}.zab"
    with ZipFile(zab) as package:
        check(package.testzip() is None, "Bad ZAB")
        catalog = json.loads((root / "catalog/zepp-models.json").read_text())
        expected = [n for model in catalog.values() for n in model["ids"]]
        declared = [p["deviceSource"] for p in app["targets"]["round"]["platforms"]]
        check(expected and len(set(expected)) == len(expected), "Duplicate Zepp ID")
        check(sorted(declared) == sorted(expected), "Wrong Zepp targets")
        built = []
        for entry in json.loads(package.read("manifest.json"))["zpks"]:
            check(entry["version"] == version, "Wrong Zepp version")
            built.extend(p["deviceSource"] for p in entry["platforms"])
            with ZipFile(io.BytesIO(package.read(entry["name"]))) as zpk:
                check(zpk.testzip() is None and "device.zip" in zpk.namelist(), "Bad device build")
                with ZipFile(io.BytesIO(zpk.read("device.zip"))) as device:
                    check(device.testzip() is None and device.namelist(), "Bad Zepp payload")
        check(sorted(built) == sorted(expected), "Wrong Zepp device coverage")
        if ".ip-package" in package.namelist():
            with ZipFile(io.BytesIO(package.read(".ip-package"))) as sources:
                check(not any(p.endswith(".zab") for p in sources.namelist()), "Nested ZAB")
                # Zeus compiles and bundles JS in this archive. Only app.json is unmodified.
                check(json.loads(sources.read("app.json")) == app, "Stale Zepp manifest")
                for name in ("app.js", "page/index.js", "page/track.js",
                             "page/screen.js", "page/hud.js", "page/satellite.js", "shared/earth.js",
                             "app-side/index.js", "setting/index.js"):
                    check(sources.getinfo(name).file_size > 0, "Empty Zepp " + name)
    return zab, version["name"], version["code"]


def prepare(apk, output):
    match = re.fullmatch(r"WristBridge-([0-9][0-9a-zA-Z._-]*)-build([0-9]+)\.apk", apk.name)
    check(match, "Unexpected APK name")
    version, build = match.groups()
    rpk, kit, kit_code = companion(apk)
    zab, zepp, zepp_code = cheetah()
    face = Path("app/src/main/assets/faces/Mochi-S5-2.5.face")
    with ZipFile(apk) as package:
        check(package.read("assets/faces/" + face.name) == face.read_bytes(), "Wrong embedded watch face")
    output.mkdir()
    checksums = []
    for source, name in ((apk, "WristBridge.apk"), (rpk, "WristKit.rpk"),
                         (zab, "WristBridge-Cheetah-Round.zab"),
                         (face, "Mochi-S5.face"), (Path("docs/Mochi.mp4"), "Mochi.mp4")):
        target = output / name
        shutil.copyfile(source, target)
        checksums.append(f"{sha(target)}  {name}\n")
    (output / "SHA256SUMS.txt").write_text("".join(checksums))
    repo = "https://github.com/xuantruongg03/WristBridge"
    tag = f"v{version}-build{build}"
    (output / "notes.md").write_text(f"""Tải trực tiếp trong **Assets**. Không cần đăng nhập GitHub.

| Thiết bị | Tệp | Phiên bản |
| --- | --- | --- |
| Android 8 trở lên | [WristBridge.apk]({repo}/releases/download/{tag}/WristBridge.apk) | {version} · build {build} |
| Xiaomi Watch S5 | [WristKit.rpk]({repo}/releases/download/{tag}/WristKit.rpk) | {kit} · mã {kit_code} |
| Amazfit · Zepp OS | [WristBridge-Cheetah-Round.zab]({repo}/releases/download/{tag}/WristBridge-Cheetah-Round.zab) | {zepp} · mã {zepp_code} · bản phát triển |

**Zalo, Messenger và cuộc gọi trên thông báo** · Chỉ cần cập nhật APK. Trong **Tiện ích → Thông báo trên đồng hồ**, chọn **Thử trả lời** và **Thử nút gọi**. Thao tác trên đồng hồ rồi xem kết quả trong WristBridge. Không gửi tin hay gọi thật khi thử. Chỉ bật cho tin thật khi ứng dụng ghép đôi chuyển được các nút. Cần cả thông báo gốc tương thích. Chưa xác minh trên đồng hồ thật. [Cài đặt và xử lý lỗi]({repo}/blob/{tag}/docs/thong-bao.md).

**Mochi 2.5** · Mặt số đã có sẵn trong APK. [Tệp rời]({repo}/releases/download/{tag}/Mochi-S5.face) dành cho người muốn chọn tệp thủ công. Mở **Mặt số → 12 con giáp → Cài lên đồng hồ**, sau đó nhấn giữ mặt chính trên Xiaomi Watch S5 46 mm Global để chọn bản mới. Thú nghiêng đầu theo nhịp thở, khép mắt nhanh và mở chậm. Mã mặt số mới lưu điểm và khẩu phần riêng. Không cần cài lại RPK. [Xem video]({repo}/releases/download/{tag}/Mochi.mp4) · [Hướng dẫn]({repo}/blob/{tag}/docs/tien-ich.md).

**Thu phóng mặc định** · Mở **Bản đồ → Đồng hồ → Thu phóng mặc định**. Chọn một trong năm mức từ 0,5× đến 2× rồi bấm **Lưu mặc định**. Mỗi mẫu đồng hồ giữ mức riêng. [Xem trước và hướng dẫn]({repo}/blob/{tag}/docs/dan-duong.md#thu-phóng-mặc-định).

**Trong chuyến đi** · Mức 1× dùng thu phóng tự động. Nút + và − trên đồng hồ chỉnh tạm thời. Độ phóng thực tế còn tùy tốc độ và thời gian truyền ảnh. Chưa kiểm tra trên đồng hồ thật.

**Đổi đồng hồ** · Mở **Bản đồ → Đồng hồ → Đổi** và tìm tên mẫu. Chọn đúng thiết bị trong ứng dụng ghép đôi. [Danh sách và lộ trình]({repo}/blob/{tag}/docs/lo-trinh.md).

**Xiaomi Watch S5** · Gói WristKit trong APK vẫn là bản {kit}, mã {kit_code}. Không cần cài hoặc mở WristKit để thử nút trên thông báo. Hộp thư trong WristKit là cách khác cho thiết bị hỗ trợ XMS.

**Tiết kiệm pin** · Bật sẵn trên Xiaomi. Giảm gửi ảnh trên đường thẳng và khi WristKit 1.1 ẩn trang bản đồ. Mẫu Xiaomi khác cần XMS và WristKit tương thích, chưa xác nhận bộ cài cho từng mẫu.

**Amazfit** · Giữ tên tệp Cheetah Round để tương thích liên kết cũ. ZAB bao gồm nhiều mẫu, chưa xác minh trên từng thiết bị thật. Dùng Zepp để nhận thông báo hoặc nhập GPX. Bản ZAB dành cho nhà phát triển sử dụng Zeus. Với ZAB 1.1.5, [dán mã WB4 để chuyển mức đã lưu hoặc WB3 ở mức tự động]({repo}/blob/{tag}/cheetah/README.md).

[Hướng dẫn cài đặt và sử dụng]({repo}/blob/{tag}/README.md) · [Kiểm tra SHA-256]({repo}/releases/download/{tag}/SHA256SUMS.txt)
""")
    print(tag)


if __name__ == "__main__":
    prepare(Path(sys.argv[1]), Path(sys.argv[2]))
