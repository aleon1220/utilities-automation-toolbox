package org.utils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves, validates, and renders built-in classpath and external custom markdown templates
 * for {@link WorkLogConfig}.
 */
public final class WorkLogTemplates {

    /** Classpath resource path for the default daily worklog template. */
    public static final String DEFAULT_DAILY_RESOURCE = "templates/worklog-day.md";

    /** Classpath resource path for the default Friday reflection template. */
    public static final String DEFAULT_FRIDAY_RESOURCE = "templates/worklog-friday.md";

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{([a-zA-Z0-9_]+)\\}\\}");
    private static final DateTimeFormatter TITLE_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd-EEEE");
    private static final DateTimeFormatter DAY_OF_WEEK_FORMATTER = DateTimeFormatter.ofPattern("EEEE");
    private static final DateTimeFormatter MONTH_NAME_FORMATTER = DateTimeFormatter.ofPattern("MMMM");

    /** Ordered list of supported template placeholder names (without surrounding braces). */
    public static final List<String> SUPPORTED_PLACEHOLDERS = List.of(
            "title_date",
            "date",
            "day_of_week",
            "year",
            "month",
            "month_name",
            "day",
            "week_number");

    /**
     * Represents a loaded template together with its origin label and whether it came from disk.
     *
     * @param content raw template text
     * @param source classpath resource name or filesystem path
     * @param external {@code true} if loaded from an external filesystem path
     */
    public record LoadedTemplate(String content, String source, boolean external) {
    }

    /**
     * Resolved daily template and optional Friday reflection template for a generation run.
     *
     * @param daily resolved daily template
     * @param friday resolved Friday template, or empty when Friday reflections are disabled
     */
    public record TemplateSet(LoadedTemplate daily, Optional<LoadedTemplate> friday) {
    }

    private WorkLogTemplates() {
    }

    /**
     * Loads a UTF-8 template resource from the classpath.
     *
     * @param resourcePath classpath-relative resource path
     * @return template text
     */
    public static String loadClasspathResource(String resourcePath) {
        try (var in = WorkLogTemplates.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IllegalStateException("Template not found on classpath: " + resourcePath);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read resource: " + resourcePath, e);
        }
    }

    /**
     * Validates that {@code rawPath} points to an existing, readable regular file.
     *
     * @param rawPath path string provided via CLI option
     * @param optionName CLI flag name for error reporting (e.g. {@code --template})
     * @return validated {@link Path}
     * @throws IllegalArgumentException if the path is empty, missing, not a regular file, or unreadable
     */
    public static Path validateTemplatePath(String rawPath, String optionName) {
        if (rawPath == null || rawPath.isBlank()) {
            throw new IllegalArgumentException(optionName + " path cannot be empty.");
        }
        Path path = Path.of(rawPath);
        if (!Files.exists(path)) {
            throw new IllegalArgumentException(optionName + " file does not exist: " + path);
        }
        if (!Files.isRegularFile(path)) {
            throw new IllegalArgumentException(optionName + " path is not a regular file: " + path);
        }
        if (!Files.isReadable(path)) {
            throw new IllegalArgumentException(optionName + " file is not readable: " + path);
        }
        return path;
    }

    /**
     * Validates and loads an external UTF-8 template file from disk.
     *
     * @param rawPath external template file path
     * @param optionName CLI flag name for error reporting
     * @return loaded external template
     * @throws IllegalArgumentException if validation fails or the file cannot be read as UTF-8
     */
    public static LoadedTemplate loadExternalTemplate(String rawPath, String optionName) {
        Path path = validateTemplatePath(rawPath, optionName);
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            return new LoadedTemplate(content, path.toString(), true);
        } catch (IOException e) {
            throw new IllegalArgumentException(
                    "Unable to read " + optionName + " file '" + path + "' as UTF-8: " + e.getMessage(), e);
        }
    }

    /**
     * Resolves daily and Friday templates, loading external overrides or built-in classpath defaults.
     *
     * @param dailyTemplatePath optional external daily template path
     * @param fridayTemplatePath optional external Friday template path
     * @param noFridayTemplate {@code true} to disable appending a Friday reflection block
     * @return resolved {@link TemplateSet}
     * @throws IllegalArgumentException if conflicting options or invalid external template files are supplied
     */
    public static TemplateSet resolve(
            Optional<String> dailyTemplatePath,
            Optional<String> fridayTemplatePath,
            boolean noFridayTemplate) {
        Objects.requireNonNull(dailyTemplatePath, "dailyTemplatePath must not be null");
        Objects.requireNonNull(fridayTemplatePath, "fridayTemplatePath must not be null");

        if (fridayTemplatePath.isPresent() && noFridayTemplate) {
            throw new IllegalArgumentException("Cannot combine --friday-template and --no-friday-template.");
        }

        LoadedTemplate daily = dailyTemplatePath.isPresent()
                ? loadExternalTemplate(dailyTemplatePath.get(), "--template")
                : new LoadedTemplate(loadClasspathResource(DEFAULT_DAILY_RESOURCE), DEFAULT_DAILY_RESOURCE, false);

        Optional<LoadedTemplate> friday;
        if (noFridayTemplate) {
            friday = Optional.empty();
        } else if (fridayTemplatePath.isPresent()) {
            friday = Optional.of(loadExternalTemplate(fridayTemplatePath.get(), "--friday-template"));
        } else {
            friday = Optional.of(new LoadedTemplate(
                    loadClasspathResource(DEFAULT_FRIDAY_RESOURCE),
                    DEFAULT_FRIDAY_RESOURCE,
                    false));
        }

        return new TemplateSet(daily, friday);
    }

    /**
     * Builds the placeholder lookup map for a given date.
     *
     * @param date worklog target date
     * @return immutable map of placeholder keys to formatted values
     */
    public static Map<String, String> buildPlaceholders(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        return Map.of(
                "title_date", TITLE_DATE_FORMATTER.format(date),
                "date", date.format(DateTimeFormatter.ISO_LOCAL_DATE),
                "day_of_week", DAY_OF_WEEK_FORMATTER.format(date),
                "year", String.format("%04d", date.getYear()),
                "month", String.format("%02d", date.getMonthValue()),
                "month_name", MONTH_NAME_FORMATTER.format(date),
                "day", String.format("%02d", date.getDayOfMonth()),
                "week_number", String.format("%02d", date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)));
    }

    /**
     * Renders supported placeholders in {@code template} for {@code date}. Unrecognized placeholders are
     * preserved verbatim.
     *
     * @param template raw template string
     * @param date worklog target date
     * @return rendered markdown string
     */
    public static String render(String template, LocalDate date) {
        Objects.requireNonNull(template, "template must not be null");
        Objects.requireNonNull(date, "date must not be null");

        Map<String, String> values = buildPlaceholders(date);
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            String replacement = values.get(key);
            if (replacement != null) {
                matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
            } else {
                matcher.appendReplacement(result, Matcher.quoteReplacement(matcher.group(0)));
            }
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Finds distinct unrecognized placeholder tokens in {@code template} in order of appearance.
     *
     * @param template template text to inspect
     * @return list of unrecognized tokens including braces (for example, {@code "{{foo}}"})
     */
    public static List<String> findUnknownPlaceholders(String template) {
        Objects.requireNonNull(template, "template must not be null");
        Set<String> unknown = new LinkedHashSet<>();
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        while (matcher.find()) {
            String key = matcher.group(1);
            if (!SUPPORTED_PLACEHOLDERS.contains(key)) {
                unknown.add(matcher.group(0));
            }
        }
        return new ArrayList<>(unknown);
    }

    /**
     * Returns a formatted comma-separated display string of supported placeholder tokens.
     *
     * @return comma-separated placeholder tokens
     */
    public static String supportedPlaceholdersDisplay() {
        return "{{title_date}}, {{date}}, {{day_of_week}}, {{year}}, {{month}}, {{month_name}}, {{day}}, {{week_number}}";
    }

    /**
     * Combines a rendered daily template and a rendered Friday block while ensuring clean blank-line separation.
     *
     * @param renderedDaily rendered daily worklog body
     * @param renderedFriday rendered Friday reflection block
     * @return combined markdown content
     */
    public static String combineDailyAndFriday(String renderedDaily, String renderedFriday) {
        if (renderedFriday == null || renderedFriday.isEmpty()) {
            return renderedDaily;
        }
        if (renderedDaily == null || renderedDaily.isEmpty()) {
            return renderedFriday;
        }

        int trailing = countTrailingNewlines(renderedDaily);
        int leading = countLeadingNewlines(renderedFriday);
        int existingNewlines = trailing + leading;

        String separator = existingNewlines >= 2 ? "" : (existingNewlines == 1 ? "\n" : "\n\n");
        return renderedDaily + separator + renderedFriday;
    }

    private static int countTrailingNewlines(String text) {
        int count = 0;
        int idx = text.length() - 1;
        while (idx >= 0 && count < 2) {
            if (text.charAt(idx) == '\n') {
                count++;
                idx--;
                if (idx >= 0 && text.charAt(idx) == '\r') {
                    idx--;
                }
            } else if (text.charAt(idx) == '\r') {
                count++;
                idx--;
            } else {
                break;
            }
        }
        return count;
    }

    private static int countLeadingNewlines(String text) {
        int count = 0;
        int idx = 0;
        int len = text.length();
        while (idx < len && count < 2) {
            if (text.charAt(idx) == '\r') {
                count++;
                idx++;
                if (idx < len && text.charAt(idx) == '\n') {
                    idx++;
                }
            } else if (text.charAt(idx) == '\n') {
                count++;
                idx++;
            } else {
                break;
            }
        }
        return count;
    }
}
