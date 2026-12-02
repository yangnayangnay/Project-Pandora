## ADDED Requirements
### Requirement: Consistent action and record presentation
Mobile and administrator interfaces SHALL use reusable primary, secondary and text action styles and consistent record typography and spacing. Clickable records SHALL show a navigation affordance and interaction feedback; read-only records SHALL NOT expose empty click handlers, navigation arrows or button semantics.
#### Scenario: Read-only membership alongside service links
- **WHEN** customer details show memberships, included entitlements and actual service records
- **THEN** all remain directly visible, memberships and entitlements are static records, and authorized service links retain their arrow, feedback and destination
### Requirement: Complete Chinese CRM navigation
Visible controls and state labels SHALL use Chinese. CRM tabs SHALL avoid unnecessary horizontal scrolling when labels fit; narrow administrator layouts SHALL wrap labels without hiding tabs behind navigation arrows.
#### Scenario: Complete section labels
- **WHEN** CRM sections are shown at normal mobile text size or in a narrow administrator viewport
- **THEN** mobile labels use compact spacing to fit where possible, and administrator labels wrap with all sections still directly accessible in Chinese
### Requirement: Persistent automatic search and reusable filter controls
CRM, log and task search SHALL remain accessible with collapsed filters. Filter toggles SHALL share triangle direction, active condition counts and state descriptions; reset SHALL use text emphasis. Text filtering SHALL update automatically, with debounce for remote requests, and selections SHALL update immediately. Returning from a related record SHALL preserve conditions and reading position; reset SHALL intentionally clear them.
#### Scenario: Log input changes
- **WHEN** a user types rapidly or changes the date range
- **THEN** no separate search button is required and stale results cannot replace the latest matching query
#### Scenario: Collapsed filters and return
- **WHEN** a user collapses filters, opens a record and returns
- **THEN** the search term, selected conditions and reading position remain available without changing the original authorized record scope
