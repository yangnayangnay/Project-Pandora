## MODIFIED Requirements

### Requirement: Readable customer and employee business detail sections
Archive cards SHALL retain the theme's white light-mode surface and associated business type colors with scoped filters. Mobile customer details SHALL show grouped module rows and display records directly within their modules. Existing button styles SHALL be reused. Permitted editors SHALL modify membership qualifications; included entitlement definitions SHALL be read-only in customer detail.
#### Scenario: Direct detail browsing
- **WHEN** a mobile user opens customer detail
- **THEN** contacts, memberships, entitlements and service records are accessible from their module rows; the triangle business filter action expands/collapses only filter controls without clearing conditions
#### Scenario: Permission-limited detail
- **WHEN** a reader cannot manage the customer or see a related task
- **THEN** no action or filter option exposes that protected capability or task

### Requirement: Consistent action and record presentation
Mobile and administrator interfaces SHALL use reusable primary, secondary and text action styles and consistent record typography and spacing. Clickable records SHALL show a navigation affordance and interaction feedback; read-only records SHALL NOT expose empty click handlers, navigation arrows or button semantics.
#### Scenario: Read-only membership alongside service links
- **WHEN** customer details show memberships, included entitlements and actual service records
- **THEN** all remain directly visible inside the respective modules, memberships and entitlements are static records, and authorized service links retain their arrow, feedback and destination

### Requirement: Clickable factual service records
Mobile service delivery records SHALL remain directly visible in the service module and clickable to a scoped detail containing related customer and authorized business links.
#### Scenario: Service navigation
- **WHEN** a permitted user opens a service record
- **THEN** the service and its permitted related links are readable, without granting hidden customer or business access

## REMOVED Requirements

### Requirement: Customer section buttons
**Reason**: User requested grouped rows.
**Migration**: Open each module from its labeled row.

## ADDED Requirements

### Requirement: Grouped Android customer archive
The Android customer header SHALL show savings below latest contact, keeping zero distinct from unknown. Only authorized contact management and dial shortcuts SHALL remain. Grouped summary rows SHALL replace section buttons and recent to-dos. Follow-up and service pages SHALL present dated records with counts and an authorized top-right add action. The task page SHALL offer authorized existing and new task links at top right.
#### Scenario: Narrow layout
- **WHEN** long labels or large fonts need more space
- **THEN** summaries and actions wrap without overlapping, and existing module content and navigation remain available
#### Scenario: Profile and enterprise contacts
- **WHEN** an authorized user opens an enterprise customer
- **THEN** separate 客户资料 and 企业联系人 rows lead to existing details, with editing and contact creation subject to their original permissions
#### Scenario: Membership qualifications
- **WHEN** a customer detail opens
- **THEN** one 会员资格 row opens qualifications, corresponding entitlements and 商城会员 together, preserving modification, linking, banquet history and service records
#### Scenario: Excel orders
- **WHEN** a user opens orders
- **THEN** only authorized Excel imports associated with that customer are shown, with contact restrictions applied and missing permission distinct from no orders

#### Scenario: Reimport a linked Excel workbook
- **WHEN** the administrator imports a workbook again with unchanged customer, member and order identities
- **THEN** each uniquely matched customer retains the same orders and savings without duplicate rows or replacing an existing membership, and unmatched identities remain available for review

#### Scenario: Existing member identity differs
- **WHEN** a customer already has a different mall member or identification is ambiguous
- **THEN** the import records the row for review without replacing that binding or assigning the order to that customer

### Requirement: Pending callbacks and optional follow-up files
The main filter row SHALL offer only 全部客户, 我的客户, 今日跟进 and 待回访. Selecting a pending customer SHALL present a bottom menu for the corresponding reminder. The full write action SHALL accept optional attachments and an optional new reminder, retaining author, history and revision checks.
#### Scenario: Complete and record
- **WHEN** the author chooses 完成回访并记录 and saves a follow-up without another reminder
- **THEN** one actual follow-up is linked to the original plan and that plan leaves the pending list
#### Scenario: Multiple reminders or cancellation
- **WHEN** more than one plan exists or an author cancels a reminder
- **THEN** each plan is individually selectable and only the selected reminder is removed after confirmation, preserving history
#### Scenario: Invalid attachment
- **WHEN** any file in the follow-up submission is invalid
- **THEN** the submission rolls back without closing the plan or saving partial data and contract upload rules are unchanged
