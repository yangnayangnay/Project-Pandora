## ADDED Requirements

### Requirement: Administrator mall workbook import
The administrator CRM SHALL import mall member and order rows from a workbook and retain a batch identity with per-row outcomes. Customer matching SHALL use the mall nickname and real name extracted from the notes, and SHALL link only one matching customer. Replaying an identical member or order identity SHALL update the existing record without duplicate accumulation.
#### Scenario: Ambiguous customer match
- **WHEN** an imported row cannot uniquely match a customer by its nickname and noted real name
- **THEN** it remains unlinked with a reviewable reason and no customer is silently selected
#### Scenario: Repeat import
- **WHEN** the same member or order appears in a later batch
- **THEN** its existing external identity is updated or reported and totals are not duplicated

### Requirement: Mall data summaries
Customer records SHALL show the imported membership level, activity participation count and returned entitlement amount when supported by imported records. Returned amount SHALL be calculated from the source rows using documented source semantics and SHALL preserve its source trace.
#### Scenario: Missing source amount
- **WHEN** the imported workbook does not define a returned amount or its meaning
- **THEN** the system SHALL show it as unavailable and SHALL NOT derive it from order totals or savings

### Requirement: Customer authorship and ownership
Customer creation SHALL record the authenticated creator independently from the optional responsible employee. A creator SHALL NOT become the responsible employee automatically. Active founders SHALL be able to create, read and edit customer records and add follow-ups, including for customers without an assigned employee, subject to contact-field permissions.
#### Scenario: Unassigned customer
- **WHEN** a founder creates a customer without selecting a responsible employee
- **THEN** the creator is recorded, the responsible employee remains empty, and the founder can maintain the customer and add follow-ups
#### Scenario: Author maintains an unassigned customer
- **WHEN** the creator is not a founder and the customer remains unassigned
- **THEN** the creator can maintain the customer and its follow-ups until a responsible employee is assigned
#### Scenario: Employee ownership scope
- **WHEN** an employee edits a customer
- **THEN** the existing responsibility and explicit-grant checks continue to govern that edit

### Requirement: Customer birthday calendar type
Customer birthdays SHALL store a calendar type that distinguishes Gregorian and lunar dates. Existing birthday values without a type SHALL be interpreted as Gregorian. Forms and details SHALL display the selected type.
#### Scenario: Existing birthday record
- **WHEN** a customer birthday predates the calendar-type field
- **THEN** it remains readable as a Gregorian birthday

### Requirement: Customer tag retirement
The customer management workflow SHALL not expose or require customer tags. Existing customer records SHALL remain readable and editable when a client omits tag fields. Task tags remain governed by task management.
#### Scenario: Save customer without tags
- **WHEN** a customer is created or edited without tag data
- **THEN** the operation succeeds without creating or replacing customer tag links

### Requirement: Structured contract compensation
Contracts SHALL support optional numeric compensation amount, currency code, payment period and tax basis as separate fields while retaining the original compensation text. Amounts SHALL be nonnegative with at most two fractional digits, and a supplied amount SHALL include a three-letter currency code. Legacy text SHALL NOT be parsed into structured fields automatically.
#### Scenario: Enter structured compensation
- **WHEN** an authorized editor records compensation details
- **THEN** the amount, currency, payment period and tax basis are stored separately under the existing contract authorization
#### Scenario: Legacy compensation text
- **WHEN** an existing contract has only compensation text
- **THEN** the text remains intact and new structured values remain empty

### Requirement: Queryable callback records
Completing a scheduled follow-up SHALL atomically close the plan and create one linked, separately queryable follow-up with its actual time, author, channel, content and optional outcome. Existing permissions, history and attachments SHALL be preserved.
#### Scenario: Review a callback
- **WHEN** an authorized author saves a completed callback
- **THEN** authorized readers can find it by its actual date, author and channel in the customer timeline, and navigate from the original plan without losing the original content
#### Scenario: Failed or repeated completion
- **WHEN** the submission is unauthorized, invalid, stale or already completed
- **THEN** no additional record is saved and the plan remains unchanged

### Requirement: Customer section buttons
The mobile customer detail SHALL show five equal-width rounded buttons with theme-aware backgrounds in one full-width row.
#### Scenario: Jump to a customer section
- **WHEN** a user taps 概览, 会员, 跟进, 任务 or 资料
- **THEN** the original corresponding section is reached without horizontal scrolling or hiding records

### Requirement: Direct customer collaborator selection
The Android customer collaborator editor SHALL immediately show departments and directly selectable personnel without a department. Opening a department SHALL list its members without an intervening team selector. Save SHALL remain visible outside the scrolling list at every level. Selection SHALL exclude the primary owner and persist across navigation and search within the authorized directory.
#### Scenario: Mixed department assignments
- **WHEN** an editor opens the customer collaborator screen
- **THEN** departments and unassigned people are directly accessible and existing collaborators are selected
#### Scenario: No departments
- **WHEN** no eligible person belongs to a department
- **THEN** eligible people appear directly without an artificial department
#### Scenario: Saving from a department
- **WHEN** the editor selects members in multiple departments and saves from the last one
- **THEN** the editor submits the whole selection with the customer revision in one request, and retains the selection on failure
