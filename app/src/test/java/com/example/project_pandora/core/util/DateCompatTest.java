package com.example.project_pandora.core.util;

import java.util.TimeZone;
import org.junit.Test;
import static org.junit.Assert.*;

public class DateCompatTest {
    @Test public void taskTimestampSuffixesBecomeLocalMinutes(){
        TimeZone previous=TimeZone.getDefault();
        try{
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
            assertEquals("2026-12-22 08:15",DateCompat.toLocalDateTime("2026-12-22T00:15:30.000+00:00"));
            assertEquals("2026-12-22 08:15",DateCompat.toLocalDateTime("2026-12-22T00:15:30Z"));
            assertEquals("2026-12-22 08:15",DateCompat.toLocalDateTime("2026-12-22T08:15:30+08:00"));
            assertEquals("2026-12-22 08:15",DateCompat.toLocalDateTime("2026-12-22 08:15:30.0"));
            assertEquals("2026-12-22",DateCompat.toLocalDateTime("2026-12-22"));
            assertNull(DateCompat.toLocalDateTime(null));
        }finally{TimeZone.setDefault(previous);}
    }
}
