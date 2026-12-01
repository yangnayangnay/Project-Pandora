## ADDED Requirements
### Requirement: Existing employee records
The system SHALL extend existing employees with duties and contracts, retaining their original identity, organization and business participation history.
#### Scenario: Employee business review
- **WHEN** a user opens an employee's business records
- **THEN** only businesses the caller is permitted to view are shown
### Requirement: Private contracts
The system SHALL require separate contract authorization for metadata and attachment access. File URLs SHALL NOT bypass authentication. Contract reminders SHALL remain disabled until their rules and recipients are confirmed.
#### Scenario: Unauthorized attachment download
- **WHEN** a caller knows an attachment identifier but lacks contract access
- **THEN** download is denied without exposing file contents
