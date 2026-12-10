# Task 3 report: VCF import and export workflow

Implemented the VCF workflow support and UI in `VCardWorkflowSupport.java`, `MainActivity.java`, and `AndroidManifest.xml`.

- Added OPEN_DOCUMENT and CREATE_DOCUMENT flows, with VCF stream reads/writes on the existing single-thread worker.
- Export uses every raw contact in the active source-account filter (or all accounts), with vCard 3.0 default, vCard 4.0 selection, and photos enabled by default. Per-raw-contact Android data rows are mapped to cards; primary rows carry `PREF=1` for the mapper. Full-size image bytes come from `RawContacts.DisplayPhoto`, and the export query omits `DATA15` and photo data rows.
- Import supports parser results for vCard 2.1, 3.0, and 4.0, maps categories to existing groups in the chosen account, and reports unmatched categories. Each raw-contact record and its rows are inserted in one provider batch. The photo is written afterward; photo failures are counted while retaining the contact. Per-card failures do not stop later cards.
- Destination choices combine account types with a Contacts sync adapter, configured accounts of those types (including empty accounts), accounts with existing contacts, and the local account option. GET_ACCOUNTS is declared and requested as an optional permission for configured-account enumeration.
- Existing selected-contact copy, move, delete, permission, and background-worker flows remain in place.

Validation: `git diff --check` passed. No tests or test dependencies were added or run, per runtime policy. Gradle build was not run because Gradle is unavailable in this environment.

Review points: scope filtering is based on `activeSourceFilter`, not selected checkboxes; account enumeration filters through Contacts sync adapters; group mapping is account-specific on import; photo bytes are not recompressed or sourced from `DATA15`; row inserts are atomic per card; photo errors are isolated; picker streams and all provider operations run on the worker; import/export summaries report totals and representative errors.

Limitations: VCF properties without an Android Contacts Provider representation are omitted by the mapper. The UI displays the first detailed import/export failure alongside aggregate counts.

## Review round 1 fixes

- Restored the required contacts permission gate to READ_CONTACTS and WRITE_CONTACTS only. GET_ACCOUNTS remains an optional request; without it, configured empty accounts are skipped while accounts already represented by contacts and the local account remain available. Account and sync-adapter enumeration is isolated behind a permission check and caught so it cannot fail the contacts reload.
- Export now catches display-photo read errors per contact, exports that contact's non-photo fields, and reports a separate photo-read error count in the final summary. A missing photo remains a normal no-photo case.
- No tests/build commands were run, per runtime policy. `git diff --check` is the requested validation.
