package com.example.project_pandora.ui.crm;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class CrmMallTest {
    @Test public void amountsAndRemarksKeepUnknownDistinctFromZero() {
        assertEquals("",CrmData.mallSavings(null));
        assertEquals("0.00",CrmData.mallSavings(0d));
        assertEquals("89.90",CrmData.mallSavings(89.9d));
        assertEquals("王芳；预约",CrmData.mallRemarks(Map.of("real_name","王芳","notes","预约")));
        assertEquals("王芳",CrmData.mallRemarks(Map.of("real_name","王芳","notes","王芳")));
        assertEquals("",CrmData.mallRemarks(Map.of("nickname","MOMO")));
    }

    @Test public void checksCategoryTotalsBeforeWritingWorkbook() {
        var headers = new HashMap<String,String>();
        headers.put("X-Export-Row-Count","4");
        headers.put("X-Export-Order-Count","2");
        headers.put("X-Export-Person-Count","3");
        headers.put("X-Export-Customer-Count","2");
        headers.put("X-Export-Linked-Count","1");
        headers.put("X-Export-Mall-Only-Count","1");
        headers.put("X-Export-Customer-Only-Count","1");
        assertEquals(3,new CrmExportCounts(headers::get).people);
        headers.put("X-Export-Person-Count","4");
        assertThrows(IllegalArgumentException.class,()->new CrmExportCounts(headers::get));
        headers.remove("X-Export-Linked-Count");
        assertThrows(IllegalArgumentException.class,()->new CrmExportCounts(headers::get));
    }
}
