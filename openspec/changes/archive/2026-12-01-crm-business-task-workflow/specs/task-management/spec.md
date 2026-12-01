## ADDED Requirements
### Requirement: Scoped bidirectional business associations
Task creation, editing and details SHALL support multiple visible business associations. Changing an association SHALL require business edit permission, task edit permission and at least one task assignee who is the business lead or a participant. Task-side association changes SHALL follow existing task approval and SHALL be revalidated before applying atomically. Business-side task selection SHALL enforce the same permissions and participant rule.
#### Scenario: Approval pending
- **WHEN** an ordinary employee submits a task with business associations
- **THEN** neither the task nor its new associations become effective until the existing approval succeeds
#### Scenario: Authorization revoked while waiting
- **WHEN** business edit permission is revoked before a task request is approved
- **THEN** approval cannot apply that association and the task transaction is rolled back
#### Scenario: Create from business
- **WHEN** a permitted editor chooses create task in a business task section
- **THEN** the existing task form opens with that business preselected and the original approval flow remains effective
