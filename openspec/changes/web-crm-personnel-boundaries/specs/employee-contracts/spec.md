# Employee Contracts Delta

## MODIFIED Requirements

### Requirement: Existing employee records
The system SHALL extend existing employee identities with verified hire and leave dates, duties and contract records, retaining original identity, organization and business participation history. The Web employee archive SHALL be reached from personnel management. An authorized reader SHALL be able to read the employee summary, the businesses the employee leads or participates in that are readable to the caller, and a list of readable employee contracts with direct access to each authorized contract. Missing verified employment dates SHALL be shown as unregistered and SHALL NOT be inferred from account creation or update timestamps.

#### Scenario: Employee business review
- **WHEN** a user opens an employee's business records
- **THEN** only businesses the caller is permitted to view are shown

#### Scenario: Employee and contract review from personnel management
- **WHEN** a permitted reader opens an employee archive and selects an authorized contract
- **THEN** the reader can review hire and leave information and reach the selected contract from the archive without browsing the customer workspace

#### Scenario: Legacy employment record
- **WHEN** an existing employee or departed employee has no verified hire or leave date
- **THEN** the available dates and prior history remain readable within scope and missing dates are shown as unregistered

## ADDED Requirements

### Requirement: Contract signature and duties summary
Each authorized contract detail SHALL display the name, actual signature date, effective dates, agreed duties and available attachments as separate fields. Authorized editors SHALL be able to enter or correct verified values. Old contracts with missing values SHALL retain their attachments and show the missing fields as unregistered. Changing the employee's current duties SHALL NOT rewrite a signed contract's duties. Contract details and attachments SHALL continue to require separate contract authorization.

#### Scenario: Signature precedes effective date
- **WHEN** a contract records a signature date that is different from the start date
- **THEN** each date is displayed under its own label and neither overwrites the other

#### Scenario: Record a signed labor services agreement
- **WHEN** an authorized editor records a signed 《劳务协议》 using the provided template
- **THEN** the archive retains the document title, records the signed date from the signature section, records the verified agreement dates from Article 1 and the agreed services from Article 2, and leaves unverified fields unregistered

#### Scenario: Distinct personnel and contract permissions
- **WHEN** a reader can open an employee archive but has no separate access to one of the employee's contracts
- **THEN** the list omits that contract and direct requests for its details and attachments are denied

#### Scenario: Historical duties
- **WHEN** an authorized editor changes an employee's current duties after a contract has been recorded
- **THEN** the previous contract retains its originally recorded duties

### Requirement: Android personnel and agreement archives
Android SHALL provide employee and agreement archives from the “我的” page and show authorized employment dates, business relationships and contracts on the employee record. The agreement detail and authorized edit form SHALL keep signature, effective and end dates separate and capture the agreed duties. The detail SHALL show unregistered values explicitly and maintain the existing attachment authorization.

#### Scenario: Open an agreement from the Android personal workspace
- **WHEN** a permitted reader opens an employee and selects an available agreement
- **THEN** the signed date, effective dates and agreed duties appear separately, with unregistered values identified and permitted attachments available

### Requirement: Contract party details and compensation
Web and Android contract details and authorized edit forms SHALL present Party A's organization and legal representative or principal, Party B's name, gender, citizen ID, own contact information and address, and the agreed compensation. These values SHALL be recorded per contract and protected by contract authorization. Contract summaries, grant selectors, employee summaries and audit events SHALL NOT include the new private fields. Omitted fields in legacy edits SHALL retain their stored values.

#### Scenario: Review the signed agreement
- **WHEN** an authorized user opens a contract with the parties and compensation recorded
- **THEN** the agreement displays the saved values alongside the signed terms and leaves missing values unregistered

#### Scenario: Request contract data from a directory
- **WHEN** a user browses a contract list, an employee profile or an authorization target selector
- **THEN** the response contains permitted summary fields and omits the detailed identity and compensation data

### Requirement: In-place Web departure archives
The administrator's departed-person view SHALL show the person's original employment identity and available departure information in a drawer over the list. Basic departure information SHALL be available independently of business and contract grants. Protected employee fields and related records SHALL retain their independent checks.

#### Scenario: Open and close a departed employee
- **WHEN** an administrator opens a departed employee who has no business, profile or contract grant
- **THEN** the drawer shows the available basic departure information and closing it retains the selected tab and underlying list position
