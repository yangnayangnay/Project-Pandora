## ADDED Requirements
### Requirement: Reserved width for company view navigation
When company view tabs and entry actions share one row, the header SHALL reserve explicit positive width for the complete tab labels and bound the action container to its measured natural width. A wrap-content action container SHALL NOT consume tab space during final parent measurement. Repeated width changes SHALL preserve labels and switch between inline and stacked layouts without blank tabs.
#### Scenario: Wide header with expanding actions
- **WHEN** the measured labels and actions fit on one row but the action container would otherwise expand to all available width
- **THEN** the tabs retain their reserved width and all three normal-size labels remain visible alongside the bounded actions
#### Scenario: Whole-page repeated layout
- **WHEN** the company page is measured at narrow, wide and narrow widths on the same view instance
- **THEN** tab bounds stay positive inside the page, complete Chinese labels remain present, and both entry actions retain their original navigation
