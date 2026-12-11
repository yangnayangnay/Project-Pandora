# CRM Delta

## MODIFIED Requirements

### Requirement: Customer and business records
The system SHALL maintain personal and enterprise customer records separately from employee accounts, with enterprise contacts, source identifiers, one lead and optional additional directly responsible employees. A business record SHALL support multiple customers, one lead and multiple participants. Related tasks SHALL retain their original authorization and state rules. Same-name customers SHALL NOT be automatically merged.

#### Scenario: Atomic relationships
- **WHEN** a permitted user saves multiple customer, responsible employee or business participant relationships
- **THEN** all submitted changes persist together or the entire write rolls back on validation or revision failure

#### Scenario: Previously single-owner customer
- **WHEN** a customer record created before multi-responsible support is opened or edited by a client that omits the new field
- **THEN** it retains its existing lead and any additional responsible relationships already saved

### Requirement: Scoped access
The system SHALL grant customer archive reading to direct customer leads, additional directly responsible employees, active founders for customers that they or their current organizational subordinates are directly responsible for, and recipients of an explicit read-capable grant on the customer. Business reading SHALL continue to depend on ownership, business participation or explicit business authorization. Business access SHALL NOT imply access to associated customers. Contact fields and orders SHALL be independently protected. An administrator SHALL manage grants without implicit customer or business reading rights. Business identity labels SHALL NOT confer organization roles. These checks SHALL apply to API lists, counts, search, details, filters, selectors, related records and service history.

#### Scenario: Tampered identifier
- **WHEN** a user substitutes an inaccessible record ID or search filter
- **THEN** no restricted record or contact information is returned

#### Scenario: Founder reads within their organization scope
- **WHEN** an active founder queries customers that are assigned to themselves, their current subordinates and a peer founder with no subordinate responsible person
- **THEN** the first two groups appear and the peer founder's exclusively assigned customers require independent authorization

#### Scenario: Business-only collaboration
- **WHEN** a business participant has no independent authorization for a linked customer
- **THEN** the participant can read the permitted business and tasks, and the server omits the customer's ID, name, details, private service history, related navigation and filter option

#### Scenario: One-customer grant and revocation
- **WHEN** an employee or administrator receives an explicit reading grant on a single customer they are not otherwise responsible for, and that grant is later revoked
- **THEN** only the named record becomes readable during the grant, protected fields retain their separate permissions, and the record is excluded from subsequent lists and details after revocation

#### Scenario: Remove additional responsibility
- **WHEN** an authorized editor removes an additional responsible employee and that employee has no other basis for access
- **THEN** that employee loses access to the customer on subsequent requests while retaining independently permitted business records

### Requirement: Scoped relationship filters and business calendar
Customer queries SHALL filter by any direct responsible employee, including both the lead and additional responsible employees. The filter SHALL combine with the customer category and text search within the caller's visibility. Business queries SHALL support lead, participant, customer and task filters in combination, within the caller's original visibility. Business calendar and editing SHALL share type colors, existing calendar and date-picker interactions. Clickable relationship cards SHALL be visually distinct, and the business lead SHALL link to the employee record when the employee record is accessible.

#### Scenario: Hidden linked object
- **WHEN** a caller supplies a customer or task identifier outside their visibility
- **THEN** no unauthorized business or object metadata is disclosed by the filter

#### Scenario: Shared business selection
- **WHEN** task creation or editing requests a business selection
- **THEN** the same scoped business filter interface is reused

#### Scenario: Combined customer filters
- **WHEN** the caller selects enterprise customers and a responsible employee who leads some records and assists on others
- **THEN** readable enterprise customers matching either responsibility are returned once each and all other records are excluded from the count

## ADDED Requirements

### Requirement: Android customer archive navigation
Android SHALL display only customer archives in the customer workspace and make the employee and contract archive accessible through “我的”. Customer list and selector SHALL support combined type and responsible person filters and name initial ordering within authorized records. Customer details SHALL show direct task links, responsible employees, customer information, memberships and entitlements. The customer workspace and detail SHALL omit business and service sections.

#### Scenario: Return to a sorted and scoped directory
- **WHEN** an Android user filters, sorts and opens an authorized customer
- **THEN** the visible results, sort order and reading position are available on return

#### Scenario: Open a business as a participant
- **WHEN** an Android user opens a business linked to a customer they cannot read
- **THEN** the business remains readable and no customer archive link or private fulfillment record appears

#### Scenario: Link multiple tasks from a customer archive
- **WHEN** a permitted Android customer editor selects multiple existing tasks within their task association scope
- **THEN** the archive shows each accessible linked task once, links to its existing detail and preserves task assignees and states

#### Scenario: Assign secondary customer responsibility
- **WHEN** the lead adds an eligible secondary responsible employee
- **THEN** the archive distinguishes the lead and the secondary employees, and the added employee can read the archive within the independent field and task permissions

#### Scenario: Manage an empty task list or responsible team
- **WHEN** a customer editor opens an archive with zero linked tasks and zero secondary responsible employees
- **THEN** the archive provides separate actions to select existing tasks and add secondary responsible employees, and confirming existing tasks saves directly from the selector

#### Scenario: Read an assigned lead from legacy customer data
- **WHEN** the customer has a lead ID and an older detail response omits the display name and newer relationship fields
- **THEN** the app presents an available matching name or an unavailable-name state, and explains which management actions require updated server support

### Requirement: Readable Android customer cards and profile
The Android customer list and profile SHALL distinguish customer name, category, lead and secondary responsible employees using standard record title sizing. Related tasks SHALL be the first workflow section in the profile. The customer details section SHALL show available profile fields directly, including the source, external identifier and notes when readable. Labeled values SHALL align when space permits and reflow without clipping at narrow widths or enlarged text sizes. Type and status labels SHALL stay readable in either theme. Existing customer filters, authorization checks and record navigation SHALL remain available.

