# Task Management Delta

## MODIFIED Requirements

### Requirement: Scoped bidirectional business associations
Task creation and editing SHALL support multiple visible business associations, and one business SHALL support multiple tasks. Tasks without customer work SHALL support zero business associations. Android task detail SHALL load customer links independently of the task business list and SHALL omit the related-business section. Customer links shown on a task SHALL include direct customer links and links from visible business records, with independent customer permission checks and duplicate customers shown once. Changing a business association SHALL require business edit permission, task edit permission and at least one task assignee who is the business lead or a participant. Task-side business association changes SHALL follow existing task approval and SHALL be revalidated before applying atomically. Business-side task selection SHALL enforce the same permissions and participant rule.

#### Scenario: Approval pending
- **WHEN** an ordinary employee submits a task with business associations
- **THEN** neither the task nor its new associations become effective until the existing approval succeeds

#### Scenario: Authorization revoked while waiting
- **WHEN** business edit permission is revoked before a task request is approved
- **THEN** approval cannot apply that association and the task transaction is rolled back

#### Scenario: Create from business
- **WHEN** a permitted editor chooses create task in a business task section
- **THEN** the existing task form opens with that business preselected and the original approval flow remains effective

#### Scenario: Many-to-many association
- **WHEN** two visible businesses, one of which already has another task, are linked to the same task with the required permissions and approval
- **THEN** each business detail shows the associated task, and Android task detail deduplicates readable customers across both business paths and direct associations

#### Scenario: Authorized task and hidden customer
- **WHEN** a user can read a task and its linked business but lacks access to one or more linked customers
- **THEN** the task only displays customers that the user can independently read

#### Scenario: Open Android task detail with existing business links
- **WHEN** a user opens the task detail from a task list or from a business detail
- **THEN** the detail shows available customer links without showing the related-business heading, links or create-business action and without requesting the task business list

## ADDED Requirements

### Requirement: Scoped direct customer task associations
The system SHALL allow a customer editor to manage direct links between an active customer archive and existing tasks within the editor's task association scope. Direct links SHALL be unique and changes SHALL be revision checked and atomic. For customer-side responses, a direct link SHALL be visible only to a caller who can access both records. Managing a direct link SHALL preserve hidden links, task assignments and task state.

#### Scenario: Customer access alone
- **WHEN** a secondary customer owner lacks reader access to a directly linked task
- **THEN** the task, its identifier and its navigation are omitted for that reader

#### Scenario: Link an inaccessible task
- **WHEN** a customer editor submits a mix of allowed and inaccessible task identifiers
- **THEN** the server rejects the update and preserves the prior links and revision

### Requirement: Recommend customer owners when creating a task
An Android customer editor SHALL be able to open task creation from a customer archive with that customer displayed. Recommendations SHALL be limited to the standard eligible assignees and prioritize the lead followed by the secondary responsible employees. The first eligible recommendation SHALL be preselected on first load, and the editor SHALL be able to replace or supplement it with any eligible assignee. Submitting and approving a customer task SHALL recheck customer edit access, active archive status, and the current assignee scope. The task and its direct customer association SHALL become effective atomically through the existing approval workflow.

#### Scenario: Customer lead or secondary is eligible
- **WHEN** the assignee directory loads for a new customer task
- **THEN** the lead is preselected when eligible, otherwise the first eligible secondary is preselected, and the editor can choose any eligible person in the standard picker

#### Scenario: Dispatch outside the customer team
- **WHEN** the editor selects an eligible assignee outside of the customer team and submits a task
- **THEN** the selected assignee remains on the task, the customer relationship takes effect with the task and neither relationship grants access to the other object

#### Scenario: Pending request loses permissions
- **WHEN** the submitter loses customer edit access or the selected person leaves their dispatch scope before approval
- **THEN** approval neither creates the task nor records the customer association
