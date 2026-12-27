# Priority fix regression tests

This suite compiles selected production classes into a separate Android instrumentation APK. It requires JDK 17, Android SDK platform 36 and build tools 36.0.0. No third-party test libraries are required.

Run from the repository root in PowerShell:

```powershell
./tests/regression/run.ps1 -Sdk '<Android SDK path>' -JavaHome '<JDK path>' -Serial '<adb device serial>' -Adb '<adb executable path>'
```

Omit `-Serial` to build only. `-Adb` defaults to `adb` on PATH. Each run creates an isolated output directory under `app/build/regression`. Device runs install the test package `org.televip.regression`, execute the suite, save `result.txt` and uninstall the test package. The suite uses its own application data; it does not read Telegram messages or log out Telegram accounts.

The manual **Android regression** workflow runs the same suite on an isolated Android 16 emulator. It has read-only repository access, no production signing environment, and no Telegram account. The suite exercises startup retry, read receipt bounds, ambiguous invites, archive cleanup and cancellation, account changes during history cleanup, and optional formatter arguments. Emulator results do not verify LSPosed injection or live Telegram behavior on a phone.

## Coverage

Thirteen groups cover:

1. Message ID parsing, including empty input, signs and overflow.
2. One-shot read permits: request identity, connection identity, expiration, concurrency and bounded capacity.
3. Child switch persistence and initialization when only one child is enabled.
4. Gregorian dates and yesterday labels across month boundaries.
5. Background worker survival after an injected exception.
6. Real Android SQLite: version 1 migration into an isolated legacy table, account and dialog separation, repeated edit versions, logout revocation, late writes, persisted cleanup after reopening and contained SQL failure.
7. Telegram storage boundary resource disposal on success, empty results and injected failure; disabled-switch behavior.
8. Hook initialization with missing targets, partial failure and retry, concurrent duplicate prevention, independent menu state reset, phone masking limited to the owning display scope, private/group/channel swipe behavior and Calendar time formatting.
9. Telegram settings row and personal info adapter renaming, rejection of ambiguous or incompatible signatures; Android 16 style switch click callbacks, accessibility state, touch targets and light/dark LTR/RTL drawing.

10. Platform dialog callback protection: successful callbacks run once, failures are logged, and positive/negative/neutral button dispatch does not crash the UI.

11. Media scheduler selection across instance/staticized layouts, rejection of wrong returns/argument order/ambiguous targets, strict ad-response reader types, disabled/null/already-empty response behavior, and media path identity isolation. Empty ad responses are also tested without a usable no-argument constructor: inherited lists are initialized, each allocation owns its lists, static/unrelated fields remain unchanged, normal constructor behavior is preserved and abstract/unsupported collection types are rejected. These selectors also run on the JVM and Android.

Database tests use real Android SQLite. Telegram storage wrappers are controlled fakes for error injection and resource checks. Hook installation, real network callbacks and Telegram UI interactions require separate device verification.

The initialization and swipe tests use the production reflection helpers and feature callback with a fake interceptor installer and synthetic chat objects. They verify callback behavior and installation bookkeeping; the actual API 102 interceptor and Telegram field mappings are checked on the installed module separately.

12. Startup failure recovery using production MainHook/BootstrapRequests against a controlled host: three bounded retries, ordinary request release and selective fallback; known read/typing/story/status classification, normal/timestamp response completion, peer/field/response faults, visible degradation, one-shot permits, switch off/on behavior, nested/exceptional TTL restoration, save-button gating and account checks that do not wait for a held database write lock.

The new failure tests deliberately leave the main privacy feature hook unavailable to exercise the permanent bootstrap fallback. Protocol classes, native dispatcher and feature initialization are controlled fakes; tests do not send network traffic from Telegram or alter its messages. Temporary media restoration tests exercise the production scope helper; real one-time media remains a separate end-to-end check.

