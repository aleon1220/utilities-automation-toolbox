package org.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WorkScheduleTest {

    @Test
    void defaultScheduleIsMondayToFriday() {
        WorkSchedule schedule = WorkSchedule.defaultSchedule();

        assertThat(schedule.isDefault()).isTrue();
        assertThat(schedule.firstWorkDay()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(schedule.lastWorkDay()).isEqualTo(DayOfWeek.FRIDAY);
        assertThat(schedule.workDays()).containsExactly(
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);
        assertThat(schedule.offDays()).containsExactly(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);
        assertThat(schedule.formatWorkDays()).isEqualTo("MON,TUE,WED,THU,FRI");
        assertThat(schedule.formatOffDays()).isEqualTo("SAT,SUN");

        assertThat(schedule.isWorkDay(LocalDate.of(2026, 3, 2))).isTrue();
        assertThat(schedule.isOffDay(LocalDate.of(2026, 3, 7))).isTrue();
        assertThat(schedule.isReflectionDay(LocalDate.of(2026, 3, 6))).isTrue();
        assertThat(schedule.isReflectionDay(LocalDate.of(2026, 3, 5))).isFalse();
    }

    @Test
    void fourDayMondayToThursdayScheduleUsesThursdayAsLastAndReflectionDay() {
        WorkSchedule schedule = WorkSchedule.fromWorkDays("MON-THU");

        assertThat(schedule.isDefault()).isFalse();
        assertThat(schedule.firstWorkDay()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(schedule.lastWorkDay()).isEqualTo(DayOfWeek.THURSDAY);
        assertThat(schedule.formatWorkDays()).isEqualTo("MON,TUE,WED,THU");
        assertThat(schedule.formatOffDays()).isEqualTo("FRI,SAT,SUN");

        assertThat(schedule.isReflectionDay(LocalDate.of(2026, 3, 5))).isTrue();
        assertThat(schedule.isReflectionDay(LocalDate.of(2026, 3, 6))).isFalse();
        assertThat(schedule.isOffDay(DayOfWeek.FRIDAY)).isTrue();

        LocalDate wednesday = LocalDate.of(2026, 3, 4);
        assertThat(schedule.resolveWeekStart(wednesday)).isEqualTo(LocalDate.of(2026, 3, 2));
        assertThat(schedule.resolveWeekEnd(wednesday)).isEqualTo(LocalDate.of(2026, 3, 5));
    }

    @Test
    void shiftedAndSplitFourDaySchedulesResolveExpectedBoundsAndMidWeekOffDays() {
        WorkSchedule tueToFri = WorkSchedule.fromWorkDays("TUE-FRI");
        assertThat(tueToFri.firstWorkDay()).isEqualTo(DayOfWeek.TUESDAY);
        assertThat(tueToFri.lastWorkDay()).isEqualTo(DayOfWeek.FRIDAY);
        assertThat(tueToFri.isOffDay(DayOfWeek.MONDAY)).isTrue();
        LocalDate thursday = LocalDate.of(2026, 3, 5);
        assertThat(tueToFri.resolveWeekStart(thursday)).isEqualTo(LocalDate.of(2026, 3, 3));
        assertThat(tueToFri.resolveWeekEnd(thursday)).isEqualTo(LocalDate.of(2026, 3, 6));

        WorkSchedule splitWeek = WorkSchedule.fromWorkDays("MON,TUE,THU,FRI");
        assertThat(splitWeek.firstWorkDay()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(splitWeek.lastWorkDay()).isEqualTo(DayOfWeek.FRIDAY);
        assertThat(splitWeek.isOffDay(DayOfWeek.WEDNESDAY)).isTrue();
        assertThat(splitWeek.isWorkDay(DayOfWeek.THURSDAY)).isTrue();
        assertThat(splitWeek.resolveWeekStart(thursday)).isEqualTo(LocalDate.of(2026, 3, 2));
        assertThat(splitWeek.resolveWeekEnd(thursday)).isEqualTo(LocalDate.of(2026, 3, 6));
    }

    @Test
    void sundayToThursdayScheduleResolvesSundayFirstWeekCorrectly() {
        WorkSchedule sunToThu = WorkSchedule.fromWorkDays("SUN-THU");
        WorkSchedule fromWeekend = WorkSchedule.fromWeekendDays("FRI,SAT");

        assertThat(sunToThu.workDays()).isEqualTo(fromWeekend.workDays());
        assertThat(sunToThu.firstWorkDay()).isEqualTo(DayOfWeek.SUNDAY);
        assertThat(sunToThu.lastWorkDay()).isEqualTo(DayOfWeek.THURSDAY);
        assertThat(sunToThu.formatWorkDays()).isEqualTo("SUN,MON,TUE,WED,THU");
        assertThat(sunToThu.formatOffDays()).isEqualTo("FRI,SAT");

        // When today is Sunday 2026-03-08, Sunday-first week is 2026-03-08 (Sun) .. 2026-03-12 (Thu)
        LocalDate sunday = LocalDate.of(2026, 3, 8);
        assertThat(sunToThu.resolveWeekStart(sunday)).isEqualTo(LocalDate.of(2026, 3, 8));
        assertThat(sunToThu.resolveWeekEnd(sunday)).isEqualTo(LocalDate.of(2026, 3, 12));

        // When today is Wednesday 2026-03-11, Sunday-first week is also 2026-03-08 (Sun) .. 2026-03-12 (Thu)
        LocalDate wednesday = LocalDate.of(2026, 3, 11);
        assertThat(sunToThu.resolveWeekStart(wednesday)).isEqualTo(LocalDate.of(2026, 3, 8));
        assertThat(sunToThu.resolveWeekEnd(wednesday)).isEqualTo(LocalDate.of(2026, 3, 12));
    }

    @Test
    void weekendDaysSupportsRangesListsFullNamesAndNone() {
        WorkSchedule friSun = WorkSchedule.fromWeekendDays("FRI-SUN");
        assertThat(friSun.workDays()).containsExactly(
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY);

        WorkSchedule wedWeekend = WorkSchedule.fromWeekendDays("Wednesday, Saturday, Sunday");
        assertThat(wedWeekend.offDays()).containsExactly(DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);

        WorkSchedule sevenDay = WorkSchedule.fromWeekendDays("NONE");
        assertThat(sevenDay.workDays()).hasSize(7);
        assertThat(sevenDay.offDays()).isEmpty();
        assertThat(sevenDay.formatOffDays()).isEqualTo("NONE");
        assertThat(sevenDay.firstWorkDay()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(sevenDay.lastWorkDay()).isEqualTo(DayOfWeek.SUNDAY);

        // Aliases & mixed range/list
        WorkSchedule mixed = WorkSchedule.fromWorkDays("monday-wedn, thurs");
        assertThat(mixed.workDays()).containsExactly(
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY);
        assertThat(WorkSchedule.parseDayToken("tues", "--work-days")).isEqualTo(DayOfWeek.TUESDAY);
    }

    @Test
    void resolveAndValidationRejectInvalidInputsAndConflicts() {
        assertThat(WorkSchedule.resolve(Optional.empty(), Optional.empty()).isDefault()).isTrue();
        assertThat(WorkSchedule.resolve(Optional.of("MON-THU"), Optional.empty()).lastWorkDay())
                .isEqualTo(DayOfWeek.THURSDAY);
        assertThat(WorkSchedule.resolve(Optional.empty(), Optional.of("FRI-SUN")).lastWorkDay())
                .isEqualTo(DayOfWeek.THURSDAY);

        assertThatThrownBy(() -> WorkSchedule.resolve(Optional.of("MON-THU"), Optional.of("SAT-SUN")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cannot combine --work-days (-w) and --weekend-days");

        assertThatThrownBy(() -> WorkSchedule.fromWorkDays(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");
        assertThatThrownBy(() -> WorkSchedule.fromWorkDays("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");
        assertThatThrownBy(() -> WorkSchedule.fromWorkDays("MON,,FRI"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid day specification");
        assertThatThrownBy(() -> WorkSchedule.fromWorkDays("MON-"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid day range");
        assertThatThrownBy(() -> WorkSchedule.fromWorkDays("MON-TUE-WED"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid day range");
        assertThatThrownBy(() -> WorkSchedule.fromWorkDays("FUNDAY"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown day 'FUNDAY'");
        assertThatThrownBy(() -> WorkSchedule.parseDayToken(" ", "--work-days"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("empty day token");
        assertThatThrownBy(() -> WorkSchedule.fromWeekendDays("MON-SUN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one working day");
    }
}
