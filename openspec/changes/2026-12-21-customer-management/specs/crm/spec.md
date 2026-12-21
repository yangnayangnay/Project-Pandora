## MODIFIED Requirements

### Requirement: Scoped access
The system SHALL allow active founders and web administrators to manage all active customers, contacts and orders. Other users retain scoped customer permissions, independent contact and order checks. Business data retains its existing access checks. Business identity labels SHALL NOT confer organization roles.
#### Scenario: Tampered identifier
- **WHEN** a user substitutes an inaccessible record ID or search filter
- **THEN** no restricted record or contact information is returned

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
- **THEN** founders can read all orders for that customer and other users see only authorized Excel imports, with contact restrictions applied and missing permission distinct from no orders

#### Scenario: Reimport a linked Excel workbook
- **WHEN** the administrator imports a workbook again with unchanged customer, member and order identities
- **THEN** each uniquely matched customer retains the same orders and savings without duplicate rows or replacing an existing membership, and unmatched identities remain available for review

#### Scenario: Existing member identity differs
- **WHEN** a customer already has a different mall member or identification is ambiguous
- **THEN** the import records the row for review without replacing that binding or assigning the order to that customer

### Requirement: Readable customer and employee business detail sections
Archive cards SHALL retain the theme's white light-mode surface without business navigation. Mobile customer details SHALL show grouped module rows and display records directly within their modules. Existing button styles SHALL be reused. Permitted editors SHALL modify membership qualifications; included entitlement definitions SHALL be read-only in customer detail.
#### Scenario: Direct detail browsing
- **WHEN** a mobile user opens customer detail
- **THEN** contacts, memberships, entitlements and service records are accessible from their module rows; business navigation is absent
#### Scenario: Permission-limited detail
- **WHEN** a reader cannot manage the customer or see a related task
- **THEN** no action or filter option exposes that protected capability or task

### Requirement: Clickable factual service records
Mobile service delivery records SHALL remain directly visible in the service module and clickable to a scoped detail containing related customer without business links.
#### Scenario: Service navigation
- **WHEN** a permitted user opens a service record
- **THEN** the service and its permitted related links are readable, without granting hidden customer or business access

### Requirement: Scoped relationship filters and business calendar
Customer queries SHALL support filtering by responsible person, including collaborators. Existing business filter APIs SHALL enforce the original scope, with calendar and relationship selectors retired from both clients.
#### Scenario: Scope of search
- **WHEN** an employee searches by responsible person
- **THEN** only customers already accessible to that employee are included

### Requirement: Direct dropdown editing and reusable relationship selection
Mobile customer type, membership, status and service-entry entitlement fields SHALL open anchored dropdowns. Customer membership forms SHALL show included entitlements read-only. Relationship selectors SHALL retain full-page existing search/filter controls and styling, and customer filters and editors SHALL reuse the same personnel picker.
#### Scenario: Membership field change
- **WHEN** the user chooses a qualification in a customer form
- **THEN** all its corresponding included entitlements are displayed without individual assignment controls, and changes remain in the form until saved
#### Scenario: Search related objects
- **WHEN** the user selects a related customer or task
- **THEN** customer type/owner or task time/assignee/status/tag filters apply within existing visibility; cancelling preserves the original selection

## ADDED Requirements

### Requirement: Administrator web customer management
Web login SHALL require an administrator. The web customer area SHALL provide founder-equivalent customer management, order access and export, and the only mall workbook import entry. Administrators SHALL be able to inspect each batch and review unmatched rows. Android founders SHALL have access to all customer orders. Only founders and administrators SHALL be able to archive customers with a current revision and audit trail.
#### Scenario: Restricted channels
- **WHEN** a non-administrator tries web login or a founder tries workbook import
- **THEN** access is denied and the existing app session is preserved
#### Scenario: Archive a customer
- **WHEN** a manager confirms deletion with the current revision
- **THEN** the customer disappears from live lists and direct access, historical data is retained, and stale or unauthorized deletion fails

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

## REMOVED Requirements

### Requirement: Complete date-driven business calendar
**Reason**: Both client entry points were retired at the user's request.
**Migration**: Retain previous records and scoped backend APIs. Redirect old web links to customer management.
