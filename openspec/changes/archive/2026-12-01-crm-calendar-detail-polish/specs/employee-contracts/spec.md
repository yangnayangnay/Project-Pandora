## ADDED Requirements
### Requirement: Complete requested demonstration contract coverage
Explicit demonstration completion SHALL create missing contract records for the current demonstration employees only, preserving existing records and separate authorization. It SHALL grant each new record's employee EDIT and the explicitly approved demonstration administrator READ. It SHALL NOT fabricate signed attachments or automatically create contracts during account registration or application startup.
#### Scenario: Repeat the completion
- **WHEN** the operator runs the backed-up completion twice
- **THEN** every current demonstration employee has a contract, no duplicate contract is added, and original records, account credentials and unrelated data remain unchanged
