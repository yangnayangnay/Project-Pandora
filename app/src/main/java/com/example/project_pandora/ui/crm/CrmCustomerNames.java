package com.example.project_pandora.ui.crm;

import android.icu.text.AlphabeticIndex;
import android.icu.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class CrmCustomerNames {
    private static final AlphabeticIndex.ImmutableIndex<Object> INDEX =
            new AlphabeticIndex<Object>(Locale.SIMPLIFIED_CHINESE).addLabels(Locale.ENGLISH).buildImmutableIndex();

    private CrmCustomerNames() {}

    static String initial(String name) {
        String normalized = normalized(name);
        if (normalized.isEmpty() || !Character.isLetter(normalized.codePointAt(0))) return "#";
        String label = INDEX.getBucket(INDEX.getBucketIndex(normalized)).getLabel();
        return label.matches("[A-Z]") ? label : "#";
    }

    static List<Map<String,Object>> sort(List<Map<String,Object>> records) {
        var collator = Collator.getInstance(Locale.SIMPLIFIED_CHINESE);
        collator.setStrength(Collator.SECONDARY);
        var sorted = new ArrayList<>(records);
        sorted.sort((first, second) -> {
            String firstName = CrmData.name(first), secondName = CrmData.name(second);
            int byInitial = rank(firstName) - rank(secondName);
            if (byInitial != 0) return byInitial;
            int byName = collator.compare(normalized(firstName), normalized(secondName));
            return byName != 0 ? byName : Long.compare(CrmData.id(first.get("id")), CrmData.id(second.get("id")));
        });
        return sorted;
    }

    private static int rank(String name) {
        String initial = initial(name);
        return initial.equals("#") ? 'Z' + 1 : initial.charAt(0);
    }

    private static String normalized(String name) {
        return Normalizer.normalize(name.trim(), Normalizer.Form.NFKC);
    }
}
