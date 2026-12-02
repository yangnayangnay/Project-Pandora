## MODIFIED Requirements
### Requirement: Readable company calendar view controls
Company month/week/day controls SHALL explicitly display the complete Chinese labels “月视图”, “周视图” and “日视图” on one line at the existing font scale. Adjacent CRM and task-detail actions SHALL retain their labels and accessible touch targets. The header SHALL reflow actions below when space is insufficient. Labels SHALL NOT be removed, blank, ellipsized or reduced in font size to fit.
#### Scenario: Narrow screen or enlarged font
- **WHEN** the company header cannot fit its three view labels and two actions on one row
- **THEN** complete labels stay visible on the first row and actions reflow below with at least 48dp touch targets, without clipping or overlap
#### Scenario: Actual label and switching regression
- **WHEN** company tabs are initialized or remeasured
- **THEN** each rendered label equals its expected nonempty Chinese text, remains visible, and selecting it opens the corresponding month, week or day view
#### Scenario: View switching after reflow
- **WHEN** a user selects any view tab after header reflow
- **THEN** the corresponding month, week or day view opens and the existing CRM and task-detail actions remain available

## ADDED Requirements
### Requirement: Intrinsic single-line calendar date actions
Mobile item, task and personnel-log calendars SHALL display “今天” completely on one line with intrinsic width and height and at least 48dp touch targets. Shared date headers SHALL reflow the date and actions when their measured text cannot fit, preserving font size, date navigation and today selection.
#### Scenario: Font and padding changes
- **WHEN** font scale grows or shared button padding changes
- **THEN** “今天” grows to fit its actual text and padding without wrapping, clipping or ellipsis, and activating it selects the current date
### Requirement: Explicit company and log action emphasis
Company CRM/task-detail entry buttons and the log directory button SHALL reuse the existing brown filled action style. The log filter SHALL reuse the shared light-surface dark-text secondary style and triangle/count states, retaining theme adaptation and existing behavior.
#### Scenario: Directory and filter together
- **WHEN** a user opens the log page
- **THEN** the directory uses brown fill with white text and the filter uses the same secondary surface and text colors as other filters, with consistent spacing
