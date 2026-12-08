package org.utils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;

import org.utils.Holidays.Region;
import org.utils.WorkLogLogger.LogLevel;
import org.utils.WorkLogTemplates.LoadedTemplate;
import org.utils.WorkLogTemplates.TemplateSet;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
        name = "worklog-cli",
        versionProvider = WorkLogConfig.ManifestVersionProvider.class,
        description = "%nGenerate daily markdown worklogs (skipping weekends and public holidays) or append timestamped notes.%n",
        footer = {
                "%nExamples:",
                "  Generate today's worklog:",
                "    worklog-cli --today",
                "  Generate today's worklog directly into a target directory:",
                "    worklog-cli --today --out /path/to/worklogs",
                "  Generate worklogs for the current work week (Mon-Fri):",
                "    worklog-cli --this-week",
                "  Generate worklogs for a 4-day work week (Mon-Thu) or custom weekend days:",
                "    worklog-cli --this-week --work-days MON-THU",
                "    worklog-cli --this-week --weekend-days WED,SAT,SUN",
                "  Generate a single specific day:",
                "    worklog-cli --start 2026-03-10",
                "  Generate a custom date range (max 30 days):",
                "    worklog-cli --start 2026-03-01 --end 2026-03-31",
                "  Generate worklogs with a regional or international holiday calendar:",
                "    worklog-cli --start 2027-01-25 --end 2027-01-29 --region NZ-WLG",
                "  Generate today's worklog with a custom template:",
                "    worklog-cli --today --template /path/to/my-day.md",
                "  Generate a week with custom daily and Friday templates (or disable Friday block):",
                "    worklog-cli --this-week -T /path/to/day.md --friday-template /path/to/friday.md",
                "    worklog-cli --this-week --no-friday-template",
                "  Preview without writing files:",
                "    worklog-cli --today --dry-run",
                "  Preview with verbose diagnostic logging:",
                "    worklog-cli --today --dry-run --verbose",
                "  Run quietly (suppress non-error output):",
                "    worklog-cli --today --quiet",
                "  Append a note to an existing markdown file:",
                "    worklog-cli --append /path/to/file.md --content \"Completed ticket PROJ-123\""
        },
        sortOptions = false)
public class WorkLogConfig implements Callable<Integer> {
    @Option(names = { "--today" }, description = "Generate a worklog for today")
    boolean today;

    @Option(names = { "-t", "--this-week" }, description = "Generate worklogs for the current work week (default: Mon-Fri)")
    boolean thisWeek;

    @Option(names = { "-s", "--start" }, paramLabel = "YYYY-MM-DD",
            description = "Start date (inclusive); generates a single day when --end is omitted")
    Optional<LocalDate> startDate = Optional.empty();

    @Option(names = { "-e", "--end" }, paramLabel = "YYYY-MM-DD",
            description = "End date (inclusive; requires --start)")
    Optional<LocalDate> endDate = Optional.empty();

    @Option(names = { "-a", "--append" }, paramLabel = "FILE",
            description = "Target markdown file path to append content to")
    Optional<String> appendFile = Optional.empty();

    @Option(names = { "-c", "--content" }, paramLabel = "TEXT",
            description = "Markdown content to append (requires --append)")
    Optional<String> appendContent = Optional.empty();

    @Option(names = { "-o", "--out" }, paramLabel = "DIR", defaultValue = "/mnt/c/workspace/TESTS",
            description = "Target output directory (default: ${DEFAULT-VALUE})")
    String baseOutputDir = "/mnt/c/workspace/TESTS";

    @Option(names = { "-r", "--region" }, paramLabel = "REGION", defaultValue = "NZ",
            description = "Holiday region (NZ, NZ-AKL, NZ-WLG, NZ-CHC, NZ-OTA, NZ-STL, NZ-TKI, NZ-HKB, NZ-MBH, NZ-NSN, NZ-WTC, NZ-STC, AU, US, UK, NONE; default: ${DEFAULT-VALUE})")
    String holidayRegion = "NZ";

