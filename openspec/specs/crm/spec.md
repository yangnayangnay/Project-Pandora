# crm Specification

## Purpose

维护个人和企业客户、订单、会员资格与权益履约。网页管理员与安卓创始人管理全部客户，其他人员按原授权访问。两端移除业务功能入口并保留历史关系，任务与合同仍按独立权限控制。
## Requirements
### Requirement: Customer and business records
The system SHALL maintain personal/enterprise customer records separately from employee accounts, with enterprise contacts, source identifiers and an optional responsible employee. Customer creator and responsible employee SHALL be recorded independently. A business SHALL support multiple customers, a lead employee and multiple participants. Related tasks SHALL retain their original authorization and state rules. Same-name customers SHALL NOT be automatically merged.
#### Scenario: Atomic relationships
- **WHEN** a permitted user saves multiple customer and participant relationships
- **THEN** all relationships persist together or none persist on validation failure

#### Scenario: Creator without assignment
- **WHEN** a founder creates a customer without selecting a responsible employee
- **THEN** the creator is recorded, the owner remains empty, and the founder can maintain the customer and add follow-ups

### Requirement: Administrator mall workbook intake
Administrators SHALL import mall member and order records from a workbook and retain a batch record with per-row outcomes. Customer matching SHALL use the mall nickname and the real name in the row notes, and SHALL link only one matching customer. Membership amount and activity snapshots SHALL update once per member. Orders SHALL be idempotently identified by source and external order number.
#### Scenario: Ambiguous member match
- **WHEN** a row does not identify exactly one customer
- **THEN** the row remains unlinked with a review reason
#### Scenario: Repeated member and order rows
- **WHEN** the same member snapshot or order is imported again
- **THEN** the member snapshot is updated and the order is updated by its external number without duplicate accumulation

### Requirement: Customer birthday calendar
Customer birthdays SHALL record the selected Gregorian or lunar calendar. New calendar-aware picker values SHALL retain their real date with an explicit SOLAR basis, while historical CALENDAR values retain their entered month and day. Saving, editing, details and birthday summaries SHALL preserve the chosen calendar without rewriting legacy dates.
#### Scenario: Birthday calendar selection
- **WHEN** a user records a customer birthday
- **THEN** the selected calendar type is saved and shown with the date

### Requirement: Scoped access
The system SHALL allow active founders and web administrators to manage all active customers, contacts and orders. Other users retain scoped customer permissions, independent contact and order checks. Business data retains its existing access checks. Business identity labels SHALL NOT confer organization roles.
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
Customer queries SHALL support filtering by responsible person, including collaborators. Existing business filter APIs SHALL enforce the original scope, with calendar and relationship selectors retired from both clients.
#### Scenario: Scope of search
- **WHEN** an employee searches by responsible person
- **THEN** only customers already accessible to that employee are included

### Requirement: Managed business type identities
Only the system administrator SHALL create, rename, order, color or deactivate business types. Business type identities SHALL remain stable on rename. Deactivated types SHALL remain readable on historical records and SHALL NOT be newly selected. Used types SHALL NOT be physically deleted.
#### Scenario: Rename and deactivate
- **WHEN** an administrator renames then deactivates an existing business type
- **THEN** historical business references retain their identity and remain editable without requiring a different type, while new businesses cannot select the inactive type

### Requirement: Readable customer and employee business detail sections
Archive cards SHALL retain the theme's white light-mode surface without business navigation. Mobile customer details SHALL show grouped module rows and display records directly within their modules. Existing button styles SHALL be reused. Permitted editors SHALL modify membership qualifications; included entitlement definitions SHALL be read-only in customer detail.
#### Scenario: Direct detail browsing
- **WHEN** a mobile user opens customer detail
- **THEN** contacts, memberships, entitlements and service records are accessible from their module rows; business navigation is absent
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
Mobile customer type, membership, status and service-entry entitlement fields SHALL open anchored dropdowns. Customer membership forms SHALL show included entitlements read-only. Relationship selectors SHALL retain full-page existing search/filter controls and styling, and customer filters and editors SHALL reuse the same personnel picker.
#### Scenario: Membership field change
- **WHEN** the user chooses a qualification in a customer form
- **THEN** all its corresponding included entitlements are displayed without individual assignment controls, and changes remain in the form until saved
#### Scenario: Search related objects
- **WHEN** the user selects a related customer or task
- **THEN** customer type/owner or task time/assignee/status/tag filters apply within existing visibility; cancelling preserves the original selection

### Requirement: Clickable factual service records
Mobile service delivery records SHALL remain directly visible in the service module and clickable to a scoped detail containing related customer without business links.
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
- **THEN** all remain directly visible inside the respective modules, memberships and entitlements are static records, and authorized service links retain their arrow, feedback and destination

