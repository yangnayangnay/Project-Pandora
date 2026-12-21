## ADDED Requirements
### Requirement: Consolidated customer archive controls
The mobile customer archive SHALL expose customer range and follow-up status only inside its filter panel, retain each unique existing condition and apply selections automatically. Responsible-person candidates SHALL include visible customer owners and collaborators independently of follow-up history. Reset and statistics SHALL share the existing filled button style and one equal-width action row.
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

## MODIFIED Requirements
### Requirement: Customer birthday calendar
Customer birthdays SHALL record the selected Gregorian or lunar calendar. New calendar-aware picker values SHALL retain their real date with an explicit SOLAR basis, while historical CALENDAR values retain their entered month and day. Saving, editing, details and birthday summaries SHALL preserve the chosen calendar without rewriting legacy dates.
#### Scenario: Birthday calendar selection
- **WHEN** a user records a customer birthday
- **THEN** the selected calendar type is saved and shown with the date

### Requirement: Persistent automatic search and reusable filter controls
CRM, log and task search SHALL remain accessible with collapsed filters. Filter toggles SHALL share triangle direction, active condition counts and state descriptions; reset SHALL use text emphasis except the customer archive, where reset and statistics SHALL use the same filled action style. Text filtering SHALL update automatically, with debounce for remote requests, and selections SHALL update immediately. Returning from a related record SHALL preserve conditions and reading position; reset SHALL intentionally clear them.
#### Scenario: Log input changes
- **WHEN** a user types rapidly or changes the date range
- **THEN** no separate search button is required and stale results cannot replace the latest matching query
#### Scenario: Collapsed filters and return
- **WHEN** a user collapses filters, opens a record and returns
- **THEN** the search term, selected conditions and reading position remain available without changing the original authorized record scope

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
