# Signing from Termux (Bash)

Prefer the existing AutoConnect signing key (`~/tbilisi-autoconnect/.cache/local-signing.p12`) if you need to update the currently installed APK. For local builds, copy this key into wifi-autoconnector/.cache/local-signing.p12 before building. Its original alias and passwords were `portal` and `android`. A newly generated key cannot update an app signed with a different certificate. Portal Test and Portal Capture may have separate local keys.

For a new key, use a protected directory:

```bash
pkg install openjdk-21 gh coreutils
mkdir -p "$HOME/.android/keys"
chmod 700 "$HOME/.android/keys"
umask 077
KEY="$HOME/.android/keys/wifi-autoconnect.p12"
keytool -genkeypair -storetype PKCS12 -keystore "$KEY" -alias wifi-autoconnect -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=WI-FI AutoConnector'
```

Do not regenerate an existing key. Back it up securely. PKCS12 generally uses the same key and store password.

```bash
gh auth login -h github.com -p https -w
gh auth setup-git
REPO=USLTD/wifi-autoconnect
read -rsp 'Keystore password: ' STORE_PASS; echo
read -rp 'Key alias: ' ALIAS
base64 -w0 "$KEY" | gh secret set ANDROID_KEYSTORE_BASE64 -R "$REPO"
printf '%s' "$STORE_PASS" | gh secret set ANDROID_KEYSTORE_PASSWORD -R "$REPO"
printf '%s' "$ALIAS" | gh secret set ANDROID_KEY_ALIAS -R "$REPO"
printf '%s' "$STORE_PASS" | gh secret set ANDROID_KEY_PASSWORD -R "$REPO"
unset STORE_PASS ALIAS
gh secret list -R "$REPO"
```
