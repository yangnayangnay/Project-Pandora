## ADDED Requirements

### Requirement: Customer archive mall membership

The system SHALL retain local mall records by source and stable member identifier, including members without customers. Only a customer archive SHALL expose a membership lookup and explicit link action to permitted editors. Customer archives SHALL display available nickname, expiry, savings and banquet use without inferring missing values. No external synchronization or automatic matching SHALL be implied.

#### Scenario: Two members share a real name
- **WHEN** an authorized editor searches using a name in a member remark
- **THEN** the candidates expose distinct identifiers for manual confirmation and only the chosen record is linked
- **AND** concurrent, stale or unauthorized attempts cannot overwrite that relationship

### Requirement: Combined customer and mall workbook

Export SHALL cover the union of permitted customer archives and local mall members without double counting linked records. The original 20 field positions SHALL be retained with customer remarks in D and association state added in U. The app SHALL report counts per state and the number of authorized orders.

#### Scenario: Three sources with different order counts
- **WHEN** export includes a linked pair with two orders, one unlinked member and one customer without a member
- **THEN** it writes one row per visible order and one for each remaining record, and counts each person once
- **AND** nicknames populate the username, customer remarks contain the available name and notes, and shipment data comes from actual orders

#### Scenario: Scoped records
- **WHEN** contact or order access is absent or a customer is outside the permitted scope
- **THEN** protected fields stay hidden and linked accounts cannot reappear as unlinked members

#### Scenario: Export while a list filter is active
- **WHEN** a user chooses the full export in the Android customer archive
- **THEN** the request omits the list filters and includes the entire permitted scope
- **AND** clients passing explicit customer filters to the existing endpoint can still narrow the result

#### Scenario: Permission transition on association
- **WHEN** a previously unlinked member is attached to a customer
- **THEN** independent member grants no longer expose orders or recipient details
- **AND** order access follows the customer order grant and recipient details additionally require customer contact access
