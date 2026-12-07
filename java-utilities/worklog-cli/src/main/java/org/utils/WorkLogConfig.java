package org.utils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
        name = "worklog-cli",
        versionProvider = WorkLogConfig.ManifestVersionProvider.class,
        description = "%nGenerate daily markdown worklogs (skipping weekends and NZ public holidays) or append timestamped notes.%n",
        footer = {
                "%nExamples:",
                "  Generate today's worklog:",
                "    worklog-cli --today",
                "  Generate today's worklog directly into a target directory:",
                "    worklog-cli --today --out /path/to/worklogs",
                "  Generate worklogs for the current work week (Mon-Fri):",
                "    worklog-cli --this-week",
                "  Generate a single specific day:",
                "    worklog-cli --start 2026-03-10",
                "  Generate a custom date range (max 30 days):",
                "    worklog-cli --start 2026-03-01 --end 2026-03-31",
                "  Preview without writing files:",
                "    worklog-cli --today --dry-run",
                "  Append a note to an existing markdown file:",
                "    worklog-cli --append /path/to/file.md --content \"Completed ticket PROJ-123\""
        },
        sortOptions = false)
public class WorkLogConfig implements Callable<Integer> {
    @Option(names = { "--today" }, description = "Generate a worklog for today")
    boolean today;

    @Option(names = { "-t", "--this-week" }, description = "Generate worklogs for the current work week (Mon-Fri)")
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

    @Option(names = { "-d", "--dry-run", "--dryrun" },
            description = "Preview actions without creating or modifying files")
    boolean dryrun;

    @Option(names = { "-h", "--help" }, usageHelp = true, description = "Show this help message and exit")
    boolean help;

    @Option(names = { "-V", "--version" }, versionHelp = true, description = "Show version information and exit")
    boolean versionRequested;

    Clock clock = Clock.systemDefaultZone();

    LocalDate today() {
        return LocalDate.now(clock);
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

    static String textFridayTemplate = """

            ## End of week Reflection 
            
            1. week_reflection
            2. week_learning
            3. next_week_goal

            """;

    static String loadResource(String resourcePath) {
        try (var in = WorkLogConfig.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in == null)
                throw new IllegalStateException("Template not found on classpath: " + resourcePath);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read resource: " + resourcePath, e);
        } // end of catch
    } // end of loadResource()

