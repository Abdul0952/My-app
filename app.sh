#!/bin/bash
# Prepares the permanent signing key so every new APK installs over the old one.
set -e
if [ -f app/keystore.b64 ]; then
  base64 -d app/keystore.b64 > app/videocall.keystore
else
  keytool -genkeypair -keystore app/videocall.keystore -storepass videocall123 -keypass videocall123 -alias videocall -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Video Call, O=Abdul, C=PK"
  base64 -w 76 app/videocall.keystore > app/keystore.b64
  git config user.name "github-actions[bot]"
  git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
  git add app/keystore.b64
  git commit -m "Add app signing key [skip ci]"
  git push
fi
echo "Signing key ready"
