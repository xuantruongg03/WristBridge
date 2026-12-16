#!/usr/bin/env bash
# Sign an aligned, unsigned APK. Only the verified result leaves the private directory.
set +x
set -euo pipefail
umask 077
input=${1:?Missing input APK}
output=${2:?Missing output APK}
signer="$ANDROID_HOME/build-tools/35.0.0/apksigner"
material=${WRISTBRIDGE_SIGNING-}
unset WRISTBRIDGE_SIGNING
pin=${WRISTBRIDGE_CERT_SHA256-}
if [[ ! "$pin" =~ ^[0-9a-f]{64}$ || "$material" != *.* ]]; then
  echo 'Missing or invalid signing configuration.' >&2
  exit 1
fi

tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
printf '%s' "${material#*.}" | base64 -d > "$tmp/cert.der"
digest=$(sha256sum "$tmp/cert.der" | cut -d' ' -f1)
if [[ "$digest" != "$pin" ]]; then
  echo 'Signing certificate does not match WRISTBRIDGE_CERT_SHA256.' >&2
  exit 1
fi
printf '%s' "${material%%.*}" | base64 -d > "$tmp/key.pk8"
unset material

"$signer" sign --key "$tmp/key.pk8" --cert "$tmp/cert.der" \
  --v4-signing-enabled false --out "$tmp/signed.apk" "$input"
"$signer" verify --verbose --print-certs "$tmp/signed.apk" > "$tmp/report"
actual=$(awk '/^Signer #[0-9]+ certificate SHA-256 digest: / { print $NF }' "$tmp/report")
if [[ "$actual" != "$pin" ]]; then
  echo 'Expected exactly one signer with the pinned certificate.' >&2
  exit 1
fi
mv "$tmp/signed.apk" "$output"
