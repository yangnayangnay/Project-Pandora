## MODIFIED Requirements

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

## ADDED Requirements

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
