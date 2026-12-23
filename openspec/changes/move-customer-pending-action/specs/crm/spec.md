## MODIFIED Requirements

### Requirement: Pending callbacks and optional follow-up files
The Android customer archive SHALL offer the existing pending callback mode as 未回访 in the action row, excluding it from the range/status dropdown. Other choices including 全部客户, 我的客户 and 今日跟进 SHALL remain inside the panel. Selecting a pending customer SHALL present a bottom menu for the corresponding reminder. The full write action SHALL accept optional attachments and an optional new reminder, retaining author, history and revision checks.
#### Scenario: Complete and record
- **WHEN** the author chooses 完成回访并记录 and saves a follow-up without another reminder
- **THEN** one actual follow-up is linked to the original plan and that plan leaves the pending list
#### Scenario: Multiple reminders or cancellation
- **WHEN** more than one plan exists or an author cancels a reminder
- **THEN** each plan is individually selectable and only the selected reminder is removed after confirmation, preserving history
#### Scenario: Invalid attachment
- **WHEN** any file in the follow-up submission is invalid
- **THEN** the submission rolls back without closing the plan or saving partial data and contract upload rules are unchanged
#### Scenario: Toggle pending callbacks
- **WHEN** the user taps 未回访
- **THEN** the existing pending mode applies immediately with other independent conditions intact, and tapping again returns to 全部客户
#### Scenario: Switch scope
- **WHEN** a pending filter is restored, reset or replaced with another range
- **THEN** its selection indicator and active filter count follow the same mode

### Requirement: Consolidated customer archive controls
The mobile customer archive SHALL expose customer range and follow-up status inside its filter panel except for the pending callback action, retain customer-type, responsible-person, range/status and sorting conditions without author or custom-day controls and apply selections automatically. Responsible-person candidates SHALL include visible customer owners and collaborators independently of follow-up history. Reset and statistics SHALL share the existing filled button style and one equal-width action row.
#### Scenario: Customer without follow-up
- **WHEN** a visible customer has assigned responsible people but no follow-up
- **THEN** its responsible people remain selectable and the filter does not widen customer access
#### Scenario: Archive action row
- **WHEN** the panel is expanded or collapsed
- **THEN** 筛选, 未回访 and the authorized 新增 share one equal-width row with matching filled styles for 未回访 and 新增, allowing label wrapping for larger fonts
