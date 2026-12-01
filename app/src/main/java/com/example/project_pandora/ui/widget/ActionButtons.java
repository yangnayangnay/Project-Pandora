package com.example.project_pandora.ui.widget;
import android.content.Context;
import android.view.LayoutInflater;
import com.google.android.material.button.MaterialButton;
import com.example.project_pandora.R;
public final class ActionButtons {
    private ActionButtons(){}
    public static MaterialButton create(Context context,int label){MaterialButton button=(MaterialButton)LayoutInflater.from(context).inflate(R.layout.view_spaced_action_button,null,false);button.setText(label);return button;}
}
