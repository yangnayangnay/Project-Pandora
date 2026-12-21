package com.example.project_pandora.ui.crm;

import com.example.project_pandora.ui.people.PeopleDirectory;
import java.util.*;

/** Keep the entire customer selection, independently of the visible department or query. */
final class CrmCollaborators {
    private final long owner;
    private final Map<String,Object> form;
    private final Set<Long> selected = new LinkedHashSet<>();
    private final Map<Long,Map<String,Object>> candidates = new LinkedHashMap<>();

    CrmCollaborators(Map<String,Object> form) {
        this.form = form;
        owner = CrmData.id(form.get("owner_id"));
        Object ids = form.get("collaborator_ids");
        if (ids instanceof List<?>) {
            for (Object value : (List<?>) ids) {
                long id = CrmData.id(value);
                if (id > 0 && id != owner) selected.add(id);
            }
        }
        sync();
    }

    void load(List<Map<String,Object>> people) {
        candidates.clear();
        for (var person : people) {
            long id = id(person);
            if (id > 0 && PeopleDirectory.isMobilePerson(person))
                candidates.put(id, person);
        }
    }

    List<Map<String,Object>> people() { return new ArrayList<>(candidates.values()); }
    Set<Long> selection() { return Collections.unmodifiableSet(selected); }
    long owner() { return owner; }
    Set<Long> displayedSelection() {
        var ids=new LinkedHashSet<>(selected);
        if(owner>0&&candidates.containsKey(owner))ids.add(owner);
        return ids;
    }
    String name(long id) {
        var person = candidates.get(id);
        return person == null ? "" : PeopleDirectory.name(person);
    }

    void toggle(Collection<Map<String,Object>> people) {
        var ids = new LinkedHashSet<Long>();
        for (var person : people) {
            long id = id(person);
            if (id!=owner&&candidates.containsKey(id)) ids.add(id);
        }
        if (selected.containsAll(ids)) selected.removeAll(ids);
        else selected.addAll(ids);
        sync();
    }

    void remove(long id) { selected.remove(id); sync(); }
    void clear() { selected.clear(); sync(); }

    private void sync() {
        // Stable order avoids an unsaved-changes warning after deselecting and reselecting.
        form.put("collaborator_ids", new ArrayList<>(new TreeSet<>(selected)));
    }

    private static long id(Map<String,Object> person) {
        return CrmData.id(PeopleDirectory.value(person, "id"));
    }
}
