## ADDED Requirements

### Requirement: Editable callback content from the selected plan
Android and web SHALL initialize callback content once from the selected plan's next action. The author SHALL be able to edit the draft before saving.
#### Scenario: Complete a planned callback
- **WHEN** a user opens a callback editor from a reminder or the timeline
- **THEN** the original next action appears as the editable content, the new reminder and next action are empty, and saving uses the author's final content
#### Scenario: No action or ordinary edit
- **WHEN** the selected plan has no next action
- **THEN** callback content starts empty, and editing an existing follow-up still uses its own saved content

### Requirement: Lunar selection exclusive to customer birthdays
Only customer birthday entry SHALL offer lunar selection. All other date pickers SHALL open with civil dates regardless of earlier lunar display preferences.
#### Scenario: Switch from birthday to a regular date field
- **WHEN** a user has enabled the lunar display for a customer birthday and opens a follow-up, task, filter or other non-birthday date picker
- **THEN** no lunar switch is offered and the civil date remains selected
#### Scenario: Birthday entry
- **WHEN** a user edits a customer birthday
- **THEN** the existing lunar option, saved calendar type and birthday reminders remain available
