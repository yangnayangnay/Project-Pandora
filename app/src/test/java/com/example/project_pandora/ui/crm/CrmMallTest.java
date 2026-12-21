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

}
