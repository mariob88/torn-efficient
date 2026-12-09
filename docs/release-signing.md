# Release signing

SEC-05 in [security.md](../security.md). Release builds must be signed with a
release key that never enters the repository. Without it the build produces an
unsigned APK, and the Release workflow fails instead of shipping it.

## Secrets and configuration

`app/build.gradle.kts` reads the signing credentials from the environment or
from `keystore.properties` at the repository root (gitignored). Environment
variables win when both are set.

| Environment variable | `keystore.properties` key | Value |
|---|---|---|
| `TORN_RELEASE_STORE_FILE` | `storeFile` | Path to the `.jks`/`.keystore` file (relative paths resolve from the repo root) |
| `TORN_RELEASE_STORE_PASSWORD` | `storePassword` | Keystore password |
| `TORN_RELEASE_KEY_ALIAS` | `keyAlias` | Release key alias |
| `TORN_RELEASE_KEY_PASSWORD` | `keyPassword` | Key password |

If none is set, the release build is left **unsigned**; if only some are set,
configuration fails loudly. It is never silently signed with the debug key.

## Create the release keystore (once)

Keep the keystore and its passwords outside the repository, and back both up:
losing the key prevents updating an installed app (unless Play App Signing is
used).

```bash
keytool -genkeypair -v \
  -keystore /secure/path/torn-release.jks \
  -alias torn-release \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=torn-efficient, O=torn-efficient, C=ES"
```

Then create `keystore.properties` locally:

```properties
storeFile=/secure/path/torn-release.jks
storePassword=...
keyAlias=torn-release
keyPassword=...
```

## Build and verify

```bash
./gradlew assembleRelease
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

`apksigner` lives in `$ANDROID_HOME/build-tools/<version>/`. The command fails
for an unsigned APK, and prints the certificate DN and SHA-256 digest for a
signed one.

## CI release job

`.github/workflows/release.yml` runs on `v*` tags and on manual dispatch. It
requires these repository secrets:

| Secret | Purpose |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | Base64 of the release keystore (`base64 < torn-release.jks \| tr -d '\n'`) |
| `RELEASE_KEYSTORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_ALIAS` | Key alias |
| `RELEASE_KEY_PASSWORD` | Key password |
| `RELEASE_CERT_SHA256` | Optional. Expected signer SHA-256 digest, hex with or without `:` separators. When set, the job fails if the APK is signed by a different certificate. |

The job fails when the APK is missing/unsigned or when it is signed with the
debug certificate (`CN=Android Debug`). It does not publish the APK.

## Certificate fingerprint

Record the release certificate SHA-256 digest here so users can verify
sideloaded builds. Obtain it with:

```bash
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk \
  | grep "certificate SHA-256 digest"
```

| Version | SHA-256 |
|---|---|
| _not yet released_ | _to be recorded when the first release is signed_ |

## Distribution notes

- **Google Play:** use Play App Signing; Google holds the app-signing key and
  this keystore becomes the upload key. Do not publish the keystore.
- **Sideloading:** publish the SHA-256 above and tell users to compare it with
  `apksigner verify --print-certs` before installing.
- **Rotation:** keep the key backed up; a new key means a new package signature
  and, outside Play App Signing, users must uninstall before updating.
