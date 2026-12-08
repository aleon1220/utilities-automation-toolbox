package org.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.utils.WorkLogTemplates.TemplateSet;

class WorkLogTemplatesTest {

    @Test
    void renderSubstitutesAllSupportedPlaceholdersAndPreservesUnknownTokens() {
        LocalDate date = LocalDate.of(2026, 1, 5); // Monday, ISO week 02
        String template = """
                # {{title_date}}
                ISO={{date}} DayOfWeek={{day_of_week}} Year={{year}} Month={{month}} ({{month_name}}) Day={{day}} Week={{week_number}}
                RegexDollar={{title_date}} Unknown={{custom_var}} Literal=$1 \\backslash
                """;

        String rendered = WorkLogTemplates.render(template, date);

        assertThat(rendered).contains("# 2026-01-05-Monday");
        assertThat(rendered).contains(
                "ISO=2026-01-05 DayOfWeek=Monday Year=2026 Month=01 (January) Day=05 Week=02");
        assertThat(rendered).contains("Unknown={{custom_var}}");
        assertThat(rendered).contains("Literal=$1 \\backslash");
    }

    @Test
    void findUnknownPlaceholdersReturnsDistinctUnsupportedTokensInOrder() {
        String template = "# {{title_date}} {{unknown_a}} {{year}} {{unknown_b}} {{unknown_a}} {{week_number}}";
        assertThat(WorkLogTemplates.findUnknownPlaceholders(template))
                .containsExactly("{{unknown_a}}", "{{unknown_b}}");

        assertThat(WorkLogTemplates.findUnknownPlaceholders(
                "{{title_date}} {{date}} {{day_of_week}} {{year}} {{month}} {{month_name}} {{day}} {{week_number}}"))
                .isEmpty();
    }

    @Test
    void resolveLoadsBuiltInDefaultsAndRespectsOverrides(@TempDir Path tempDir) throws IOException {
        TemplateSet defaults = WorkLogTemplates.resolve(Optional.empty(), Optional.empty(), false);
        assertThat(defaults.daily().external()).isFalse();
        assertThat(defaults.daily().source()).isEqualTo(WorkLogTemplates.DEFAULT_DAILY_RESOURCE);
        assertThat(defaults.daily().content()).contains("# {{title_date}}");
        assertThat(defaults.daily().content()).contains("## Goals of the Day");
        assertThat(defaults.daily().content()).contains("## Morning");
        assertThat(defaults.daily().content()).contains("## Afternoon");
        assertThat(defaults.daily().content()).contains("## Reflection Time");
        assertThat(WorkLogTemplates.findUnknownPlaceholders(defaults.daily().content())).isEmpty();
        assertThat(defaults.friday()).isPresent();
        assertThat(defaults.friday().get().external()).isFalse();
        assertThat(defaults.friday().get().source()).isEqualTo(WorkLogTemplates.DEFAULT_FRIDAY_RESOURCE);
        assertThat(defaults.friday().get().content()).contains("End of week Reflection");
        assertThat(WorkLogTemplates.findUnknownPlaceholders(defaults.friday().get().content())).isEmpty();

        TemplateSet withoutFriday = WorkLogTemplates.resolve(Optional.empty(), Optional.empty(), true);
        assertThat(withoutFriday.friday()).isEmpty();

        Path customDay = tempDir.resolve("custom-day.md");
        Path customFriday = tempDir.resolve("custom-friday.md");
        Files.writeString(customDay, "# {{date}}");
        Files.writeString(customFriday, "## Wrap {{week_number}}");

        TemplateSet custom = WorkLogTemplates.resolve(
                Optional.of(customDay.toString()),
                Optional.of(customFriday.toString()),
                false);
        assertThat(custom.daily().external()).isTrue();
        assertThat(custom.daily().source()).isEqualTo(customDay.toString());
        assertThat(custom.daily().content()).isEqualTo("# {{date}}");
        assertThat(custom.friday()).isPresent();
        assertThat(custom.friday().get().external()).isTrue();
        assertThat(custom.friday().get().source()).isEqualTo(customFriday.toString());
        assertThat(custom.friday().get().content()).isEqualTo("## Wrap {{week_number}}");

        assertThatThrownBy(() -> WorkLogTemplates.resolve(
                Optional.empty(), Optional.of(customFriday.toString()), true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cannot combine --friday-template and --no-friday-template");
    }

    @Test
    void validateAndLoadExternalTemplateRejectInvalidPathsAndNonUtf8(@TempDir Path tempDir) throws IOException {
        assertThatThrownBy(() -> WorkLogTemplates.validateTemplatePath(null, "--template"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");
        assertThatThrownBy(() -> WorkLogTemplates.validateTemplatePath("   ", "--template"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");

        Path missing = tempDir.resolve("missing.md");
        assertThatThrownBy(() -> WorkLogTemplates.loadExternalTemplate(missing.toString(), "--template"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not exist");

        assertThatThrownBy(() -> WorkLogTemplates.loadExternalTemplate(tempDir.toString(), "--friday-template"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not a regular file");

        Path badUtf8 = tempDir.resolve("invalid-utf8.md");
        Files.write(badUtf8, new byte[] { (byte) 0xFF, (byte) 0xFE, (byte) 0xFD });
        assertThatThrownBy(() -> WorkLogTemplates.loadExternalTemplate(badUtf8.toString(), "--template"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("as UTF-8");
    }

    @Test
    void loadClasspathResourceThrowsWhenMissing() {
        assertThatThrownBy(() -> WorkLogTemplates.loadClasspathResource("templates/does-not-exist.md"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Template not found on classpath");
    }

    @Test
    void combineDailyAndFridayMaintainsCleanSpacingForLfAndCrlf() {
        assertThat(WorkLogTemplates.combineDailyAndFriday("Body", "")).isEqualTo("Body");
        assertThat(WorkLogTemplates.combineDailyAndFriday("", "## Fri")).isEqualTo("## Fri");
        assertThat(WorkLogTemplates.combineDailyAndFriday("Body", "## Fri")).isEqualTo("Body\n\n## Fri");
        assertThat(WorkLogTemplates.combineDailyAndFriday("Body\n", "## Fri")).isEqualTo("Body\n\n## Fri");
        assertThat(WorkLogTemplates.combineDailyAndFriday("Body\r\n", "## Fri")).isEqualTo("Body\r\n\n## Fri");
        assertThat(WorkLogTemplates.combineDailyAndFriday("Body\n\n", "## Fri")).isEqualTo("Body\n\n## Fri");
        assertThat(WorkLogTemplates.combineDailyAndFriday("Body\n", "\n## Fri")).isEqualTo("Body\n\n## Fri");
        assertThat(WorkLogTemplates.combineDailyAndFriday("Body", "\r\n## Fri")).isEqualTo("Body\n\r\n## Fri");
        assertThat(WorkLogTemplates.combineDailyAndFriday("Body", "\n\n## Fri")).isEqualTo("Body\n\n## Fri");
    }
}
