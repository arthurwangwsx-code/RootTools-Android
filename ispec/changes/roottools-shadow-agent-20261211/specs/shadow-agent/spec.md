## ADDED Requirements

### Requirement: Explicit session fencing
All Controller instances MUST serialize shadow mutations and capture. Supplied malformed or mismatched session UUIDs MUST refuse before privileged dispatch, including START. Legacy null identity MUST retain local behavior without claiming fencing.

#### Scenario: A queued action targets an old session
- **WHEN** another operation replaces the display before the queued action acquires the shared gate
- **THEN** the action is rejected without privileged input dispatch

### Requirement: Clipboard preservation
Concurrent text requests MUST serialize paste transactions. Read failure MUST not publish; cancellation MUST release the transaction and restore only an observed owned clip. No clipboard privacy protection may be disabled.

#### Scenario: A background caller cannot read the existing clipboard
- **WHEN** the read fails or null is ambiguous without a focused owner window
- **THEN** text returns an explicit failure without publishing or clearing the user clipboard

### Requirement: Truthful lifecycle and evidence
Unknown legacy startup scripts MUST be preserved and block automatic boot changes. An unconfirmed daemon MUST not be signalled by guessed identity or replaced by socket removal. Local tests MUST remain distinct from physical acceptance.

#### Scenario: A legacy script includes additional user steps
- **WHEN** boot configuration is requested while that legacy path exists
- **THEN** RootTools refuses before changing either script and retains the original bytes
