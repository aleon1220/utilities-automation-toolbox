# WorkLog CLI (`java-utilities/worklog-cli`)

← Back to [java-utilities README](../README.md)

`org.utils` is a Java 25 CLI utility designed for automated worklog markdown creation, New Zealand public holiday filtering, date range calculations, and markdown content append operations.

---

## Architecture & Code Structure

The CLI module consists of six components under `src/main/java/org/utils`:

- **`WorkLogConfig.java`**: Core Picocli CLI command and markdown file generator. Implements `Callable<Integer>` (returning standard CLI exit codes) with a backward-compatible `run()` method and a `Clock`-injectable `today()` helper for deterministic testing.
- **`WorkLogLogger.java`**: Lightweight structured console logger with ordered severity/verbosity levels (`ERROR`, `WARN`, `INFO`, `DEBUG`), routing `ERROR` messages to `stderr` and `WARN`/`INFO`/`DEBUG` messages to `stdout`.
- **`WorkLogTemplates.java`**: Resolves, validates, and renders built-in classpath templates (`templates/worklog-day.md` and `templates/worklog-friday.md`) and external markdown template files with rich date placeholders.
- **`WorkSchedule.java`**: Configurable work-week model supporting custom working days (`--work-days`) or custom weekend/off days (`--weekend-days`), `--this-week` bounds resolution (including Sunday-first schedules like `SUN-THU`), and end-of-week reflection day detection.
- **`Holidays.java`**: Dynamic, multi-year, multi-region public holiday engine. Computes movable holidays (Easter/Good Friday/Easter Monday, nth-weekday and nearest-Monday rules, statutory Mondayisation/Tuesdayisation, US federal Friday/Monday observance, UK substitute bank holidays), official NZ Matariki dates (2022–2052), NZ regional anniversary days, and caches results per `(year, Region)`.
- **`WorkLogDisplay.java`**: Diagnostic display utility for rendering formatted holiday schedules (for any year and `Holidays.Region`), counting days remaining until the end of the month, and calculating ISO/NZ week numbers using `WeekFields`.

---

## Picocli CLI & Execution Flow (`WorkLogConfig`)

### Command Definition & CLI Options

`WorkLogConfig` is annotated with `@Command(name = "worklog-cli", versionProvider = WorkLogConfig.ManifestVersionProvider.class, ...)`:

| Short | Long Flag(s) | Parameter | Description | Default / Type |
| --- | --- | --- | --- | --- |
| | `--today` | — | Generate a worklog for today (`today()`) | `boolean` |
| `-t` | `--this-week` | — | Generate worklogs for the current work week (default: Mon–Fri) | `boolean` |
| `-s` | `--start` | `YYYY-MM-DD` | Start date (inclusive); generates a single day when `--end` is omitted | `Optional<LocalDate>` |
| `-e` | `--end` | `YYYY-MM-DD` | End date (inclusive; requires `--start`) | `Optional<LocalDate>` |
| `-a` | `--append` | `FILE` | Target markdown file path to append content to | `Optional<String>` |
| `-c` | `--content` | `TEXT` | Markdown content to append (requires `--append`) | `Optional<String>` |
| `-o` | `--out` | `DIR` | Target output directory | `/mnt/c/workspace/TESTS` |
| `-r` | `--region` | `REGION` | Holiday region (`NZ`, `NZ-AKL`, `NZ-WLG`, `NZ-CHC`, `NZ-OTA`, `NZ-STL`, `NZ-TKI`, `NZ-HKB`, `NZ-MBH`, `NZ-NSN`, `NZ-WTC`, `NZ-STC`, `AU`, `US`, `UK`, `NONE`) | `NZ` |
| `-w` | `--work-days` | `DAYS` | Active working days as range or comma-separated list (e.g., `MON-THU`, `MON,TUE,THU,FRI`) | `MON-FRI` |
| | `--weekend-days` | `DAYS` | Non-working/weekend days as range or list (e.g., `FRI-SUN`, `WED,SAT,SUN`, `NONE`; mutually exclusive with `--work-days`) | `SAT,SUN` |
| `-T` | `--template` | `FILE` | External daily markdown template file (overrides built-in template) | `Optional<String>` |
| | `--friday-template` | `FILE` | External Friday reflection template file (overrides built-in Friday block) | `Optional<String>` |
| | `--no-friday-template` | — | Disable appending the Friday reflection block on Fridays | `boolean` |
| `-d` | `--dry-run`, `--dryrun` | — | Preview actions without creating or modifying files | `boolean` |
| `-v` | `--verbose` | — | Enable verbose logging (detailed `DEBUG` diagnostic output) | `boolean` |
| `-q` | `--quiet` | — | Suppress informational and warning output; only show errors | `boolean` |
| `-h` | `--help` | — | Show help message and exit | `boolean` |
| `-V` | `--version` | — | Show version from JAR manifest (`Implementation-Version`) and exit | `boolean` |