#### Scenario: Open a long-named customer on a narrow screen
- **WHEN** an authorized user opens a customer with a long name or large text enabled
- **THEN** the name and labeled fields wrap, and authorized task links and the association action remain reachable

#### Scenario: Read an authorized customer profile without contact access
- **WHEN** a user has permission to read the profile and lacks contact access
- **THEN** the profile shows readable fields and authorized related records, while contact details, notes and external identifiers stay hidden

### Requirement: Web access for business employees
Approved active business employees SHALL be able to sign into Web with their existing accounts and open the CRM workspace. Personnel administration and grant management SHALL continue to require their existing roles and permissions.

#### Scenario: Employee signs in to work on customers
- **WHEN** an approved active employee signs in from Web
- **THEN** the CRM workspace is available and the employee sees only their authorized customers and businesses

### Requirement: Customer archives on Android and Web business navigation
Android SHALL provide searchable personal and enterprise customer archives. A name sort SHALL group Chinese names by pinyin initials and Latin names by letter, with stable ordering within each group and a `#` group for names without a recognized initial. Both Android sort labels SHALL occupy the same button bounds at a given available width and text scale. Web SHALL omit the customer archive directory and detail and preserve the business calendar, authorized customer names in relationships and scoped selection and authorization.

#### Scenario: Find and revisit a customer
- **WHEN** a user filters customers, sorts by name and returns from a customer detail
- **THEN** the workspace retains the active filters, sort and reading position and shows only permitted archives

#### Scenario: Browse Web business records
- **WHEN** a Web user opens the business workspace
- **THEN** authorized customer names are available in relationships and selectors without navigation to a customer archive

### Requirement: Android customer alphabetical index
The Android customer archive SHALL show a fixed right-side A–Z and # index while nonempty results are sorted by name. Index entries SHALL target the headings generated by the current filtered list. The index SHALL support taps, vertical gestures and accessibility activation for available initials. Empty groups SHALL appear disabled. The index SHALL disappear outside name sorting and while results are unavailable.

#### Scenario: Jump to a customer group
- **WHEN** a user taps or slides onto an available letter in the right-side index
- **THEN** the existing group is brought into view without changing filters or sorting

### Requirement: Android mall order workbook export
The Android customer archive SHALL provide a mall order export action immediately after Refresh. The workbook SHALL keep the supplied template's 20 columns and original order. The server SHALL emit one row for each accessible customer with no orders, and one row per authorized stored order, including customer details on every row. Order data SHALL additionally require order authorization. Phone and address SHALL require contact access. Customer name SHALL populate the recipient column only for individual customers. An explicit payment status stored in the order status SHALL populate the payment-status column. Known values SHALL retain text or numeric cell types, order codes SHALL preserve leading zeroes, and columns without a reliable data source SHALL be blank. No order export SHALL initiate an external synchronization. The app SHALL report exported customer and order counts or report an empty customer scope.

Employee export scope SHALL be limited to non-archived customers directly led or secondarily owned by the actor. Founder export scope SHALL include all non-archived customer archives. Explicit type and responsible-person filters SHALL continue to narrow either scope. Neither scope SHALL bypass independent contact-field or order authorization.

#### Scenario: Export filtered authorized orders
- **WHEN** a user exports with an active customer filter and some matching orders are outside their order grant
- **THEN** every row has the authorized customer name and profile, while order columns are populated only for customers with order authorization; phone and address appear only with contact authorization

#### Scenario: Employee and founder export scope
- **WHEN** an employee exports customers and a founder exports customers under the same filters
- **THEN** the employee receives only customers where they are the lead or secondary owner, the founder receives all matching non-archived customers, and contact and order values still follow separate grants

#### Scenario: Save the template when no orders can be exported
- **WHEN** there are no visible customers matching the current filter
- **THEN** the workbook still contains its template columns and the app reports that an empty template was saved

#### Scenario: Export customers before mall order sync
- **WHEN** visible customers have no stored order rows
- **THEN** each customer still appears with mapped profile and membership data, while order fields remain blank

### Requirement: Web business relationship entry points
The Web application SHALL use business records to connect customer engagements with internal tasks. A new relationship created from the Web task workflow SHALL identify at least one customer the editor can access. Existing business records and calendar history SHALL remain navigable within scope. Related tasks SHALL be managed through the existing task workflow.

#### Scenario: Prepare work from a customer
- **WHEN** an authorized editor starts a new business relationship from the task workflow
- **THEN** they can select an authorized customer and submit the task association through the existing approval flow

#### Scenario: Existing business has no customer
- **WHEN** the user opens a historical business without a customer link
- **THEN** authorized history remains available and the interface does not fabricate a relationship

### Requirement: Contract editing by administrator and founder role

Active approved administrators and founders SHALL be able to list, read and edit existing contracts and upload contract attachments. All other accounts SHALL be denied contract edits and attachment uploads even with a legacy edit grant. Existing read access derived from a historical edit grant SHALL continue. New contract creation SHALL require an allowed role and the employee's explicit contract creation grant. Contract permissions SHALL remain independent of other CRM records.

#### Scenario: Existing employee edit grant

- **WHEN** an active employee with a historical contract edit grant opens the contract
- **THEN** the employee can view it and download its attachments, while the server reports it as read-only and rejects updates and attachment uploads

#### Scenario: Administrator or founder edits an existing contract

- **WHEN** an active approved administrator or founder opens an existing contract
- **THEN** that account can edit its fields and upload attachments without an object-level edit grant

#### Scenario: Configure a new authorization

- **WHEN** an administrator grants contract access
- **THEN** a contract can be granted for reading and an employee contract creation grant can only be given to an administrator or founder
