## ADDED Requirements
### Requirement: Canonical employee directory
Employee lists and details SHALL reuse existing account identity, employee number and normalized organization roles. All approved active business employees SHALL appear in the directory and its total; the system administrator SHALL be excluded from company employee counts and collaboration options. Filtering SHALL operate on normalized roles and organization, without expanding private profile or contract permissions.
#### Scenario: Legacy founder department
- **WHEN** a founder has legacy department and team values in storage
- **THEN** CRM lists, details and filters show no department or team, consistent with personnel management
#### Scenario: Identity and count
- **WHEN** the directory is searched by a zero-prefixed employee number or filtered by role and department
- **THEN** the original employee number is retained and matching counts are shown against the complete active business employee total