    @Option(names = { "-w", "--work-days" }, paramLabel = "DAYS",
            description = "Active working days as range or comma-separated list (e.g. MON-THU, MON,TUE,THU,FRI; default: MON-FRI)")
    Optional<String> workDaysOption = Optional.empty();

    @Option(names = { "--weekend-days" }, paramLabel = "DAYS",
            description = "Non-working/weekend days as range or comma-separated list (e.g. FRI-SUN, WED,SAT,SUN; mutually exclusive with --work-days)")
    Optional<String> weekendDaysOption = Optional.empty();

    @Option(names = { "-T", "--template" }, paramLabel = "FILE",
            description = "External daily markdown template file (overrides built-in template)")
    Optional<String> templateFile = Optional.empty();

    @Option(names = { "--friday-template" }, paramLabel = "FILE",
            description = "External Friday reflection template file (overrides built-in Friday block)")
    Optional<String> fridayTemplateFile = Optional.empty();

    @Option(names = { "--no-friday-template" },
            description = "Disable appending the Friday reflection block on Fridays")
    boolean noFridayTemplate;

    @Option(names = { "-d", "--dry-run", "--dryrun" },
            description = "Preview actions without creating or modifying files")
    boolean dryrun;

    @Option(names = { "-v", "--verbose" },
            description = "Enable verbose logging (detailed DEBUG diagnostic output)")
    boolean verbose;

    @Option(names = { "-q", "--quiet" },
            description = "Suppress informational and warning output; only show errors")
    boolean quiet;

    @Option(names = { "-h", "--help" }, usageHelp = true, description = "Show this help message and exit")
    boolean help;

    @Option(names = { "-V", "--version" }, versionHelp = true, description = "Show version information and exit")
    boolean versionRequested;

    Clock clock = Clock.systemDefaultZone();

    final WorkLogLogger logger = new WorkLogLogger();

    LocalDate today() {
        return LocalDate.now(clock);
    }

    Region resolveHolidayRegion() {
        return Region.parse(holidayRegion);
    }

    WorkSchedule resolveWorkSchedule() {
        return WorkSchedule.resolve(workDaysOption, weekendDaysOption);
    }

    TemplateSet resolveTemplates() {
        return WorkLogTemplates.resolve(templateFile, fridayTemplateFile, noFridayTemplate);
    }

    LogLevel resolveLogLevel() {
        if (verbose && quiet) {
            throw new IllegalStateException("Cannot combine --verbose (-v) and --quiet (-q).");
        }
        if (verbose) {
            return LogLevel.DEBUG;
        }
        if (quiet) {
            return LogLevel.ERROR;
        }
        return LogLevel.INFO;
    }

    static class ManifestVersionProvider implements CommandLine.IVersionProvider {
        @Override
        public String[] getVersion() {
            Package pkg = WorkLogConfig.class.getPackage();
            String ver = (pkg != null && pkg.getImplementationVersion() != null)
                    ? pkg.getImplementationVersion()
                    : "dev";
            return new String[] { "worklog-cli " + ver };
        }
    }

    static String textFridayTemplate = WorkLogTemplates.loadClasspathResource(WorkLogTemplates.DEFAULT_FRIDAY_RESOURCE);

    static String loadResource(String resourcePath) {
        return WorkLogTemplates.loadClasspathResource(resourcePath);
    } // end of loadResource()

