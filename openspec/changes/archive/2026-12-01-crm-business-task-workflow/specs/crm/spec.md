## ADDED Requirements
### Requirement: Scoped relationship filters and business calendar
Customer queries SHALL support owner filtering. Business queries SHALL support lead, participant, customer and task filters in combination, within the caller's original visibility. Business calendar and editing SHALL share type colors, existing calendar and date-picker interactions. Clickable relationship cards SHALL be visually distinct, and the business lead SHALL link to the employee record.
#### Scenario: Hidden linked object
- **WHEN** a caller supplies a customer or task identifier outside their visibility
- **THEN** no unauthorized business or object metadata is disclosed by the filter
#### Scenario: Shared business selection
- **WHEN** task creation or editing requests a business selection
- **THEN** the same scoped business filter interface is reused
### Requirement: Managed business type identities
Only the system administrator SHALL create, rename, order, color or deactivate business types. Business type identities SHALL remain stable on rename. Deactivated types SHALL remain readable on historical records and SHALL NOT be newly selected. Used types SHALL NOT be physically deleted.
#### Scenario: Rename and deactivate
- **WHEN** an administrator renames then deactivates an existing business type
- **THEN** historical business references retain their identity and remain editable without requiring a different type, while new businesses cannot select the inactive type
