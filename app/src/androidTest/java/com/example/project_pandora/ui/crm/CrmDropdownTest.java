package com.example.project_pandora.ui.crm;
import org.junit.Test;
import android.view.ContextThemeWrapper;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.project_pandora.R;
import java.util.*;
import static org.junit.Assert.*;
/** Source compilation only, never device execution without APK authorization. */
public class CrmDropdownTest {
    @Test public void dropdownHasReadableHintAndDoesNotAllowTyping(){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{var context=new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),R.style.Theme_Project_Pandora);var field=new CrmDropdown(context,R.string.crm_customer_kind);field.options(List.of(Map.of("id","PERSON","name","个人客户")),"个人客户",row->{});assertNull(field.input.getKeyListener());assertEquals("个人客户",field.input.getText().toString());assertEquals(1,field.input.getAdapter().getCount());assertTrue(field.layout.isEnabled());});}
}
