## ADDED Requirements
### Requirement: Complete date-driven business calendar
The business month calendar SHALL display every week without clipping. Selecting a date SHALL update the selected date and the business list below without opening a dialog. Business entries SHALL open details, and overflow SHALL use the task-calendar record popup. Continuous businesses SHALL render as continuous bars within each week, with continuation across weeks. Visible calendar controls and business enums SHALL use Chinese.
#### Scenario: Six-week month
- **WHEN** the visible month occupies six calendar weeks with enlarged text
- **THEN** all dates remain reachable and the business list shows only the selected date's scoped records
### Requirement: Readable customer and employee business detail sections
Customer and employee archive cards SHALL use the theme's white light-mode content surface. Their associated businesses SHALL retain business type colors and support related-customer, task and time filters within authorized records. Customer detail SHALL prioritize key facts, group secondary information and expose membership and entitlement entry actions to permitted editors.
#### Scenario: Permission-limited detail
- **WHEN** a reader cannot manage the customer or see a related task
- **THEN** no entry action or filter option exposes that protected capability or task
