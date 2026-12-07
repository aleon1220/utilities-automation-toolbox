package org.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import org.utils.WorkLogLogger.LogLevel;
import picocli.CommandLine;

class WorkLogConfigTest {

    @Test
    void methodRunWorkLogCliReturnsTrue() {
        WorkLogConfig classUnderTest = new WorkLogConfig();
        classUnderTest.baseOutputDir = "mocked";
        assertDoesNotThrow(() -> classUnderTest.run(), "run() should execute without throwing an exception");
    }

    @Test
    void accessibleMethodExists() {
        assertDoesNotThrow(() -> {
            WorkLogConfig.class.getDeclaredMethod("isValidDateRange", LocalDate.class, LocalDate.class);
        });
    }

    @Test
    void testDryRunExecutionWithThisWeek() {
        WorkLogConfig classUnderTest = new WorkLogConfig();
        classUnderTest.dryrun = true;
        classUnderTest.thisWeek = true;
        classUnderTest.baseOutputDir = "mocked";
        assertDoesNotThrow(() -> classUnderTest.run());
    }

    @Test
    void testDryRunExecutionWithExplicitDates() {
        WorkLogConfig classUnderTest = new WorkLogConfig();
        classUnderTest.dryrun = true;
        classUnderTest.startDate = Optional.of(LocalDate.of(2026, 3, 1));
        classUnderTest.endDate = Optional.of(LocalDate.of(2026, 3, 31));
        classUnderTest.baseOutputDir = "mocked";
        assertDoesNotThrow(() -> classUnderTest.run());
    }

    @Test
    void testIsWeekend() {
        LocalDate monday = LocalDate.of(2026, 3, 2);
        LocalDate friday = LocalDate.of(2026, 3, 6);
        LocalDate saturday = LocalDate.of(2026, 3, 7);
        LocalDate sunday = LocalDate.of(2026, 3, 8);

        assertThat(WorkLogConfig.isWeekend(monday)).isFalse();
        assertThat(WorkLogConfig.isWeekend(friday)).isFalse();
        assertThat(WorkLogConfig.isWeekend(saturday)).isTrue();
        assertThat(WorkLogConfig.isWeekend(sunday)).isTrue();
    }

    @Test
    void testIsNZHoliday() {
        LocalDate waitangiDay = LocalDate.of(2026, 2, 6);
        LocalDate anzacMonday = LocalDate.of(2026, 4, 27);
        LocalDate matariki = LocalDate.of(2026, 7, 10);
        LocalDate boxingDay = LocalDate.of(2026, 12, 26);
        LocalDate normalDay = LocalDate.of(2026, 3, 15);

        assertThat(WorkLogConfig.isNZHoliday(waitangiDay)).isTrue();
        assertThat(WorkLogConfig.isNZHoliday(anzacMonday)).isTrue();
        assertThat(WorkLogConfig.isNZHoliday(matariki)).isTrue();
        assertThat(WorkLogConfig.isNZHoliday(boxingDay)).isTrue();
        assertThat(WorkLogConfig.isNZHoliday(normalDay)).isFalse();
    }

    @Test
    void testValidDateRange() {
        LocalDate start = LocalDate.of(2026, 3, 1);
        LocalDate end = LocalDate.of(2026, 3, 15);
        LocalDate tooLongEnd = LocalDate.of(2026, 4, 15);
        LocalDate beforeStart = LocalDate.of(2026, 2, 15);

        assertThat(WorkLogConfig.isValidDateRange(start, end)).isTrue();
        assertThat(WorkLogConfig.isValidDateRange(start, tooLongEnd)).isFalse();
        assertThat(WorkLogConfig.isValidDateRange(start, beforeStart)).isFalse();
    }

    @Test
    void testDateValidationResult() {
        WorkLogConfig.DateValidationResult result = WorkLogConfig.performDateValidation(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 15));
        assertThat(result.valid()).isTrue();
        assertThat(result.hasError()).isFalse();

