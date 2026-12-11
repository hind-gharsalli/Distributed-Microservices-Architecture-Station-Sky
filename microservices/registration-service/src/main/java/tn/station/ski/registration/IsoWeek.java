package tn.station.ski.registration;

import java.time.LocalDate;
import java.time.temporal.IsoFields;

record IsoWeek(int year, int week) {
    static IsoWeek parse(String value) {
        if (value == null || !value.matches("[0-9]{4}-W[0-9]{2}")) {
            throw RegistrationProblem.badWeek();
        }
        int year = Integer.parseInt(value.substring(0, 4));
        int week = Integer.parseInt(value.substring(6));
        if (year == 0 || week == 0 || week > LocalDate.of(year, 12, 28).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)) {
            throw RegistrationProblem.badWeek();
        }
        return new IsoWeek(year, week);
    }

    @Override
    public String toString() {
        return "%04d-W%02d".formatted(year, week);
    }
}