13. Upstream 1.5 adaptations: the production edit-history hook and real module SQLite run against a controlled host queue. Cases cover offline/group and channel edits, account/dialog separation, live edits without an edit flag, unedited/no-op/missing-cache loads, disabled recording, old-text capture before the host overwrite, and cursor/buffer disposal. Typed story-list filtering covers existing items, indexed/bulk insertion, final instance fields, idempotence, unrelated upload lists and rejection before partial replacement. Host message decoding remains a controlled boundary; real remote edits still require disposable Telegram content.

14. Profile render scope: primary versus hidden overlay selection, stale/duplicate numeric ID removal, nested profile updates, callback-failure cleanup, unrelated-view preservation and thread isolation. Final text drawing, gradient-layer behavior, centring and Downloads/search transitions still require actual Telegram UI checks.

The 13.2 adaptation extends group 13 with the actual reordered storage prototype `(int, int, int, long, long, messages_Messages, boolean)` for live and offline edits. The suite now reports 2716 assertions. This checks production capture/SQLite behavior against controlled host storage; it does not send remote edits.

## Device verification

For the priority fix build, confirm the TeleVip entry opens from Telegram settings and check startup logs for installed history, deletion and ghost mode hooks.

Use disposable messages between your own accounts for functional checks:

- With hidden read receipts enabled, opening an incoming message should not mark it read for the sender. If mark after sending is enabled, sending a reply should mark the intended conversation read.
- A message deleted remotely should remain visible when anti-delete is enabled. Your own local delete should still work. With anti-delete disabled, remote deletion should follow Telegram's normal behavior.
- Edit a text message from A to B to A. Its history should retain both previous versions. Messages in other chats or accounts must not share history, even if their message IDs match.
- If testing logout cleanup, use a disposable account. Logging out must remove only that account's new history. The unassigned legacy backup remains isolated and is never displayed.
- Invalid message ID input must show a validation message without crashing.

Passing the suite confirms these isolated regression cases; it does not certify every TeleVip feature or replace the functional checks above.

15. Independent local features: actual module SQLite, account/dialog/topic boundaries, monotonic reading watermark versus scroll, reopen persistence, logout generations and persisted cleanup, production serialized-row capture and TTL exclusion, Unicode JSON round trips, current-account-only merge, atomic failure rollback, duplicate/tombstone/clear-cutoff behavior, payload/total storage limits without eviction and failed-output preservation. Also tests search matching and nested/failing/thread-isolated permission-field restoration. UI/SAF and real host decoding remain device gates.

16. Default mute: production request/delegate wrapper with isolated host/native-action fixtures. Successful joins, requested-channel matching, error and web-challenge exclusion, ordinary/timestamp callback preservation, once-only application, existing versus first bot conversation, human /start exclusion, account changes and cursor cleanup. No bot command or network request is sent by the suite. Real join approval/invitation delivery requires separate server fixtures.

The 3.6.20 isolated suite reports 16 groups / 2814 assertions on the connected Android 16 test device. It does not execute a real bot start or remote peer deletion.

Device-discovered history repair: compile the production MessageObject wrapper, reject dependence on an absent zero-argument decoder, exercise the history menu, and invoke the production capture from the controlled native queue body rather than assuming the public enqueue wrapper remains on every live-edit path. Ordinary/grouped layouts pass 16 groups / 2818 assertions.

Local optimistic edits now exercise the production ArrayList queue-write hook and regular-versus-scheduled mode guard; duplicate adjacent snapshots are suppressed without discarding A/B/A reversions. Current suite: 16 groups / 2822 assertions.

The 26.11.12 suite compiles production ArchiveUi/ReadTimeMenu and adds deterministic local-state revocation/failure tests, real platform read-time request/dialog coordination (including a 30-second timeout), and four legacy-serializer conversion cases. These operate only in org.televip.regression with synthetic data; they do not log out a real account or contact Telegram servers.

The additional translation group exercises ordered multi-segment responses and malformed/empty JSON rejection through the production parser. MainHook startup uses a native-init fixture because the isolated package has no Telegram DEX; the actual native_init signature is enforced by TelegramExtrasAudit against the authenticated Play APK.
