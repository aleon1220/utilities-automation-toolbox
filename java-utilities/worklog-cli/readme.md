# WorkLog CLI (`java-utilities/worklog-cli`)

← Back to [java-utilities README](../README.md)

`org.utils` is a Java 25 CLI utility designed for automated worklog markdown creation, New Zealand public holiday filtering, date range calculations, and markdown content append operations.

---

## Architecture & Code Structure

The CLI module consists of four components under `src/main/java/org/utils`:

- **`WorkLogConfig.java`**: Core Picocli CLI command and markdown file generator. Implements `Callable<Integer>` (returning standard CLI exit codes) with a backward-compatible `run()` method and a `Clock`-injectable `today()` helper for deterministic testing.
- **`WorkLogLogger.java`**: Lightweight structured console logger with ordered severity/verbosity levels (`ERROR`, `WARN`, `INFO`, `DEBUG`), routing `ERROR` messages to `stderr` and `WARN`/`INFO`/`DEBUG` messages to `stdout`.
- **`Holidays.java`**: Dynamic, multi-year, multi-region public holiday engine. Computes movable holidays (Easter/Good Friday/Easter Monday, nth-weekday and nearest-Monday rules, statutory Mondayisation/Tuesdayisation, US federal Friday/Monday observance, UK substitute bank holidays), official NZ Matariki dates (2022–2052), NZ regional anniversary days, and caches results per `(year, Region)`.
- **`WorkLogDisplay.java`**: Diagnostic display utility for rendering formatted holiday schedules (for any year and `Holidays.Region`), counting days remaining until the end of the month, and calculating ISO/NZ week numbers using `WeekFields`.

---

## Picocli CLI & Execution Flow (`WorkLogConfig`)

### Command Definition & CLI Options

`WorkLogConfig` is annotated with `@Command(name = "worklog-cli", versionProvider = WorkLogConfig.ManifestVersionProvider.class, ...)`:

| Short | Long Flag(s) | Parameter | Description | Default / Type |
| --- | --- | --- | --- | --- |
| | `--today` | — | Generate a worklog for today (`today()`) | `boolean` |
| `-t` | `--this-week` | — | Generate worklogs for the current work week (Mon–Fri) | `boolean` |
| `-s` | `--start` | `YYYY-MM-DD` | Start date (inclusive); generates a single day when `--end` is omitted | `Optional<LocalDate>` |
| `-e` | `--end` | `YYYY-MM-DD` | End date (inclusive; requires `--start`) | `Optional<LocalDate>` |
| `-a` | `--append` | `FILE` | Target markdown file path to append content to | `Optional<String>` |
| `-c` | `--content` | `TEXT` | Markdown content to append (requires `--append`) | `Optional<String>` |
| `-o` | `--out` | `DIR` | Target output directory | `/mnt/c/workspace/TESTS` |
| `-r` | `--region` | `REGION` | Holiday region (`NZ`, `NZ-AKL`, `NZ-WLG`, `NZ-CHC`, `NZ-OTA`, `NZ-STL`, `NZ-TKI`, `NZ-HKB`, `NZ-MBH`, `NZ-NSN`, `NZ-WTC`, `NZ-STC`, `AU`, `US`, `UK`, `NONE`) | `NZ` |
| `-d` | `--dry-run`, `--dryrun` | — | Preview actions without creating or modifying files | `boolean` |
| `-v` | `--verbose` | — | Enable verbose logging (detailed `DEBUG` diagnostic output) | `boolean` |
| `-q` | `--quiet` | — | Suppress informational and warning output; only show errors | `boolean` |
| `-h` | `--help` | — | Show help message and exit | `boolean` |
| `-V` | `--version` | — | Show version from JAR manifest (`Implementation-Version`) and exit | `boolean` |

### Dynamic Multi-Year & Multi-Region Holidays (`Holidays`)

