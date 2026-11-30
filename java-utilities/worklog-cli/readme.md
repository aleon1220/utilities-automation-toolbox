# WorkLog CLI (`java-utilities/worklog-cli`)

← Back to [java-utilities README](../README.md)

`org.utils` is a Java 25 CLI utility designed for automated worklog markdown creation, New Zealand public holiday filtering, date range calculations, and markdown content append operations.

---

## Architecture & Code Structure

The CLI module consists of three components under `src/main/java/org/utils`:

- **`WorkLogConfig.java`**: Core Picocli CLI command and markdown file generator. Implements `Callable<Integer>` (returning standard CLI exit codes) with a backward-compatible `run()` method and a `Clock`-injectable `today()` helper for deterministic testing.
- **`Holidays.java`**: Reference dataset for New Zealand public holidays (`NZ_HOLIDAYS_2026`), exposing `isNZHoliday(LocalDate)` and `getNZHolidayName(LocalDate)`.
- **`WorkLogDisplay.java`**: Diagnostic display utility for rendering formatted holiday schedules, counting days remaining until the end of the month, and calculating ISO/NZ week numbers using `WeekFields`.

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
| `-o` | `--out` | `DIR` | Base output directory | `/mnt/c/workspace/TESTS` |
| `-d` | `--dry-run`, `--dryrun` | — | Preview actions without creating or modifying files | `boolean` |
| `-h` | `--help` | — | Show help message and exit | `boolean` |
| `-V` | `--version` | — | Show version from JAR manifest (`Implementation-Version`) and exit | `boolean` |

### `call()` / `run()` Execution Flow

When executed via Picocli (`new CommandLine(new WorkLogConfig()).execute(args)`), `call()` returns `CommandLine.ExitCode.OK` (`0`) on success or `CommandLine.ExitCode.USAGE` (`2`) on invalid/conflicting arguments:

1. **Mode Conflict Check**: Rejects combining `--append`/`--content` with any date generation flag (`--today`, `--this-week`, `--start`, `--end`), and rejects combining more than one date mode (`--today` vs `--this-week` vs `--start`/`--end`).
2. **Append Mode**: When `--append` and `--content` are both supplied:
   - In dry-run mode (`--dry-run` / `--dryrun`), prints mock append logs without touching disk.
   - Otherwise calls `addContentToMarkdownFile(String, String)` to append a dated header (`## yyyy-MM-dd-EEEE appending`) and content.
   - Rejects providing only one of `--append` or `--content`.
3. **Date Resolution**:
   - `--today`: Sets both `startDate` and `endDate` to `today()`.
   - `--this-week`: Sets `startDate` to Monday and `endDate` to Friday of the current week.
   - `--start` alone: Defaults `endDate = startDate` to generate a single day.
   - `--end` alone: Returns usage error (`--end requires --start`).
4. **Validation & Single-Write Generation**:
   - Validates `endDate >= startDate` and span ≤ 30 days via `isValidDateRange` / `performDateValidation`.
   - Loads `templates/worklog-day.md` once per run (skipped in dry-run mode).
   - Iterates each date in range, skipping weekends (`isWeekend`) and NZ public holidays (`Holidays.isNZHoliday`), appending `textFridayTemplate` in-memory on Fridays before writing each file in a single UTF-8 `Files.writeString` call under `<out>/<YYYY-MM-DD>/`.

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

Automated JUnit 5 + AssertJ tests live in `src/test/java/org/utils/WorkLogConfigTest.java`, with JaCoCo enforcing ≥ 80% coverage on `org.utils.WorkLogConfig`:

```bash
./gradlew :java-utilities:worklog-cli:test
```

### Interactive Smoke Testing

```bash
# Display help and version
./gradlew :java-utilities:worklog-cli:run --args="--help"
./gradlew :java-utilities:worklog-cli:run --args="--version"

# Dry-run for today, a single date, and the current work week
./gradlew :java-utilities:worklog-cli:run --args="--today --dry-run"
./gradlew :java-utilities:worklog-cli:run --args="-s 2026-03-10 --dry-run"
./gradlew :java-utilities:worklog-cli:run --args="--this-week --dry-run"

# Dry-run append operation
./gradlew :java-utilities:worklog-cli:run --args="-a /tmp/test.md -c 'Smoke test note' --dry-run"
```

---

## Future Work

- [ ] **Enhanced Logging**: Add structured logging levels (`--verbose` / `--quiet`) alongside output summaries.
- [ ] **Dynamic & Multi-Year Holiday Support**: Expand `Holidays.java` to dynamically calculate movable holidays or support multi-year / multi-region holiday sets.
- [ ] **Customizable Templates**: Allow specifying external template files via CLI option instead of relying solely on built-in classpath resources.
- [ ] **Configurable Work Schedules**: Support custom work-week definitions (e.g. 4-day work weeks or custom weekend days).
- [ ] **Javadoc Cleanup**: Add Javadoc comments to resolve remaining public API Javadoc warnings.
