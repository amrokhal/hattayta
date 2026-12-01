# Releasing Wain Hattayta

Releases are GitHub Releases with a debug-signed APK, built by
`.github/workflows/release.yml` when a version tag is pushed. Direct install
only, no Google Play — the same pattern as DAYN and Tahmeel.

## Making a release

1. Make sure everything for the release is merged into `main` and CI is green.
2. Tag the commit on `main` and push the tag:
   ```bash
   git switch main && git pull
   git tag -a v1.0.0 -m "Wain Hattayta 1.0.0"
   git push origin v1.0.0
   ```
3. Watch **Actions › Release**. When it's done, the release appears under
   **Releases** with `wainhattayta-1.0.0.apk`, its `.sha256`, the signing
   certificate fingerprint, and notes generated from the merged PRs.

### Version numbers

The tag is the only place a version is written:

| Tag | versionName | versionCode |
|---|---|---|
| `v1.0.0-beta.1` | 1.0.0-beta.1 (marked pre-release) | 1000001 |
| `v1.0.0-rc.1` | 1.0.0-rc.1 (marked pre-release) | 1000051 |
| `v1.0.0` | 1.0.0 | 1000099 |
| `v1.0.1` | 1.0.1 | 1000199 |

Codes always increase in that order (Android refuses to "update" to a lower
one). Limits: minor and patch ≤ 99, `beta.1`–`beta.49`, `rc.1`–`rc.48`.
The workflow rejects any other tag format, and any tag not on `main`.

### Signing

v1.0.0 is signed with the **debug key** (`app/build.gradle.kts` falls back to
it when no `WAIN_KEYSTORE_*` variables are set). That means:

- Anyone can install the APK directly. No Google Play.
- **A later release signed with a different key cannot update this one.**
  Users would have to uninstall first (which deletes their stash unless they
  made a backup). So the key decision should be made before the app has many
  users, not after.

### If a dedicated release key is wanted later

Create the key and give it to GitHub, then re-enable keystore signing in
`release.yml` (the upstream Stash workflow this was adapted from did exactly
that). The key lives only in GitHub secrets and in your own safe backup,
never in the repo:

```bash
keytool -genkeypair -v \
  -storetype PKCS12 \
  -keystore ~/wainhattayta-release.jks \
  -alias wainhattayta \
  -keyalg RSA -keysize 4096 \
  -validity 10000 \
  -dname "CN=Wain Hattayta"
```

- Choose a long password when asked. With PKCS12 the key password **is** the
  keystore password, so you only set one.
- `-dname` is shown publicly in every APK's certificate; `CN=Wain Hattayta`
  keeps your name out of it.
- Keep the file **outside** the project folder. (`*.jks` is git-ignored anyway.)
- Back it up: losing it means losing updates. Store **both** the `.jks` file
  and its password somewhere safe and separate, e.g. a password manager's
  secure attachment.

### If something goes wrong

- **"No build"**: the release build failed — read the Gradle log above it.
- **Release failed after the tag was pushed**: fix on `main` via a PR, then
  delete the tag (`git push origin :refs/tags/v1.0.0 && git tag -d v1.0.0`)
  and tag again. Only do this if no release was published for that tag.
- Local builds never need the key: without the `WAIN_KEYSTORE_*` variables,
  `./gradlew assembleRelease` signs with the debug key.
