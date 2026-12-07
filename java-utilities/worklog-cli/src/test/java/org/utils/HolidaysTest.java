package org.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.utils.Holidays.Region;

class HolidaysTest {

    @Test
    void easterSundayCalculationMatchesKnownDatesAcrossYears() {
        assertThat(Holidays.calculateEasterSunday(2024)).isEqualTo(LocalDate.of(2024, 3, 31));
        assertThat(Holidays.calculateEasterSunday(2025)).isEqualTo(LocalDate.of(2025, 4, 20));
        assertThat(Holidays.calculateEasterSunday(2026)).isEqualTo(LocalDate.of(2026, 4, 5));
        assertThat(Holidays.calculateEasterSunday(2027)).isEqualTo(LocalDate.of(2027, 3, 28));
        assertThat(Holidays.calculateEasterSunday(2028)).isEqualTo(LocalDate.of(2028, 4, 16));
        assertThat(Holidays.calculateEasterSunday(2030)).isEqualTo(LocalDate.of(2030, 4, 21));
        assertThat(Holidays.calculateEasterSunday(2035)).isEqualTo(LocalDate.of(2035, 3, 25));
    }

    @Test
    void matarikiDates2022Through2052AreAllFridays() {
        for (int year = 2022; year <= 2052; year++) {
            LocalDate matariki = Holidays.getMatarikiDate(year).orElseThrow();
            assertThat(matariki.getYear()).isEqualTo(year);
            assertThat(matariki.getDayOfWeek())
                    .as("Matariki %d (%s) should be a Friday", year, matariki)
                    .isEqualTo(DayOfWeek.FRIDAY);
        }

        assertThat(Holidays.getMatarikiDate(2021)).isEmpty();
        assertThat(Holidays.getMatarikiDate(2053)).isEmpty();
        assertThat(Holidays.getMatarikiDate(2026)).contains(LocalDate.of(2026, 7, 10));
        assertThat(Holidays.getMatarikiDate(2027)).contains(LocalDate.of(2027, 6, 25));
        assertThat(Holidays.getMatarikiDate(2030)).contains(LocalDate.of(2030, 6, 21));
    }