    static String formatDateForFileName(LocalDate date) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-EEEE");
        return formatter.format(date);
    }

    public void createMarkdownFiles() {
        logger.setLevel(resolveLogLevel());
        if (startDate.isEmpty() || endDate.isEmpty()) {
            logger.error("Start and end dates are required");
            return;
        }
        createMarkdownFiles(startDate.get());
    }

    public void createMarkdownFiles(LocalDate startDate) {
        logger.setLevel(resolveLogLevel());
        if (startDate == null || endDate.isEmpty()) {
            logger.error("Start and end dates are required");
            return;
        }
        if (!isValidDateRange(startDate, endDate.get())) {
            logger.error("Invalid date range");
            return;
        }

        Region region = resolveHolidayRegion();
        TemplateSet templates = resolveTemplates();
        WorkSchedule schedule = resolveWorkSchedule();
        createMarkdownFiles(startDate, region, templates, schedule);
    }

    private void createMarkdownFiles(
            LocalDate startDate,
            Region region,
            TemplateSet templates,
            WorkSchedule schedule) {
        try {
            if (dryrun) {
                logger.info("🧪 DRY RUN MODE ENABLED");
            }

            Path outputDir = resolveOutputDirectory();
            logger.info("📂 Target output directory: " + outputDir);
            if (!schedule.isDefault()) {
                logger.infof("📅 Using custom work schedule: workDays=%s (offDays=%s, reflectionDay=%s)",
                        schedule.formatWorkDays(), schedule.formatOffDays(), schedule.lastWorkDay());
            }

            LoadedTemplate dailyTemplate = templates.daily();
            logger.debugf("Loaded template '%s' (%d chars)",
                    dailyTemplate.source(), dailyTemplate.content().length());
            if (dailyTemplate.external()) {
                logger.info("🧩 Using custom daily template: " + dailyTemplate.source());
                if (dailyTemplate.content().isBlank()) {
                    logger.warn("Custom daily template is empty: " + dailyTemplate.source());
                }
            }
            warnUnknownPlaceholders(dailyTemplate);

            if (templates.friday().isPresent()) {
                LoadedTemplate fridayTemplate = templates.friday().get();
                logger.debugf("Loaded Friday template '%s' (%d chars)",
                        fridayTemplate.source(), fridayTemplate.content().length());
                if (fridayTemplate.external()) {
                    logger.info("🧩 Using custom Friday template: " + fridayTemplate.source());
                    if (fridayTemplate.content().isBlank()) {
                        logger.warn("Custom Friday template is empty: " + fridayTemplate.source());
                    }
                }
                warnUnknownPlaceholders(fridayTemplate);
            } else {
                logger.debug("Friday template disabled via --no-friday-template");
            }

            List<Path> createdFiles = new ArrayList<>();
            int skippedWeekends = 0;
            int skippedHolidays = 0;

            for (LocalDate date = startDate; !date.isAfter(endDate.get()); date = date.plusDays(1)) {

                if (isWeekend(date, schedule)) {
                    skippedWeekends++;
                    logger.debugf("Evaluating date %s (%s): skipped (weekend)", date, date.getDayOfWeek());
                    logger.info("Skipping Weekend for " + formatDateForFileName(date));
                    continue;
                }

                if (isHoliday(date, region)) {
                    skippedHolidays++;
                    String holidayName = Holidays.getHolidayName(date, region);
                    logger.debugf("Evaluating date %s (%s): skipped (%s holiday: %s)",
                            date, date.getDayOfWeek(), region.getCode(), holidayName);
                    logger.infof("Skipping %s holiday: %s", region.getDisplayName(), holidayName);
                    continue;
                }

                var standardizedDateName = formatDateForFileName(date);
                String fileName = standardizedDateName + ".md";
                Path filePath = outputDir.resolve(fileName);
                boolean isReflectionDay = schedule.isReflectionDay(date);
                boolean appendReflection = isReflectionDay && templates.friday().isPresent();
                boolean alreadyExists = Files.exists(filePath);

                logger.debugf("Evaluating date %s (%s): eligible worklog day (friday=%s, exists=%s)",
                        date, date.getDayOfWeek(), isReflectionDay, alreadyExists);

                if (dryrun) {
                    if (alreadyExists) {
                        logger.warn("Target file already exists (would overwrite): " + filePath);
                    }
                    logger.infof("📝 [DRY RUN] Would create file %s at path %s", fileName, filePath);
                    if (appendReflection) {
                        logger.infof("🛠️ [DRY RUN] Would add Friday Reflection block to file %s", fileName);
                    } else if (isReflectionDay) {
                        logger.debugf("Skipping Friday reflection block for %s (--no-friday-template)", fileName);
                    }
                    createdFiles.add(filePath);
                    continue;
                } // end of dryrun check

                String fullMarkdownContent = WorkLogTemplates.render(dailyTemplate.content(), date);
                if (appendReflection) {
                    String renderedFriday = WorkLogTemplates.render(templates.friday().get().content(), date);
                    fullMarkdownContent = WorkLogTemplates.combineDailyAndFriday(fullMarkdownContent, renderedFriday);
                }

                if (alreadyExists) {
                    logger.warn("Overwriting existing file: " + filePath);
                }

                int byteLength = fullMarkdownContent.getBytes(StandardCharsets.UTF_8).length;
                logger.debugf("Writing %d bytes (UTF-8) to %s", byteLength, filePath);
                Files.writeString(filePath, fullMarkdownContent, StandardCharsets.UTF_8);

                if (appendReflection) {
                    logger.infof("🔀 Friday Reflection block added to file %s", fileName);
                }

                logger.infof("✅ Created file %s at path %s", fileName, filePath);
                createdFiles.add(filePath);
            } // end of for loop iterating over dates

            if (dryrun) {
                logger.infof(
                        "📋 [DRY RUN] Summary: %d file(s) would be generated in %s (skipped: %d weekend(s), %d holiday(s))",
                        createdFiles.size(), outputDir, skippedWeekends, skippedHolidays);
            } else {
                logger.infof("📋 Summary: %d file(s) generated in %s (skipped: %d weekend(s), %d holiday(s))",
                        createdFiles.size(), outputDir, skippedWeekends, skippedHolidays);
                for (Path file : createdFiles) {
                    logger.info("📄 Generated file: " + file);
                }
            }
        } catch (IOException e) {
            logger.error("Error creating markdown files: " + e.getMessage(), e);
        } // end of catch block
    } // end of createMarkdownFiles()

    private void warnUnknownPlaceholders(LoadedTemplate template) {
        List<String> unknown = WorkLogTemplates.findUnknownPlaceholders(template.content());
        if (!unknown.isEmpty()) {
            logger.warnf("Template '%s' contains unrecognized placeholder(s): %s (supported: %s)",
                    template.source(),
                    String.join(", ", unknown),
                    WorkLogTemplates.supportedPlaceholdersDisplay());
        }
    }

    public static void addContentToMarkdownFile(String overrideMarkdownFilePath, String xtraMarkdownContent) {
        addContentToMarkdownFile(overrideMarkdownFilePath, xtraMarkdownContent, new WorkLogLogger());
    }

    static void addContentToMarkdownFile(String overrideMarkdownFilePath, String xtraMarkdownContent,
            WorkLogLogger activeLogger) {
        if (overrideMarkdownFilePath == null || overrideMarkdownFilePath.isBlank()) {
            activeLogger.error("File path cannot be null or empty");
            return;
        }
        addContentToMarkdownFile(Path.of(overrideMarkdownFilePath), xtraMarkdownContent, activeLogger);
    }

    public static void addContentToMarkdownFile(Path filePath, String xtraMarkdownContent) {
        addContentToMarkdownFile(filePath, xtraMarkdownContent, new WorkLogLogger());
    }

    static void addContentToMarkdownFile(Path filePath, String xtraMarkdownContent, WorkLogLogger activeLogger) {
        if (filePath == null) {
            activeLogger.error("File path cannot be null");
            return;
        }
        try {
            var headerWorkLogDayFormatted = String.format("## %s appending %n", formatDateForFileName(LocalDate.now()));
            String body = xtraMarkdownContent != null ? xtraMarkdownContent : "";
            String contentToAppend = headerWorkLogDayFormatted + body + System.lineSeparator();
            int byteLength = contentToAppend.getBytes(StandardCharsets.UTF_8).length;

            activeLogger.debugf("Appending %d bytes (UTF-8) to %s (exists=%s)",
                    byteLength, filePath, Files.exists(filePath));
            activeLogger.info("⏭️ markdown content to add: " + headerWorkLogDayFormatted + body);

            if (filePath.getParent() != null) {
                if (!Files.exists(filePath.getParent())) {
                    activeLogger.debug("Creating parent directory: " + filePath.getParent());
                }
                Files.createDirectories(filePath.getParent());
            }
            Files.writeString(filePath, contentToAppend, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            activeLogger.info("📝 markdown override added to file " + filePath);
            activeLogger.infof("📋 Summary: appended %d byte(s) to %s", byteLength, filePath);
        } catch (IOException e) {
            activeLogger.error("Error appending to file " + filePath + ": " + e.getMessage(), e);
        }
    }

    public static boolean isValidDateRange(LocalDate start, LocalDate end) {
        var result = performDateValidation(start, end);
        if (result.hasError()) {
            new WorkLogLogger(LogLevel.ERROR).error(result.errorMessage());
        }
        return !result.hasError();
    }

    record DateValidationResult(boolean valid, String errorMessage) {
        boolean hasError() {
            return !valid;
        }
    }

    static DateValidationResult performDateValidation(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            return new DateValidationResult(false,
                    "Date Error Validation: endDate cannot be before startDate");
        }

        long daysBetween = ChronoUnit.DAYS.between(start, end);
        if (daysBetween > 30) {
            return new DateValidationResult(false,
                    "Error: Date range cannot span more than a Month");
        }

        return new DateValidationResult(true, "");
    }

    static boolean isNZHoliday(LocalDate date) {
        // Returns TRUE if it IS a holiday (Simple check)
        return Holidays.isNZHoliday(date);
    }

    static boolean isHoliday(LocalDate date, Region region) {
        return Holidays.isHoliday(date, region);
    }

    static boolean isWeekend(LocalDate date) {
        return WorkSchedule.defaultSchedule().isOffDay(date);
    }

    static boolean isWeekend(LocalDate date, WorkSchedule schedule) {
        return schedule.isOffDay(date);
    }

    @Override
    public Integer call() {
        if (verbose && quiet) {
            return usageError("Cannot combine --verbose (-v) and --quiet (-q).");
        }
        logger.setLevel(resolveLogLevel());

        boolean hasAppendArgs = appendFile.isPresent() || appendContent.isPresent();
        boolean hasDateArgs = today || thisWeek || startDate.isPresent() || endDate.isPresent();
        boolean hasTemplateArgs = templateFile.isPresent() || fridayTemplateFile.isPresent() || noFridayTemplate;
        boolean hasScheduleArgs = workDaysOption.isPresent() || weekendDaysOption.isPresent();

        if (hasAppendArgs && hasDateArgs) {
            return usageError("Cannot combine --append/--content with date generation options.");
        }

        if (hasAppendArgs && hasTemplateArgs) {
            return usageError(
                    "Cannot combine --append/--content with template options (--template, --friday-template, --no-friday-template).");
        }

        if (hasAppendArgs && hasScheduleArgs) {
            return usageError(
                    "Cannot combine --append/--content with work schedule options (--work-days, --weekend-days).");
        }

        if (hasAppendArgs) {
            if (appendFile.isEmpty() || appendContent.isEmpty()) {
                return usageError("Both --append (-a) and --content (-c) are required to append content.");
            }
            logger.debugf("Execution config: mode=append, file=%s, contentChars=%d, dryRun=%s, logLevel=%s",
                    appendFile.get(), appendContent.get().length(), dryrun, logger.getLevel());
            if (dryrun) {
                logger.info("🧪 DRY RUN MODE ENABLED");
                logger.infof("📝 [DRY RUN] Would append content to %s", appendFile.get());
                logger.infof("⏭️ [DRY RUN] Content: %s", appendContent.get());
                logger.infof("📋 [DRY RUN] Summary: would append %d char(s) to %s",
                        appendContent.get().length(), appendFile.get());
                return CommandLine.ExitCode.OK;
            }
            addContentToMarkdownFile(appendFile.get(), appendContent.get(), logger);
            return CommandLine.ExitCode.OK;
        }

        if (fridayTemplateFile.isPresent() && noFridayTemplate) {
            return usageError("Cannot combine --friday-template and --no-friday-template.");
        }

        int selectedModes = (today ? 1 : 0)
                + (thisWeek ? 1 : 0)
                + ((startDate.isPresent() || endDate.isPresent()) ? 1 : 0);
        if (selectedModes > 1) {
            return usageError("Cannot combine --today, --this-week, and --start/--end.");
        }

        WorkSchedule schedule;
        try {
            schedule = resolveWorkSchedule();
        } catch (IllegalArgumentException e) {
            return usageError(e.getMessage());
        }

        if (today) {
            LocalDate currentDate = today();
            startDate = Optional.of(currentDate);
            endDate = Optional.of(currentDate);
        } else if (thisWeek) {
            LocalDate now = today();
            startDate = Optional.of(schedule.resolveWeekStart(now));
            endDate = Optional.of(schedule.resolveWeekEnd(now));
        } else if (startDate.isPresent() && endDate.isEmpty()) {
            endDate = startDate;
        } else if (startDate.isEmpty() && endDate.isPresent()) {
            return usageError("--end requires --start.");
        }

        if (startDate.isEmpty() || endDate.isEmpty()) {
            return usageError("Specify --today, --this-week, --start [--end], or --append/--content.");
        }

        if (!isValidDateRange(startDate.get(), endDate.get())) {
            return CommandLine.ExitCode.USAGE;
        }

        if (baseOutputDir == null || baseOutputDir.isBlank()) {
            return usageError("Output directory (--out) cannot be empty.");
        }

        Region region;
        try {
            region = resolveHolidayRegion();
        } catch (IllegalArgumentException e) {
            return usageError(e.getMessage());
        }

        TemplateSet templates;
        try {
            templates = resolveTemplates();
        } catch (IllegalArgumentException e) {
            return usageError(e.getMessage());
        }

        String mode = today ? "today" : (thisWeek ? "this-week" : "date-range");
        String fridaySource = templates.friday().map(LoadedTemplate::source).orElse("disabled");
        logger.debugf(
                "Execution config: mode=%s, start=%s, end=%s, out=%s, region=%s, workDays=%s, template=%s, fridayTemplate=%s, dryRun=%s, logLevel=%s",
                mode, startDate.get(), endDate.get(), baseOutputDir, region.getCode(),
                schedule.formatWorkDays(), templates.daily().source(), fridaySource, dryrun, logger.getLevel());

        createMarkdownFiles(startDate.get(), region, templates, schedule);
        return CommandLine.ExitCode.OK;
    }

    public void run() {
        call();
    }

    private int usageError(String message) {
        System.out.println("[ERROR] " + message);
        new CommandLine(this).usage(System.out);
        return CommandLine.ExitCode.USAGE;
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new WorkLogConfig()).execute(args);
        System.exit(exitCode);
    }

    private Path resolveOutputDirectory() {
        if (baseOutputDir == null || baseOutputDir.isBlank()) {
            throw new IllegalArgumentException("Output directory cannot be null or blank");
        }
        Path dir = Path.of(baseOutputDir);
        boolean exists = Files.exists(dir);

        if (dryrun) {
            logger.debugf("Output directory status: path=%s, exists=%s", dir, exists);
            logger.info("🛠️ [DRY RUN] Would ensure output directory exists: " + dir);
            return dir;
        }

        try {
            if (exists) {
                logger.debug("Output directory already exists: " + dir);
            } else {
                logger.debug("Creating output directory: " + dir);
            }
            Files.createDirectories(dir);
            logger.info("📁 Output directory: " + dir);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to create output directory: " + dir, e);
        }
        return dir;
    } // end of resolveOutputDirectory()
} // end of Class
