## ADDED Requirements
### Requirement: Available and recoverable CRM connection
The deployed backend serving the configured client endpoint SHALL include CRM routes and additive schema initialization. Missing APIs, authentication errors and permissions SHALL be distinguished from empty data, with a retry action and no false successful state. Failed initialization SHALL NOT expose create actions or stale data as current.
#### Scenario: Old backend
- **WHEN** the configured server lacks CRM routes
- **THEN** the client explains service availability and preserves retry rather than displaying an unexplained generic error
#### Scenario: Transactional backend initialization
- **WHEN** authenticated administrator and employee clients request metadata from the actual proxied service
- **THEN** metadata and personnel return successfully with role-appropriate create and grant actions, without direct reads of service proxy instance fields
#### Scenario: Recovery
- **WHEN** initialization subsequently succeeds
- **THEN** the selected page loads and its permitted actions become available
### Requirement: Consistent spaced mobile actions
The CRM action row SHALL maintain at least 8dp spacing between visible buttons. Log filter and directory actions SHALL have equal widths and heights with at least 8dp spacing. Touch targets SHALL be at least 48dp, and narrow screens or large fonts SHALL NOT clip the actions or overlap the page title.
#### Scenario: Large text toolbar
- **WHEN** log filter text includes an active count or the font is enlarged
- **THEN** filter and directory remain equally sized and spaced, with wrapping as necessary