### Configurable Work Schedules (`WorkSchedule`)

Customize which days of the week are active work days vs. off/weekend days:

- **`-w, --work-days <DAYS>`**: Specify active working days using ranges (`MON-THU`, `TUE-FRI`, `SUN-THU`), comma-separated lists (`MON,TUE,THU,FRI`), or mixed expressions (`MON-WED,FRI`), case-insensitively with short or full weekday names.
- **`--weekend-days <DAYS>`**: Specify non-working/off days instead (e.g., `FRI-SUN`, `WED,SAT,SUN`, or `NONE` for a 7-day schedule). Cannot be combined with `--work-days` and must leave at least 1 working day.
- **`--this-week` Range Resolution**: Automatically spans from the schedule's first working day to its last working day in the current week (for example, Mon–Thu for `MON-THU`, Tue–Fri for `TUE-FRI`, Sun–Thu for `SUN-THU`, or Mon–Fri with Wed skipped for `MON,TUE,THU,FRI`).
- **End-of-Week Reflection Day**: Automatically appends the end-of-week reflection block (`templates/worklog-friday.md` or `--friday-template`) on the **last working day** of the configured schedule (Thursday for `MON-THU`, Friday for `MON-FRI`/`TUE-FRI`/`MON,TUE,THU,FRI`, or disabled with `--no-friday-template`).

### Customizable Templates (`WorkLogTemplates`)

Override either the daily worklog layout, the Friday reflection block, or both using UTF-8 external files:

- `-T, --template <FILE>`: Replaces the built-in `templates/worklog-day.md`.
- `--friday-template <FILE>`: Replaces the built-in `templates/worklog-friday.md` appended on the end-of-week reflection day.
- `--no-friday-template`: Disables appending any Friday reflection block (cannot be combined with `--friday-template`).
- **Up-front Validation**: External template files are validated and loaded before generation—even in `--dry-run` mode—returning exit code `2` (`USAGE`) if missing, unreadable, a directory, or invalid UTF-8. Empty templates or unrecognized placeholders emit a `[WARN]` log while preserving unknown tokens verbatim.

#### Supported Template Placeholders

Available in both daily and Friday templates (example date `2026-03-06`):

| Placeholder | Description | Example Value |
| --- | --- | --- |
| `{{title_date}}` | Standardized file-name date (`yyyy-MM-dd-EEEE`) | `2026-03-06-Friday` |
| `{{date}}` | ISO-8601 date (`yyyy-MM-dd`) | `2026-03-06` |
| `{{day_of_week}}` | Full weekday name (`EEEE`) | `Friday` |
| `{{year}}` | 4-digit year | `2026` |
| `{{month}}` | Zero-padded month (`01`–`12`) | `03` |
| `{{month_name}}` | Full month name (`MMMM`) | `March` |
| `{{day}}` | Zero-padded day of month (`01`–`31`) | `06` |
| `{{week_number}}` | Zero-padded ISO week of year (`01`–`53`) | `10` |

### Dynamic Multi-Year & Multi-Region Holidays (`Holidays`)