    static String formatDateForFileName(LocalDate date) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-EEEE");
        return formatter.format(date);
    }

    public void createMarkdownFiles() {
        if (startDate.isEmpty() || endDate.isEmpty()) {
            System.out.println("======= Start and end dates are required");
            return;
        }
        createMarkdownFiles(startDate.get());
    }

    public void createMarkdownFiles(LocalDate startDate) {
        if (startDate == null || endDate.isEmpty()) {
            System.out.println("======= Start and end dates are required");
            return;
        }
        if (!isValidDateRange(startDate, endDate.get())) {
            System.out.println("======= Invalid date range");
            return;
        }

        try {
            if (dryrun) {
                System.out.println("🧪 ======= DRY RUN MODE ENABLED =======");
            }

            Path outputDir = resolveOutputDirectory();
            System.out.println("======= 📂 Target output directory: " + outputDir);

            String template = dryrun ? null : loadResource("templates/worklog-day.md");
            List<Path> createdFiles = new ArrayList<>();

            for (LocalDate date = startDate; !date.isAfter(endDate.get()); date = date.plusDays(1)) {

                if (isWeekend(date)) {
                    System.out.println("======= Skipping Weekend for " + formatDateForFileName(date));
                    continue;
                }

                if (isNZHoliday(date)) {
                    System.out.println("======= Skipping new Zealand Holiday " + Holidays.getNZHolidayName(date));
                    continue;
                }

                var standardizedDateName = formatDateForFileName(date);
                String fileName = standardizedDateName + ".md";
                Path filePath = outputDir.resolve(fileName);
                boolean isFriday = date.getDayOfWeek() == DayOfWeek.FRIDAY;

                if (dryrun) {
                    System.out.printf("======= 📝 [DRY RUN] Would create file %s at path %s %n", fileName,
                            filePath);
                    if (isFriday) {
                        System.out.printf("======= 🛠️ [DRY RUN] Would add Friday Reflection block to file %s %n",
                                fileName);
                    }
                    createdFiles.add(filePath);
                    continue;
                } // end of dryrun check

                String fullMarkdownContent = template.replace("{{title_date}}", standardizedDateName);
                if (isFriday) {
                    fullMarkdownContent += textFridayTemplate;
                }

                Files.writeString(filePath, fullMarkdownContent, StandardCharsets.UTF_8);

                if (isFriday) {
                    System.out.printf("======= 🔀 Friday Reflection block added to file %s %n", fileName);
                }

                System.out.printf("======= ✅ Created file %s at path %s %n", fileName, filePath);
                createdFiles.add(filePath);
            } // end of for loop iterating over dates

            if (dryrun) {
                System.out.printf("======= 📋 [DRY RUN] Summary: %d file(s) would be generated in %s%n",
                        createdFiles.size(), outputDir);
            } else {
                System.out.printf("======= 📋 Summary: %d file(s) generated in %s%n",
                        createdFiles.size(), outputDir);
                for (Path file : createdFiles) {
                    System.out.println("======= 📄 Generated file: " + file);
                }
            }
        } catch (IOException e) {
            System.err.println("Error creating markdown files: " + e.getMessage());
            e.printStackTrace();
        } // end of catch block
    } // end of createMarkdownFiles()

    public static void addContentToMarkdownFile(String overrideMarkdownFilePath, String xtraMarkdownContent) {
        if (overrideMarkdownFilePath == null || overrideMarkdownFilePath.isBlank()) {
            System.err.println("======= Error: File path cannot be null or empty");
            return;
        }
        addContentToMarkdownFile(Path.of(overrideMarkdownFilePath), xtraMarkdownContent);
    }

    public static void addContentToMarkdownFile(Path filePath, String xtraMarkdownContent) {
        if (filePath == null) {
            System.err.println("======= Error: File path cannot be null");
            return;
        }
        try {
            var headerWorkLogDayFormatted = String.format("## %s appending %n", formatDateForFileName(LocalDate.now()));
            String body = xtraMarkdownContent != null ? xtraMarkdownContent : "";
            String contentToAppend = headerWorkLogDayFormatted + body + System.lineSeparator();
            System.out.println("======= ⏭️ markdown content to add: " + headerWorkLogDayFormatted + body);

            if (filePath.getParent() != null) {
                Files.createDirectories(filePath.getParent());
            }
            Files.writeString(filePath, contentToAppend, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            System.out.println("======= 📝 markdown override added to file " + filePath);
        } catch (IOException e) {
            System.err.println("======= Error appending to file " + filePath + ": " + e.getMessage());
            e.printStackTrace();
        }
    }

    public static boolean isValidDateRange(LocalDate start, LocalDate end) {
        var result = performDateValidation(start, end);
        if (result.hasError()) {
            System.out.println("======= " + result.errorMessage());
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

    static boolean isWeekend(LocalDate date) {
        return switch (date.getDayOfWeek()) {
            case SATURDAY, SUNDAY -> true;
            // Returns FALSE for Mon-Fri
            default -> false;
        };
    }

    @Override
    public Integer call() {
        boolean hasAppendArgs = appendFile.isPresent() || appendContent.isPresent();
        boolean hasDateArgs = today || thisWeek || startDate.isPresent() || endDate.isPresent();

        if (hasAppendArgs && hasDateArgs) {
            return usageError("Cannot combine --append/--content with date generation options.");
        }

        if (hasAppendArgs) {
            if (appendFile.isEmpty() || appendContent.isEmpty()) {
                return usageError("Both --append (-a) and --content (-c) are required to append content.");
            }
            if (dryrun) {
                System.out.println("🧪 ======= DRY RUN MODE ENABLED =======");
                System.out.printf("======= 📝 [DRY RUN] Would append content to %s%n", appendFile.get());
                System.out.printf("======= ⏭️ [DRY RUN] Content: %s%n", appendContent.get());
                return CommandLine.ExitCode.OK;
            }
            addContentToMarkdownFile(appendFile.get(), appendContent.get());
            return CommandLine.ExitCode.OK;
        }

        int selectedModes = (today ? 1 : 0)
                + (thisWeek ? 1 : 0)
                + ((startDate.isPresent() || endDate.isPresent()) ? 1 : 0);
        if (selectedModes > 1) {
            return usageError("Cannot combine --today, --this-week, and --start/--end.");
        }

        if (today) {
            LocalDate currentDate = today();
            startDate = Optional.of(currentDate);
            endDate = Optional.of(currentDate);
        } else if (thisWeek) {
            LocalDate now = today();
            startDate = Optional.of(now.with(DayOfWeek.MONDAY));
            endDate = Optional.of(now.with(DayOfWeek.FRIDAY));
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

        createMarkdownFiles(startDate.get());
        return CommandLine.ExitCode.OK;
    }

    public void run() {
        call();
    }

    private int usageError(String message) {
        System.out.println("======= Error: " + message);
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

        if (dryrun) {
            System.out.println("======= 🛠️ [DRY RUN] Would ensure output directory exists: " + dir);
            return dir;
        }

        try {
            Files.createDirectories(dir);
            System.out.println("======= 📁 Output directory: " + dir);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to create output directory: " + dir, e);
        }
        return dir;
    } // end of resolveOutputDirectory()
} // end of Class
