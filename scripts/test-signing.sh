#!/usr/bin/env bash
# Exercise the same signing path without ever accessing a repository secret.
set -euo pipefail
umask 077
apk=${1:?Missing unsigned APK}
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT

openssl req -x509 -newkey rsa:2048 -nodes -days 1 -subj '/CN=Disposable test' \
  -keyout "$tmp/key.pem" -outform DER -out "$tmp/cert.der" 2>/dev/null
openssl pkcs8 -topk8 -nocrypt -in "$tmp/key.pem" -outform DER -out "$tmp/key.pk8"
export WRISTBRIDGE_SIGNING WRISTBRIDGE_CERT_SHA256
WRISTBRIDGE_SIGNING="$(base64 -w0 "$tmp/key.pk8").$(base64 -w0 "$tmp/cert.der")"
WRISTBRIDGE_CERT_SHA256=$(sha256sum "$tmp/cert.der" | cut -d' ' -f1)
bash scripts/sign-apk.sh "$apk" "$tmp/test.apk"
test -s "$tmp/test.apk"
python3 -I scripts/wristkit.py "$tmp/test.rpk"
unzip -tqq "$tmp/test.rpk"
if WRISTBRIDGE_CERT_SHA256=$(printf '%064d' 0) python3 -I scripts/wristkit.py "$tmp/wrong.rpk" 2>/dev/null; then
  echo 'Invalid watch signing configuration was accepted.' >&2
  exit 1
fi
test ! -e "$tmp/wrong.rpk"

if WRISTBRIDGE_CERT_SHA256=$(printf '%064d' 0) bash scripts/sign-apk.sh "$apk" "$tmp/wrong.apk" 2>/dev/null ||
   WRISTBRIDGE_SIGNING='' bash scripts/sign-apk.sh "$apk" "$tmp/missing.apk" 2>/dev/null; then
  echo 'Invalid signing configuration was accepted.' >&2
  exit 1
fi
test ! -e "$tmp/wrong.apk"
test ! -e "$tmp/missing.apk"
echo 'Signing checks passed with temporary test material.'
