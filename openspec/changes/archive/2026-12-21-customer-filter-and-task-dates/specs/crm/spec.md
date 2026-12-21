## ADDED Requirements
### Requirement: Customer filter controls without author or day settings
The customer archive filter SHALL NOT expose 按跟进员工筛选 or 筛选天数. Restoring a prior screen SHALL discard those removed conditions. Existing inactivity and membership-expiry classifications SHALL use the established 30-day thresholds. Responsible-person filtering, statistics and timeline author/channel filtering SHALL remain available.
#### Scenario: Restore old filters
- **WHEN** a customer screen restores state containing a follow-up author and custom day limits
- **THEN** neither hidden author filtering nor custom day limits apply, and no removed control is displayed

### Requirement: Readable related-task timestamps
The existing-task selector and draft-task cards SHALL format task timestamps through the shared local-date utility at minute precision, removing serialization separators, fractional seconds and timezone suffixes from visible labels while preserving their local-time meaning.
#### Scenario: Offset timestamp
- **WHEN** a task time arrives as an ISO timestamp with an offset and fractional seconds
- **THEN** the card displays the corresponding local date and minute without raw T, fractional-second or offset markers

## MODIFIED Requirements
### Requirement: Consolidated customer archive controls
The mobile customer archive SHALL expose customer range and follow-up status only inside its filter panel, retain customer-type, responsible-person, range/status and sorting conditions without author or custom-day controls and apply selections automatically. Responsible-person candidates SHALL include visible customer owners and collaborators independently of follow-up history. Reset and statistics SHALL share the existing filled button style and one equal-width action row.
#### Scenario: Customer without follow-up
- **WHEN** a visible customer has assigned responsible people but no follow-up
- **THEN** its responsible people remain selectable and the filter does not widen customer access
