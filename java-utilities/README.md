# java-utilities

← Back to the [main README](../README.md) · Module details: [worklog-cli](worklog-cli/readme.md)

A collection of Java 25 CLI utilities in `utilities-automation-toolbox` designed to automate repetitive developer workflows.

The primary utility is **`worklog-cli`**, a Picocli-based markdown generator that creates structured daily worklog files (skipping weekends and New Zealand public holidays) or appends timestamped notes to existing markdown files.

- **File Name Format**: `yyyy-MM-dd-EEEE.md` (example: `2026-03-17-Tuesday.md`)
- **Output Directory**: Files are created directly in `<out>/` (created automatically if it does not exist)

---

## 📘 `worklog-cli` Options & Usage

| Option | Argument | Description |
| --- | --- | --- |
| `--today` | — | Generate a worklog for today |
| `-t`, `--this-week` | — | Generate worklogs for the current work week (default: Mon–Fri) |
| `-s`, `--start` | `YYYY-MM-DD` | Start date (inclusive); generates a single day when `--end` is omitted |
| `-e`, `--end` | `YYYY-MM-DD` | End date (inclusive; requires `--start`, max 30-day span) |
| `-a`, `--append` | `FILE` | Target markdown file path to append content to |
| `-c`, `--content` | `TEXT` | Markdown content to append (requires `--append`) |
| `-o`, `--out` | `DIR` | Target output directory (default: `/mnt/c/workspace/TESTS`) |
| `-r`, `--region` | `REGION` | Holiday region: `NZ`, `NZ-AKL`, `NZ-WLG`, `NZ-CHC`, `NZ-OTA`, `NZ-STL`, `NZ-TKI`, `NZ-HKB`, `NZ-MBH`, `NZ-NSN`, `NZ-WTC`, `NZ-STC`, `AU`, `US`, `UK`, `NONE` (default: `NZ`) |
| `-w`, `--work-days` | `DAYS` | Active working days as range or list (e.g., `MON-THU`, `MON,TUE,THU,FRI`; default: `MON-FRI`) |
| `--weekend-days` | `DAYS` | Non-working/weekend days as range or list (e.g., `FRI-SUN`, `WED,SAT,SUN`, `NONE`) |
| `-T`, `--template` | `FILE` | External daily markdown template file (overrides built-in template) |
| `--friday-template` | `FILE` | External Friday reflection template file (overrides built-in Friday block) |
| `--no-friday-template` | — | Disable appending the Friday reflection block on Fridays |
| `-d`, `--dry-run`, `--dryrun` | — | Preview actions without creating or modifying files |
| `-v`, `--verbose` | — | Enable verbose logging (detailed `DEBUG` diagnostic output) |
| `-q`, `--quiet` | — | Suppress informational and warning output; only show errors |
| `-h`, `--help` | — | Show help message and exit |
| `-V`, `--version` | — | Show version information and exit |

### Quick Examples

```bash
# Generate today's worklog
java -jar worklog-cli-0.4.3-all.jar --today

# Generate today's worklog directly into a target directory
java -jar worklog-cli-0.4.3-all.jar --today --out "./2026/12-December"

# Preview today's worklog without writing files (with verbose diagnostics)
java -jar worklog-cli-0.4.3-all.jar --today --dry-run --verbose

# Generate today's worklog quietly (errors only)
java -jar worklog-cli-0.4.3-all.jar --today --out "./2026/12-December" --quiet

# Generate the current work week (Mon-Fri)
java -jar worklog-cli-0.4.3-all.jar --this-week

# Generate a 4-day work week (Mon-Thu) or custom weekend days
java -jar worklog-cli-0.4.3-all.jar --this-week --work-days MON-THU
java -jar worklog-cli-0.4.3-all.jar --this-week --weekend-days WED,SAT,SUN

# Generate a single specific day (--end defaults to --start)
java -jar worklog-cli-0.4.3-all.jar -s 2026-03-10

# Generate a date range using a regional or international holiday calendar
java -jar worklog-cli-0.4.3-all.jar -s 2027-01-25 -e 2027-01-29 --region NZ-WLG -o ./worklogs

# Generate a work week with custom daily and Friday markdown templates
java -jar worklog-cli-0.4.3-all.jar --this-week -T ./my-day.md --friday-template ./my-friday.md

# Append a timestamped note to an existing markdown file
java -jar worklog-cli-0.4.3-all.jar -a ./notes.md -c "Completed ticket PROJ-123"
```

### Behavior & Exit Codes

- Renders the daily markdown template (`templates/worklog-day.md`, or a custom file via `-T`/`--template`) and optional end-of-week reflection block (`templates/worklog-friday.md`, `--friday-template`, or disabled via `--no-friday-template`) on the **last working day** of the configured schedule (e.g., Thursday for `MON-THU`, Friday for `MON-FRI`) with date placeholders (`{{title_date}}`, `{{date}}`, `{{day_of_week}}`, `{{year}}`, `{{month}}`, `{{month_name}}`, `{{day}}`, `{{week_number}}`).
- Validates external template files up front (including in `--dry-run` mode) and warns on empty files or unrecognized placeholders.
- Skips **configured off/weekend days** (default `SAT,SUN`, customizable via `-w`/`--work-days` or `--weekend-days`) and **dynamically calculated multi-year public holidays** (default `NZ`, plus NZ regional anniversary days, `AU`, `US`, `UK`, or `NONE` via `--region`) and reports skipped counts in the output summary.
- Emits structured log levels (`[DEBUG]`, `[INFO]`, `[WARN]`, `[ERROR]`): default is `INFO`, `--verbose` (`-v`) enables `DEBUG` diagnostics and exception stack traces, and `--quiet` (`-q`) suppresses non-error output (`ERROR` only).
- Validates mutually exclusive modes (`--today`, `--this-week`, `--start`/`--end`, and `--append`/`--content` cannot be combined, nor can `--verbose`/`--quiet`, `--work-days`/`--weekend-days`, `--friday-template`/`--no-friday-template`, or `--append` with template/schedule flags).
- **Exit codes**: `0` on success, `2` on invalid or conflicting CLI options/date ranges/template paths/schedules.

