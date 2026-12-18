## ADDED Requirements

### Requirement: Signed contract intake during employee account creation

The Web employee account creation form SHALL require an existing signed PDF, PNG or JPEG to be supplied for onboarding. The browser SHALL extract recognized contract data from PDF text or local OCR and allow the operator to review or complete the fields. The onboarding transaction SHALL associate the contract and its private attachment with the employee created by that transaction under the existing account creation authorization. Standalone account and contract APIs SHALL retain their authorization and request compatibility. Attachment previews SHALL use the existing contract read authorization.

#### Scenario: Create an account and archive its signed contract

- **WHEN** an authorized administrator uploads a readable agreement and submits verified account and contract information
- **THEN** the confirmed employee name and identity number are recorded on the associated agreement, the original is saved, and an authorized reader can preview the attachment from the agreement details

#### Scenario: Recognition or attachment failure

- **WHEN** OCR returns incomplete or ambiguous fields
- **THEN** the administrator can verify the original and fill or correct the fields before submission
- **AND** when server-side contract validation or attachment storage fails, the account and contract are rolled back
