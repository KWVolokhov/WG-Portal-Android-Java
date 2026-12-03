package com.example.calendar4.records;

import java.util.Date;

public class holidayRecord {
    public Integer id;
    public String CountryCode; // e.g., 'RUS' for Russia
    public Date HolidayDate;
    public String HolidayName;
    public String HolidayType; // "HOLIDAY"=нерабочий, "WORKDAY"=перенос(рабочий), "SHORTDAY"=сокращённый

    public static final String TYPE_HOLIDAY = "HOLIDAY";
    public static final String TYPE_WORKDAY = "WORKDAY";
    public static final String TYPE_SHORTDAY = "SHORTDAY";

    public holidayRecord() {
        this.HolidayType = TYPE_HOLIDAY;
    }

    public holidayRecord(String countryCode, Date holidayDate, String holidayName) {
        this.CountryCode = countryCode;
        this.HolidayDate = holidayDate;
        this.HolidayName = holidayName;
        this.HolidayType = TYPE_HOLIDAY;
    }

    public holidayRecord(String countryCode, Date holidayDate, String holidayName, String holidayType) {
        this.CountryCode = countryCode;
        this.HolidayDate = holidayDate;
        this.HolidayName = holidayName;
        this.HolidayType = holidayType;
    }
}