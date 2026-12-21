package com.example.project_pandora.ui.crm;

import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.project_pandora.R;
import com.example.project_pandora.databinding.ViewCrmCollaboratorsBinding;
import com.google.android.material.chip.Chip;
import java.util.*;

final class CrmCollaboratorEditor {
    private final CrmScreen screen;
    private final CrmCollaborators selection;
    private final ViewCrmCollaboratorsBinding views;
    private boolean loading, ready, saving, keyboard;

    CrmCollaboratorEditor(CrmScreen screen, Map<String,Object> form, Bundle state, Runnable save) {
        this.screen = screen;
        selection = new CrmCollaborators(form);
        WindowCompat.setDecorFitsSystemWindows(screen.getWindow(), false);
        screen.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        screen.findViewById(R.id.crmPageScroll).setVisibility(View.GONE);
        FrameLayout page = screen.findViewById(R.id.crmPageContent);
        views = ViewCrmCollaboratorsBinding.inflate(screen.getLayoutInflater(), page, true);
        screen.status = views.peopleStatus;
        views.directory.useDirectDepartmentMembers();
        views.directory.setSelectionMode(true);
        views.directory.configure("", screen.getString(R.string.crm_no_collaborators), this::load,
                person -> toggle(List.of(person)),
                department -> toggle(department == null ? selection.people() : department.people));
        if (state != null) views.directory.restoreDirectoryState(state.getBundle("directory"));
        views.clearPeople.setOnClickListener(v -> {
            if (!ready || saving) return;
            selection.clear();
            renderSelection();
        });
        views.savePeople.setOnClickListener(v -> {
            if (!ready || saving) return;
            WindowCompat.getInsetsController(screen.getWindow(), v).hide(WindowInsetsCompat.Type.ime());
            save.run();
        });
        ViewCompat.setOnApplyWindowInsetsListener(views.getRoot(), (view, insets) -> {
            keyboard = insets.isVisible(WindowInsetsCompat.Type.ime());
            // The CRM root already applies the navigation bar inset.
            int ime = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            int bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            view.setPadding(0, 0, 0, Math.max(0, ime - bars));
            showChips();
            return insets;
        });
        renderSelection();
    }

    void load() {
        if (loading || saving) return;
        loading = true;
        ready = false;
        updateActions();
        views.directory.showLoading();
        screen.call(screen.api.get("crm/meta"), raw -> {
            loading = false;
            var people = CrmData.map(raw).get("people");
            if (!(people instanceof List<?>)) {
                views.directory.showError();
                return;
            }
            selection.load(CrmData.rows(people));
            ready = true;
            views.directory.setPeople(selection.people());
            views.directory.setFixedSelectedIds(selection.owner()>0?Set.of(selection.owner()):Set.of());
            renderSelection();
        }, error -> {
            loading = false;
            views.directory.showError();
        });
    }

    boolean back() { return views.directory.back(); }
    void saveState(Bundle state) { state.putBundle("directory", views.directory.saveDirectoryState()); }

    void setSaving(boolean value) {
        saving = value;
        updateActions();
    }

    private void toggle(List<Map<String,Object>> people) {
        if (!ready || saving) return;
        selection.toggle(people);
        renderSelection();
    }

    private void updateActions() {
        views.savePeople.setEnabled(ready && !saving);
        views.clearPeople.setEnabled(ready && !saving && !selection.selection().isEmpty());
    }

    private void showChips() {
        views.chipStrip.setVisibility(keyboard || selection.displayedSelection().isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void renderSelection() {
        views.directory.setSelectedIds(selection.displayedSelection());
        views.selectionCount.setText(screen.getString(R.string.crm_selected_people, selection.displayedSelection().size()));
        views.selectedPeople.removeAllViews();
        for (long id : selection.displayedSelection()) {
            String name = selection.name(id);
            if (name.isEmpty()) name = screen.getString(R.string.crm_unavailable_person, id);
            var chip = new Chip(screen);
            chip.setText(id==selection.owner()?screen.getString(R.string.crm_fixed_owner,name):name);
            chip.setCheckable(false);
            chip.setCloseIconVisible(id!=selection.owner());
            chip.setCloseIconContentDescription(screen.getString(R.string.crm_remove_person, name));
            chip.setOnCloseIconClickListener(v -> {
                if (!ready || saving) return;
                selection.remove(id);
                renderSelection();
            });
            views.selectedPeople.addView(chip);
        }
        showChips();
        updateActions();
    }
}
