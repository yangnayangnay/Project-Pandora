## ADDED Requirements
### Requirement: Readable themed CRM records
Mobile CRM records and web employee cards SHALL separate primary names from secondary identifiers and organization details, use opaque theme-aware content surfaces and retain the existing warm theme. Search and filtering SHALL be collapsible, show active condition counts and support reset. Employee queries SHALL refresh organization choices as well as results. Main and secondary actions SHALL have distinct visual emphasis and preserve the existing minimum touch targets and spacing.
#### Scenario: Photo and dark themes
- **WHEN** a background photo or dark theme is active
- **THEN** record names and secondary text remain readable against opaque theme surfaces with at least 4.5:1 contrast for normal text
#### Scenario: Enlarged search panel
- **WHEN** text is enlarged or the viewport is narrow
- **THEN** search controls remain reachable through scrolling or wrapping and do not obscure the record list
### Requirement: Explicit reusable demonstration records
Demonstration records SHALL be clearly labeled, reuse existing employees, retain all existing records and use independent contract authorization. Repeating the fill operation SHALL NOT duplicate records. Unconfirmed external synchronization, revenue and automatic entitlement deduction SHALL remain disabled.
#### Scenario: Repeated fill
- **WHEN** the authorized demonstration fill is executed a second time
- **THEN** it preserves existing data and yields the same sample records without duplicate customers, relationships or grants
