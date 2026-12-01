## ADDED Requirements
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
