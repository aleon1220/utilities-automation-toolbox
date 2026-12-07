package org.utils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import static java.time.Month.*;

/**
 * Dynamic, multi-year, multi-region public holiday calculator.
 *
 * <p>Supports dynamic calculation of movable holidays (Easter/Good Friday/Easter Monday,
 * nth-weekday and nearest-Monday rules, NZ Mondayisation/Tuesdayisation, US Friday/Monday
 * federal observance, and UK substitute bank holidays) alongside the official New Zealand
 * Matariki public holiday schedule (2022–2052) and regional anniversary days.
 */
public final class Holidays {

    /**
     * Supported holiday regions and regional anniversary schedules.
     */
    public enum Region {
        /** New Zealand national public holidays (default). */
        NZ("NZ", "New Zealand"),
        /** New Zealand national holidays plus Auckland Anniversary Day. */
        NZ_AUCKLAND("NZ-AKL", "New Zealand (Auckland)"),
        /** New Zealand national holidays plus Wellington Anniversary Day. */
        NZ_WELLINGTON("NZ-WLG", "New Zealand (Wellington)"),
        /** New Zealand national holidays plus Canterbury Anniversary Day (Christchurch Show Day). */
        NZ_CANTERBURY("NZ-CHC", "New Zealand (Canterbury)"),
        /** New Zealand national holidays plus Otago Anniversary Day. */
        NZ_OTAGO("NZ-OTA", "New Zealand (Otago)"),
        /** New Zealand national holidays plus Southland Anniversary Day (Easter Tuesday). */
        NZ_SOUTHLAND("NZ-STL", "New Zealand (Southland)"),
        /** New Zealand national holidays plus Taranaki Anniversary Day. */
        NZ_TARANAKI("NZ-TKI", "New Zealand (Taranaki)"),
        /** New Zealand national holidays plus Hawke's Bay Anniversary Day. */
        NZ_HAWKES_BAY("NZ-HKB", "New Zealand (Hawke's Bay)"),
        /** New Zealand national holidays plus Marlborough Anniversary Day. */
        NZ_MARLBOROUGH("NZ-MBH", "New Zealand (Marlborough)"),
        /** New Zealand national holidays plus Nelson Anniversary Day. */
        NZ_NELSON("NZ-NSN", "New Zealand (Nelson)"),
        /** New Zealand national holidays plus Westland Anniversary Day. */
        NZ_WESTLAND("NZ-WTC", "New Zealand (Westland)"),
        /** New Zealand national holidays plus South Canterbury Anniversary Day. */
        NZ_SOUTH_CANTERBURY("NZ-STC", "New Zealand (South Canterbury)"),
        /** Australia national public holidays. */
        AU("AU", "Australia"),
        /** United States federal holidays. */
        US("US", "United States"),
        /** United Kingdom (England and Wales) bank holidays. */
        UK("UK", "United Kingdom"),
        /** Disables public holiday skipping. */
        NONE("NONE", "None");

        private final String code;
        private final String displayName;

        Region(String code, String displayName) {
            this.code = code;
            this.displayName = displayName;
        }

        /**
         * Returns the canonical short code for this region (e.g., {@code "NZ"}, {@code "NZ-AKL"}, {@code "US"}).
         *
         * @return canonical region code
         */
        public String getCode() {
            return code;
        }

        /**
         * Returns the human-readable display name for this region.
         *
         * @return display name
         */
        public String getDisplayName() {
            return displayName;
        }

