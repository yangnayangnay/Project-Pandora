## ADDED Requirements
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
