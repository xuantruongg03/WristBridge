"""Sign the pinned WristKit resource bundle on the same runner as the APK.

The signing step runs only Python stdlib and system OpenSSL. It never executes
the JS, npm tooling or other code from the watch repository. Vela toolkit 2.0.5
uses two RPK Sig Block 42 containers (inner hash.json and outer resources).
"""
import base64
import hashlib
import io
import json
import os
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import zipfile
import zlib

BUNDLE = Path("vendor/wristkit-0.7.0.zip")
PIN = "b0b89e36c914d09c49adba28beb836f542aaa15e42e0509b59cb420ffe6135a6"
APP = "io.github.xuantruongg03.wristbridge"
MAGIC = b"RPK Sig Block 42"


def require(condition):
    if not condition:
        raise ValueError("Invalid signing material, package, or Vela signature")


def sha(data):
    return hashlib.sha256(data).digest()


def u32(n):
    return struct.pack("<I", n)


def sized(data):
    return u32(len(data)) + data


def pair(tag, value):
    entry = u32(tag) + sized(value)
    return struct.pack("<Q", len(entry)) + entry


def archive(entries, comment):
    out = io.BytesIO()
    with zipfile.ZipFile(out, "w") as z:
        z.comment = comment
        for path, data in entries.items():
            z.writestr(zipfile.ZipInfo(path), data, zipfile.ZIP_DEFLATED)
    return out.getvalue()


def sections(raw):
    end = raw.rindex(b"PK\x05\x06")
    central = struct.unpack_from("<I", raw, end + 16)[0]
    require(raw[central:central + 4] == b"PK\x01\x02")
    return raw[:central], raw[central:end], raw[end:]


def wrap(raw, digests, cert, public, sign):
    local, directory, end = sections(raw)
    chunks = b"".join(sha(b"\xa5" + sized(part)) for part in (local, directory, end))
    algorithm = u32(0x0103)  # RSA PKCS#1 v1.5 with SHA-256
    digest = sha(b"\x5a" + u32(3) + chunks)
    payload = sized(sized(algorithm + sized(digest))) + sized(sized(cert)) + u32(0)
    signer = sized(payload) + sized(sized(algorithm + sized(sign(payload)))) + sized(public)
    files = algorithm + b"".join(
        struct.pack("<IH", zlib.crc32(name.encode()), len(value)) + value
        for name, value in digests.items())
    block = pair(0x01000101, sized(signer)) + pair(
        0x01000201, sized(files) + sized(algorithm + sized(sign(files))))
    length = struct.pack("<Q", len(block) + 24)
    envelope = length + block + length + MAGIC
    return local + envelope + directory + end[:16] + u32(len(local) + len(envelope)) + end[20:]


def build(cert, public, sign):
    data = BUNDLE.read_bytes()
    require(sha(data).hex() == PIN)
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        files = {name: z.read(name) for name in z.namelist()}
        require(len(files) == len(z.namelist()) and "META-INF/CERT" not in files)
    manifest = json.loads(files["manifest.json"])
    require(manifest["package"] == json.loads(files["manifest-watch.json"])["package"] == APP)
    require(manifest["versionName"] == "0.7.0" and manifest["versionCode"] == 8)
    require(APP.encode() in files["app.js"] and "Study/index.js" in files)
    comment = json.dumps(manifest["packageInfo"], separators=(",", ":")).encode()
    hashes = {path: sha(data) for path, data in files.items()}
    meta = {"algorithm": "SHA-256", "digests": {p: h.hex() for p, h in hashes.items()}}
    inner = archive({"hash.json": json.dumps(meta, separators=(",", ":")).encode()}, comment)
    # AIoT uses the digest of the whole unsigned inner zip for this list entry.
    seal = wrap(inner, {"hash.json": sha(inner)}, cert, public, sign)
    package = {"META-INF/CERT": seal, **files}
    result = wrap(archive(package, comment), {p: sha(b) for p, b in package.items()}, cert, public, sign)
    with zipfile.ZipFile(io.BytesIO(result)) as z:
        require(z.testzip() is None and z.read("META-INF/CERT") == seal)
        require(all(sha(z.read(p)) == h for p, h in hashes.items()))
    return result


def openssl(*args, data):
    return subprocess.run(["openssl", *args], input=data, check=True, stdout=subprocess.PIPE).stdout


def main():
    pair64 = os.environ.pop("WRISTBRIDGE_SIGNING", "")
    key64, cert64 = pair64.split(".", 1)
    cert = base64.b64decode(cert64, validate=True)
    require(sha(cert).hex() == os.environ["WRISTBRIDGE_CERT_SHA256"])
    # Restrict temporary signing files even on shared hosts.
    os.umask(0o077)
    with tempfile.TemporaryDirectory() as work:
        root = Path(work)
        key = root / "key.pk8"
        key.write_bytes(base64.b64decode(key64, validate=True))
        pub = root / "public.pem"
        pub.write_bytes(openssl("x509", "-inform", "DER", "-pubkey", "-noout", data=cert))
        public = openssl("rsa", "-pubin", "-outform", "DER", "-pubout", data=pub.read_bytes())

        def sign(payload):
            sig = openssl("dgst", "-sha256", "-keyform", "DER", "-sign", key, data=payload)
            signature = root / "signature"
            signature.write_bytes(sig)
            openssl("dgst", "-sha256", "-verify", pub, "-signature", signature, data=payload)
            return sig

        package = build(cert, public, sign)
        require(package.count(MAGIC) == 1 and cert in package)
        Path(sys.argv[1]).write_bytes(package)
        print("WristKit 0.7.0", APP, "certificate", sha(cert).hex(), "file", sha(package).hex())


if __name__ == "__main__":
    main()
