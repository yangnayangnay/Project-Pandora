# employee-contracts Specification

## Purpose

在既有员工身份和组织关系上补充职责、业务参与历史和合同档案，通过独立授权保护合同元数据与附件。保留历史资料，避免另建重复人员体系；按已确认的自然月规则提醒管理员、创始人和员工本人，并保持两端合同修订一致。

## Requirements

### Requirement: Existing employee records
The system SHALL extend existing employees with duties and contracts, retaining their original identity, organization and business participation history.
#### Scenario: Employee business review
- **WHEN** a user opens an employee's business records
- **THEN** only businesses the caller is permitted to view are shown

### Requirement: Private contracts
Active administrators and founders SHALL read all employee contracts and attachments and edit existing contracts. Other roles SHALL require separate contract read authorization and SHALL NOT edit contracts. Creating a contract SHALL preserve the existing employee CONTRACT_EDIT prerequisite. File URLs SHALL NOT bypass authentication. Expiry notifications SHALL follow the newly confirmed calendar-month and recipient rules without granting extra access to compensation or attachments.
#### Scenario: Unauthorized attachment download
- **WHEN** a non-administrator/non-founder knows an attachment identifier but lacks contract access
- **THEN** download is denied without exposing file contents
#### Scenario: Founder and administrator contract editing
- **WHEN** an active founder or administrator saves changes to an existing contract with its current revision
- **THEN** the shared contract is updated and the other client can read the same revision
#### Scenario: Founder contract review
- **WHEN** an active founder requests any employee contract list, detail or attachment
- **THEN** it is readable, and existing contracts can be edited with a current revision under the latest confirmed editor rule
#### Scenario: Employee notification is not a read grant
- **WHEN** an employee receives an expiry notification but has no contract read authorization
- **THEN** only the minimal notification is visible and private detail and attachment requests remain denied

### Requirement: Structured compensation details
Contracts SHALL store optional numeric compensation amount, three-letter currency code, payment period and tax basis separately while preserving legacy compensation text. Existing free text SHALL NOT be guessed into structured values.
#### Scenario: Read a legacy contract
- **WHEN** a contract has only the original compensation description
- **THEN** the description remains readable and the structured fields remain empty

#### Scenario: Validate a compensation amount
- **WHEN** an authorized editor enters a compensation amount
- **THEN** it is stored as a nonnegative numeric value with at most two decimal places and requires a three-letter currency code

### Requirement: Canonical employee directory
Employee lists and details SHALL reuse existing account identity, employee number and normalized organization roles. All approved active business employees SHALL appear in the directory and its total; the system administrator SHALL be excluded from company employee counts and collaboration options. Filtering SHALL operate on normalized roles and organization, without expanding private profile or contract permissions.
#### Scenario: Legacy founder department
- **WHEN** a founder has legacy department and team values in storage
- **THEN** CRM lists, details and filters show no department or team, consistent with personnel management
#### Scenario: Identity and count
- **WHEN** the directory is searched by a zero-prefixed employee number or filtered by role and department
- **THEN** the original employee number is retained and matching counts are shown against the complete active business employee total

### Requirement: Complete requested demonstration contract coverage
Explicit demonstration completion SHALL create missing contract records for the current demonstration employees only, preserving existing records and separate authorization. It SHALL grant each new record's employee EDIT and the explicitly approved demonstration administrator READ. It SHALL NOT fabricate signed attachments or automatically create contracts during account registration or application startup.
#### Scenario: Repeat the completion
- **WHEN** the operator runs the backed-up completion twice
- **THEN** every current demonstration employee has a contract, no duplicate contract is added, and original records, account credentials and unrelated data remain unchanged

### Requirement: Contract-only personal archive entry
The mobile personal-page archive entry SHALL be labeled 合同档案 and open contracts directly without an employee archive tab. Existing employee identity data, other directory features and contract read/edit authorization SHALL remain unchanged.
#### Scenario: Open personal contracts
- **WHEN** a user opens 合同档案
- **THEN** the authorized contract list is shown immediately and no employee archive tab is displayed

### Requirement: Contract-only administrator archive navigation
The administrator archive entry SHALL open only contract records. Employee context passed from personnel management SHALL filter those contracts without displaying an employee archive tab or employee-profile drawer. Existing personnel management and archived-employment records SHALL remain available independently.
#### Scenario: Open from an employee
- **WHEN** an administrator opens the archive entry from a selected employee
- **THEN** that employee's contract list appears and the archive page contains no employee tab

### Requirement: Calendar-month contract expiry indicators
Contract lists and details on both clients SHALL use server-calculated expiry status based on Asia/Shanghai dates. The expiry window SHALL start at ends_on minus one calendar month, including that day and the expiry day. An absent end date SHALL produce no warning, and past end dates SHALL display 已到期.
#### Scenario: End-of-month boundary
- **WHEN** a contract ends on March31 of a non-leap year
- **THEN** its expiry warning starts on February28, and the same status is returned to both clients

### Requirement: Shared contract updates across clients
Administrator and active-founder edits SHALL persist to the same contract record with optimistic revision validation. Both client views SHALL refresh after saves, return/focus and bounded foreground polling. Unsaved drafts SHALL remain intact and stale edits SHALL fail without overwriting newer data.
#### Scenario: Cross-client edit
- **WHEN** the administrator saves a changed deadline while the founder has the contract page open
- **THEN** the founder view refreshes to the new record and expiry state, and submitting an older revision is rejected

### Requirement: Reliable expiry state presentation
Contract expiry state SHALL reflect the saved end date. Clients SHALL distinguish a missing date from missing status metadata and SHALL NOT label a dated contract as 未登记到期日 solely because the API omits expiry_state. Runtime validation SHALL cover actual serialized list/detail data as well as JDBC rows.
#### Scenario: Dated legacy response
- **WHEN** a contract response contains ends_on but lacks expiry_state
- **THEN** the UI does not claim the end date is unregistered and the saved date remains visible

### Requirement: Prominent expiry review
Active founders SHALL see expiring mobile contracts before other contracts, ordered by nearest expiry. Authorized administrators SHALL see prominent Chinese expiry indicators in the personnel table, with an accessible route to the relevant employee contracts. Changes to expiry SHALL refresh these indicators without expanding contract permissions.
#### Scenario: Extend a marked contract
- **WHEN** the administrator extends the employee contract outside the expiry window
- **THEN** the warning disappears from the personnel table and the founder contract is no longer pinned as expiring

### Requirement: Preserve existing contract values during enrichment
Explicitly requested scenario enrichment SHALL fill only empty fields on existing demonstration employee contracts after backup. Existing dates, identity values, compensation and attachments SHALL remain unchanged. Repeating enrichment SHALL not duplicate records or overwrite user edits. Fictional signed attachments SHALL NOT be created.
#### Scenario: Preserve a newly edited deadline
- **WHEN** enrichment runs after the user changes 李四's end date
- **THEN** that date is preserved and missing contract fields are filled without adding a test label