---

## 📋 Prerequisites

- **Java JDK 25** (configured via Gradle Java toolchain).
- **Gradle Wrapper** (`./gradlew`, pinned to Gradle 9.3.1).
- **WSL (Optional)**: Recommended on Windows 11 for running bash release/build commands.

---

## 📦 Signed Release Process

Execute from `main` in an environment configured for GPG tag signing:

```bash
# Check existing tags
git tag

# Print signed tag & push instructions for the calculated version
./gradlew :java-utilities:worklog-cli:hybridRelease
```

Once the signed `v*.*.*` tag is pushed, ⚙️ [`ci-cd worklog-cli`](https://github.com/aleon1220/utilities-automation-toolbox/actions/workflows/ci-cd-worklog-cli.yml) builds, tests, smoke-tests, and publishes `worklog-cli-<version>-all.jar` to [GitHub Releases](https://github.com/aleon1220/utilities-automation-toolbox/releases).

---

## 🚀 Building & Running the Fat JAR

### Local Build & Execution

Run from the repository root:

```bash
# Check current version
./gradlew :java-utilities:worklog-cli:currentVersion

# Test (includes JaCoCo >= 80% coverage check) and package Fat JAR
./gradlew :java-utilities:worklog-cli:clean :java-utilities:worklog-cli:test :java-utilities:worklog-cli:shadowJar

# Resolve versioned Fat JAR name
UTIL_APP_VERSION=$(./gradlew -q :java-utilities:worklog-cli:getVersion)
UTIL_JAR_NAME="worklog-cli-${UTIL_APP_VERSION}-all.jar"
ls -lh "./java-utilities/worklog-cli/build/libs/${UTIL_JAR_NAME}"

# Copy to execution sandbox (example for WSL on Windows 11)
EXECUTION_SANDBOX="/mnt/c/workspace/TESTS/"
mkdir -pv "$EXECUTION_SANDBOX"
cp "./java-utilities/worklog-cli/build/libs/${UTIL_JAR_NAME}" "$EXECUTION_SANDBOX"

# Smoke test
pushd "$EXECUTION_SANDBOX" || exit
java -jar "$UTIL_JAR_NAME" --version
java -jar "$UTIL_JAR_NAME" --today --dry-run
java -jar "$UTIL_JAR_NAME" --this-week --dry-run
popd || exit
```

### Download & Run Latest GitHub Release

```bash
EXECUTION_SANDBOX="/mnt/c/workspace/TESTS/"
mkdir -pv "$EXECUTION_SANDBOX"
pushd "$EXECUTION_SANDBOX" || exit

LATEST_VERSION=$(curl -s https://api.github.com/repos/aleon1220/utilities-automation-toolbox/releases/latest \
  | grep '"tag_name":' | sed -E 's/.*"([^"]+)".*/\1/')
UTIL_JAR_NAME="worklog-cli-${LATEST_VERSION#v}-all.jar"

# Download with curl (or use wget)
curl --fail --location --remote-name \
  "https://github.com/aleon1220/utilities-automation-toolbox/releases/download/${LATEST_VERSION}/${UTIL_JAR_NAME}"

# Smoke test
java -jar "$UTIL_JAR_NAME" --version
java -jar "$UTIL_JAR_NAME" --today --dry-run
java -jar "$UTIL_JAR_NAME" --this-week --dry-run
```

---

## 🧪 Local Development & Testing

```bash
# Verify Kotlin Gradle formatting
./gradlew spotlessCheck

# Run unit tests + JaCoCo coverage report & verification (>= 80% on WorkLogConfig)
./gradlew :java-utilities:worklog-cli:test :java-utilities:worklog-cli:jacocoTestReport :java-utilities:worklog-cli:jacocoTestCoverageVerification

# Generated test & coverage reports:
#   java-utilities/worklog-cli/build/reports/tests/test/index.html
#   java-utilities/worklog-cli/build/reports/jacoco/test/html/index.html
#   java-utilities/worklog-cli/build/reports/jacoco/test/jacocoTestReport.xml

# Run a single test class or method
./gradlew :java-utilities:worklog-cli:test --tests "org.utils.WorkLogConfigTest" --info

# Run CLI directly via Gradle
./gradlew :java-utilities:worklog-cli:run --args="--help"
./gradlew :java-utilities:worklog-cli:run --args="--today --dry-run"
./gradlew :java-utilities:worklog-cli:run --args="--start $(date +%F) --dry-run"
```

---

## ⚙️ CI/CD with GitHub Actions

The [`ci-cd worklog-cli`](../.github/workflows/ci-cd-worklog-cli.yml) workflow uses the [`worklog-cli-build-test`](../.github/actions/worklog-cli-build-test/action.yml) composite action to:

1. **Checkout & Setup**: Checks out full history (for Axion SemVer) and configures JDK 25 + Gradle.
2. **Lint & Test**: Runs `spotlessCheck`, unit tests, and JaCoCo coverage verification (≥ 80% on `WorkLogConfig`).
3. **Package Fat JAR**: Builds `worklog-cli-<version>-all.jar` via `shadowJar`.
4. **Smoke Test**: Executes `--version`, `--help`, `--today --dry-run`, and `--this-week --dry-run` against the packaged Fat JAR.
5. **Release**: On `v*.*.*` tags, verifies the tag matches the calculated version and uploads `worklog-cli-<version>-all.jar` to GitHub Releases.
