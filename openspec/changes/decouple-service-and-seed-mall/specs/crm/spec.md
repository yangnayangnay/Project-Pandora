## MODIFIED Requirements

### Requirement: Clickable factual service records
Service records SHALL remain directly visible and clickable within customer scope. Forms and responses SHALL omit business associations, including reverse business detail links. Existing service facts SHALL survive disassociation. Employee history SHALL include only services recorded by that employee within the reader's customer scope.

#### Scenario: Service navigation
- **WHEN** a customer with a previously business-linked service is opened after migration
- **THEN** the service retains its customer, date, fulfillment, qualification and entitlement details without a business link
- **AND** users lacking customer access cannot open it through former business participation

#### Scenario: Service creation
- **WHEN** an editor submits a service for a permitted customer
- **THEN** the service saves without a business and an explicit nonempty business identifier is rejected

## ADDED Requirements

### Requirement: Explicit mall export demonstration
An operator SHALL explicitly seed synthetic members and orders against stable demonstration identifiers only, retain all other records, and respect separate order and contact permissions. A second execution SHALL NOT create duplicates or replace existing links.

#### Scenario: Verify the workbook
- **WHEN** an authorized full export runs after the demonstration fill
- **THEN** linked, mall-only and customer-only rows remain distinct and each visible order has its own row, with nickname in B, name in D, numeric savings in E and association in U
- **AND** profile screen permissions remain independent

### Requirement: Responsibility based workbook visibility
The export SHALL include the full order, shipping and remark fields of all active customers and unlinked members for approved founders. Other users SHALL only export customers they own or co-manage, including their orders. Independent grants SHALL NOT expand this scope. Direct profile and order viewing SHALL retain their existing checks.

#### Scenario: Full and restricted exports
- **WHEN** a founder, a collaborator and an unrelated reader export the same dataset
- **THEN** only the founder receives unlinked members, the collaborator receives the shared customer's complete rows and the unrelated reader receives none of those rows
- **AND** a forged owner filter cannot extend export scope