        WorkLogConfig.DateValidationResult resultError = WorkLogConfig.performDateValidation(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 15));
        assertThat(resultError.valid()).isFalse();
        assertThat(resultError.hasError()).isTrue();
    }

    @Test
    void testEndOfMonthBoundary() {
        LocalDate start = LocalDate.of(2026, 2, 28);
        LocalDate leapYearEnd = LocalDate.of(2024, 2, 29); // 2024 is leap

        assertThat(WorkLogConfig.isValidDateRange(LocalDate.of(2024, 2, 1), leapYearEnd)).isTrue();
        assertThat(WorkLogConfig.isValidDateRange(LocalDate.of(2026, 2, 1), start)).isTrue();
    }

    @Test
    void testCreateMarkdownFiles(@TempDir Path tempDir) throws IOException {
        WorkLogConfig config = new WorkLogConfig();
        config.baseOutputDir = tempDir.toString();
        config.startDate = Optional.of(LocalDate.of(2026, 3, 5)); // Thursday
        config.endDate = Optional.of(LocalDate.of(2026, 3, 6)); // Friday

        config.createMarkdownFiles();

        String todayStr = LocalDate.now().format(DateTimeFormatter.ISO_DATE);
        assertThat(Files.exists(tempDir.resolve(todayStr))).isFalse();

        String thursName = "2026-03-05-Thursday.md";
        String friName = "2026-03-06-Friday.md";

        Path thursFile = tempDir.resolve(thursName);
        Path friFile = tempDir.resolve(friName);

        assertThat(Files.exists(thursFile)).isTrue();
        assertThat(Files.exists(friFile)).isTrue();

        String thursContent = Files.readString(thursFile);
        String friContent = Files.readString(friFile);

        assertThat(thursContent).contains("2026-03-05-Thursday");
        assertThat(thursContent).doesNotContain("week_reflection");

        assertThat(friContent).contains("2026-03-06-Friday");
        assertThat(friContent).contains("week_reflection"); // Friday template appended
    }

    @Test
    void testCreateMarkdownFilesLogsOutputDirectoryAndGeneratedFiles(@TempDir Path tempDir) {
        WorkLogConfig config = new WorkLogConfig();
        config.baseOutputDir = tempDir.toString();
        config.startDate = Optional.of(LocalDate.of(2026, 3, 5)); // Thursday
        config.endDate = Optional.of(LocalDate.of(2026, 3, 6)); // Friday

        PrintStream originalOut = System.out;
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        try {
            System.setOut(new PrintStream(outputStream, true, StandardCharsets.UTF_8));
            config.createMarkdownFiles();
        } finally {
            System.setOut(originalOut);
        }

        String output = outputStream.toString(StandardCharsets.UTF_8);

        assertThat(output).contains("Output directory: " + tempDir);
        assertThat(output).contains("Target output directory: " + tempDir);
        assertThat(output).contains("Summary: 2 file(s) generated in " + tempDir);
        assertThat(output).contains("Generated file:");
        assertThat(output).contains("2026-03-05-Thursday.md");
        assertThat(output).contains("2026-03-06-Friday.md");
    }

    @Test
    void testCreateMarkdownFilesDryRunSummaryLog(@TempDir Path tempDir) {
        WorkLogConfig config = new WorkLogConfig();
        config.dryrun = true;
        config.baseOutputDir = tempDir.toString();
        config.startDate = Optional.of(LocalDate.of(2026, 3, 5)); // Thursday
        config.endDate = Optional.of(LocalDate.of(2026, 3, 6)); // Friday

        PrintStream originalOut = System.out;
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        try {
            System.setOut(new PrintStream(outputStream, true, StandardCharsets.UTF_8));
            config.createMarkdownFiles();
        } finally {
            System.setOut(originalOut);
        }

        String output = outputStream.toString(StandardCharsets.UTF_8);
        assertThat(output).contains("[DRY RUN] Summary: 2 file(s) would be generated in");
    }

    @Test
    void testCreateMarkdownFilesDryRunDoesNotDuplicateDates(@TempDir Path tempDir) {
        WorkLogConfig config = new WorkLogConfig();
        config.dryrun = true;
        config.baseOutputDir = tempDir.toString();
        config.startDate = Optional.of(LocalDate.of(2026, 3, 5)); // Thursday
        config.endDate = Optional.of(LocalDate.of(2026, 3, 6)); // Friday

        PrintStream originalOut = System.out;
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        try {
            System.setOut(new PrintStream(outputStream, true, StandardCharsets.UTF_8));
            config.createMarkdownFiles();
        } finally {
            System.setOut(originalOut);
        }

        String output = outputStream.toString(StandardCharsets.UTF_8);

        assertThat(countOccurrences(output, "Would create file 2026-03-05-Thursday.md")).isEqualTo(1);
        assertThat(countOccurrences(output, "Would create file 2026-03-06-Friday.md")).isEqualTo(1);
    }

    @Test
    void testCreateMarkdownFilesInvalidRange() {
        WorkLogConfig config = new WorkLogConfig();
        config.startDate = Optional.empty(); // missing
        config.createMarkdownFiles(); // Should just return early
    }

    @Test
    void testCreateMarkdownFilesInvalidDates() {
        WorkLogConfig config = new WorkLogConfig();
        config.startDate = Optional.of(LocalDate.of(2026, 4, 1)); 
        config.endDate = Optional.of(LocalDate.of(2026, 3, 1)); 
        config.createMarkdownFiles(); // Should just print error and return
    }

    @Test
    void testAddContentToMarkdownFile(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test.md");
        Files.writeString(file, "Initial content\n");

        WorkLogConfig.addContentToMarkdownFile(file.toString(), "extra data");

        String content = Files.readString(file);
        assertThat(content).contains("Initial content");
        assertThat(content).contains("extra data");
        assertThat(content).contains("appending");
    }

    @Test
    void testAddContentToMarkdownFileWithPath(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test-path.md");
        Files.writeString(file, "# Existing Header\n");

        WorkLogConfig.addContentToMarkdownFile(file, "content added via Path");

        String content = Files.readString(file);
        assertThat(content).contains("# Existing Header");
        assertThat(content).contains("content added via Path");
        assertThat(content).contains("appending");
    }

    @Test
    void testAddContentToMarkdownFileCreatesParentDirectory(@TempDir Path tempDir) throws IOException {
        Path nestedFile = tempDir.resolve("nested").resolve("sub").resolve("new-file.md");

        WorkLogConfig.addContentToMarkdownFile(nestedFile, "auto created dirs");

        assertThat(Files.exists(nestedFile)).isTrue();
        String content = Files.readString(nestedFile);
        assertThat(content).contains("auto created dirs");
    }

    @Test
    void testAddContentToMarkdownFileNullAndEmpty() {
        assertDoesNotThrow(() -> WorkLogConfig.addContentToMarkdownFile((String) null, "content"));
        assertDoesNotThrow(() -> WorkLogConfig.addContentToMarkdownFile("", "content"));
        assertDoesNotThrow(() -> WorkLogConfig.addContentToMarkdownFile("   ", "content"));
        assertDoesNotThrow(() -> WorkLogConfig.addContentToMarkdownFile((Path) null, "content"));
    }

    @Test
    void testRunAppendMode(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("append-run.md");
        Files.writeString(file, "Run initial\n");

        WorkLogConfig config = new WorkLogConfig();
        config.appendFile = Optional.of(file.toString());
        config.appendContent = Optional.of("run append content");
        config.run();

        String content = Files.readString(file);
        assertThat(content).contains("Run initial");
        assertThat(content).contains("run append content");
    }

    @Test
    void testRunAppendModeDryRun(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("append-dryrun.md");
        Files.writeString(file, "Dry run initial\n");

        WorkLogConfig config = new WorkLogConfig();
        config.dryrun = true;
        config.appendFile = Optional.of(file.toString());
        config.appendContent = Optional.of("dry run content");

        PrintStream originalOut = System.out;
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(outputStream, true, StandardCharsets.UTF_8));
            config.run();
        } finally {
            System.setOut(originalOut);
        }

        String output = outputStream.toString(StandardCharsets.UTF_8);
        assertThat(output).contains("[DRY RUN] Would append content to");
        assertThat(output).contains("dry run content");

        String fileContent = Files.readString(file);
        assertThat(fileContent).isEqualTo("Dry run initial\n");
    }

    @Test
    void testRunAppendMissingArgs() {
        WorkLogConfig config = new WorkLogConfig();
        config.appendFile = Optional.of("some/path.md");
        // appendContent is empty
        assertDoesNotThrow(() -> config.run());

        WorkLogConfig config2 = new WorkLogConfig();
        config2.appendContent = Optional.of("some content");
        // appendFile is empty
        assertDoesNotThrow(() -> config2.run());
    }

    @Test
    void testCommandLineExecuteAppend(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("cli-append.md");
        Files.writeString(file, "CLI initial\n");

        int exitCode = new CommandLine(new WorkLogConfig())
                .execute("-a", file.toString(), "-c", "CLI appended note");

        assertThat(exitCode).isEqualTo(0);
        String content = Files.readString(file);
        assertThat(content).contains("CLI initial");
        assertThat(content).contains("CLI appended note");
    }

    @Test
    void testTodayGeneratesSingleFileForWeekday(@TempDir Path tempDir) throws IOException {
        LocalDate thursday = LocalDate.of(2026, 3, 5);
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(thursday);
        config.today = true;
        config.baseOutputDir = tempDir.toString();

        config.run();

        Path expectedFile = tempDir.resolve("2026-03-05-Thursday.md");
        assertThat(Files.exists(expectedFile)).isTrue();
        assertThat(Files.exists(tempDir.resolve("2026-03-05"))).isFalse();

        String content = Files.readString(expectedFile);
        assertThat(content).contains("2026-03-05-Thursday");
        assertThat(content).doesNotContain("week_reflection");
    }

    @Test
    void testTodayGeneratesFridayWithReflection(@TempDir Path tempDir) throws IOException {
        LocalDate friday = LocalDate.of(2026, 3, 6);
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(friday);
        config.today = true;
        config.baseOutputDir = tempDir.toString();

        config.run();

        Path expectedFile = tempDir.resolve("2026-03-06-Friday.md");
        assertThat(Files.exists(expectedFile)).isTrue();
        assertThat(Files.exists(tempDir.resolve("2026-03-06"))).isFalse();

        String content = Files.readString(expectedFile);
        assertThat(content).contains("2026-03-06-Friday");
        assertThat(content).contains("week_reflection");
    }

    @Test
    void testTodaySkipsWeekend(@TempDir Path tempDir) {
        LocalDate saturday = LocalDate.of(2026, 3, 7);
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(saturday);
        config.today = true;
        config.baseOutputDir = tempDir.toString();

        String output = captureStdout(config::run);

        assertThat(output).contains("Skipping Weekend for 2026-03-07-Saturday");
        assertThat(output).contains("Summary: 0 file(s) generated in");
        assertThat(Files.exists(tempDir.resolve("2026-03-07-Saturday.md"))).isFalse();
        assertThat(Files.exists(tempDir.resolve("2026-03-07"))).isFalse();
    }

    @Test
    void testTodaySkipsNZHoliday(@TempDir Path tempDir) {
        LocalDate waitangiDay = LocalDate.of(2026, 2, 6);
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(waitangiDay);
        config.today = true;
        config.baseOutputDir = tempDir.toString();

        String output = captureStdout(config::run);

        assertThat(output).contains("Skipping New Zealand holiday: Waitangi Day");
        assertThat(output).contains("Summary: 0 file(s) generated in");
        assertThat(Files.exists(tempDir.resolve("2026-02-06-Friday.md"))).isFalse();
        assertThat(Files.exists(tempDir.resolve("2026-02-06"))).isFalse();
    }

    @Test
    void testTodayDryRun(@TempDir Path tempDir) {
        LocalDate thursday = LocalDate.of(2026, 3, 5);
        Path targetDir = tempDir.resolve("12-December");
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(thursday);
        config.today = true;
        config.dryrun = true;
        config.baseOutputDir = targetDir.toString();

        String output = captureStdout(config::run);

        assertThat(output).contains("[DRY RUN] Would create file 2026-03-05-Thursday.md at path "
                + targetDir.resolve("2026-03-05-Thursday.md"));
        assertThat(output).contains("[DRY RUN] Summary: 1 file(s) would be generated in " + targetDir);
        assertThat(Files.exists(targetDir)).isFalse();
    }

    @Test
    void testConflictingOptionsReturnUsageExitCode(@TempDir Path tempDir) {
        WorkLogConfig conflictThisWeek = new WorkLogConfig();
        conflictThisWeek.today = true;
        conflictThisWeek.thisWeek = true;
        conflictThisWeek.baseOutputDir = tempDir.toString();

        String outputThisWeek = captureStdout(() -> assertThat(conflictThisWeek.call()).isEqualTo(CommandLine.ExitCode.USAGE));
        assertThat(outputThisWeek).contains("Cannot combine --today, --this-week, and --start/--end");

        WorkLogConfig conflictStart = new WorkLogConfig();
        conflictStart.today = true;
        conflictStart.startDate = Optional.of(LocalDate.of(2026, 3, 1));
        conflictStart.baseOutputDir = tempDir.toString();

        String outputStart = captureStdout(() -> assertThat(conflictStart.call()).isEqualTo(CommandLine.ExitCode.USAGE));
        assertThat(outputStart).contains("Cannot combine --today, --this-week, and --start/--end");

        WorkLogConfig conflictThisWeekAndEnd = new WorkLogConfig();
        conflictThisWeekAndEnd.thisWeek = true;
        conflictThisWeekAndEnd.endDate = Optional.of(LocalDate.of(2026, 3, 5));
        conflictThisWeekAndEnd.baseOutputDir = tempDir.toString();

        String outputWeekEnd = captureStdout(() -> assertThat(conflictThisWeekAndEnd.call()).isEqualTo(CommandLine.ExitCode.USAGE));
        assertThat(outputWeekEnd).contains("Cannot combine --today, --this-week, and --start/--end");

        WorkLogConfig conflictAppendAndToday = new WorkLogConfig();
        conflictAppendAndToday.today = true;
        conflictAppendAndToday.appendFile = Optional.of(tempDir.resolve("note.md").toString());
        conflictAppendAndToday.appendContent = Optional.of("note");

        String outputAppendConflict = captureStdout(() -> assertThat(conflictAppendAndToday.call()).isEqualTo(CommandLine.ExitCode.USAGE));
        assertThat(outputAppendConflict).contains("Cannot combine --append/--content with date generation options");
    }

    @Test
    void testStartWithoutEndGeneratesSingleDay(@TempDir Path tempDir) throws IOException {
        LocalDate tuesday = LocalDate.of(2026, 3, 10);
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(tuesday);

        int exitCode = new CommandLine(config)
                .execute("--start", "2026-03-10", "--out", tempDir.toString());

        assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        Path expectedFile = tempDir.resolve("2026-03-10-Tuesday.md");
        assertThat(Files.exists(expectedFile)).isTrue();
        assertThat(Files.exists(tempDir.resolve("2026-03-10"))).isFalse();
        assertThat(Files.readString(expectedFile)).contains("2026-03-10-Tuesday");
    }

    @Test
    void testEndWithoutStartReturnsUsageError(@TempDir Path tempDir) {
        WorkLogConfig config = new WorkLogConfig();

        String output = captureStdout(() -> {
            int exitCode = new CommandLine(config)
                    .execute("--end", "2026-03-10", "--out", tempDir.toString());
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.USAGE);
        });

        assertThat(output).contains("--end requires --start");
    }

    @Test
    void testDryRunAndLegacyDryrunAliasesBothWork(@TempDir Path tempDir) {
        LocalDate wednesday = LocalDate.of(2026, 3, 4);
        Path dashDir = tempDir.resolve("dry-run-dash");
        Path legacyDir = tempDir.resolve("dry-run-legacy");

        WorkLogConfig dryRunDash = new WorkLogConfig();
        dryRunDash.clock = fixedClock(wednesday);
        int codeDash = new CommandLine(dryRunDash).execute("--today", "--dry-run", "--out", dashDir.toString());
        assertThat(codeDash).isEqualTo(CommandLine.ExitCode.OK);
        assertThat(Files.exists(dashDir)).isFalse();

        WorkLogConfig dryRunLegacy = new WorkLogConfig();
        dryRunLegacy.clock = fixedClock(wednesday);
        int codeLegacy = new CommandLine(dryRunLegacy).execute("--today", "--dryrun", "--out", legacyDir.toString());
        assertThat(codeLegacy).isEqualTo(CommandLine.ExitCode.OK);
        assertThat(Files.exists(legacyDir)).isFalse();
    }

    @Test
    void testVersionOptionExitsZero() {
        int exitCode = new CommandLine(new WorkLogConfig()).execute("--version");
        assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
    }

    @Test
    void testCommandLineExecuteToday(@TempDir Path tempDir) throws IOException {
        LocalDate wednesday = LocalDate.of(2026, 3, 4);
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(wednesday);

        int exitCode = new CommandLine(config)
                .execute("--today", "--out", tempDir.toString());

        assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        Path expectedFile = tempDir.resolve("2026-03-04-Wednesday.md");
        assertThat(Files.exists(expectedFile)).isTrue();
        assertThat(Files.exists(tempDir.resolve("2026-03-04"))).isFalse();
        assertThat(Files.readString(expectedFile)).contains("2026-03-04-Wednesday");
    }

    @Test
    void testCommandLineExecuteTodayCreatesFilesDirectlyInNestedTargetDirectory(@TempDir Path tempDir) throws IOException {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        Path targetDir = tempDir.resolve("2026").resolve("12-December");
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(monday);

        int exitCode = new CommandLine(config)
                .execute("--today", "--out", targetDir.toString());

        assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        Path expectedFile = targetDir.resolve("2026-12-07-Monday.md");
        assertThat(Files.exists(expectedFile)).isTrue();
        assertThat(Files.exists(targetDir.resolve("2026-12-07"))).isFalse();
        assertThat(Files.readString(expectedFile)).contains("2026-12-07-Monday");
    }

    @Test
    void testBlankOutputDirectoryReturnsUsageExitCode() {
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(LocalDate.of(2026, 12, 7));

        String output = captureStdout(() -> {
            int exitCode = new CommandLine(config).execute("--today", "--out", "   ");
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.USAGE);
        });

        assertThat(output).contains("Output directory (--out) cannot be empty.");
    }

    @Test
    void testCommandLineExecuteInvalidRangeReturnsUsageExitCode(@TempDir Path tempDir) {
        String err = captureStderr(() -> {
            int exitCode = new CommandLine(new WorkLogConfig())
                    .execute("--start", "2026-04-01", "--end", "2026-03-01", "--out", tempDir.toString());
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.USAGE);
        });
        assertThat(err).contains("[ERROR]");
        assertThat(err).contains("endDate cannot be before startDate");
    }

    @Test
    void testVerboseModeOutputsDebugDiagnosticsAlongsideSummary(@TempDir Path tempDir) throws IOException {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        Path targetDir = tempDir.resolve("12-December");
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(monday);

        String output = captureStdout(() -> {
            int exitCode = new CommandLine(config)
                    .execute("--today", "--out", targetDir.toString(), "--verbose");
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        });

        assertThat(config.logger.getLevel()).isEqualTo(LogLevel.DEBUG);
        assertThat(output).contains("[DEBUG] Execution config: mode=today");
        assertThat(output).contains("logLevel=DEBUG");
        assertThat(output).contains("[DEBUG] Creating output directory: " + targetDir);
        assertThat(output).contains("[DEBUG] Loaded template 'templates/worklog-day.md'");
        assertThat(output).contains("[DEBUG] Evaluating date 2026-12-07 (MONDAY): eligible worklog day");
        assertThat(output).contains("[DEBUG] Writing ");
        assertThat(output).contains("[INFO] 📋 Summary: 1 file(s) generated in " + targetDir
                + " (skipped: 0 weekend(s), 0 holiday(s))");
        assertThat(Files.exists(targetDir.resolve("2026-12-07-Monday.md"))).isTrue();
    }

    @Test
    void testDefaultModeOmitsDebugMessagesAndShowsInfoSummary(@TempDir Path tempDir) {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(monday);

        String output = captureStdout(() -> {
            int exitCode = new CommandLine(config)
                    .execute("--today", "--out", tempDir.toString());
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        });

        assertThat(config.logger.getLevel()).isEqualTo(LogLevel.INFO);
        assertThat(output).doesNotContain("[DEBUG]");
        assertThat(output).contains("[INFO] ");
        assertThat(output).contains("[INFO] 📋 Summary: 1 file(s) generated in " + tempDir
                + " (skipped: 0 weekend(s), 0 holiday(s))");
    }

    @Test
    void testQuietModeSuppressesStdoutWhileCreatingFiles(@TempDir Path tempDir) {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        WorkLogConfig config = new WorkLogConfig();
        config.clock = fixedClock(monday);

        String output = captureStdout(() -> {
            int exitCode = new CommandLine(config)
                    .execute("--today", "--out", tempDir.toString(), "--quiet");
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        });

        assertThat(config.logger.getLevel()).isEqualTo(LogLevel.ERROR);
        assertThat(output).isEmpty();
        assertThat(Files.exists(tempDir.resolve("2026-12-07-Monday.md"))).isTrue();
    }

    @Test
    void testQuietModeStillEmitsErrorsOnInvalidDateRange(@TempDir Path tempDir) {
        String err = captureStderr(() -> {
            int exitCode = new CommandLine(new WorkLogConfig())
                    .execute("--start", "2026-04-01", "--end", "2026-03-01", "--out", tempDir.toString(), "-q");
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.USAGE);
        });

        assertThat(err).contains("[ERROR]");
        assertThat(err).contains("endDate cannot be before startDate");
    }

    @Test
    void testVerboseAndQuietConflictReturnsUsageExitCode(@TempDir Path tempDir) {
        WorkLogConfig config = new WorkLogConfig();

        String output = captureStdout(() -> {
            int exitCode = new CommandLine(config)
                    .execute("--today", "--out", tempDir.toString(), "--verbose", "--quiet");
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.USAGE);
        });

        assertThat(output).contains("[ERROR] Cannot combine --verbose (-v) and --quiet (-q).");
    }

    @Test
    void testResolveLogLevelRejectsVerboseAndQuietCombined() {
        WorkLogConfig config = new WorkLogConfig();
        config.verbose = true;
        config.quiet = true;

        assertThatThrownBy(config::resolveLogLevel)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot combine --verbose (-v) and --quiet (-q)");
    }

    @Test
    void testOverwritingExistingFileLogsWarningAndQuietSuppressesWarning(@TempDir Path tempDir) throws IOException {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        Path existingFile = tempDir.resolve("2026-12-07-Monday.md");
        Files.writeString(existingFile, "old content");

        WorkLogConfig dryRunConfig = new WorkLogConfig();
        dryRunConfig.clock = fixedClock(monday);
        String dryRunOut = captureStdout(() -> {
            int code = new CommandLine(dryRunConfig)
                    .execute("--today", "--dry-run", "--out", tempDir.toString());
            assertThat(code).isEqualTo(CommandLine.ExitCode.OK);
        });
        assertThat(dryRunOut).contains("[WARN] Target file already exists (would overwrite): " + existingFile);

        WorkLogConfig normalConfig = new WorkLogConfig();
        normalConfig.clock = fixedClock(monday);
        String normalOut = captureStdout(() -> {
            int code = new CommandLine(normalConfig)
                    .execute("--today", "--out", tempDir.toString());
            assertThat(code).isEqualTo(CommandLine.ExitCode.OK);
        });
        assertThat(normalOut).contains("[WARN] Overwriting existing file: " + existingFile);

        WorkLogConfig quietConfig = new WorkLogConfig();
        quietConfig.clock = fixedClock(monday);
        String quietOut = captureStdout(() -> {
            int code = new CommandLine(quietConfig)
                    .execute("--today", "--out", tempDir.toString(), "-q");
            assertThat(code).isEqualTo(CommandLine.ExitCode.OK);
        });
        assertThat(quietOut).isEmpty();
    }

    @Test
    void testSummaryIncludesSkippedWeekendAndHolidayCounts(@TempDir Path tempDir) {
        // 2026-02-05 (Thu), 2026-02-06 (Waitangi Day - Fri), 2026-02-07 (Sat), 2026-02-08 (Sun), 2026-02-09 (Mon)
        WorkLogConfig config = new WorkLogConfig();

        String output = captureStdout(() -> {
            int exitCode = new CommandLine(config)
                    .execute("--start", "2026-02-05", "--end", "2026-02-09", "--out", tempDir.toString(), "-v");
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        });

        assertThat(output).contains("[DEBUG] Evaluating date 2026-02-06 (FRIDAY): skipped (NZ holiday: Waitangi Day)");
        assertThat(output).contains("[DEBUG] Evaluating date 2026-02-07 (SATURDAY): skipped (weekend)");
        assertThat(output).contains("[INFO] 📋 Summary: 2 file(s) generated in " + tempDir
                + " (skipped: 2 weekend(s), 1 holiday(s))");
    }

    @Test
    void testAppendModeSupportsVerboseAndQuiet(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("nested").resolve("append-log.md");

        String verboseOut = captureStdout(() -> {
            int exitCode = new CommandLine(new WorkLogConfig())
                    .execute("-a", file.toString(), "-c", "Verbose note", "-v");
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        });
        assertThat(verboseOut).contains("[DEBUG] Execution config: mode=append");
        assertThat(verboseOut).contains("[DEBUG] Creating parent directory:");
        assertThat(verboseOut).contains("[INFO] 📋 Summary: appended ");

        String quietOut = captureStdout(() -> {
            int exitCode = new CommandLine(new WorkLogConfig())
                    .execute("-a", file.toString(), "-c", "Quiet note", "-q");
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        });
        assertThat(quietOut).isEmpty();

        String content = Files.readString(file);
        assertThat(content).contains("Verbose note");
        assertThat(content).contains("Quiet note");
    }

    @Test
    void testCrossYearRangeSkipsHolidaysAcross2026And2027(@TempDir Path tempDir) {
        // 2026-12-24 (Thu) through 2027-01-05 (Tue):
        // Weekends: Dec 26 (Sat), Dec 27 (Sun), Jan 2 (Sat), Jan 3 (Sun) -> 4 weekends
        // NZ Holidays on weekdays: Dec 25 (Christmas), Dec 28 (Boxing Day Observed),
        // Jan 1 (New Year's Day), Jan 4 (Day after New Year's Day Observed) -> 4 holidays
        // Generated weekdays: Dec 24, Dec 29, Dec 30, Dec 31, Jan 5 -> 5 files
        String output = captureStdout(() -> {
            int exitCode = new CommandLine(new WorkLogConfig())
                    .execute("--start", "2026-12-24", "--end", "2027-01-05", "--out", tempDir.toString());
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        });

        assertThat(output).contains("Skipping New Zealand holiday: Christmas Day");
        assertThat(output).contains("Skipping New Zealand holiday: Boxing Day (Observed)");
        assertThat(output).contains("Skipping New Zealand holiday: New Year's Day");
        assertThat(output).contains("Skipping New Zealand holiday: Day after New Year's Day (Observed)");
        assertThat(output).contains("Summary: 5 file(s) generated in " + tempDir
                + " (skipped: 4 weekend(s), 4 holiday(s))");

        assertThat(Files.exists(tempDir.resolve("2026-12-24-Thursday.md"))).isTrue();
        assertThat(Files.exists(tempDir.resolve("2026-12-28-Monday.md"))).isFalse();
        assertThat(Files.exists(tempDir.resolve("2027-01-01-Friday.md"))).isFalse();
        assertThat(Files.exists(tempDir.resolve("2027-01-04-Monday.md"))).isFalse();
        assertThat(Files.exists(tempDir.resolve("2027-01-05-Tuesday.md"))).isTrue();
    }

    @Test
    void testRegionalAndInternationalHolidayRegionsViaCli(@TempDir Path tempDir) {
        // Auckland Anniversary 2026 is Mon 2026-01-26
        Path aklDir = tempDir.resolve("akl");
        String aklOut = captureStdout(() -> {
            int exitCode = new CommandLine(new WorkLogConfig())
                    .execute("--start", "2026-01-26", "--out", aklDir.toString(), "--region", "NZ-AKL", "-v");
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.OK);
        });
        assertThat(aklOut).contains("region=NZ-AKL");
        assertThat(aklOut).contains("Skipping New Zealand (Auckland) holiday: Auckland Anniversary Day");
        assertThat(Files.exists(aklDir.resolve("2026-01-26-Monday.md"))).isFalse();

        // US region skips 2026-07-03 (Independence Day Observed) but NOT Waitangi Day (2026-02-06)
        Path usDir = tempDir.resolve("us");
        String usOut = captureStdout(() -> {
            int code1 = new CommandLine(new WorkLogConfig())
                    .execute("--start", "2026-07-03", "--out", usDir.toString(), "-r", "US");
            assertThat(code1).isEqualTo(CommandLine.ExitCode.OK);
            int code2 = new CommandLine(new WorkLogConfig())
                    .execute("--start", "2026-02-06", "--out", usDir.toString(), "-r", "US");
            assertThat(code2).isEqualTo(CommandLine.ExitCode.OK);
        });
        assertThat(usOut).contains("Skipping United States holiday: Independence Day (Observed)");
        assertThat(Files.exists(usDir.resolve("2026-07-03-Friday.md"))).isFalse();
        assertThat(Files.exists(usDir.resolve("2026-02-06-Friday.md"))).isTrue();

        // NONE disables holiday skipping (even on Christmas Day)
        Path noneDir = tempDir.resolve("none");
        int noneCode = new CommandLine(new WorkLogConfig())
                .execute("--start", "2026-12-25", "--out", noneDir.toString(), "--region", "NONE");
        assertThat(noneCode).isEqualTo(CommandLine.ExitCode.OK);
        assertThat(Files.exists(noneDir.resolve("2026-12-25-Friday.md"))).isTrue();
    }

    @Test
    void testUnknownRegionReturnsUsageExitCode(@TempDir Path tempDir) {
        String output = captureStdout(() -> {
            int exitCode = new CommandLine(new WorkLogConfig())
                    .execute("--start", "2026-03-10", "--out", tempDir.toString(), "--region", "ATLANTIS");
            assertThat(exitCode).isEqualTo(CommandLine.ExitCode.USAGE);
        });

        assertThat(output).contains("[ERROR] Unknown holiday region 'ATLANTIS'");
        assertThat(output).contains("Supported regions:");
    }

    private static Clock fixedClock(LocalDate date) {
        ZoneId zone = ZoneId.systemDefault();
        return Clock.fixed(date.atStartOfDay(zone).toInstant(), zone);
    }

    private static String captureStdout(Runnable action) {
        PrintStream originalOut = System.out;
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(outputStream, true, StandardCharsets.UTF_8));
            action.run();
        } finally {
            System.setOut(originalOut);
        }
        return outputStream.toString(StandardCharsets.UTF_8);
    }

    private static String captureStderr(Runnable action) {
        PrintStream originalErr = System.err;
        ByteArrayOutputStream errStream = new ByteArrayOutputStream();
        try {
            System.setErr(new PrintStream(errStream, true, StandardCharsets.UTF_8));
            action.run();
        } finally {
            System.setErr(originalErr);
        }
        return errStream.toString(StandardCharsets.UTF_8);
    }

    private static int countOccurrences(String text, String search) {
        int count = 0;
        int index = 0;

        while ((index = text.indexOf(search, index)) != -1) {
            count++;
            index += search.length();
        }

        return count;
    }
}