### Requirement: Complete Chinese CRM navigation
Visible controls and state labels SHALL use Chinese. CRM tabs SHALL avoid unnecessary horizontal scrolling when labels fit; narrow administrator layouts SHALL wrap labels without hiding tabs behind navigation arrows.
#### Scenario: Complete section labels
- **WHEN** CRM sections are shown at normal mobile text size or in a narrow administrator viewport
- **THEN** mobile labels use compact spacing to fit where possible, and administrator labels wrap with all sections still directly accessible in Chinese

### Requirement: Persistent automatic search and reusable filter controls
CRM, log and task search SHALL remain accessible with collapsed filters. Filter toggles SHALL share triangle direction, active condition counts and state descriptions; reset SHALL use text emphasis except the customer archive, where reset and statistics SHALL use the same filled action style. Text filtering SHALL update automatically, with debounce for remote requests, and selections SHALL update immediately. Returning from a related record SHALL preserve conditions and reading position; reset SHALL intentionally clear them.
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

### Requirement: Queryable callback records
Completing a scheduled follow-up SHALL atomically close the plan and create one linked, separately queryable follow-up with its actual time, author, channel, content and optional outcome. Existing permissions, history and attachments SHALL be preserved.
#### Scenario: Review a callback
- **WHEN** an authorized author saves a completed callback
- **THEN** authorized readers can find it by its actual date, author and channel in the customer timeline without losing the original content
#### Scenario: Failed or repeated completion
- **WHEN** the submission is unauthorized, invalid, stale or already completed
- **THEN** no additional record is saved and the plan remains unchanged

### Requirement: Grouped Android customer archive
The Android customer header SHALL show savings below latest contact, keeping zero distinct from unknown. Only authorized contact management and dial shortcuts SHALL remain. Grouped summary rows SHALL replace section buttons and recent to-dos. The follow-up entry SHALL show the visible record count in the same format as services, including zero, without a content preview. Follow-up and service pages SHALL present dated records with counts and an authorized top-right add action. The task page SHALL offer authorized existing and new task links in an equal-width full-content action row without unused leading space; narrow screens SHALL reflow without clipping labels.
#### Scenario: Narrow layout
- **WHEN** long labels or large fonts need more space
- **THEN** summaries and actions wrap without overlapping, and existing module content and navigation remain available
#### Scenario: Customer profile label
- **WHEN** the archive opens with or without contact access
- **THEN** the 客户资料 row SHALL show only its label and navigation arrow, without notes or permission text, and the same access rules apply inside the profile
#### Scenario: Profile and enterprise contacts
- **WHEN** an authorized user opens an enterprise customer
- **THEN** separate 客户资料 and 企业联系人 rows lead to existing details, with editing and contact creation subject to their original permissions
#### Scenario: Membership qualifications
- **WHEN** a customer detail opens
- **THEN** one 会员资格 row opens qualifications, corresponding entitlements and 商城会员 together, preserving modification, linking, banquet history and service records
#### Scenario: Excel orders
- **WHEN** a user opens orders
- **THEN** founders can read all orders for that customer and other users see only authorized Excel imports, with contact restrictions applied and missing permission distinct from no orders

#### Scenario: Reimport a linked Excel workbook
- **WHEN** the administrator imports a workbook again with unchanged customer, member and order identities
- **THEN** each uniquely matched customer retains the same orders and savings without duplicate rows or replacing an existing membership, and unmatched identities remain available for review

#### Scenario: Existing member identity differs
- **WHEN** a customer already has a different mall member or identification is ambiguous
- **THEN** the import records the row for review without replacing that binding or assigning the order to that customer
#### Scenario: Follow-up count in the customer archive
- **WHEN** a customer has one follow-up and one callback and the user returns after deleting one of them
- **THEN** the entry changes from 2 条 to 1 条, shows 0 条 after both are deleted, and still opens the follow-up list

### Requirement: Pending callbacks and optional follow-up files
Customer range and follow-up status choices, including 全部客户, 我的客户, 今日跟进 and 待回访, SHALL appear once inside the collapsible filter panel without a separate shortcut row. Selecting a pending customer SHALL present a bottom menu for the corresponding reminder. The full write action SHALL accept optional attachments and an optional new reminder, retaining author, history and revision checks.
#### Scenario: Complete and record
- **WHEN** the author chooses 完成回访并记录 and saves a follow-up without another reminder
- **THEN** one actual follow-up is linked to the original plan and that plan leaves the pending list
#### Scenario: Multiple reminders or cancellation
- **WHEN** more than one plan exists or an author cancels a reminder
- **THEN** each plan is individually selectable and only the selected reminder is removed after confirmation, preserving history
#### Scenario: Invalid attachment
- **WHEN** any file in the follow-up submission is invalid
- **THEN** the submission rolls back without closing the plan or saving partial data and contract upload rules are unchanged

