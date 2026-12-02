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
Archive cards SHALL retain the theme's white light-mode surface and associated business type colors with scoped filters. Mobile customer details SHALL display records directly and collapse only business filters. Existing button styles SHALL be reused. Permitted editors SHALL modify membership qualifications; included entitlement definitions SHALL be read-only in customer detail.
#### Scenario: Direct detail browsing
- **WHEN** a mobile user opens customer detail
- **THEN** contacts, memberships, entitlements and service records remain directly visible; the triangle business filter action expands/collapses only filter controls without clearing conditions
#### Scenario: Permission-limited detail
- **WHEN** a reader cannot manage the customer or see a related task
- **THEN** no action or filter option exposes that protected capability or task

### Requirement: Administrator maintained membership choices
Only administrators SHALL maintain reusable membership qualification and entitlement options, including enablement and ordering. An entitlement option SHALL belong to a qualification option. Historical customer records SHALL survive catalog changes; disabled options SHALL remain readable but not newly selectable. Catalog metadata SHALL NOT contain private customer data.
#### Scenario: Disabled historical option
- **WHEN** a configured option is disabled
- **THEN** existing customer records remain visible and the option cannot be newly assigned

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

### Requirement: Direct dropdown editing and reusable relationship selection
Mobile customer type, membership, business type, status and service-entry entitlement fields SHALL open anchored dropdowns. Customer membership forms SHALL show included entitlements read-only. Relationship selectors SHALL retain full-page existing search/filter controls and styling, and business/customer filters and editors SHALL reuse the same personnel picker.
#### Scenario: Membership field change
- **WHEN** the user chooses a qualification in a customer form
- **THEN** all its corresponding included entitlements are displayed without individual assignment controls, and changes remain in the form until saved
#### Scenario: Search related objects
- **WHEN** the user selects a related customer or task
- **THEN** customer type/owner or task time/assignee/status/tag filters apply within existing visibility; cancelling preserves the original selection

### Requirement: Clickable factual service records
Mobile service delivery records SHALL remain directly visible and clickable to a scoped detail containing related customer and authorized business links.
#### Scenario: Service navigation
- **WHEN** a permitted user opens a service record
- **THEN** the service and its permitted related links are readable, without granting hidden customer or business access

### Requirement: Complete membership bundles without rewriting fulfillment
Existing identifiable memberships SHALL receive missing enabled entitlements idempotently. New or re-enabled catalog entitlements SHALL be added to matching memberships. Existing names, descriptions and service references SHALL remain intact; obsolete unreferenced assignments SHALL be retained as historical records. Actual service entry SHALL still choose the entitlement used and SHALL NOT deduct balances automatically.
#### Scenario: Repeat completion
- **WHEN** existing memberships are completed twice
- **THEN** the second completion creates no duplicates and does not change original service rows
#### Scenario: Unidentified legacy membership
- **WHEN** no unique qualification matches both its system and name
- **THEN** it is preserved and reported without guessing an association

### Requirement: Readable company calendar view controls
Company month/week/day controls SHALL explicitly display the complete Chinese labels “月视图”, “周视图” and “日视图” on one line at the existing font scale. Adjacent CRM and task-detail actions SHALL retain their labels and accessible touch targets. The header SHALL reflow actions below when space is insufficient. Labels SHALL NOT be removed, blank, ellipsized or reduced in font size to fit.
#### Scenario: Narrow screen or enlarged font
- **WHEN** the company header cannot fit its three view labels and two actions on one row
- **THEN** complete labels stay visible on the first row and actions reflow below with at least 48dp touch targets, without clipping or overlap
#### Scenario: Actual label and switching regression
- **WHEN** company tabs are initialized or remeasured
- **THEN** each rendered label equals its expected nonempty Chinese text, remains visible, and selecting it opens the corresponding month, week or day view
#### Scenario: View switching after reflow
- **WHEN** a user selects any view tab after header reflow
- **THEN** the corresponding month, week or day view opens and the existing CRM and task-detail actions remain available

### Requirement: Consistent action and record presentation
Mobile and administrator interfaces SHALL use reusable primary, secondary and text action styles and consistent record typography and spacing. Clickable records SHALL show a navigation affordance and interaction feedback; read-only records SHALL NOT expose empty click handlers, navigation arrows or button semantics.
#### Scenario: Read-only membership alongside service links
- **WHEN** customer details show memberships, included entitlements and actual service records
- **THEN** all remain directly visible, memberships and entitlements are static records, and authorized service links retain their arrow, feedback and destination

### Requirement: Complete Chinese CRM navigation
Visible controls and state labels SHALL use Chinese. CRM tabs SHALL avoid unnecessary horizontal scrolling when labels fit; narrow administrator layouts SHALL wrap labels without hiding tabs behind navigation arrows.
#### Scenario: Complete section labels
- **WHEN** CRM sections are shown at normal mobile text size or in a narrow administrator viewport
- **THEN** mobile labels use compact spacing to fit where possible, and administrator labels wrap with all sections still directly accessible in Chinese

### Requirement: Persistent automatic search and reusable filter controls
CRM, log and task search SHALL remain accessible with collapsed filters. Filter toggles SHALL share triangle direction, active condition counts and state descriptions; reset SHALL use text emphasis. Text filtering SHALL update automatically, with debounce for remote requests, and selections SHALL update immediately. Returning from a related record SHALL preserve conditions and reading position; reset SHALL intentionally clear them.
#### Scenario: Log input changes
- **WHEN** a user types rapidly or changes the date range
- **THEN** no separate search button is required and stale results cannot replace the latest matching query
#### Scenario: Collapsed filters and return
- **WHEN** a user collapses filters, opens a record and returns
- **THEN** the search term, selected conditions and reading position remain available without changing the original authorized record scope

### Requirement: Intrinsic single-line calendar date actions
Mobile item, task and personnel-log calendars SHALL display “今天” completely on one line with intrinsic width and height and at least 48dp touch targets. Shared date headers SHALL reflow the date and actions when their measured text cannot fit, preserving font size, date navigation and today selection.
#### Scenario: Font and padding changes
- **WHEN** font scale grows or shared button padding changes
- **THEN** “今天” grows to fit its actual text and padding without wrapping, clipping or ellipsis, and activating it selects the current date

### Requirement: Explicit company and log action emphasis
Company CRM/task-detail entry buttons and the log directory button SHALL reuse the existing brown filled action style. The log filter SHALL reuse the shared light-surface dark-text secondary style and triangle/count states, retaining theme adaptation and existing behavior.
#### Scenario: Directory and filter together
- **WHEN** a user opens the log page
- **THEN** the directory uses brown fill with white text and the filter uses the same secondary surface and text colors as other filters, with consistent spacing

### Requirement: Reserved width for company view navigation
When company view tabs and entry actions share one row, the header SHALL reserve explicit positive width for the complete tab labels and bound the action container to its measured natural width. A wrap-content action container SHALL NOT consume tab space during final parent measurement. Repeated width changes SHALL preserve labels and switch between inline and stacked layouts without blank tabs.
#### Scenario: Wide header with expanding actions
- **WHEN** the measured labels and actions fit on one row but the action container would otherwise expand to all available width
- **THEN** the tabs retain their reserved width and all three normal-size labels remain visible alongside the bounded actions
#### Scenario: Whole-page repeated layout
- **WHEN** the company page is measured at narrow, wide and narrow widths on the same view instance
- **THEN** tab bounds stay positive inside the page, complete Chinese labels remain present, and both entry actions retain their original navigation
