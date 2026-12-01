package com.example.project_pandora.ui.crm;
import android.content.Context;
import android.util.AttributeSet;
/** Empty statuses consume no space; errors and progress always restore visibility. */
public final class CrmStatusView extends androidx.appcompat.widget.AppCompatTextView {
    public CrmStatusView(Context context,AttributeSet attrs){super(context,attrs);}
    @Override protected void onTextChanged(CharSequence text,int start,int before,int count){super.onTextChanged(text,start,before,count);setVisibility(text==null||text.length()==0?GONE:VISIBLE);}
}