### Requirement: Direct customer collaborator selection
The Android customer collaborator editor SHALL immediately show departments and directly selectable personnel without a department. Opening a department SHALL list its members without an intervening team selector. Save SHALL remain visible outside the scrolling list at every level. The primary owner SHALL remain visible as a fixed responsible person, including when that person is the current user. The submitted collaborator IDs SHALL exclude the owner. Selection SHALL persist across navigation and search within the authorized directory.
#### Scenario: Mixed department assignments
- **WHEN** an editor opens the customer collaborator screen
- **THEN** departments and unassigned people are directly accessible and existing collaborators are selected
#### Scenario: No departments
- **WHEN** no eligible person belongs to a department
- **THEN** eligible people appear directly without an artificial department
#### Scenario: Saving from a department
- **WHEN** the editor selects members in multiple departments and saves from the last one
- **THEN** the editor submits the whole selection with the customer revision in one request, and retains the selection on failure

### Requirement: Administrator web customer management
Web login SHALL require an administrator. The web customer area SHALL provide founder-equivalent customer management, order access without Excel export, and the only mall workbook import entry. Administrators SHALL be able to inspect each batch and review unmatched rows. Android founders SHALL have access to all customer orders. Only founders and administrators SHALL be able to archive customers with a current revision and audit trail.
#### Scenario: Restricted channels
- **WHEN** a non-administrator tries web login or a founder tries workbook import
- **THEN** access is denied and the existing app session is preserved
#### Scenario: Archive a customer
- **WHEN** a manager confirms deletion with the current revision
- **THEN** the customer disappears from live lists and direct access, historical data is retained, and stale or unauthorized deletion fails

#### Scenario: No web export
- **WHEN** an administrator uses the web customer module or requests an export directly
- **THEN** no export action is offered and direct export is denied, while mall import, batch review and order viewing remain available

### Requirement: Retire business entry points
Android and web SHALL expose no business calendar, module, authorization entry, type management or business relationship controls. Prior business history SHALL remain intact.
#### Scenario: Edit an existing task
- **WHEN** a task with prior business links is edited
- **THEN** no business controls are offered and no business changes are submitted

### Requirement: Optional follow-up dates and birthday countdowns
Android follow-up forms SHALL save from the top right, present date-only reminders and accept a reminder with no next action. Customer cards SHALL append the registered birthday with its calendar and days remaining only within the next fifteen days including today.
#### Scenario: Independent reminder
- **WHEN** a user chooses only a reminder day
- **THEN** no time picker appears and saving does not require next-action text
#### Scenario: Birthday boundaries
- **WHEN** the recorded lunar or solar birthday is today or up to fifteen days away in Shanghai
- **THEN** the card shows the original date and correct countdown at the bottom, with no reminder for hidden or more distant birthdays

### Requirement: Enterprise contact creation and correction
Android and web SHALL support optional, multiple contacts directly in enterprise creation and allow authorized users to edit the name, title, phone and email of existing contacts. The contact identifier and existing follow-up references SHALL be preserved.
#### Scenario: Create together
- **WHEN** an enterprise customer and contacts are submitted
- **THEN** all are saved together or all rolled back on invalid input, and empty draft rows do not create contacts
#### Scenario: Personal customer
- **WHEN** the form is switched to a personal customer
- **THEN** contact drafts are omitted and the server rejects attempts to attach enterprise contacts to a personal customer
#### Scenario: Correct a contact
- **WHEN** an editor with contact access saves an existing enterprise contact
- **THEN** the original contact is updated in place and subsequent follow-up choices reflect the change
#### Scenario: Invalid edit
- **WHEN** the customer is archived, the revision is stale, the contact belongs to another customer or the user lacks either permission
- **THEN** no contact is modified

### Requirement: Consistent follow-up record management
Android and web SHALL use the same record layout for follow-ups and callbacks within each client. The only management actions SHALL be 修改跟进 and 删除 for authors with current write access. Android SHALL open the full follow-up editor from both completion paths.
#### Scenario: Complete a reminder
- **WHEN** the author chooses 完成回访 beside an open reminder or 完成回访并记录 in 待回访
- **THEN** the same full editor opens with the plan reference, optional attachments and optional new reminder, and cancellation leaves the plan open
#### Scenario: Delete one record
- **WHEN** an authorized author confirms deletion of a current revision
- **THEN** only that record disappears from views, statistics, file access and pending reminders while audit history, related records, independent customer tasks and closed status survive
#### Scenario: Protected records
- **WHEN** a different author, stale revision or wrong customer is submitted
- **THEN** the change is rejected without altering any record

