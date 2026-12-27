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
        check(package.read("assets/watch/WristKit.rpk") == rpk.read_bytes(), "Wrong embedded RPK")
    with ZipFile(rpk) as package:
        check(package.testzip() is None, "Bad RPK")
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
    zab = root / "downloads" / f"WristBridge-Cheetah-Round-{version['name']}.zab"
    with ZipFile(zab) as package:
        check(package.testzip() is None, "Bad ZAB")
        entry, = json.loads(package.read("manifest.json"))["zpks"]
        check(entry["version"] == version, "Wrong Zepp version")
        check(entry["platforms"] == app["targets"]["round"]["platforms"], "Wrong Zepp model")
        with ZipFile(io.BytesIO(package.read(entry["name"]))) as zpk:
            check(zpk.testzip() is None and "device.zip" in zpk.namelist(), "Bad device build")
        if ".ip-package" in package.namelist():
            with ZipFile(io.BytesIO(package.read(".ip-package"))) as sources:
                check(not any(p.endswith(".zab") for p in sources.namelist()), "Nested ZAB")
                # Zeus compiles and bundles JS in this archive. Only app.json is unmodified.
                check(json.loads(sources.read("app.json")) == app, "Stale Zepp manifest")
                for name in ("app.js", "page/index.js", "page/track.js",
                             "page/hud.js", "page/satellite.js", "shared/earth.js",
                             "app-side/index.js", "setting/index.js"):
                    check(sources.getinfo(name).file_size > 0, "Empty Zepp " + name)
    return zab, version["name"], version["code"]


def prepare(apk, output):
    match = re.fullmatch(r"WristBridge-([0-9][0-9a-zA-Z._-]*)-build([0-9]+)\.apk", apk.name)
    check(match, "Unexpected APK name")
    version, build = match.groups()
    rpk, kit, kit_code = companion(apk)
    zab, zepp, zepp_code = cheetah()
    output.mkdir()
    checksums = []
    for source, name in ((apk, "WristBridge.apk"), (rpk, "WristKit.rpk"),
                         (zab, "WristBridge-Cheetah-Round.zab")):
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
| Amazfit Cheetah Round | [WristBridge-Cheetah-Round.zab]({repo}/releases/download/{tag}/WristBridge-Cheetah-Round.zab) | {zepp} · mã {zepp_code} · bản phát triển |

**Xiaomi** · APK đã chứa RPK. Sau khi cập nhật APK, mở **Đồng hồ → Cài / cập nhật WristKit → Kiểm tra và cài** rồi mở lại Bản đồ trên S5.

**Amazfit** · Dùng Zepp để nhận thông báo hoặc nhập GPX. Bản ZAB dành cho nhà phát triển sử dụng Zeus. Để thử nền vệ tinh trong ứng dụng riêng, [dán WB3 và bật Vệ tinh EOX]({repo}/blob/{tag}/cheetah/README.md).

[Hướng dẫn cài đặt và sử dụng]({repo}/blob/{tag}/README.md) · [Kiểm tra SHA-256]({repo}/releases/download/{tag}/SHA256SUMS.txt)
""")
    print(tag)


if __name__ == "__main__":
    prepare(Path(sys.argv[1]), Path(sys.argv[2]))