        /**
         * Parses a region code or common alias (case-insensitive).
         *
         * @param value region code or alias (e.g., {@code "NZ"}, {@code "nz-akl"}, {@code "auckland"}, {@code "USA"})
         * @return matching {@link Region}
         * @throws IllegalArgumentException if {@code value} is null, blank, or unrecognized
         */
        public static Region parse(String value) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(
                        "Holiday region cannot be empty. Supported regions: " + supportedCodes());
            }
            String normalized = value.trim().toUpperCase(Locale.ROOT).replace('_', '-');
            return switch (normalized) {
                case "NZ", "NEW-ZEALAND" -> NZ;
                case "NZ-AKL", "NZ-AUCKLAND", "AUCKLAND" -> NZ_AUCKLAND;
                case "NZ-WLG", "NZ-WELLINGTON", "WELLINGTON" -> NZ_WELLINGTON;
                case "NZ-CHC", "NZ-CANTERBURY", "CANTERBURY" -> NZ_CANTERBURY;
                case "NZ-OTA", "NZ-OTAGO", "OTAGO" -> NZ_OTAGO;
                case "NZ-STL", "NZ-SOUTHLAND", "SOUTHLAND" -> NZ_SOUTHLAND;
                case "NZ-TKI", "NZ-TARANAKI", "TARANAKI" -> NZ_TARANAKI;
                case "NZ-HKB", "NZ-HAWKES-BAY", "HAWKES-BAY" -> NZ_HAWKES_BAY;
                case "NZ-MBH", "NZ-MARLBOROUGH", "MARLBOROUGH" -> NZ_MARLBOROUGH;
                case "NZ-NSN", "NZ-NELSON", "NELSON" -> NZ_NELSON;
                case "NZ-WTC", "NZ-WESTLAND", "WESTLAND" -> NZ_WESTLAND;
                case "NZ-STC", "NZ-SOUTH-CANTERBURY", "SOUTH-CANTERBURY" -> NZ_SOUTH_CANTERBURY;
                case "AU", "AUS", "AUSTRALIA" -> AU;
                case "US", "USA", "UNITED-STATES" -> US;
                case "UK", "GB", "UNITED-KINGDOM" -> UK;
                case "NONE" -> NONE;
                default -> throw new IllegalArgumentException(
                        "Unknown holiday region '" + value + "'. Supported regions: " + supportedCodes());
            };
        }

        /**
         * Returns a comma-separated list of canonical supported region codes.
         *
         * @return supported region codes
         */
        public static String supportedCodes() {
            return Arrays.stream(values())
                    .map(Region::getCode)
                    .collect(Collectors.joining(", "));
        }
    }

    private record CacheKey(int year, Region region) {
    }

    private static final Map<CacheKey, Map<LocalDate, String>> HOLIDAY_CACHE = new ConcurrentHashMap<>();

    /**
     * Official gazetted Matariki public holiday dates (2022–2052) per Schedule 1 of the
     * Te Kāhui o Matariki Public Holiday Act 2022. Every date is a Friday.
     */
    private static final Map<Integer, LocalDate> MATARIKI_DATES = Map.ofEntries(
            Map.entry(2022, LocalDate.of(2022, JUNE, 24)),
            Map.entry(2023, LocalDate.of(2023, JULY, 14)),
            Map.entry(2024, LocalDate.of(2024, JUNE, 28)),
            Map.entry(2025, LocalDate.of(2025, JUNE, 20)),
            Map.entry(2026, LocalDate.of(2026, JULY, 10)),
            Map.entry(2027, LocalDate.of(2027, JUNE, 25)),
            Map.entry(2028, LocalDate.of(2028, JULY, 14)),
            Map.entry(2029, LocalDate.of(2029, JULY, 6)),
            Map.entry(2030, LocalDate.of(2030, JUNE, 21)),
            Map.entry(2031, LocalDate.of(2031, JULY, 11)),
            Map.entry(2032, LocalDate.of(2032, JULY, 2)),
            Map.entry(2033, LocalDate.of(2033, JUNE, 24)),
            Map.entry(2034, LocalDate.of(2034, JULY, 7)),
            Map.entry(2035, LocalDate.of(2035, JUNE, 29)),
            Map.entry(2036, LocalDate.of(2036, JULY, 18)),
            Map.entry(2037, LocalDate.of(2037, JULY, 10)),
            Map.entry(2038, LocalDate.of(2038, JUNE, 25)),
            Map.entry(2039, LocalDate.of(2039, JULY, 15)),
            Map.entry(2040, LocalDate.of(2040, JULY, 6)),
            Map.entry(2041, LocalDate.of(2041, JULY, 19)),
            Map.entry(2042, LocalDate.of(2042, JULY, 11)),
            Map.entry(2043, LocalDate.of(2043, JULY, 3)),
            Map.entry(2044, LocalDate.of(2044, JUNE, 24)),
            Map.entry(2045, LocalDate.of(2045, JULY, 7)),
            Map.entry(2046, LocalDate.of(2046, JUNE, 29)),
            Map.entry(2047, LocalDate.of(2047, JULY, 19)),
            Map.entry(2048, LocalDate.of(2048, JULY, 3)),
            Map.entry(2049, LocalDate.of(2049, JUNE, 25)),
            Map.entry(2050, LocalDate.of(2050, JULY, 15)),
            Map.entry(2051, LocalDate.of(2051, JUNE, 30)),
            Map.entry(2052, LocalDate.of(2052, JUNE, 21)));

    private Holidays() {
    }

    /**
     * Checks whether {@code date} is a New Zealand national public holiday for its year.
     *
     * @param date date to check
     * @return {@code true} if {@code date} is a New Zealand national public holiday
     */
    public static boolean isNZHoliday(LocalDate date) {
        return isHoliday(date, Region.NZ);
    }

    /**
     * Returns the New Zealand national public holiday name for {@code date}, or {@code null} if none.
     *
     * @param date date to look up
     * @return holiday name, or {@code null}
     */
    public static String getNZHolidayName(LocalDate date) {
        return getHolidayName(date, Region.NZ);
    }

    /**
     * Checks whether {@code date} is a public holiday in the specified {@link Region}.
     *
     * @param date date to check
     * @param region holiday region (must not be {@code null})
     * @return {@code true} if {@code date} is a public holiday in {@code region}
     */
    public static boolean isHoliday(LocalDate date, Region region) {
        Objects.requireNonNull(region, "region must not be null");
        if (date == null || region == Region.NONE) {
            return false;
        }
        return getHolidays(date.getYear(), region).containsKey(date);
    }

    /**
     * Returns the public holiday name for {@code date} in the specified {@link Region}, or {@code null} if none.
     *
     * @param date date to look up
     * @param region holiday region (must not be {@code null})
     * @return holiday name, or {@code null}
     */
    public static String getHolidayName(LocalDate date, Region region) {
        Objects.requireNonNull(region, "region must not be null");
        if (date == null || region == Region.NONE) {
            return null;
        }
        return getHolidays(date.getYear(), region).get(date);
    }

    /**
     * Returns an unmodifiable chronologically sorted map of New Zealand national public holidays for {@code year}.
     *
     * @param year calendar year
     * @return sorted map of dates to holiday names
     */
    public static Map<LocalDate, String> getNZHolidays(int year) {
        return getHolidays(year, Region.NZ);
    }

    /**
     * Returns an unmodifiable chronologically sorted map of public holidays for the given {@code year} and {@code region}.
     *
     * @param year calendar year
     * @param region holiday region (must not be {@code null})
     * @return sorted map of dates to holiday names
     */
    public static Map<LocalDate, String> getHolidays(int year, Region region) {
        Objects.requireNonNull(region, "region must not be null");
        if (region == Region.NONE) {
            return Map.of();
        }
        return HOLIDAY_CACHE.computeIfAbsent(new CacheKey(year, region),
                key -> Collections.unmodifiableMap(computeHolidays(key.year(), key.region())));
    }

    /**
     * Calculates Gregorian Easter Sunday for {@code year} using the Anonymous Gregorian
     * (Meeus/Jones/Butcher) algorithm.
     *
     * @param year Gregorian calendar year
     * @return Easter Sunday date
     */
    public static LocalDate calculateEasterSunday(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(year, month, day);
    }

    /**
     * Returns the official gazetted New Zealand Matariki public holiday date for {@code year} (2022–2052).
     *
     * @param year calendar year
     * @return Matariki date if gazetted for {@code year}, otherwise empty
     */
    public static Optional<LocalDate> getMatarikiDate(int year) {
        return Optional.ofNullable(MATARIKI_DATES.get(year));
    }

    private static TreeMap<LocalDate, String> computeHolidays(int year, Region region) {
        return switch (region) {
            case NZ -> computeNZNationalHolidays(year);
            case NZ_AUCKLAND, NZ_WELLINGTON, NZ_CANTERBURY, NZ_OTAGO, NZ_SOUTHLAND,
                    NZ_TARANAKI, NZ_HAWKES_BAY, NZ_MARLBOROUGH, NZ_NELSON, NZ_WESTLAND,
                    NZ_SOUTH_CANTERBURY -> computeNZRegionalHolidays(year, region);
            case AU -> computeAUHolidays(year);
            case US -> computeUSHolidays(year);
            case UK -> computeUKHolidays(year);
            case NONE -> new TreeMap<>();
        };
    }

    private static TreeMap<LocalDate, String> computeNZNationalHolidays(int year) {
        TreeMap<LocalDate, String> holidays = new TreeMap<>();

        addPairedMondayisedHolidays(holidays,
                LocalDate.of(year, JANUARY, 1), "New Year's Day",
                LocalDate.of(year, JANUARY, 2), "Day after New Year's Day");

        addMondayisedHoliday(holidays, LocalDate.of(year, FEBRUARY, 6), "Waitangi Day");

        LocalDate easterSunday = calculateEasterSunday(year);
        addHoliday(holidays, easterSunday.minusDays(2), "Good Friday");
        addHoliday(holidays, easterSunday.plusDays(1), "Easter Monday");

        addMondayisedHoliday(holidays, LocalDate.of(year, APRIL, 25), "ANZAC Day");

        addHoliday(holidays, nthDayOfWeekInMonth(year, JUNE, 1, DayOfWeek.MONDAY), "King's Birthday");

        getMatarikiDate(year).ifPresent(date -> addHoliday(holidays, date, "Matariki"));

        addHoliday(holidays, nthDayOfWeekInMonth(year, OCTOBER, 4, DayOfWeek.MONDAY), "Labour Day");

        addPairedMondayisedHolidays(holidays,
                LocalDate.of(year, DECEMBER, 25), "Christmas Day",
                LocalDate.of(year, DECEMBER, 26), "Boxing Day");

        return holidays;
    }

    private static TreeMap<LocalDate, String> computeNZRegionalHolidays(int year, Region region) {
        TreeMap<LocalDate, String> holidays = computeNZNationalHolidays(year);
        LocalDate easterSunday = calculateEasterSunday(year);
        LocalDate labourDay = nthDayOfWeekInMonth(year, OCTOBER, 4, DayOfWeek.MONDAY);

        switch (region) {
            case NZ_WELLINGTON ->
                addHoliday(holidays, mondayNearestTo(LocalDate.of(year, JANUARY, 22)), "Wellington Anniversary Day");
            case NZ_AUCKLAND ->
                addHoliday(holidays, mondayNearestTo(LocalDate.of(year, JANUARY, 29)), "Auckland Anniversary Day");
            case NZ_NELSON ->
                addHoliday(holidays, mondayNearestTo(LocalDate.of(year, FEBRUARY, 1)), "Nelson Anniversary Day");
            case NZ_TARANAKI ->
                addHoliday(holidays, nthDayOfWeekInMonth(year, MARCH, 2, DayOfWeek.MONDAY), "Taranaki Anniversary Day");
            case NZ_OTAGO -> {
                LocalDate otagoDay = mondayNearestTo(LocalDate.of(year, MARCH, 23));
                if (otagoDay.equals(easterSunday.plusDays(1))) {
                    otagoDay = easterSunday.plusDays(2);
                }
                addHoliday(holidays, otagoDay, "Otago Anniversary Day");
            }
            case NZ_SOUTHLAND ->
                addHoliday(holidays, easterSunday.plusDays(2), "Southland Anniversary Day");
            case NZ_SOUTH_CANTERBURY ->
                addHoliday(holidays, nthDayOfWeekInMonth(year, SEPTEMBER, 4, DayOfWeek.MONDAY),
                        "South Canterbury Anniversary Day");
            case NZ_HAWKES_BAY ->
                addHoliday(holidays, labourDay.minusDays(3), "Hawke's Bay Anniversary Day");
            case NZ_MARLBOROUGH ->
                addHoliday(holidays, labourDay.plusDays(7), "Marlborough Anniversary Day");
            case NZ_CANTERBURY -> {
                LocalDate firstTuesdayNov = LocalDate.of(year, NOVEMBER, 1)
                        .with(TemporalAdjusters.nextOrSame(DayOfWeek.TUESDAY));
                addHoliday(holidays, firstTuesdayNov.plusDays(10), "Canterbury Anniversary Day");
            }
            case NZ_WESTLAND ->
                addHoliday(holidays, mondayNearestTo(LocalDate.of(year, DECEMBER, 1)), "Westland Anniversary Day");
            default -> {
                // Non-regional enum values are routed directly in computeHolidays
            }
        }
        return holidays;
    }

    private static TreeMap<LocalDate, String> computeAUHolidays(int year) {
        TreeMap<LocalDate, String> holidays = new TreeMap<>();

        addMondayisedHoliday(holidays, LocalDate.of(year, JANUARY, 1), "New Year's Day");
        addMondayisedHoliday(holidays, LocalDate.of(year, JANUARY, 26), "Australia Day");

        LocalDate easterSunday = calculateEasterSunday(year);
        addHoliday(holidays, easterSunday.minusDays(2), "Good Friday");
        addHoliday(holidays, easterSunday.plusDays(1), "Easter Monday");

        addHoliday(holidays, LocalDate.of(year, APRIL, 25), "ANZAC Day");

        addPairedMondayisedHolidays(holidays,
                LocalDate.of(year, DECEMBER, 25), "Christmas Day",
                LocalDate.of(year, DECEMBER, 26), "Boxing Day");

        return holidays;
    }

    private static TreeMap<LocalDate, String> computeUSHolidays(int year) {
        TreeMap<LocalDate, String> holidays = new TreeMap<>();

        addUSObservedHoliday(holidays, LocalDate.of(year, JANUARY, 1), "New Year's Day", year);
        addHoliday(holidays, nthDayOfWeekInMonth(year, JANUARY, 3, DayOfWeek.MONDAY), "Martin Luther King Jr. Day");
        addHoliday(holidays, nthDayOfWeekInMonth(year, FEBRUARY, 3, DayOfWeek.MONDAY), "Presidents' Day");
        addHoliday(holidays, lastDayOfWeekInMonth(year, MAY, DayOfWeek.MONDAY), "Memorial Day");

        if (year >= 2021) {
            addUSObservedHoliday(holidays, LocalDate.of(year, JUNE, 19), "Juneteenth National Independence Day", year);
        }

        addUSObservedHoliday(holidays, LocalDate.of(year, JULY, 4), "Independence Day", year);
        addHoliday(holidays, nthDayOfWeekInMonth(year, SEPTEMBER, 1, DayOfWeek.MONDAY), "Labor Day");
        addHoliday(holidays, nthDayOfWeekInMonth(year, OCTOBER, 2, DayOfWeek.MONDAY), "Columbus Day");
        addUSObservedHoliday(holidays, LocalDate.of(year, NOVEMBER, 11), "Veterans Day", year);
        addHoliday(holidays, nthDayOfWeekInMonth(year, NOVEMBER, 4, DayOfWeek.THURSDAY), "Thanksgiving Day");
        addUSObservedHoliday(holidays, LocalDate.of(year, DECEMBER, 25), "Christmas Day", year);

        // If next year's Jan 1 falls on Saturday, US federal observance occurs on Dec 31 of this year
        if (LocalDate.of(year + 1, JANUARY, 1).getDayOfWeek() == DayOfWeek.SATURDAY) {
            addHoliday(holidays, LocalDate.of(year, DECEMBER, 31), "New Year's Day (Observed)");
        }

        return holidays;
    }

    private static TreeMap<LocalDate, String> computeUKHolidays(int year) {
        TreeMap<LocalDate, String> holidays = new TreeMap<>();

        addMondayisedHoliday(holidays, LocalDate.of(year, JANUARY, 1), "New Year's Day");

        LocalDate easterSunday = calculateEasterSunday(year);
        addHoliday(holidays, easterSunday.minusDays(2), "Good Friday");
        addHoliday(holidays, easterSunday.plusDays(1), "Easter Monday");

        addHoliday(holidays, nthDayOfWeekInMonth(year, MAY, 1, DayOfWeek.MONDAY), "Early May Bank Holiday");
        addHoliday(holidays, lastDayOfWeekInMonth(year, MAY, DayOfWeek.MONDAY), "Spring Bank Holiday");
        addHoliday(holidays, lastDayOfWeekInMonth(year, AUGUST, DayOfWeek.MONDAY), "Summer Bank Holiday");

        addPairedMondayisedHolidays(holidays,
                LocalDate.of(year, DECEMBER, 25), "Christmas Day",
                LocalDate.of(year, DECEMBER, 26), "Boxing Day");

        return holidays;
    }

    private static void addMondayisedHoliday(Map<LocalDate, String> holidays, LocalDate actualDate, String name) {
        addHoliday(holidays, actualDate, name);
        DayOfWeek dow = actualDate.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY) {
            addHoliday(holidays, actualDate.plusDays(2), name + " (Observed)");
        } else if (dow == DayOfWeek.SUNDAY) {
            addHoliday(holidays, actualDate.plusDays(1), name + " (Observed)");
        }
    }

    private static void addPairedMondayisedHolidays(Map<LocalDate, String> holidays,
            LocalDate firstDay, String firstName,
            LocalDate secondDay, String secondName) {
        addHoliday(holidays, firstDay, firstName);
        addHoliday(holidays, secondDay, secondName);

        DayOfWeek firstDow = firstDay.getDayOfWeek();
        if (firstDow == DayOfWeek.SATURDAY) {
            // Sat + Sun -> observed Mon + Tue
            addHoliday(holidays, firstDay.plusDays(2), firstName + " (Observed)");
            addHoliday(holidays, secondDay.plusDays(2), secondName + " (Observed)");
        } else if (firstDow == DayOfWeek.SUNDAY) {
            // Sun + Mon -> first day observed Tue, second day stays Mon
            addHoliday(holidays, firstDay.plusDays(2), firstName + " (Observed)");
        } else if (firstDow == DayOfWeek.FRIDAY) {
            // Fri + Sat -> first day stays Fri, second day observed Mon
            addHoliday(holidays, secondDay.plusDays(2), secondName + " (Observed)");
        }
    }

    private static void addUSObservedHoliday(Map<LocalDate, String> holidays, LocalDate actualDate, String name,
            int year) {
        addHoliday(holidays, actualDate, name);
        DayOfWeek dow = actualDate.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY) {
            LocalDate observed = actualDate.minusDays(1);
            if (observed.getYear() == year) {
                addHoliday(holidays, observed, name + " (Observed)");
            }
        } else if (dow == DayOfWeek.SUNDAY) {
            addHoliday(holidays, actualDate.plusDays(1), name + " (Observed)");
        }
    }

    private static void addHoliday(Map<LocalDate, String> holidays, LocalDate date, String name) {
        holidays.merge(date, name, (existing, added) -> existing + " / " + added);
    }

    private static LocalDate nthDayOfWeekInMonth(int year, Month month, int ordinal, DayOfWeek dayOfWeek) {
        return LocalDate.of(year, month, 1)
                .with(TemporalAdjusters.dayOfWeekInMonth(ordinal, dayOfWeek));
    }

    private static LocalDate lastDayOfWeekInMonth(int year, Month month, DayOfWeek dayOfWeek) {
        return LocalDate.of(year, month, 1)
                .with(TemporalAdjusters.lastInMonth(dayOfWeek));
    }

    static LocalDate mondayNearestTo(LocalDate date) {
        return switch (date.getDayOfWeek()) {
            case MONDAY -> date;
            case TUESDAY -> date.minusDays(1);
            case WEDNESDAY -> date.minusDays(2);
            case THURSDAY -> date.minusDays(3);
            case FRIDAY -> date.plusDays(3);
            case SATURDAY -> date.plusDays(2);
            case SUNDAY -> date.plusDays(1);
        };
    }
}
