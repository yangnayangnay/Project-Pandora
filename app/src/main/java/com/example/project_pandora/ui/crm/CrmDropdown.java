package com.example.project_pandora.ui.crm;
import android.content.Context;
import android.view.LayoutInflater;
import android.widget.*;
import com.example.project_pandora.R;
import com.google.android.material.textfield.*;
import java.util.*;
import java.util.function.Consumer;

/** One themed, non-editable exposed dropdown for form fields and matching filter controls. */
final class CrmDropdown {
    final TextInputLayout layout;final MaterialAutoCompleteTextView input;
    private List<Map<String,Object>> options=List.of();private Consumer<Map<String,Object>> changed=row->{};
    CrmDropdown(Context context,int label){layout=(TextInputLayout)LayoutInflater.from(context).inflate(R.layout.view_crm_dropdown,null,false);layout.setHint(label);input=(MaterialAutoCompleteTextView)layout.getEditText();input.setKeyListener(null);input.setOnItemClickListener((parent,view,index,id)->{if(index>=0&&index<options.size())changed.accept(options.get(index));});}
    void options(List<Map<String,Object>> rows,String value,Consumer<Map<String,Object>> selected){options=rows;changed=selected;layout.setEnabled(!rows.isEmpty());layout.setHelperText(rows.isEmpty()?layout.getContext().getString(R.string.crm_no_options):null);input.setAdapter(new ArrayAdapter<>(layout.getContext(),android.R.layout.simple_dropdown_item_1line,rows.stream().map(CrmData::name).toArray(String[]::new)));input.setText(value,false);}
}
