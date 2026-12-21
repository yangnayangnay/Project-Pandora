package com.example.project_pandora.ui.crm;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.function.ToIntFunction;

final class CrmBirthdays {
    static final int WINDOW=15;
    private final LocalDate today;
    private final ToIntFunction<LocalDate> lunarDay;
    private int[] lunar;

    CrmBirthdays(LocalDate today,ToIntFunction<LocalDate> lunarDay){
        this.today=today;
        this.lunarDay=lunarDay;
    }

    int remaining(Map<String,Object> customer){
        if(!CrmData.yes(customer.get("can_contact")))return -1;
        LocalDate registered;
        try{registered=LocalDate.parse(CrmData.text(customer.get("birthday")));}
        catch(DateTimeParseException e){return -1;}
        boolean isLunar="LUNAR".equals(customer.get("birthday_calendar"));
        if(isLunar&&lunar==null){
            lunar=new int[WINDOW+1];
            for(int i=0;i<=WINDOW;i++)lunar[i]=lunarDay.applyAsInt(today.plusDays(i));
        }
        int expected=CrmBirthdayDates.monthDay(customer);
        for(int i=0;i<=WINDOW;i++){
            if(expected==(isLunar?lunar[i]:monthDay(today.plusDays(i))))return i;
        }
        return -1;
    }

    private static int monthDay(LocalDate date){return date.getMonthValue()*100+date.getDayOfMonth();}
}
