## ADDED Requirements
### Requirement: Direct dropdown editing and reusable relationship selection
Mobile customer type, membership, entitlement, business type and status fields SHALL open anchored dropdowns. Selection SHALL update that field without redundant choose buttons. Relationship selectors SHALL use full pages with existing search/filter controls and styling. Business/customer filters and editors SHALL reuse the same personnel picker.
#### Scenario: Membership field change
- **WHEN** the user taps a membership field and chooses an option
- **THEN** its entitlement fields offer matching choices and the original form retains changes until saved
#### Scenario: Search related objects
- **WHEN** the user selects a related customer or task
- **THEN** customer type/owner or task time/assignee/status/tag filters apply within existing visibility; cancelling preserves the original selection
### Requirement: Clickable factual service records
Mobile service delivery records SHALL remain directly visible and clickable to a scoped detail containing related customer and authorized business links.
#### Scenario: Service navigation
- **WHEN** a permitted user opens a service record
- **THEN** the service and its permitted related links are readable, without granting hidden customer or business access
