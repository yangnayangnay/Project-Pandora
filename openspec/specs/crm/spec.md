# crm Specification

## Purpose

集中维护个人和企业客户、会员资格、权益履约与业务协作记录，通过独立客户、业务和人员关联实现双向追溯。按本人负责、参与及明确授权控制资料范围，保持原任务权限，禁止把未知商城和权益规则当成已实现能力。

## Requirements

### Requirement: Customer and business records
The system SHALL maintain personal/enterprise customer records separately from employee accounts, with enterprise contacts, source identifiers and explicit ownership. A business SHALL support multiple customers, a lead employee and multiple participants. Related tasks SHALL retain their original authorization and state rules. Same-name customers SHALL NOT be automatically merged.
#### Scenario: Atomic relationships
- **WHEN** a permitted user saves multiple customer and participant relationships
- **THEN** all relationships persist together or none persist on validation failure

### Requirement: Scoped access
The system SHALL restrict customer and business lists, search, details and related queries to ownership, participation or explicit authorization. Contact fields and orders SHALL be independently protected. An administrator SHALL manage grants without implicit business access. Business identity labels SHALL NOT confer organization roles.
#### Scenario: Tampered identifier
- **WHEN** a user substitutes an inaccessible record ID or search filter
- **THEN** no restricted record or contact information is returned

### Requirement: Membership and factual fulfillment
The system SHALL distinguish membership systems, validity periods, entitlement definitions and actual service records. It SHALL NOT invent automatic deduction, refund, revenue or external synchronization rules.
#### Scenario: No external interface
- **WHEN** external orders have not been connected
- **THEN** the interface indicates no connection and never reports a successful synchronization

### Requirement: Navigation consistency
The mobile system SHALL place CRM at the company directory's former position and move the directory to the log page, preserving existing directory functionality and theme typography, colors, interaction feedback and accessible touch targets.
#### Scenario: Open directory
- **WHEN** the user taps directory on the log page
- **THEN** the existing company personnel directory opens

### Requirement: Available and recoverable CRM connection
The deployed backend serving the configured client endpoint SHALL include CRM routes and additive schema initialization. Missing APIs, authentication errors and permissions SHALL be distinguished from empty data, with a retry action and no false successful state. Failed initialization SHALL NOT expose create actions or stale data as current.
#### Scenario: Old backend
- **WHEN** the configured server lacks CRM routes
- **THEN** the client explains service availability and preserves retry rather than displaying an unexplained generic error
#### Scenario: Transactional backend initialization
- **WHEN** authenticated administrator and employee clients request metadata from the actual proxied service
- **THEN** metadata and personnel return successfully with role-appropriate create and grant actions, without direct reads of service proxy instance fields
#### Scenario: Recovery
- **WHEN** initialization subsequently succeeds
- **THEN** the selected page loads and its permitted actions become available

### Requirement: Consistent spaced mobile actions
The CRM action row SHALL maintain at least 8dp spacing between visible buttons. Log filter and directory actions SHALL have equal widths and heights with at least 8dp spacing. Touch targets SHALL be at least 48dp, and narrow screens or large fonts SHALL NOT clip the actions or overlap the page title.
#### Scenario: Large text toolbar
- **WHEN** log filter text includes an active count or the font is enlarged
- **THEN** filter and directory remain equally sized and spaced, with wrapping as necessary

### Requirement: Readable themed CRM records
Mobile CRM records and web employee cards SHALL separate primary names from secondary identifiers and organization details, use opaque theme-aware content surfaces and retain the existing warm theme. Search and filtering SHALL be collapsible, show active condition counts and support reset. Employee queries SHALL refresh organization choices as well as results. Main and secondary actions SHALL have distinct visual emphasis and preserve the existing minimum touch targets and spacing.
#### Scenario: Photo and dark themes
- **WHEN** a background photo or dark theme is active
- **THEN** record names and secondary text remain readable against opaque theme surfaces with at least 4.5:1 contrast for normal text
#### Scenario: Enlarged search panel
- **WHEN** text is enlarged or the viewport is narrow
- **THEN** search controls remain reachable through scrolling or wrapping and do not obscure the record list

### Requirement: Explicit reusable demonstration records
Demonstration records SHALL reuse existing employees, retain unrelated data and preserve independent contract authorization. At the user's explicit request, natural fictional names MAY replace visible labels while retaining internal traceability. Repeated updates SHALL NOT duplicate records. Unconfirmed automation SHALL remain disabled. Explicit access to current demonstration objects SHALL NOT change defaults for future records.
#### Scenario: Repeated fill
- **WHEN** the authorized demonstration fill or presentation update is executed a second time
- **THEN** it preserves unrelated data and yields the same records and relationships without duplicates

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

### Requirement: Complete date-driven business calendar
The business month calendar SHALL display every week without clipping. Selecting a date SHALL update the selected date and the business list below without opening a dialog. Business entries SHALL open details, and overflow SHALL use the task-calendar record popup. Continuous businesses SHALL render as continuous bars within each week, with continuation across weeks. Visible calendar controls and business enums SHALL use Chinese.
#### Scenario: Six-week month
- **WHEN** the visible month occupies six calendar weeks with enlarged text
- **THEN** all dates remain reachable and the business list shows only the selected date's scoped records

### Requirement: Readable customer and employee business detail sections
Customer and employee archive cards SHALL use the theme's white light-mode surface. Associated businesses SHALL retain type colors and scoped customer, task and time filters. Mobile customer detail SHALL display records directly, collapse only business filters and reuse existing button styles. Membership and entitlement actions in detail SHALL modify records for permitted editors.
#### Scenario: Direct detail browsing
- **WHEN** a mobile user opens customer detail
- **THEN** contacts, memberships, entitlements and service records are directly visible; the triangle filter action beside the business heading expands/collapses only filter controls without hiding records or clearing conditions
#### Scenario: Permission-limited detail
- **WHEN** a reader cannot manage the customer or see a related task
- **THEN** no entry action or filter option exposes that protected capability or task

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

### Requirement: Direct dropdown editing and reusable relationship selection
Mobile customer type, membership, entitlement, business type and status fields SHALL open anchored dropdowns. Selection SHALL update that field without redundant choose buttons. Relationship selectors SHALL use full pages with existing search/filter controls and styling. Business/customer filters and editors SHALL reuse the same personnel picker.
#### Scenario: Membership field change
- **WHEN** the user taps a membership field and chooses an option
- **THEN** its entitlement fields offer matching choices and the original form retains changes until saved
#### Scenario: Search related objects
- **WHEN** the user selects a related customer or task
- **THEN** customer type/owner or task time/assignee/status/tag filters apply within existing visibility; cancelling preserves the original selection

### Requirement: Clickable factual service records
Mobile service delivery records SHALL remain directly visible and clickable to a scoped detail containing related customer and authorized business links.
#### Scenario: Service navigation
- **WHEN** a permitted user opens a service record
- **THEN** the service and its permitted related links are readable, without granting hidden customer or business access
