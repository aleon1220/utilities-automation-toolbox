package org.utils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Defines a configurable weekly work schedule, supporting custom working days
 * (such as 4-day work weeks) or custom weekend/off days, week-span resolution,
 * and end-of-week reflection day detection.
 */
public final class WorkSchedule {

    /** Default working-days specification ({@code MON-FRI}). */
    public static final String DEFAULT_WORK_DAYS_SPEC = "MON-FRI";

    private static final List<DayOfWeek> ISO_WEEK_ORDER = List.of(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY);

    private static final List<DayOfWeek> SUNDAY_FIRST_ORDER = List.of(
            DayOfWeek.SUNDAY,
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY);

    private static final WorkSchedule DEFAULT_SCHEDULE = fromWorkDays(DEFAULT_WORK_DAYS_SPEC);

    private final Set<DayOfWeek> workDays;
    private final Set<DayOfWeek> offDays;
    private final DayOfWeek firstWorkDay;
    private final DayOfWeek lastWorkDay;
    private final boolean sundayFirst;

    private WorkSchedule(EnumSet<DayOfWeek> workDays) {
        if (workDays == null || workDays.isEmpty()) {
            throw new IllegalArgumentException("Work schedule must include at least one working day.");
        }
        EnumSet<DayOfWeek> workCopy = EnumSet.copyOf(workDays);
        EnumSet<DayOfWeek> offCopy = EnumSet.complementOf(workCopy);
        this.workDays = Collections.unmodifiableSet(workCopy);
        this.offDays = Collections.unmodifiableSet(offCopy);
        this.sundayFirst = workCopy.contains(DayOfWeek.SUNDAY) && !workCopy.contains(DayOfWeek.SATURDAY);

        List<DayOfWeek> order = orderedWeekDays();
        DayOfWeek first = null;
        DayOfWeek last = null;
        for (DayOfWeek day : order) {
            if (workCopy.contains(day)) {
                if (first == null) {
                    first = day;
                }
                last = day;
            }
        }
        this.firstWorkDay = first;
        this.lastWorkDay = last;
    }

    /**
     * Returns the default Monday-to-Friday work schedule.
     *
     * @return default {@link WorkSchedule}
     */
    public static WorkSchedule defaultSchedule() {
        return DEFAULT_SCHEDULE;
    }

    /**
     * Resolves a {@link WorkSchedule} from optional {@code --work-days} and {@code --weekend-days} CLI values.
     *
     * @param workDaysSpec optional working-days specification
     * @param weekendDaysSpec optional weekend/off-days specification
     * @return resolved {@link WorkSchedule}
     * @throws IllegalArgumentException if both options are present or a specification is invalid
     */
    public static WorkSchedule resolve(Optional<String> workDaysSpec, Optional<String> weekendDaysSpec) {
        Objects.requireNonNull(workDaysSpec, "workDaysSpec must not be null");
        Objects.requireNonNull(weekendDaysSpec, "weekendDaysSpec must not be null");

        if (workDaysSpec.isPresent() && weekendDaysSpec.isPresent()) {
            throw new IllegalArgumentException("Cannot combine --work-days (-w) and --weekend-days.");
        }
        if (workDaysSpec.isPresent()) {
            return fromWorkDays(workDaysSpec.get());
        }
        if (weekendDaysSpec.isPresent()) {
            return fromWeekendDays(weekendDaysSpec.get());
        }
        return DEFAULT_SCHEDULE;
    }

    /**
     * Creates a {@link WorkSchedule} from an active working-days specification (for example, {@code MON-THU}).
     *
     * @param spec working-days specification
     * @return constructed {@link WorkSchedule}
     * @throws IllegalArgumentException if {@code spec} is empty or invalid
     */
    public static WorkSchedule fromWorkDays(String spec) {
        EnumSet<DayOfWeek> parsed = EnumSet.copyOf(parseDaySet(spec, "--work-days"));
        return new WorkSchedule(parsed);
    }

