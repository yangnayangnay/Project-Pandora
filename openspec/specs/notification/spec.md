# notification Specification

## Purpose
通知能力支持应用内消息的推送与展示，包括通知偏好、既有接收与保活机制、日志评论和合同到期提醒。合同提醒按确认的自然月窗口和接收人去重，失效后撤回且保留历史，不扩大合同私密资料的阅读权限。

## Requirements

### Requirement: In-App Notification
The system SHALL support in-app notifications for task and log events.

#### Scenario: Receive notification
GIVEN a user has pending notifications
WHEN the notification is triggered
THEN the notification is displayed in the app

### Requirement: Notification Preference
The system SHALL allow users to configure notification preferences.

#### Scenario: Toggle notification preference
GIVEN a user opens notification settings
WHEN they toggle a preference switch
THEN the preference is saved and applied

### Requirement: Polling Mechanism
The system SHALL poll for new notifications every 15 minutes.

#### Scenario: Background polling
GIVEN the app is running in background
WHEN 15 minutes have passed
THEN the app polls for new notifications

### Requirement: Screen-Off Notification
The system SHALL support screen-off notification keep-alive.

#### Scenario: Screen-off notification
GIVEN the device screen is off
WHEN a notification is received
THEN the notification is displayed and kept alive

### Requirement: Log Comment Notification
The system SHALL notify users about log comments.

#### Scenario: Log comment notification
GIVEN a user receives a comment on their log
WHEN the comment is posted
THEN a notification is generated

### Requirement: Idempotent contract expiry notifications
During the calendar-month expiry window, the server SHALL notify active administrators, active founders and the active employee named on the contract. Other authorized readers SHALL NOT receive this event. Each contract/deadline/recipient combination SHALL be created once. The notification SHALL participate in unread/read/preference flows and expose only the contract name, employee and expiry date. Existing access checks SHALL guard any contract destination.
#### Scenario: Repeated scans and edits
- **WHEN** scans repeat or unrelated contract details change
- **THEN** the same recipient receives no duplicate event and an already-read event remains read
#### Scenario: Deadline or recipient invalidation
- **WHEN** the contract deadline changes, becomes absent, the employee leaves, or a recipient no longer qualifies
- **THEN** obsolete reminders stop appearing and stop contributing to unread counts while historical notification rows are retained
