## ADDED Requirements
### Requirement: Automatic filtering and consistent reload actions
CRM SHALL apply text filters after a short debounce and selection filters immediately, without a separate query button on mobile. Its filter toggle SHALL use the task detail triangle convention, and its record count SHALL be integrated with the upper filter surface. All existing explicit product reload buttons SHALL use a consistent reload icon with accessible names and preserve their existing actions.
#### Scenario: Rapid input
- **WHEN** the user types successive search characters
- **THEN** stale results cannot replace the newest query and only the settled text is requested
### Requirement: Usable explicit authorization management
Administrators SHALL search grants by recipient name or employee number and resource identifier, and filter by recipient, resource type and permission. An authorization selector SHALL identify records by minimal object metadata without granting access to their private contents. Access to business records and original tasks SHALL retain their separate authorization rules.
#### Scenario: Grant selection without implicit reading
- **WHEN** an administrator searches a customer as an authorization target
- **THEN** the selector returns only minimal identifying fields and the customer detail remains forbidden without explicit authorization
## MODIFIED Requirements
### Requirement: Explicit reusable demonstration records
Demonstration records SHALL reuse existing employees, retain unrelated data and preserve independent contract authorization. At the user's explicit request, natural fictional names MAY replace visible labels while retaining internal traceability. Repeated updates SHALL NOT duplicate records. Unconfirmed automation SHALL remain disabled. Explicit access to current demonstration objects SHALL NOT change defaults for future records.
#### Scenario: Repeated fill
- **WHEN** the authorized demonstration fill or presentation update is executed a second time
- **THEN** it preserves unrelated data and yields the same records and relationships without duplicates