### Requirement: Follow-ups independent of tasks
Follow-up and callback forms and records SHALL omit task association. Their write endpoints SHALL reject task references and task drafts.
#### Scenario: No task coupling
- **WHEN** a client submits an existing task or a new task through follow-up or callback saving
- **THEN** no record, reminder state or task changes and the standalone customer task module remains available

### Requirement: Editable callback content from the selected plan
Android and web SHALL initialize callback content once from the selected plan's next action. The author SHALL be able to edit the draft before saving.
#### Scenario: Complete a planned callback
- **WHEN** a user opens a callback editor from a reminder or the timeline
- **THEN** the original next action appears as the editable content, the new reminder and next action are empty, and saving uses the author's final content
#### Scenario: No action or ordinary edit
- **WHEN** the selected plan has no next action
- **THEN** callback content starts empty, and editing an existing follow-up still uses its own saved content

### Requirement: Lunar selection exclusive to customer birthdays
Only customer birthday entry SHALL offer lunar selection. All other date pickers SHALL open with civil dates regardless of earlier lunar display preferences.
#### Scenario: Switch from birthday to a regular date field
- **WHEN** a user has enabled the lunar display for a customer birthday and opens a follow-up, task, filter or other non-birthday date picker
- **THEN** no lunar switch is offered and the civil date remains selected
#### Scenario: Birthday entry
- **WHEN** a user edits a customer birthday
- **THEN** the existing lunar option, saved calendar type and birthday reminders remain available

### Requirement: Consolidated customer archive controls
The mobile customer archive SHALL expose customer range and follow-up status only inside its filter panel, retain customer-type, responsible-person, range/status and sorting conditions without author or custom-day controls and apply selections automatically. Responsible-person candidates SHALL include visible customer owners and collaborators independently of follow-up history. Reset and statistics SHALL share the existing filled button style and one equal-width action row.
#### Scenario: Customer without follow-up
- **WHEN** a visible customer has assigned responsible people but no follow-up
- **THEN** its responsible people remain selectable and the filter does not widen customer access

### Requirement: Correct customer editing and actions
Customer forms SHALL place save after all fields and preserve birthday calendar choice across submission and editing. Collaborator management SHALL show the current employee, including an owner as a fixed responsible person without duplicating their collaborator assignment. Task relationship actions SHALL fill the available width equally. Timeline author and channel selectors SHALL use anchored dropdowns.
#### Scenario: Birthday calendar round trip
- **WHEN** a user confirms a lunar birthday and saves the customer
- **THEN** detail and reopening the editor retain the selected lunar birthday and calendar, while ordinary date selection remains Gregorian
#### Scenario: Fixed customer owner
- **WHEN** the owner manages collaborators
- **THEN** their own identity is visible and remains responsible after selecting, clearing or saving collaborators

### Requirement: Customer filter controls without author or day settings
The customer archive filter SHALL NOT expose 按跟进员工筛选 or 筛选天数. Restoring a prior screen SHALL discard those removed conditions. Existing inactivity and membership-expiry classifications SHALL use the established 30-day thresholds. Responsible-person filtering, statistics and timeline author/channel filtering SHALL remain available.
#### Scenario: Restore old filters
- **WHEN** a customer screen restores state containing a follow-up author and custom day limits
- **THEN** neither hidden author filtering nor custom day limits apply, and no removed control is displayed

### Requirement: Readable related-task timestamps
The existing-task selector and draft-task cards SHALL format task timestamps through the shared local-date utility at minute precision, removing serialization separators, fractional seconds and timezone suffixes from visible labels while preserving their local-time meaning.
#### Scenario: Offset timestamp
- **WHEN** a task time arrives as an ISO timestamp with an offset and fractional seconds
- **THEN** the card displays the corresponding local date and minute without raw T, fractional-second or offset markers

### Requirement: Hierarchical customer statistics presentation
The mobile customer statistics dialog SHALL retain its existing opening interaction and authorized source/counting rules. It SHALL emphasize customer total and follow-up record count above read-only detail groups for follow-up status, membership status and service outcomes. Every prior classification SHALL appear exactly once across totals and detail groups; overlapping classifications SHALL NOT be summed into a new total. The statistics button SHALL retain the shared filled style and equal-width placement beside reset, with a themed vector statistics icon.
#### Scenario: Open statistics
- **WHEN** a user opens customer statistics with current search, customer-type and responsible-person conditions
- **THEN** the original scope and counts remain unchanged, including zero values, and each detail count appears with its label under the corresponding group
#### Scenario: Narrow screen and large text
- **WHEN** available width or enlarged text prevents side-by-side summaries
- **THEN** the summary cards stack without hiding labels or digits, detail content scrolls and read-only values do not expose navigation actions
