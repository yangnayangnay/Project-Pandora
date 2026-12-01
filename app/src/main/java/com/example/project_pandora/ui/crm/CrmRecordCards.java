package com.example.project_pandora.ui.crm;
import android.content.Context;
import android.view.*;
import android.widget.*;
import com.example.project_pandora.R;

/** A single card implementation for primary and embedded archive lists. */
final class CrmRecordCards {
    /** Selection pages reuse the personnel row itself, including its 16sp/13sp hierarchy and checkbox. */
    static View selection(Context context,LinearLayout parent,String label,boolean selectable,boolean selected,Runnable action){View view=LayoutInflater.from(context).inflate(R.layout.item_people_directory,parent,false);String[] lines=label.split("\n",2);TextView title=view.findViewById(R.id.textName),detail=view.findViewById(R.id.textDetail);title.setText(lines[0]);detail.setText(lines.length>1?lines[1]:"");detail.setVisibility(lines.length>1?View.VISIBLE:View.GONE);title.setId(R.id.crmRecordTitle);detail.setId(R.id.crmRecordSubtitle);CheckBox check=view.findViewById(R.id.checkSelected);check.setVisibility(selectable?View.VISIBLE:View.GONE);check.setChecked(selected);view.findViewById(R.id.imageChevron).setVisibility(selectable?View.GONE:View.VISIBLE);view.setContentDescription(label);view.setOnClickListener(v->action.run());var params=new LinearLayout.LayoutParams(-1,-2);params.bottomMargin=Math.round(8*context.getResources().getDisplayMetrics().density);parent.addView(view,params);return view;}
    static View add(Context context,LinearLayout parent,String label,Runnable action){View view=LayoutInflater.from(context).inflate(R.layout.view_crm_record,parent,false);String[] lines=label.split("\n",2);((TextView)view.findViewById(R.id.crmRecordTitle)).setText(lines[0]);TextView subtitle=view.findViewById(R.id.crmRecordSubtitle);subtitle.setText(lines.length>1?lines[1]:"");subtitle.setVisibility(lines.length>1?View.VISIBLE:View.GONE);view.setContentDescription(label);view.setOnClickListener(v->action.run());var params=new LinearLayout.LayoutParams(-1,-2);params.bottomMargin=Math.round(12*context.getResources().getDisplayMetrics().density);parent.addView(view,params);return view;}
}