    /**
     * Creates a {@link WorkSchedule} from a non-working/weekend-days specification
     * (for example, {@code FRI-SUN}, {@code WED,SAT,SUN}, or {@code NONE}).
     *
     * @param spec weekend/off-days specification
     * @return constructed {@link WorkSchedule}
     * @throws IllegalArgumentException if {@code spec} is empty, invalid, or leaves zero working days
     */
    public static WorkSchedule fromWeekendDays(String spec) {
        if (spec != null && spec.trim().equalsIgnoreCase("NONE")) {
            return new WorkSchedule(EnumSet.allOf(DayOfWeek.class));
        }
        EnumSet<DayOfWeek> weekend = EnumSet.copyOf(parseDaySet(spec, "--weekend-days"));
        EnumSet<DayOfWeek> work = EnumSet.complementOf(weekend);
        if (work.isEmpty()) {
            throw new IllegalArgumentException(
                    "Work schedule must include at least one working day (all 7 days were marked as weekend/off days).");
        }
        return new WorkSchedule(work);
    }

    /**
     * Parses a comma-separated list of day tokens and/or day ranges (for example, {@code MON-THU} or
     * {@code MON-WED,FRI}) into an unmodifiable set of {@link DayOfWeek} values.
     *
     * @param spec day list or range specification
     * @param optionName CLI option name used in error messages
     * @return parsed set of days
     * @throws IllegalArgumentException if {@code spec} is empty or malformed
     */
    public static Set<DayOfWeek> parseDaySet(String spec, String optionName) {
        if (spec == null || spec.isBlank()) {
            throw new IllegalArgumentException(optionName + " cannot be empty.");
        }
        EnumSet<DayOfWeek> result = EnumSet.noneOf(DayOfWeek.class);
        String[] parts = spec.split(",", -1);
        for (String rawToken : parts) {
            String token = rawToken.trim();
            if (token.isEmpty()) {
                throw new IllegalArgumentException("Invalid day specification in " + optionName + ": '" + spec + "'");
            }
            if (token.contains("-")) {
                String[] rangeParts = token.split("-", -1);
                if (rangeParts.length != 2 || rangeParts[0].isBlank() || rangeParts[1].isBlank()) {
                    throw new IllegalArgumentException("Invalid day range '" + token + "' in "
                            + optionName + ". Expected format like MON-THU.");
                }
                DayOfWeek start = parseDayToken(rangeParts[0], optionName);
                DayOfWeek end = parseDayToken(rangeParts[1], optionName);
                DayOfWeek current = start;
                result.add(current);
                while (current != end) {
                    current = current.plus(1);
                    result.add(current);
                }
            } else {
                result.add(parseDayToken(token, optionName));
            }
        }
        return Collections.unmodifiableSet(result);
    }

