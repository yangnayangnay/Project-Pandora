# employee-contracts Specification

## Purpose

在既有员工身份和组织关系上补充职责、业务参与历史和合同档案，通过独立授权保护合同元数据与附件。保留历史资料，避免另建重复人员体系，不启用尚未确认规则的自动到期提醒。
## Requirements
### Requirement: Existing employee records
The system SHALL extend existing employees with duties and contracts, retaining their original identity, organization and business participation history.
#### Scenario: Employee business review
- **WHEN** a user opens an employee's business records
- **THEN** only businesses the caller is permitted to view are shown

### Requirement: Private contracts
Active founders SHALL read all employee contracts and attachments. Other roles SHALL require separate contract authorization. Editing SHALL retain explicit contract/employee edit authorization for every role. File URLs SHALL NOT bypass authentication. Contract reminders SHALL remain disabled until their rules and recipients are confirmed.
#### Scenario: Unauthorized attachment download
- **WHEN** a non-founder knows an attachment identifier but lacks contract access
- **THEN** download is denied without exposing file contents
#### Scenario: Founder contract review
- **WHEN** an active founder requests any employee contract list, detail or attachment
- **THEN** it is readable, while editing remains denied without explicit edit permission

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
