## ADDED Requirements
### Requirement: Prepare associated tasks while creating business
Business creation/editing SHALL support preparing new tasks through the existing task form in the task selector. Tasks SHALL remain local to the business draft until saving. Business saving SHALL submit prepared tasks through the original task flow atomically. Exempt tasks SHALL link immediately; pending tasks SHALL link only after approval, with permissions and personnel overlap revalidated.
#### Scenario: Cancel unsaved business
- **WHEN** the user prepares tasks and then abandons the business draft
- **THEN** no server task, task approval or business is created
#### Scenario: Atomic submission
- **WHEN** any prepared task fails validation or permission checks
- **THEN** business changes, task submissions and associations all roll back
#### Scenario: Pending prepared task
- **WHEN** a non-exempt actor saves a business with a prepared task
- **THEN** the original task request is pending, and no task association exists until its normal approval succeeds
