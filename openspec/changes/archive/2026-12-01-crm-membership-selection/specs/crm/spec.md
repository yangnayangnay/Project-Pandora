## MODIFIED Requirements
### Requirement: Readable customer and employee business detail sections
Customer and employee archive cards SHALL use the theme's white light-mode surface. Associated businesses SHALL retain type colors and scoped customer, task and time filters. Mobile customer detail SHALL display records directly, collapse only business filters and reuse existing button styles. Membership and entitlement actions in detail SHALL modify records for permitted editors.
#### Scenario: Direct detail browsing
- **WHEN** a mobile user opens customer detail
- **THEN** contacts, memberships, entitlements and service records are directly visible; the triangle filter action beside the business heading expands/collapses only filter controls without hiding records or clearing conditions
#### Scenario: Permission-limited detail
- **WHEN** a reader cannot manage the customer or see a related task
- **THEN** no entry action or filter option exposes that protected capability or task
## ADDED Requirements
### Requirement: Administrator maintained membership choices
Only administrators SHALL maintain reusable membership qualification and entitlement options, including enablement and ordering. An entitlement option SHALL belong to a qualification option. Historical customer records SHALL survive catalog changes; disabled options SHALL remain readable but not newly selectable. Catalog metadata SHALL NOT contain private customer data.
#### Scenario: Disabled historical option
- **WHEN** a configured option is disabled
- **THEN** existing customer records remain visible and the option cannot be newly assigned
### Requirement: Choice-based customer membership entry and modification
Mobile customer creation SHALL offer optional membership/entitlement selection and existing date pickers. Customer detail SHALL offer modification using the same selection controls. Creation SHALL save the customer and selected records atomically. Modification SHALL enforce customer editing scope, record ownership, optimistic revisions and qualification/entitlement consistency, preserving existing service references and historical records.
#### Scenario: Invalid nested choice
- **WHEN** creation includes an entitlement from a different qualification or an unavailable option
- **THEN** the entire customer creation is rejected without partial customer or membership records
#### Scenario: Concurrent or cross-customer modification
- **WHEN** a modifier supplies another customer's record or a stale revision
- **THEN** the update is rejected and all prior records remain unchanged
