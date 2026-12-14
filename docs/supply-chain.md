# Supply-chain hardening

SEC-10 in [security.md](../security.md). The goal is that neither a compromised
Gradle distribution, a mutable Action tag, nor an over-privileged CI token can
run arbitrary code or change the repository unnoticed.

## Gradle wrapper integrity

`gradle/wrapper/gradle-wrapper.properties` pins the distribution by URL **and**
SHA-256:

```properties
distributionUrl=https\://services.gradle.org/distributions/gradle-9.9.4-bin.zip
distributionSha256Sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b
```

The checksum comes from the official
`https://services.gradle.org/distributions/gradle-9.9.4-bin.zip.sha256`.
CI runs `gradle/actions/wrapper-validation` before any Gradle command, which
verifies the committed `gradle-wrapper.jar` against the published checksums.

When upgrading Gradle, update both the `distributionUrl` and the checksum, and
run `./gradlew wrapper --gradle-version <version>` so the jar matches. A version
bump can also pull new **build-classpath** artifacts (Gradle embeds its own
Kotlin for the Kotlin DSL), which `gradle/verification-metadata.xml` must know
about: if the build fails with `Dependency verification failed for configuration
'classpath'`, regenerate the metadata with
`./gradlew --write-verification-metadata sha256 help`, sanity-check the added
SHA-256 values, and commit the new entries with the upgrade.

## GitHub Actions are pinned to commit SHAs

Every `uses:` in `.github/workflows/` references a full commit SHA with the
release in a trailing comment, for example:

```yaml
uses: actions/checkout@11d5960a326750d5838078e36cf38b85af677262 # v4.4.0
```

Mutable tags (`@v4`) can be moved by the action owner; a SHA cannot. Dependabot
(`.github/dependabot.yml`, `github-actions` ecosystem) opens weekly PRs that
update the SHA and the comment together. Review those PRs like any other
dependency update.

Both ecosystems target `develop` (`target-branch: develop`), so dependency PRs
never land on `main` directly — see [git flow](./gitflow.md).

## Least-privilege CI permissions

Every workflow declares a top-level `permissions:` block. The build,
push-guard and dependency-review jobs only need `contents: read`. The release
job is read-only except for its publish step, which needs the job-scoped
`contents: write` that creates the GitHub Release; no other job can write to the
repository or use an elevated `GITHUB_TOKEN`. Grant additional scopes only to a
job that genuinely needs them.

## Dependency review and locking

- `dependency-review-action` (pinned) runs on every pull request and fails on
  low-severity runtime advisories (SEC-04).
- `dependencyLocking { lockAllConfigurations() }` and the committed
  `app/gradle.lockfile` / `settings-gradle.lockfile` pin the full resolved
  graph, so a version cannot change silently.
- Dependabot keeps Gradle and Actions dependencies current.

### Gradle dependency verification

`gradle/verification-metadata.xml` pins the SHA-256 of every artifact in the
resolved graph, on top of dependency locking (which pins versions). A build
fails if an artifact's bytes change even when its version does not.

Regenerate after any dependency or plugin update:

```bash
./gradlew --write-verification-metadata sha256 clean testDebugUnitTest lintDebug assembleDebug assembleRelease
```

The metadata includes the Linux, macOS and Windows AAPT2 jars (the only
platform-specific artifact), so it works on all three hosts. Dependabot PRs
that change a dependency will fail verification until the metadata is
regenerated; that is intentional — review the new checksums in the same PR.

## Secret scanning and push protection

The `build` job in `.github/workflows/ci.yml` runs a best-effort secret scan on
every push and pull request. It fails when a credential file (`keystore.properties`,
`local.properties`, `*.jks`, `*.pem`, `*.p12`, …) is tracked, or when a tracked
text file matches a known secret format (private-key headers, AWS/GCP/GitHub
token prefixes). It is a safety net, not a replacement for a full scanner.

GitHub's own scanning is a repository setting, not a file in the tree:

1. **Settings → Code security → Secret scanning**: enable it.
2. **Settings → Code security → Push protection**: enable it so a commit that
   contains a recognized secret is rejected before it reaches the remote.
3. Private repositories need GitHub Advanced Security for the built-in scanner;
   on the Free plan, run a local scan before release instead:

```bash
# Tracked-file names that should never contain credentials
git ls-files | grep -iE 'keystore|\.jks|secret|token|\.env|local\.properties|\.pem|\.p12'

# Content scan (gitleaks is optional and runs locally)
gitleaks detect --source . --no-git
```

The repository already ignores keystores, `local.properties`, and
`keystore.properties`, and the API key is stored encrypted at rest (never in
source, Room, logs, or WorkManager input data).

## PR-only workflow guard

`hooks/pre-push` and `.github/workflows/push-guard.yml` keep `main`/`develop`
PR-only. They are process controls, not a substitute for the integrity controls
above.