    /**
     * Parses a single weekday name or abbreviation (case-insensitive).
     *
     * @param token day token (such as {@code MON} or {@code Monday})
     * @param optionName CLI option name used in error messages
     * @return matching {@link DayOfWeek}
     * @throws IllegalArgumentException if {@code token} is unrecognized
     */
    public static DayOfWeek parseDayToken(String token, String optionName) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException(optionName + " cannot contain an empty day token.");
        }
        String normalized = token.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "MON", "MONDAY" -> DayOfWeek.MONDAY;
            case "TUE", "TUES", "TUESDAY" -> DayOfWeek.TUESDAY;
            case "WED", "WEDN", "WEDNESDAY" -> DayOfWeek.WEDNESDAY;
            case "THU", "THUR", "THURS", "THURSDAY" -> DayOfWeek.THURSDAY;
            case "FRI", "FRIDAY" -> DayOfWeek.FRIDAY;
            case "SAT", "SATURDAY" -> DayOfWeek.SATURDAY;
            case "SUN", "SUNDAY" -> DayOfWeek.SUNDAY;
            default -> throw new IllegalArgumentException("Unknown day '" + token.trim() + "' in "
                    + optionName + ". Use MON, TUE, WED, THU, FRI, SAT, SUN (or full names).");
        };
    }

    /**
     * Returns the unmodifiable set of working days in this schedule.
     *
     * @return active working days
     */
    public Set<DayOfWeek> workDays() {
        return workDays;
    }

    /**
     * Returns the unmodifiable set of non-working/off days in this schedule.
     *
     * @return non-working days
     */
    public Set<DayOfWeek> offDays() {
        return offDays;
    }

    /**
     * Returns the first working day of the configured work week.
     *
     * @return first working {@link DayOfWeek}
     */
    public DayOfWeek firstWorkDay() {
        return firstWorkDay;
    }

    /**
     * Returns the last working day of the configured work week.
     *
     * @return last working {@link DayOfWeek}
     */
    public DayOfWeek lastWorkDay() {
        return lastWorkDay;
    }

    /**
     * Returns {@code true} if {@code date} falls on a configured working day.
     *
     * @param date target date
     * @return {@code true} if {@code date} is non-null and a working day
     */
    public boolean isWorkDay(LocalDate date) {
        return date != null && isWorkDay(date.getDayOfWeek());
    }

    /**
     * Returns {@code true} if {@code day} is a configured working day.
     *
     * @param day day of week
     * @return {@code true} if working day
     */
    public boolean isWorkDay(DayOfWeek day) {
        return day != null && workDays.contains(day);
    }

    /**
     * Returns {@code true} if {@code date} falls on a non-working/weekend day in this schedule.
     *
     * @param date target date
     * @return {@code true} if {@code date} is non-null and an off day
     */
    public boolean isOffDay(LocalDate date) {
        return date != null && isOffDay(date.getDayOfWeek());
    }

    /**
     * Returns {@code true} if {@code day} is a non-working/weekend day in this schedule.
     *
     * @param day day of week
     * @return {@code true} if off day
     */
    public boolean isOffDay(DayOfWeek day) {
        return day != null && offDays.contains(day);
    }

    /**
     * Returns {@code true} if {@code date} is the end-of-week reflection day (last working day of the schedule).
     *
     * @param date target date
     * @return {@code true} if {@code date} matches {@link #lastWorkDay()}
     */
    public boolean isReflectionDay(LocalDate date) {
        return date != null && date.getDayOfWeek() == lastWorkDay;
    }

    /**
     * Returns {@code true} if this schedule matches the default Monday-to-Friday work week.
     *
     * @return {@code true} when equal to the default schedule
     */
    public boolean isDefault() {
        return workDays.equals(DEFAULT_SCHEDULE.workDays);
    }

    /**
     * Resolves the first working date of the work week containing {@code referenceDate}.
     *
     * @param referenceDate anchor date (typically today)
     * @return start date of the work week
     */
    public LocalDate resolveWeekStart(LocalDate referenceDate) {
        Objects.requireNonNull(referenceDate, "referenceDate must not be null");
        if (sundayFirst) {
            LocalDate weekSunday = referenceDate.getDayOfWeek() == DayOfWeek.SUNDAY
                    ? referenceDate
                    : referenceDate.with(DayOfWeek.MONDAY).minusDays(1);
            return weekSunday.plusDays(firstWorkDay == DayOfWeek.SUNDAY ? 0 : firstWorkDay.getValue());
        }
        return referenceDate.with(firstWorkDay);
    }

    /**
     * Resolves the last working date of the work week containing {@code referenceDate}.
     *
     * @param referenceDate anchor date (typically today)
     * @return end date of the work week
     */
    public LocalDate resolveWeekEnd(LocalDate referenceDate) {
        Objects.requireNonNull(referenceDate, "referenceDate must not be null");
        if (sundayFirst) {
            LocalDate weekSunday = referenceDate.getDayOfWeek() == DayOfWeek.SUNDAY
                    ? referenceDate
                    : referenceDate.with(DayOfWeek.MONDAY).minusDays(1);
            return weekSunday.plusDays(lastWorkDay == DayOfWeek.SUNDAY ? 0 : lastWorkDay.getValue());
        }
        return referenceDate.with(lastWorkDay);
    }

    /**
     * Formats active working days in schedule order as uppercase 3-letter codes joined by commas.
     *
     * @return formatted working-days string (for example, {@code "MON,TUE,WED,THU"})
     */
    public String formatWorkDays() {
        return formatDays(workDays);
    }

    /**
     * Formats off/weekend days in schedule order as uppercase 3-letter codes joined by commas,
     * or {@code "NONE"} when all 7 days are working days.
     *
     * @return formatted off-days string (for example, {@code "FRI,SAT,SUN"})
     */
    public String formatOffDays() {
        return offDays.isEmpty() ? "NONE" : formatDays(offDays);
    }

    private List<DayOfWeek> orderedWeekDays() {
        return sundayFirst ? SUNDAY_FIRST_ORDER : ISO_WEEK_ORDER;
    }

    private String formatDays(Set<DayOfWeek> days) {
        return orderedWeekDays().stream()
                .filter(days::contains)
                .map(day -> day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).toUpperCase(Locale.ROOT))
                .collect(Collectors.joining(","));
    }
}
