## ADDED Requirements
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

## MODIFIED Requirements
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
