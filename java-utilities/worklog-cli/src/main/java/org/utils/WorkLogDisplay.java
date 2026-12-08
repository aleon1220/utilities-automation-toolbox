package org.utils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.IsoFields;
import java.time.temporal.WeekFields;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Console display and diagnostics utility for printing formatted public holiday tables, remaining
 * days in the current month with ISO/NZ week numbers, and holiday map inspection details.
 */
public class WorkLogDisplay {

    /**
     * Creates a {@link WorkLogDisplay} instance.
     */
    public WorkLogDisplay() {
    }

    void main() {
        System.out.println("Hello from instance JDK25 main!");
        printHolidays();
        printDaysUntilEndofMonth(LocalDate.now());
        printDataStructures();
    }

    static LocalDate dateToday = LocalDate.now();

    static LocalDate endOfMonth = LocalDate.now()
            .withDayOfMonth(LocalDate.now().getMonth().length(LocalDate.now().isLeapYear()));

    /**
     * Prints a formatted table of New Zealand national public holidays ({@link
     * Holidays.Region#NZ}) for the current calendar year by delegating to {@link
     * #printHolidays(int, Holidays.Region)}.
     */
    public static void printHolidays() {
        printHolidays(LocalDate.now().getYear(), Holidays.Region.NZ);
    }

    /**
     * Prints a formatted table of public holidays for the given year and region.
     *
     * @param year calendar year
     * @param region holiday region
     */
    public static void printHolidays(int year, Holidays.Region region) {
        Map<LocalDate, String> holidayMap = Holidays.getHolidays(year, region);
        // Use TreeMap to sort by date automatically
        var sortedHolidays = new TreeMap<>(holidayMap);
        var formatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy");

        System.out.println("==============================================");
        System.out.printf("     %s PUBLIC HOLIDAYS %d%n", region.getDisplayName().toUpperCase(Locale.ROOT), year);
        System.out.println("==============================================");
        System.out.printf("%-20s | %-20s%n", "DATE", "HOLIDAY NAME");
        System.out.println("----------------------------------------------");

        sortedHolidays.forEach((date, name) -> {
            System.out.printf("%-20s | %-20s%n", date.format(formatter), name);
        });

        System.out.println("Total: " + sortedHolidays.size() + " Public Holidays");
        System.out.printf("----------------------------------------------%n");
    }

    static void printDaysUntilEndofMonth(LocalDate date) {
        long daysUntilEndOfMonth = dateToday.lengthOfMonth() - dateToday.getDayOfMonth();
        int weekNumber = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        System.out.println("======= Printing info until End of Month =======");
        System.out.println("======= " + daysUntilEndOfMonth +
                " Days from today until end of Month from " + WorkLogConfig.formatDateForFileName(date));
        System.out.println("======= Current Week Number " + weekNumber);
        System.out.println("======= " + String.format("%s ", daysUntilEndOfMonth) + " Days until end of Month");
        System.out.println("======= Finishing month of " + date.getMonth() + " Total remaining Days "
                + daysUntilEndOfMonth);

        System.out.println("======= Listing remaining days until end of month");
        int lastWeek = -1;
        // WeekFields weekFields = WeekFields.ISO; // ISO standard for week numbering
        WeekFields weekFields = WeekFields.of(Locale.of("en", "NZ"));
        // WeekFields weekFields = WeekFields.of(Locale.of("en", "UK"));

        for (LocalDate current = date; !current.isAfter(endOfMonth); current = current.plusDays(1)) {
            int currentWeek = current.get(weekFields.weekOfWeekBasedYear());

            if (currentWeek != lastWeek) {
                System.out.printf("%n======= Header for a new week =======");
                System.out.printf("%n Week Number %d%n", currentWeek);
                lastWeek = currentWeek;
            }
            System.out.println(current);
        }

        System.out.printf("  %n%n%-40s | %s%n", WorkLogConfig.formatDateForFileName(date), date.getDayOfWeek());
        System.out.printf("----------------------------------------------%n");
    }

    /**
     * Prints diagnostic details for the current year's New Zealand public holiday map, including
     * its runtime {@link Map} implementation class and entries.
     */
    public static void printDataStructures() {
        int currentYear = LocalDate.now().getYear();
        Map<LocalDate, String> nzHolidays = Holidays.getNZHolidays(currentYear);
        System.out.println("======= Print details using Java 25!");
        System.out.println("======= Map Class Type " + nzHolidays.getClass());
        System.out.println("======= NZ Holidays " + currentYear + " - Contents");
        System.out.println(nzHolidays);
    }
} // end of Class
