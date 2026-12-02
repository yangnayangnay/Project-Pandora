package com.example.project_pandora.ui.crm;
import java.util.*;
import com.example.project_pandora.ui.task.TaskTagColors;
import com.google.android.material.button.MaterialButton;
final class CrmTypeStyles {
    static int index(List<Map<String,Object>> catalog,String name){for(var type:catalog)if(name.equals(type.get("name")))return (int)CrmData.id(type.get("color_index"));return 0;}
    static void tint(MaterialButton button,List<Map<String,Object>> catalog,String name){int fill=TaskTagColors.color(button.getContext(),index(catalog,name));button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(fill));button.setTextColor(TaskTagColors.text(button.getContext(),fill));}
    static void tintCard(android.view.View card,List<Map<String,Object>> catalog,String name){int fill=TaskTagColors.color(card.getContext(),index(catalog,name));if(card instanceof com.google.android.material.card.MaterialCardView)((com.google.android.material.card.MaterialCardView)card).setCardBackgroundColor(fill);int text=TaskTagColors.text(card.getContext(),fill);((android.widget.TextView)card.findViewById(com.example.project_pandora.R.id.crmRecordTitle)).setTextColor(text);((android.widget.TextView)card.findViewById(com.example.project_pandora.R.id.crmRecordSubtitle)).setTextColor(text);android.view.View chevron=card.findViewById(com.example.project_pandora.R.id.crmRecordChevron);if(chevron instanceof android.widget.ImageView)((android.widget.ImageView)chevron).setImageTintList(android.content.res.ColorStateList.valueOf(text));}
}
