package com.my.televip.calendar;

import com.my.televip.language.Keys;
import com.my.televip.language.Translator;

import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.util.Calendar;

import ir.huri.jcal.JalaliCalendar;

public class CalendarDate {

    private final int year;
    private final int month;
    private final String monthName;
    private final int day;

    private static final String[] HIJRI_KEYS = {
            Keys.HijriMonthMuharram, Keys.HijriMonthSafar, Keys.HijriMonthRabiAlAwal,
            Keys.HijriMonthRabiAlThani, Keys.HijriMonthJumadaAlAwal, Keys.HijriMonthJumadaAlThani,
            Keys.HijriMonthRajab, Keys.HijriMonthShaban, Keys.HijriMonthRamadan,
            Keys.HijriMonthShawwal, Keys.HijriMonthDhulQidah, Keys.HijriMonthDhulHijjah
    };

    private static final String[] PERSIAN_KEYS = {
            Keys.PersianMonthFarvardin, Keys.PersianMonthOrdibehesht, Keys.PersianMonthKhordad,
            Keys.PersianMonthTir, Keys.PersianMonthMordad, Keys.PersianMonthShahrivar,
            Keys.PersianMonthMehr, Keys.PersianMonthAban, Keys.PersianMonthAzar,
            Keys.PersianMonthDey, Keys.PersianMonthBahman, Keys.PersianMonthEsfand
    };

    private static final String[] GREGORIAN_KEYS = {
            Keys.GregorianMonthJanuary, Keys.GregorianMonthFebruary, Keys.GregorianMonthMarch,
            Keys.GregorianMonthApril, Keys.GregorianMonthMay, Keys.GregorianMonthJune,
            Keys.GregorianMonthJuly, Keys.GregorianMonthAugust, Keys.GregorianMonthSeptember,
            Keys.GregorianMonthOctober, Keys.GregorianMonthNovember, Keys.GregorianMonthDecember
    };

    private static String monthFor(String[] keys, int month) {
        if (month < 1 || month > keys.length) return "";
        return Translator.get(keys[month - 1]);
    }

    public CalendarDate(HijrahDate hijrahDate) {
        day = hijrahDate.get(ChronoField.DAY_OF_MONTH);
        month = hijrahDate.get(ChronoField.MONTH_OF_YEAR);
        year = hijrahDate.get(ChronoField.YEAR);
        monthName = monthFor(HIJRI_KEYS, month);
    }

    public CalendarDate(JalaliCalendar jalaliCalendar) {
        year = jalaliCalendar.getYear();
        month = jalaliCalendar.getMonth();
        day = jalaliCalendar.getDay();
        monthName = monthFor(PERSIAN_KEYS, month);
    }

    public CalendarDate(Calendar calendar) {
        year = calendar.get(Calendar.YEAR);
        month = calendar.get(Calendar.MONTH) + 1;
        day = calendar.get(Calendar.DAY_OF_MONTH);
        monthName = monthFor(GREGORIAN_KEYS, month);
    }

    public int getDay() {
        return day;
    }

    public int getMonth() {
        return month;
    }

    public int getYear() {
        return year;
    }

    public String getMonthName() {
        return monthName;
    }
}
