# Shadow Agent owner contract

## Requirement: explicit session fencing
All Controller instances MUST serialize shadow mutations/capture. A supplied malformed or mismatched session UUID MUST refuse before privileged dispatch, including START. Legacy null identity MUST preserve existing local behavior without claiming the fenced guarantee.

## Requirement: clipboard preservation
Concurrent text requests MUST not publish over each other during paste. Read failure MUST not publish; cancellation MUST release the transaction and best-effort restore only an owned clip. Another application's observed replacement MUST remain intact. No clipboard privacy protection may be disabled.

## Requirement: truthful lifecycle
Unknown legacy startup scripts MUST be preserved and block automatic boot changes. An unconfirmed or mismatched daemon MUST not be signalled by guessed identity or replaced through socket removal. Unit/build acceptance MUST remain distinct from physical/network/reboot acceptance.