- **Any Gregorian Year**: Movable holidays (Good Friday, Easter Monday, King's Birthday, Labour Day, Memorial Day, Thanksgiving, UK Bank Holidays, etc.) and statutory weekend observances (NZ Mondayisation/Tuesdayisation, US Friday/Monday observance, UK substitute days) are computed dynamically per year—including ranges spanning year boundaries (e.g., Dec 2026 → Jan 2027).
- **Matariki (NZ)**: Uses the official gazetted Schedule 1 dates (2022–2052) from the Te Kāhui o Matariki Public Holiday Act 2022.
- **Supported `--region` Codes** (case-insensitive; also accepts common aliases like `auckland`, `wellington`, `australia`, `usa`, `gb`):
  - `NZ` *(default)*: New Zealand national public holidays.
  - `NZ-AKL`, `NZ-WLG`, `NZ-CHC`, `NZ-OTA`, `NZ-STL`, `NZ-TKI`, `NZ-HKB`, `NZ-MBH`, `NZ-NSN`, `NZ-WTC`, `NZ-STC`: NZ national holidays plus the corresponding provincial anniversary day.
  - `AU`, `US`, `UK`: Australia national, United States federal, and UK (England & Wales) bank holidays.
  - `NONE`: Disables public holiday skipping (only skips weekends).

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

1. **Logging & Mode Conflict Check**: Rejects combining `--verbose` and `--quiet`, rejects combining `--append`/`--content` with any date generation flag (`--today`, `--this-week`, `--start`, `--end`), and rejects combining more than one date mode (`--today` vs `--this-week` vs `--start`/`--end`).
2. **Append Mode**: When `--append` and `--content` are both supplied:
   - In dry-run mode (`--dry-run` / `--dryrun`), prints mock append logs and summary without touching disk.
   - Otherwise calls `addContentToMarkdownFile(...)` to append a dated header (`## yyyy-MM-dd-EEEE appending`), content, and an append summary.
   - Rejects providing only one of `--append` or `--content`.
3. **Date Resolution**:
   - `--today`: Sets both `startDate` and `endDate` to `today()`.
   - `--this-week`: Sets `startDate` to Monday and `endDate` to Friday of the current week.
   - `--start` alone: Defaults `endDate = startDate` to generate a single day.
   - `--end` alone: Returns usage error (`--end requires --start`).
4. **Validation & Single-Write Generation**:
   - Validates `endDate >= startDate` and span ≤ 30 days via `isValidDateRange` / `performDateValidation`, validates non-blank `--out`, and resolves `--region` via `Holidays.Region.parse`.
   - Loads `templates/worklog-day.md` once per run (skipped in dry-run mode).
   - Iterates each date in range, skipping weekends (`isWeekend`) and public holidays for the resolved region (`Holidays.isHoliday`), warning when overwriting an existing file, appending `textFridayTemplate` in-memory on Fridays, and writing each file in a single UTF-8 `Files.writeString` call directly under `<out>/` followed by a structured summary with generated and skipped counts.

---

## Javadoc Generation

```bash
./gradlew :java-utilities:worklog-cli:javadoc
```

Generated HTML output:
```
java-utilities/worklog-cli/build/docs/javadoc/index.html
```

---

## Testing & Verification

### Unit Test Suite & Coverage

Automated JUnit 5 + AssertJ tests live in `src/test/java/org/utils/WorkLogConfigTest.java`, `src/test/java/org/utils/WorkLogLoggerTest.java`, and `src/test/java/org/utils/HolidaysTest.java`, with JaCoCo enforcing ≥ 80% coverage on `org.utils.WorkLogConfig`:

```bash
./gradlew :java-utilities:worklog-cli:test
```

### Interactive Smoke Testing

```bash
# Display help and version
./gradlew :java-utilities:worklog-cli:run --args="--help"
./gradlew :java-utilities:worklog-cli:run --args="--version"

# Dry-run for today (default, verbose, and quiet), regional holiday sets, and the current work week
./gradlew :java-utilities:worklog-cli:run --args="--today --dry-run"
./gradlew :java-utilities:worklog-cli:run --args="--today --dry-run --verbose"
./gradlew :java-utilities:worklog-cli:run --args="--today --dry-run --quiet"
./gradlew :java-utilities:worklog-cli:run --args="-s 2027-01-25 -e 2027-01-29 --region NZ-WLG --dry-run"
./gradlew :java-utilities:worklog-cli:run --args="--this-week --dry-run"

# Dry-run append operation
./gradlew :java-utilities:worklog-cli:run --args="-a /tmp/test.md -c 'Smoke test note' --dry-run"
```

---

## Future Work

- [x] **Enhanced Logging**: Add structured logging levels (`--verbose` / `--quiet`) alongside output summaries.
- [x] **Dynamic & Multi-Year Holiday Support**: Expand `Holidays.java` to dynamically calculate movable holidays or support multi-year / multi-region holiday sets.
- [ ] **Customizable Templates**: Allow specifying external template files via CLI option instead of relying solely on built-in classpath resources.
- [ ] **Configurable Work Schedules**: Support custom work-week definitions (e.g. 4-day work weeks or custom weekend days).
- [ ] **Javadoc Cleanup**: Add Javadoc comments to resolve remaining public API Javadoc warnings.
