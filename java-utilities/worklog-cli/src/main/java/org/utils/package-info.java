/**
 * WorkLog CLI utilities for automated daily markdown worklog generation, configurable work
 * schedules, template rendering, and multi-region public holiday calendars.
 *
 * <p>Core components:
 *
 * <ul>
 *   <li>{@link org.utils.WorkLogConfig} — Picocli CLI command, option validation, and markdown
 *       generator.
 *   <li>{@link org.utils.WorkLogLogger} — Structured console logger supporting {@code ERROR}, {@code
 *       WARN}, {@code INFO}, and {@code DEBUG} verbosity levels.
 *   <li>{@link org.utils.WorkLogTemplates} — Built-in classpath and external custom markdown
 *       template resolver and placeholder renderer.
 *   <li>{@link org.utils.WorkSchedule} — Configurable work-week model supporting custom working or
 *       weekend days, week-span calculation, and reflection-day detection.
 *   <li>{@link org.utils.Holidays} — Dynamic, multi-year, multi-region public holiday calendar
 *       calculator.
 *   <li>{@link org.utils.WorkLogDisplay} — Console diagnostics for public holiday schedules and
 *       calendar week summaries.
 * </ul>
 */
package org.utils;
