package com.example.project_pandora.ui.crm;

import java.time.LocalDate;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class CrmBirthdayDatesTest {
    @Test public void pickerCalendarAndRealDateSurvivePayloadAndReopening(){
        var form=new LinkedHashMap<String,Object>();
        CrmBirthdayDates.select(form,LocalDate.of(2024,2,10),true);
        assertEquals("LUNAR",form.get("birthday_calendar"));
        assertEquals("SOLAR",CrmForms.payload("customers",form).get("birthday_basis"));
        assertEquals("2024年1月1日",CrmBirthdayDates.display(form));
        assertEquals(101,CrmBirthdayDates.monthDay(form));
        assertEquals(LocalDate.of(2024,2,10),CrmBirthdayDates.solarDate(form));
        CrmBirthdayDates.select(form,LocalDate.of(2024,2,10),false);
        assertEquals("2024-02-10",CrmBirthdayDates.display(form));
        assertEquals("GREGORIAN",form.get("birthday_calendar"));
    }
    @Test public void legacyLunarMonthDayIsNotReinterpretedAsSolar(){
        var legacy=Map.<String,Object>of("birthday","1990-01-01","birthday_calendar","LUNAR");
        assertEquals("1990-01-01",CrmBirthdayDates.display(legacy));
        assertEquals(101,CrmBirthdayDates.monthDay(legacy));
        assertEquals(LocalDate.of(1990,1,27),CrmBirthdayDates.solarDate(legacy));
    }
    @Test public void lunarLeapMonthAndThirtiethDayUseValidRealDates(){
        var row=new HashMap<String,Object>();
        CrmBirthdayDates.select(row,LocalDate.of(2023,3,22),true);
        assertEquals("2023年闰2月1日",CrmBirthdayDates.display(row));
        CrmBirthdayDates.select(row,LocalDate.of(2024,4,8),true);
        assertEquals("2024年2月30日",CrmBirthdayDates.display(row));
    }
}
