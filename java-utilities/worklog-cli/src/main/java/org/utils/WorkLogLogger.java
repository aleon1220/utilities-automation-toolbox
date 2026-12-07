package org.utils;

import java.io.PrintStream;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Lightweight structured console logger supporting verbosity levels
 * ({@link LogLevel#ERROR}, {@link LogLevel#WARN}, {@link LogLevel#INFO}, {@link LogLevel#DEBUG}).
 */
public class WorkLogLogger {

    /**
     * Ordered logging levels from least verbose ({@link #ERROR}) to most verbose ({@link #DEBUG}).
     */
    public enum LogLevel {
        /** Fatal or operational errors (always emitted to {@code stderr}). */
        ERROR(0),
        /** Non-fatal warnings (e.g., overwriting existing files). */
        WARN(1),
        /** Standard operational progress and output summaries (default). */
        INFO(2),
        /** Detailed diagnostic output enabled by {@code --verbose}. */
        DEBUG(3);

        private final int verbosity;

        LogLevel(int verbosity) {
            this.verbosity = verbosity;
        }

        /**
         * Returns {@code true} if a message at {@code messageLevel} should be emitted when
         * this level is active.
         *
         * @param messageLevel the level of the candidate log message
         * @return {@code true} if the message should be logged
         */
        public boolean allows(LogLevel messageLevel) {
            Objects.requireNonNull(messageLevel, "messageLevel must not be null");
            return messageLevel.verbosity <= this.verbosity;
        }
    }

    private LogLevel level;
    private final Supplier<PrintStream> outSupplier;
    private final Supplier<PrintStream> errSupplier;

    /**
     * Creates a logger defaulting to {@link LogLevel#INFO} writing to standard output/error streams.
     */
    public WorkLogLogger() {
        this(LogLevel.INFO);
    }

    /**
     * Creates a logger at the specified {@link LogLevel} writing to standard output/error streams.
     *
     * @param level initial active log level
     */
    public WorkLogLogger(LogLevel level) {
        this(level, () -> System.out, () -> System.err);
    }

    WorkLogLogger(LogLevel level, PrintStream out, PrintStream err) {
        this(level, () -> Objects.requireNonNull(out, "out must not be null"),
                () -> Objects.requireNonNull(err, "err must not be null"));
    }

    private WorkLogLogger(LogLevel level, Supplier<PrintStream> outSupplier, Supplier<PrintStream> errSupplier) {
        this.level = Objects.requireNonNull(level, "level must not be null");
        this.outSupplier = Objects.requireNonNull(outSupplier, "outSupplier must not be null");
        this.errSupplier = Objects.requireNonNull(errSupplier, "errSupplier must not be null");
    }

    /**
     * Returns the currently active log level.
     *
     * @return active {@link LogLevel}
     */
    public LogLevel getLevel() {
        return level;
    }

    /**
     * Updates the active log level.
     *
     * @param level new {@link LogLevel} (must not be {@code null})
     */
    public void setLevel(LogLevel level) {
        this.level = Objects.requireNonNull(level, "level must not be null");
    }

    /**
     * Returns {@code true} if messages at {@code messageLevel} are currently enabled.
     *
     * @param messageLevel candidate message level
     * @return {@code true} if enabled
     */
    public boolean isEnabled(LogLevel messageLevel) {
        return level.allows(messageLevel);
    }

    /**
     * Returns {@code true} when {@link LogLevel#DEBUG} logging is active.
     *
     * @return {@code true} if debug logging is enabled
     */
    public boolean isDebugEnabled() {
        return isEnabled(LogLevel.DEBUG);
    }

    /**
     * Logs a {@link LogLevel#DEBUG} message.
     *
     * @param message message text
     */
    public void debug(String message) {
        log(LogLevel.DEBUG, message);
    }

    /**
     * Logs a formatted {@link LogLevel#DEBUG} message.
     *
     * @param format format string
     * @param args format arguments
     */
    public void debugf(String format, Object... args) {
        if (isEnabled(LogLevel.DEBUG)) {
            log(LogLevel.DEBUG, String.format(format, args));
        }
    }

    /**
     * Logs an {@link LogLevel#INFO} message.
     *
     * @param message message text
     */
    public void info(String message) {
        log(LogLevel.INFO, message);
    }

    /**
     * Logs a formatted {@link LogLevel#INFO} message.
     *
     * @param format format string
     * @param args format arguments
     */
    public void infof(String format, Object... args) {
        if (isEnabled(LogLevel.INFO)) {
            log(LogLevel.INFO, String.format(format, args));
        }
    }

    /**
     * Logs a {@link LogLevel#WARN} message.
     *
     * @param message message text
     */
    public void warn(String message) {
        log(LogLevel.WARN, message);
    }

    /**
     * Logs a formatted {@link LogLevel#WARN} message.
     *
     * @param format format string
     * @param args format arguments
     */
    public void warnf(String format, Object... args) {
        if (isEnabled(LogLevel.WARN)) {
            log(LogLevel.WARN, String.format(format, args));
        }
    }

    /**
     * Logs an {@link LogLevel#ERROR} message to {@code stderr}.
     *
     * @param message message text
     */
    public void error(String message) {
        log(LogLevel.ERROR, message);
    }

    /**
     * Logs a formatted {@link LogLevel#ERROR} message to {@code stderr}.
     *
     * @param format format string
     * @param args format arguments
     */
    public void errorf(String format, Object... args) {
        if (isEnabled(LogLevel.ERROR)) {
            log(LogLevel.ERROR, String.format(format, args));
        }
    }

    /**
     * Logs an {@link LogLevel#ERROR} message to {@code stderr}, printing the exception stack trace
     * when {@link LogLevel#DEBUG} is enabled.
     *
     * @param message message text
     * @param cause optional exception cause
     */
    public void error(String message, Throwable cause) {
        log(LogLevel.ERROR, message);
        if (cause != null && isDebugEnabled()) {
            cause.printStackTrace(errSupplier.get());
        }
    }

    private void log(LogLevel messageLevel, String message) {
        if (!isEnabled(messageLevel)) {
            return;
        }
        PrintStream target = (messageLevel == LogLevel.ERROR) ? errSupplier.get() : outSupplier.get();
        target.printf("[%s] %s%n", messageLevel.name(), message);
    }
}
