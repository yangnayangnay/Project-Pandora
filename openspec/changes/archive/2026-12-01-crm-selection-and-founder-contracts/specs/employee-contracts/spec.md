## MODIFIED Requirements
### Requirement: Private contracts
Active founders SHALL read all employee contracts and attachments. Other roles SHALL require separate contract authorization. Editing SHALL retain explicit contract/employee edit authorization for every role. File URLs SHALL NOT bypass authentication. Contract reminders SHALL remain disabled until their rules and recipients are confirmed.
#### Scenario: Unauthorized attachment download
- **WHEN** a non-founder knows an attachment identifier but lacks contract access
- **THEN** download is denied without exposing file contents
#### Scenario: Founder contract review
- **WHEN** an active founder requests any employee contract list, detail or attachment
- **THEN** it is readable, while editing remains denied without explicit edit permission
