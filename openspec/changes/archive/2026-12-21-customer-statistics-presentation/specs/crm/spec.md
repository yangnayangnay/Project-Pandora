## ADDED Requirements
### Requirement: Hierarchical customer statistics presentation
The mobile customer statistics dialog SHALL retain its existing opening interaction and authorized source/counting rules. It SHALL emphasize customer total and follow-up record count above read-only detail groups for follow-up status, membership status and service outcomes. Every prior classification SHALL appear exactly once across totals and detail groups; overlapping classifications SHALL NOT be summed into a new total. The statistics button SHALL retain the shared filled style and equal-width placement beside reset, with a themed vector statistics icon.
#### Scenario: Open statistics
- **WHEN** a user opens customer statistics with current search, customer-type and responsible-person conditions
- **THEN** the original scope and counts remain unchanged, including zero values, and each detail count appears with its label under the corresponding group
#### Scenario: Narrow screen and large text
- **WHEN** available width or enlarged text prevents side-by-side summaries
- **THEN** the summary cards stack without hiding labels or digits, detail content scrolls and read-only values do not expose navigation actions
