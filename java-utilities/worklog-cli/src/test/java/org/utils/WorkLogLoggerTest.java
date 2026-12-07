package org.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.utils.WorkLogLogger.LogLevel;

class WorkLogLoggerTest {

    @Test
    void defaultLevelIsInfo() {
        WorkLogLogger logger = new WorkLogLogger();
        assertThat(logger.getLevel()).isEqualTo(LogLevel.INFO);
        assertThat(logger.isEnabled(LogLevel.ERROR)).isTrue();
        assertThat(logger.isEnabled(LogLevel.WARN)).isTrue();
        assertThat(logger.isEnabled(LogLevel.INFO)).isTrue();
        assertThat(logger.isEnabled(LogLevel.DEBUG)).isFalse();
        assertThat(logger.isDebugEnabled()).isFalse();
    }

    @Test
    void debugLevelEmitsAllLevelsToExpectedStreams() {
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        WorkLogLogger logger = new WorkLogLogger(
                LogLevel.DEBUG,
                new PrintStream(outBytes, true, StandardCharsets.UTF_8),
                new PrintStream(errBytes, true, StandardCharsets.UTF_8));

        logger.debug("debug msg");
        logger.debugf("debug %d", 1);
        logger.info("info msg");
        logger.infof("info %s", "formatted");
        logger.warn("warn msg");
        logger.warnf("warn %d", 2);
        logger.error("error msg");
        logger.errorf("error %s", "formatted");

        String out = outBytes.toString(StandardCharsets.UTF_8);
        String err = errBytes.toString(StandardCharsets.UTF_8);

        assertThat(out).contains("[DEBUG] debug msg");
        assertThat(out).contains("[DEBUG] debug 1");
        assertThat(out).contains("[INFO] info msg");
        assertThat(out).contains("[INFO] info formatted");
        assertThat(out).contains("[WARN] warn msg");
        assertThat(out).contains("[WARN] warn 2");
        assertThat(out).doesNotContain("[ERROR]");

        assertThat(err).contains("[ERROR] error msg");
        assertThat(err).contains("[ERROR] error formatted");
        assertThat(err).doesNotContain("[INFO]");
    }

    @Test
    void errorLevelQuietModeSuppressesDebugInfoAndWarn() {
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        WorkLogLogger logger = new WorkLogLogger(
                LogLevel.ERROR,
                new PrintStream(outBytes, true, StandardCharsets.UTF_8),
                new PrintStream(errBytes, true, StandardCharsets.UTF_8));

        logger.debug("hidden debug");
        logger.debugf("hidden debug %d", 1);
        logger.info("hidden info");
        logger.infof("hidden info %d", 2);
        logger.warn("hidden warn");
        logger.warnf("hidden warn %d", 3);
        logger.error("visible error");

        assertThat(outBytes.toString(StandardCharsets.UTF_8)).isEmpty();
        assertThat(errBytes.toString(StandardCharsets.UTF_8)).contains("[ERROR] visible error");
    }

    @Test
    void errorWithCausePrintsStackTraceOnlyWhenDebugEnabled() {
        RuntimeException cause = new RuntimeException("boom-cause");

        ByteArrayOutputStream infoErr = new ByteArrayOutputStream();
        WorkLogLogger infoLogger = new WorkLogLogger(
                LogLevel.INFO,
                new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8),
                new PrintStream(infoErr, true, StandardCharsets.UTF_8));
        infoLogger.error("operation failed", cause);

        String infoErrText = infoErr.toString(StandardCharsets.UTF_8);
        assertThat(infoErrText).contains("[ERROR] operation failed");
        assertThat(infoErrText).doesNotContain("boom-cause");

        ByteArrayOutputStream debugErr = new ByteArrayOutputStream();
        WorkLogLogger debugLogger = new WorkLogLogger(
                LogLevel.DEBUG,
                new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8),
                new PrintStream(debugErr, true, StandardCharsets.UTF_8));
        debugLogger.error("operation failed", cause);

        String debugErrText = debugErr.toString(StandardCharsets.UTF_8);
        assertThat(debugErrText).contains("[ERROR] operation failed");
        assertThat(debugErrText).contains("RuntimeException: boom-cause");
    }

    @Test
    void setLevelUpdatesActiveThresholdAndRejectsNull() {
        WorkLogLogger logger = new WorkLogLogger(LogLevel.INFO);
        logger.setLevel(LogLevel.DEBUG);
        assertThat(logger.isDebugEnabled()).isTrue();

        logger.setLevel(LogLevel.ERROR);
        assertThat(logger.isEnabled(LogLevel.WARN)).isFalse();

        assertThatThrownBy(() -> logger.setLevel(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> LogLevel.INFO.allows(null))
                .isInstanceOf(NullPointerException.class);
    }
}