- **Any Gregorian Year**: Movable holidays (Good Friday, Easter Monday, King's Birthday, Labour Day, Memorial Day, Thanksgiving, UK Bank Holidays, etc.) and statutory weekend observances (NZ Mondayisation/Tuesdayisation, US Friday/Monday observance, UK substitute days) are computed dynamically per year—including ranges spanning year boundaries (e.g., Dec 2026 → Jan 2027).
- **Matariki (NZ)**: Uses the official gazetted Schedule 1 dates (2022–2052) from the Te Kāhui o Matariki Public Holiday Act 2022.
- **Supported `--region` Codes** (case-insensitive; also accepts common aliases like `auckland`, `wellington`, `australia`, `usa`, `gb`):
  - `NZ` *(default)*: New Zealand national public holidays.
  - `NZ-AKL`, `NZ-WLG`, `NZ-CHC`, `NZ-OTA`, `NZ-STL`, `NZ-TKI`, `NZ-HKB`, `NZ-MBH`, `NZ-NSN`, `NZ-WTC`, `NZ-STC`: NZ national holidays plus the corresponding provincial anniversary day.
  - `AU`, `US`, `UK`: Australia national, United States federal, and UK (England & Wales) bank holidays.
  - `NONE`: Disables public holiday skipping (only skips weekends/off days).

### Structured Logging Levels (`WorkLogLogger`)

Log lines are prefixed with their structured level (`[DEBUG]`, `[INFO]`, `[WARN]`, `[ERROR]`):

| CLI Flag | Active Level | Output Behavior |
| --- | --- | --- |
| *(default)* | `INFO` | Emits `[INFO]`, `[WARN]` (e.g. overwriting an existing file), `[ERROR]`, and output summaries (generated count, skipped weekend/holiday counts, and generated file paths). |
| `-v`, `--verbose` | `DEBUG` | Includes everything from `INFO` plus `[DEBUG]` diagnostics (resolved execution config, template load size, per-date evaluation, UTF-8 byte counts, and exception stack traces). |
| `-q`, `--quiet` | `ERROR` | Suppresses all non-error output (`stdout` stays silent on success); only `[ERROR]` messages are emitted. |

Combining `--verbose` and `--quiet` is rejected with exit code `2` (`USAGE`).

### `call()` / `run()` Execution Flow

When executed via Picocli (`new CommandLine(new WorkLogConfig()).execute(args)`), `call()` returns `CommandLine.ExitCode.OK` (`0`) on success or `CommandLine.ExitCode.USAGE` (`2`) on invalid/conflicting arguments:

1. **Logging & Mode Conflict Check**: Rejects combining `--verbose` and `--quiet`, rejects combining `--append`/`--content` with any date generation flag (`--today`, `--this-week`, `--start`, `--end`), template option (`--template`, `--friday-template`, `--no-friday-template`), or work schedule option (`--work-days`, `--weekend-days`), rejects combining `--friday-template` and `--no-friday-template`, rejects combining `--work-days` and `--weekend-days`, and rejects combining more than one date mode (`--today` vs `--this-week` vs `--start`/`--end`).
2. **Append Mode**: When `--append` and `--content` are both supplied:
   - In dry-run mode (`--dry-run` / `--dryrun`), prints mock append logs and summary without touching disk.
   - Otherwise calls `addContentToMarkdownFile(...)` to append a dated header (`## yyyy-MM-dd-EEEE appending`), content, and an append summary.
   - Rejects providing only one of `--append` or `--content`.
3. **Schedule & Date Resolution**:
   - Resolves `WorkSchedule` from `--work-days` or `--weekend-days` (default `MON-FRI`).
   - `--today`: Sets both `startDate` and `endDate` to `today()`.
   - `--this-week`: Resolves `startDate` and `endDate` to the first and last working days of the current week per `WorkSchedule`.
   - `--start` alone: Defaults `endDate = startDate` to generate a single day.
   - `--end` alone: Returns usage error (`--end requires --start`).
4. **Validation & Single-Write Generation**:
   - Validates `endDate >= startDate` and span ≤ 30 days via `isValidDateRange` / `performDateValidation`, validates non-blank `--out`, resolves `--region` via `Holidays.Region.parse`, and resolves/validates daily & Friday templates via `WorkLogTemplates.resolve` (even in `--dry-run` mode).
   - Iterates each date in range, skipping configured off/weekend days (`WorkSchedule.isOffDay`) and public holidays for the resolved region (`Holidays.isHoliday`), warning when overwriting an existing file, rendering date placeholders in both daily and Friday templates, combining them on the schedule's last working day when enabled, and writing each file in a single UTF-8 `Files.writeString` call directly under `<out>/` followed by a structured summary with generated and skipped counts.

---

## Javadoc Generation

`:javadoc` enforces strict `-Xdoclint:all` and `-Werror` checks with UTF-8 encoding (warnings fail the build):

```bash
./gradlew :java-utilities:worklog-cli:javadoc
```

Generated HTML output:
```
java-utilities/worklog-cli/build/docs/javadoc/index.html
```

Open the generated Javadoc HTML in a browser:

```bash
# Linux desktop
xdg-open java-utilities/worklog-cli/build/docs/javadoc/index.html

# WSL (opens in Windows default browser)
explorer.exe "$(wslpath -w java-utilities/worklog-cli/build/docs/javadoc/index.html)"
```

---

## Testing & Verification

### Unit Test Suite & Coverage

Automated JUnit 5 + AssertJ tests live in `src/test/java/org/utils/WorkLogConfigTest.java`, `src/test/java/org/utils/WorkLogLoggerTest.java`, `src/test/java/org/utils/WorkLogTemplatesTest.java`, `src/test/java/org/utils/WorkScheduleTest.java`, and `src/test/java/org/utils/HolidaysTest.java`. Running `:test` automatically finalizes with `jacocoTestReport` and `jacocoTestCoverageVerification` (enforcing ≥ 80% coverage on `org.utils.WorkLogConfig`):

```bash
./gradlew :java-utilities:worklog-cli:test
```

Generated report paths:

| Report | Format | Path |
| --- | --- | --- |
| JUnit Test Results | HTML | `java-utilities/worklog-cli/build/reports/tests/test/index.html` |
| JaCoCo Code Coverage | HTML | `java-utilities/worklog-cli/build/reports/jacoco/test/html/index.html` |
| JaCoCo Code Coverage | XML | `java-utilities/worklog-cli/build/reports/jacoco/test/jacocoTestReport.xml` |

Open the HTML reports in a browser after running tests:

```bash
# Linux desktop
xdg-open java-utilities/worklog-cli/build/reports/tests/test/index.html
xdg-open java-utilities/worklog-cli/build/reports/jacoco/test/html/index.html

# WSL (opens in Windows default browser)
explorer.exe "$(wslpath -w java-utilities/worklog-cli/build/reports/tests/test/index.html)"
explorer.exe "$(wslpath -w java-utilities/worklog-cli/build/reports/jacoco/test/html/index.html)"
```

### Interactive Smoke Testing

```bash
# Display help and version
./gradlew :java-utilities:worklog-cli:run --args="--help"
./gradlew :java-utilities:worklog-cli:run --args="--version"

# Dry-run for today (default, verbose, and quiet), regional holidays, custom templates, and custom work schedules
./gradlew :java-utilities:worklog-cli:run --args="--today --dry-run"
./gradlew :java-utilities:worklog-cli:run --args="--today --dry-run --verbose"
./gradlew :java-utilities:worklog-cli:run --args="--today --dry-run --quiet"
./gradlew :java-utilities:worklog-cli:run --args="-s 2027-01-25 -e 2027-01-29 --region NZ-WLG --dry-run"
./gradlew :java-utilities:worklog-cli:run --args="--today --template /path/to/custom-day.md --no-friday-template --dry-run"
./gradlew :java-utilities:worklog-cli:run --args="--this-week --work-days MON-THU --dry-run --verbose"
./gradlew :java-utilities:worklog-cli:run --args="--this-week --weekend-days WED,SAT,SUN --dry-run"
./gradlew :java-utilities:worklog-cli:run --args="--this-week --dry-run"

# Dry-run append operation
./gradlew :java-utilities:worklog-cli:run --args="-a /tmp/test.md -c 'Smoke test note' --dry-run"
```

---

## Future Work

- [x] **Enhanced Logging**: Add structured logging levels (`--verbose` / `--quiet`) alongside output summaries.
- [x] **Dynamic & Multi-Year Holiday Support**: Expand `Holidays.java` to dynamically calculate movable holidays or support multi-year / multi-region holiday sets.
- [x] **Customizable Templates**: Allow specifying external template files via CLI option instead of relying solely on built-in classpath resources.
- [x] **Configurable Work Schedules**: Support custom work-week definitions (e.g. 4-day work weeks or custom weekend days).
- [x] **Javadoc Cleanup**: Add Javadoc comments to resolve remaining public API Javadoc warnings.
