## ADDED Requirements
### Requirement: CRM changes are traceable
The system SHALL record successful CRM business and authorization changes without passwords or private contract contents. Failed writes SHALL NOT leave success audit records.
#### Scenario: Rejected relationship save
- **WHEN** a related record cannot be accessed
- **THEN** the write and its success audit are rolled back
