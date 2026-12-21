## MODIFIED Requirements

### Requirement: Queryable callback records
Completing a scheduled follow-up SHALL atomically close the plan and create one linked, separately queryable follow-up with its actual time, author, channel, content and optional outcome. Existing permissions, history and attachments SHALL be preserved.
#### Scenario: Review a callback
- **WHEN** an authorized author saves a completed callback
- **THEN** authorized readers can find it by its actual date, author and channel in the customer timeline without losing the original content
#### Scenario: Failed or repeated completion
- **WHEN** the submission is unauthorized, invalid, stale or already completed
- **THEN** no additional record is saved and the plan remains unchanged

## ADDED Requirements

### Requirement: Consistent follow-up record management
Android and web SHALL use the same record layout for follow-ups and callbacks within each client. The only management actions SHALL be 修改跟进 and 删除 for authors with current write access. Android SHALL open the full follow-up editor from both completion paths.
#### Scenario: Complete a reminder
- **WHEN** the author chooses 完成回访 beside an open reminder or 完成回访并记录 in 待回访
- **THEN** the same full editor opens with the plan reference, optional attachments and optional new reminder, and cancellation leaves the plan open
#### Scenario: Delete one record
- **WHEN** an authorized author confirms deletion of a current revision
- **THEN** only that record disappears from views, statistics, file access and pending reminders while audit history, related records, independent customer tasks and closed status survive
#### Scenario: Protected records
- **WHEN** a different author, stale revision or wrong customer is submitted
- **THEN** the change is rejected without altering any record

### Requirement: Follow-ups independent of tasks
Follow-up and callback forms and records SHALL omit task association. Their write endpoints SHALL reject task references and task drafts.
#### Scenario: No task coupling
- **WHEN** a client submits an existing task or a new task through follow-up or callback saving
- **THEN** no record, reminder state or task changes and the standalone customer task module remains available
