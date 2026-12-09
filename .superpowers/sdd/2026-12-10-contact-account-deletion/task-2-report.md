# Task 2 report: User documentation

## Implemented

- Updated `README.md` to document deleting selected visible contact records with **Delete selected**.
- Documented the account-wide flow: choose an account in **Show contacts from**, choose **Select All**, then choose **Delete selected**.
- Stated explicitly that deletion removes contact records only; it does not remove the account's credentials or configuration, or delete the account itself.

## Verification

- Reviewed the README against the contact-account deletion design spec and Task 2 brief.
- `git diff --check` passed.
- Automated tests were not added or run because this is a documentation-only change and the workspace instruction prohibits tests unless requested.

## Self-review and concerns

The documentation describes the selected-record and filtered account-wide flows without implying account deletion. No concerns found.

## Commit

- `cf0cb43 Document contact record deletion flow`
