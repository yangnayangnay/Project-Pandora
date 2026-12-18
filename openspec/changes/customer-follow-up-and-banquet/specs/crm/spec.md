## ADDED Requirements

### Requirement: Mobile customer service overview
The Android archive SHALL reuse existing themed controls and readable, directly visible records, provide section jumps, recent and next contact, dial, follow-up and task actions, show authorized fulfillment history, and retain non-hierarchical contacts. The directory SHALL support nickname search, scope, contact plan, inactivity, membership and linkage filters with reminders and traceable counts.

#### Scenario: Handoff and filtering
- **WHEN** two employees serve the same customer and one schedules a follow-up
- **THEN** the permitted colleague sees the actual author and the earliest unfinished contact, can find the client via filters, and cannot read unauthorized contact or task data

#### Scenario: Reviewed customer data
- **WHEN** an editor saves optional preferences and administrator-maintained tags
- **THEN** labels remain available for filtering and protected fields remain scoped to contact access

### Requirement: Banquet-only entitlement section
Customer-facing entitlement summaries SHALL show only one banquet allowing the member to invite ten guests. Usage SHALL be binary and independent of savings, orders and returned merchandise. Missing or unlinked membership data SHALL NOT imply non-use or eligibility. Authorized corrections SHALL be revision checked and auditable, with historical service and catalog data preserved.

#### Scenario: Record an actual banquet
- **WHEN** an editor records a banquet as used after actual service
- **THEN** its usage changes once, stale changes fail, and the saved amount, order amounts and merchandise remain unchanged

#### Scenario: No confirmed status
- **WHEN** an account does not have a confirmed usage value
- **THEN** only a verification prompt is offered and the record does not enter the unused filter

### Requirement: Scoped customer timeline
The system SHALL record the authenticated staff member, actual time, channel, content, optional outcome, contact, attachments and next plan. Only a current editor or assigned collaborator MAY add records. Only their author with current permission MAY change a record. History SHALL survive staff changes. Related tasks SHALL maintain independent scope and approvals.

#### Scenario: Save and complete a plan
- **WHEN** a contributor records a past contact with a future plan and later completes it
- **THEN** the next reminder reflects remaining open plans, actual communication times order the timeline and revisions retain changes

#### Scenario: Unauthorized or stale edits
- **WHEN** another user, a stale revision or an unrelated contact or task is submitted
- **THEN** no partial mutation, attachment disclosure or task authorization occurs

#### Scenario: Task preparation
- **WHEN** an editor prepares a task alongside a follow-up
- **THEN** the original approval flow controls effective linking, with failed submissions rolling back the follow-up
