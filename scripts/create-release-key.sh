#!/usr/bin/env bash
# Run locally. Never upload the key or passwords to source control.
set -euo pipefail
umask 077
path="${1:-$HOME/pocketlab-signing/pocketlab-release.p12}"
mkdir -p "$(dirname "$path")"
if [[ -e "$path" ]]; then echo "Refusing to overwrite an existing signing key"; exit 1; fi
keytool -genkeypair -storetype PKCS12 -keystore "$path" -alias pocketlab -keyalg RSA -keysize 3072 -validity 10000
echo "Keep a secure offline backup of $path. Configure GitHub environment release secrets using the same PKCS12 password for both passwords."
