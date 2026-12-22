## ADDED Requirements
### Requirement: Idempotent contract expiry notifications
During the calendar-month expiry window, the server SHALL notify active administrators, active founders and the active employee named on the contract. Other authorized readers SHALL NOT receive this event. Each contract/deadline/recipient combination SHALL be created once. The notification SHALL participate in unread/read/preference flows and expose only the contract name, employee and expiry date. Existing access checks SHALL guard any contract destination.
#### Scenario: Repeated scans and edits
- **WHEN** scans repeat or unrelated contract details change
- **THEN** the same recipient receives no duplicate event and an already-read event remains read
#### Scenario: Deadline or recipient invalidation
- **WHEN** the contract deadline changes, becomes absent, the employee leaves, or a recipient no longer qualifies
- **THEN** obsolete reminders stop appearing and stop contributing to unread counts while historical notification rows are retained
