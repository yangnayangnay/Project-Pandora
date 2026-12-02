package com.example.project_pandora.ui.widget;
import android.content.Context;
import android.view.LayoutInflater;
import com.google.android.material.button.MaterialButton;
import com.example.project_pandora.R;
public final class ActionButtons {
    private ActionButtons(){}
    public static MaterialButton create(Context context,int label){MaterialButton button=(MaterialButton)LayoutInflater.from(context).inflate(R.layout.view_spaced_action_button,null,false);button.setText(label);return button;}
    public static MaterialButton secondary(Context context,int label){return inflate(context,com.example.project_pandora.R.layout.view_crm_secondary_action,label);}
    public static MaterialButton text(Context context,int label){return inflate(context,com.example.project_pandora.R.layout.view_text_action_button,label);}
    private static MaterialButton inflate(Context context,int layout,int label){MaterialButton button=(MaterialButton)LayoutInflater.from(context).inflate(layout,null,false);if(label!=0)button.setText(label);return button;}
}
