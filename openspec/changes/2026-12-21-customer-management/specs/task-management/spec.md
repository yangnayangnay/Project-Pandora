## MODIFIED Requirements

### Requirement: Scoped bidirectional business associations
Android and web task screens SHALL omit business controls and preserve existing links on ordinary edits. Legacy association changes SHALL require business and task edit permission and at least one assignee who leads or participates in the business. Task changes SHALL retain existing approval and atomic revalidation. Business-side task selection SHALL enforce the same access and personnel rules.
#### Scenario: Approval pending
- **WHEN** an ordinary employee submits a task with business associations
- **THEN** neither the task nor its new associations become effective until the existing approval succeeds
#### Scenario: Authorization revoked while waiting
- **WHEN** business edit permission is revoked before a task request is approved
- **THEN** approval cannot apply that association and the task transaction is rolled back
#### Scenario: Preserve historical links
- **WHEN** an existing task is edited in either client
- **THEN** no business identifier is submitted and existing business relationships remain unchanged

### Requirement: Prepare associated tasks while creating business
Neither client SHALL expose a business task selector. The server SHALL retain compatibility with existing drafts and approvals. Business saving SHALL submit prepared tasks through the original task flow atomically. Exempt tasks SHALL link immediately; pending tasks SHALL link only after approval, with permissions and personnel overlap revalidated.
#### Scenario: Cancel unsaved business
- **WHEN** the user prepares tasks and then abandons the business draft
- **THEN** no server task, task approval or business is created
#### Scenario: Atomic submission
- **WHEN** any prepared task fails validation or permission checks
- **THEN** business changes, task submissions and associations all roll back
#### Scenario: Pending prepared task
- **WHEN** a non-exempt actor saves a business with a prepared task
- **THEN** the original task request is pending, and no task association exists until its normal approval succeeds