    @Test
    void nzNationalHolidays2026IncludeMovableAndMondayisedDays() {
        Map<LocalDate, String> nz2026 = Holidays.getNZHolidays(2026);

        assertThat(nz2026).containsEntry(LocalDate.of(2026, 1, 1), "New Year's Day");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 1, 2), "Day after New Year's Day");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 2, 6), "Waitangi Day");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 4, 3), "Good Friday");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 4, 6), "Easter Monday");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 4, 25), "ANZAC Day");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 4, 27), "ANZAC Day (Observed)");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 6, 1), "King's Birthday");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 7, 10), "Matariki");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 10, 26), "Labour Day");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 12, 25), "Christmas Day");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 12, 26), "Boxing Day");
        assertThat(nz2026).containsEntry(LocalDate.of(2026, 12, 28), "Boxing Day (Observed)");
    }

    @Test
    void nzNationalHolidays2027ComputeMultiYearMondayAndTuesdayObservance() {
        // 2027: Jan 1 Fri, Jan 2 Sat -> observed Mon Jan 4
        // Feb 6 Sat -> observed Mon Feb 8
        // Easter Sunday Mar 28 -> Good Friday Mar 26, Easter Monday Mar 29
        // Apr 25 Sun -> observed Mon Apr 26
        // King's Birthday -> Mon Jun 7, Matariki -> Fri Jun 25, Labour Day -> Mon Oct 25
        // Dec 25 Sat, Dec 26 Sun -> observed Mon Dec 27 & Tue Dec 28
        Map<LocalDate, String> nz2027 = Holidays.getNZHolidays(2027);

        assertThat(nz2027).containsEntry(LocalDate.of(2027, 1, 1), "New Year's Day");
        assertThat(nz2027).containsEntry(LocalDate.of(2027, 1, 4), "Day after New Year's Day (Observed)");
        assertThat(nz2027).containsEntry(LocalDate.of(2027, 2, 8), "Waitangi Day (Observed)");
        assertThat(nz2027).containsEntry(LocalDate.of(2027, 3, 26), "Good Friday");
        assertThat(nz2027).containsEntry(LocalDate.of(2027, 3, 29), "Easter Monday");
        assertThat(nz2027).containsEntry(LocalDate.of(2027, 4, 26), "ANZAC Day (Observed)");
        assertThat(nz2027).containsEntry(LocalDate.of(2027, 6, 7), "King's Birthday");
        assertThat(nz2027).containsEntry(LocalDate.of(2027, 6, 25), "Matariki");
        assertThat(nz2027).containsEntry(LocalDate.of(2027, 10, 25), "Labour Day");
        assertThat(nz2027).containsEntry(LocalDate.of(2027, 12, 27), "Christmas Day (Observed)");
        assertThat(nz2027).containsEntry(LocalDate.of(2027, 12, 28), "Boxing Day (Observed)");
    }

    @Test
    void nzSundayMondayPairObservedOnTuesday() {
        // 2023: Jan 1 is Sunday, Jan 2 is Monday -> New Year's Day observed Tuesday Jan 3
        Map<LocalDate, String> nz2023 = Holidays.getNZHolidays(2023);
        assertThat(nz2023).containsEntry(LocalDate.of(2023, 1, 2), "Day after New Year's Day");
        assertThat(nz2023).containsEntry(LocalDate.of(2023, 1, 3), "New Year's Day (Observed)");
    }

    @Test
    void nzRegionalAnniversaryDaysAreCalculatedDynamically() {
        // 2026 NZ Regional Anniversary Days
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 1, 19), Region.NZ_WELLINGTON))
                .isEqualTo("Wellington Anniversary Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 1, 26), Region.NZ_AUCKLAND))
                .isEqualTo("Auckland Anniversary Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 2, 2), Region.NZ_NELSON))
                .isEqualTo("Nelson Anniversary Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 3, 9), Region.NZ_TARANAKI))
                .isEqualTo("Taranaki Anniversary Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 3, 23), Region.NZ_OTAGO))
                .isEqualTo("Otago Anniversary Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 4, 7), Region.NZ_SOUTHLAND))
                .isEqualTo("Southland Anniversary Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 9, 28), Region.NZ_SOUTH_CANTERBURY))
                .isEqualTo("South Canterbury Anniversary Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 10, 23), Region.NZ_HAWKES_BAY))
                .isEqualTo("Hawke's Bay Anniversary Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 11, 2), Region.NZ_MARLBOROUGH))
                .isEqualTo("Marlborough Anniversary Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 11, 13), Region.NZ_CANTERBURY))
                .isEqualTo("Canterbury Anniversary Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 11, 30), Region.NZ_WESTLAND))
                .isEqualTo("Westland Anniversary Day");

        // Ensure regional anniversary is NOT present in plain NZ national set
        assertThat(Holidays.isHoliday(LocalDate.of(2026, 1, 26), Region.NZ)).isFalse();

        // 2035 Otago clash with Easter Monday (Mar 26) -> shifts to Easter Tuesday (Mar 27)
        assertThat(Holidays.getHolidayName(LocalDate.of(2035, 3, 27), Region.NZ_OTAGO))
                .isEqualTo("Otago Anniversary Day");
    }

    @Test
    void internationalRegionsComputeMovableAndObservedHolidays() {
        // Australia 2026
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 1, 26), Region.AU)).isEqualTo("Australia Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 4, 3), Region.AU)).isEqualTo("Good Friday");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 12, 28), Region.AU)).isEqualTo("Boxing Day (Observed)");

        // US 2026: July 4 is Saturday -> observed Friday July 3; Thanksgiving 4th Thu Nov -> Nov 26
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 1, 19), Region.US)).isEqualTo("Martin Luther King Jr. Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 5, 25), Region.US)).isEqualTo("Memorial Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 6, 19), Region.US))
                .isEqualTo("Juneteenth National Independence Day");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 7, 3), Region.US))
                .isEqualTo("Independence Day (Observed)");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 11, 26), Region.US)).isEqualTo("Thanksgiving Day");
        // US year-boundary: 2028-01-01 is Saturday -> observed on 2027-12-31
        assertThat(Holidays.getHolidayName(LocalDate.of(2027, 12, 31), Region.US))
                .isEqualTo("New Year's Day (Observed)");
        // Pre-2021 US does not include Juneteenth
        assertThat(Holidays.isHoliday(LocalDate.of(2020, 6, 19), Region.US)).isFalse();

        // UK (England & Wales) 2026
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 5, 4), Region.UK)).isEqualTo("Early May Bank Holiday");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 5, 25), Region.UK)).isEqualTo("Spring Bank Holiday");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 8, 31), Region.UK)).isEqualTo("Summer Bank Holiday");
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 12, 28), Region.UK)).isEqualTo("Boxing Day (Observed)");
    }

    @Test
    void noneRegionAndNullDateHandling() {
        assertThat(Holidays.getHolidays(2026, Region.NONE)).isEmpty();
        assertThat(Holidays.isHoliday(LocalDate.of(2026, 12, 25), Region.NONE)).isFalse();
        assertThat(Holidays.getHolidayName(LocalDate.of(2026, 12, 25), Region.NONE)).isNull();
        assertThat(Holidays.isHoliday(null, Region.NZ)).isFalse();
        assertThat(Holidays.getHolidayName(null, Region.NZ)).isNull();
    }

    @Test
    void regionParsingSupportsAliasesCaseInsensitivelyAndRejectsInvalidValues() {
        assertThat(Region.parse("nz")).isEqualTo(Region.NZ);
        assertThat(Region.parse("nz-akl")).isEqualTo(Region.NZ_AUCKLAND);
        assertThat(Region.parse("NZ_WLG")).isEqualTo(Region.NZ_WELLINGTON);
        assertThat(Region.parse("auckland")).isEqualTo(Region.NZ_AUCKLAND);
        assertThat(Region.parse("Canterbury")).isEqualTo(Region.NZ_CANTERBURY);
        assertThat(Region.parse("otago")).isEqualTo(Region.NZ_OTAGO);
        assertThat(Region.parse("southland")).isEqualTo(Region.NZ_SOUTHLAND);
        assertThat(Region.parse("taranaki")).isEqualTo(Region.NZ_TARANAKI);
        assertThat(Region.parse("hawkes_bay")).isEqualTo(Region.NZ_HAWKES_BAY);
        assertThat(Region.parse("marlborough")).isEqualTo(Region.NZ_MARLBOROUGH);
        assertThat(Region.parse("nelson")).isEqualTo(Region.NZ_NELSON);
        assertThat(Region.parse("westland")).isEqualTo(Region.NZ_WESTLAND);
        assertThat(Region.parse("south-canterbury")).isEqualTo(Region.NZ_SOUTH_CANTERBURY);
        assertThat(Region.parse("australia")).isEqualTo(Region.AU);
        assertThat(Region.parse("usa")).isEqualTo(Region.US);
        assertThat(Region.parse("gb")).isEqualTo(Region.UK);
        assertThat(Region.parse("none")).isEqualTo(Region.NONE);

        assertThatThrownBy(() -> Region.parse(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");
        assertThatThrownBy(() -> Region.parse("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");
        assertThatThrownBy(() -> Region.parse("MARS"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown holiday region 'MARS'");
    }
}
