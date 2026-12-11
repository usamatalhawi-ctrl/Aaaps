package com.example.documentrenewal;

import com.github.msarhan.ummalqura.calendar.UmmalquraCalendar;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

final class CalendarDateFormatter {
    private static final String[] HIJRI_MONTHS = {
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى",
            "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    };

    private CalendarDateFormatter() {
    }

    static String gregorian(long millis) {
        return DateFormat.getDateInstance(DateFormat.MEDIUM, new Locale("ar"))
                .format(new Date(millis));
    }

    static String hijri(long millis) {
        UmmalquraCalendar calendar = new UmmalquraCalendar();
        calendar.setTimeInMillis(millis);
        int day = calendar.get(Calendar.DAY_OF_MONTH);
        int month = calendar.get(Calendar.MONTH);
        int year = calendar.get(Calendar.YEAR);
        String monthName = month >= 0 && month < HIJRI_MONTHS.length
                ? HIJRI_MONTHS[month] : String.valueOf(month + 1);
        return day + " " + monthName + " " + year + " هـ";
    }

    static String both(long millis) {
        return gregorian(millis) + "\n" + hijri(millis);
    }

    static long hijriToMillis(int year, int month, int day) {
        UmmalquraCalendar calendar = new UmmalquraCalendar();
        calendar.clear();
        calendar.setLenient(false);
        calendar.set(year, month - 1, day, 23, 59, 59);
        calendar.set(Calendar.MILLISECOND, 999);
        try {
            return calendar.getTimeInMillis();
        } catch (IllegalArgumentException | RuntimeException invalid) {
            return -1;
        }
    }

    static int[] millisToHijri(long millis) {
        UmmalquraCalendar calendar = new UmmalquraCalendar();
        calendar.setTimeInMillis(millis);
        return new int[]{
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH) + 1,
                calendar.get(Calendar.DAY_OF_MONTH)
        };
    }
}
