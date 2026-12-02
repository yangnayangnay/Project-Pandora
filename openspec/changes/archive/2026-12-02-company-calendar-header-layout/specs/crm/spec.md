## ADDED Requirements
### Requirement: Readable company calendar view controls
Company month/week/day view labels SHALL remain complete single-line text at the existing font scale. Adjacent CRM and task-detail actions SHALL retain their labels and accessible touch targets. The header SHALL measure its actual content and reflow actions below the tabs when space is insufficient, without changing navigation behavior.
#### Scenario: Narrow screen or enlarged font
- **WHEN** the company header cannot fit its three view labels and two actions on one row
- **THEN** the view tabs remain on the first row with at least 48dp touch targets and actions reflow below without clipping, overlap or reduced text size
#### Scenario: View switching after reflow
- **WHEN** a user selects any view tab after header reflow
- **THEN** the corresponding month, week or day view opens and the existing CRM and task-detail actions remain available
