## MODIFIED Requirements
### Requirement: Direct dropdown editing and reusable relationship selection
Mobile customer type, membership, business type, status and service-entry entitlement fields SHALL open anchored dropdowns. Customer membership forms SHALL show included entitlements read-only. Relationship selectors SHALL retain full-page existing search/filter controls and styling, and business/customer filters and editors SHALL reuse the same personnel picker.
#### Scenario: Membership field change
- **WHEN** the user chooses a qualification in a customer form
- **THEN** all its corresponding included entitlements are displayed without individual assignment controls, and changes remain in the form until saved
#### Scenario: Search related objects
- **WHEN** the user selects a related customer or task
- **THEN** customer type/owner or task time/assignee/status/tag filters apply within existing visibility; cancelling preserves the original selection
### Requirement: Readable customer and employee business detail sections
Archive cards SHALL retain the theme's white light-mode surface and associated business type colors with scoped filters. Mobile customer details SHALL display records directly and collapse only business filters. Existing button styles SHALL be reused. Permitted editors SHALL modify membership qualifications; included entitlement definitions SHALL be read-only in customer detail.
#### Scenario: Direct detail browsing
- **WHEN** a mobile user opens customer detail
- **THEN** contacts, memberships, entitlements and service records remain directly visible; the triangle business filter action expands/collapses only filter controls without clearing conditions
#### Scenario: Permission-limited detail
- **WHEN** a reader cannot manage the customer or see a related task
- **THEN** no action or filter option exposes that protected capability or task
### Requirement: Choice-based customer membership entry and modification
Customer creation and membership modification SHALL select qualifications with existing date pickers and automatically include all enabled entitlement definitions belonging to them. Customer forms SHALL display included entitlements without individual assignment controls. Saving SHALL remain atomic and enforce editing scope, ownership and revisions, preserving historical service references.
#### Scenario: Invalid nested choice
- **WHEN** a legacy client submits a choice from another qualification or an unavailable option
- **THEN** the request is rejected atomically without partial customer or membership records
#### Scenario: Concurrent or cross-customer modification
- **WHEN** a modifier supplies another customer's record or a stale revision
- **THEN** the update is rejected and all prior records remain unchanged
#### Scenario: Full membership bundle
- **WHEN** a customer receives a configured qualification without selecting individual entitlements
- **THEN** every enabled entitlement belonging to it is assigned exactly once
## ADDED Requirements
### Requirement: Complete membership bundles without rewriting fulfillment
Existing identifiable memberships SHALL receive missing enabled entitlements idempotently. New or re-enabled catalog entitlements SHALL be added to matching memberships. Existing names, descriptions and service references SHALL remain intact; obsolete unreferenced assignments SHALL be retained as historical records. Actual service entry SHALL still choose the entitlement used and SHALL NOT deduct balances automatically.
#### Scenario: Repeat completion
- **WHEN** existing memberships are completed twice
- **THEN** the second completion creates no duplicates and does not change original service rows
#### Scenario: Unidentified legacy membership
- **WHEN** no unique qualification matches both its system and name
- **THEN** it is preserved and reported without guessing an association
