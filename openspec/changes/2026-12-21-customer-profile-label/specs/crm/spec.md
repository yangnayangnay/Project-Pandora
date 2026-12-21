## MODIFIED Requirements

### Requirement: Grouped Android customer archive
The Android customer header SHALL show savings below latest contact, keeping zero distinct from unknown. Only authorized contact management and dial shortcuts SHALL remain. Grouped summary rows SHALL replace section buttons and recent to-dos. The follow-up entry SHALL show the visible record count in the same format as services, including zero, without a content preview. Follow-up and service pages SHALL present dated records with counts and an authorized top-right add action. The task page SHALL offer authorized existing and new task links at top right.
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
