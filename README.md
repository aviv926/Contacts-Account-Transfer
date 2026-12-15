# Contact Account Transfer

A small Android app for copying or moving raw contacts between accounts visible in the Android Contacts Provider. It is intended for cases such as moving contacts saved on the device into a Google account synced through DAVx⁵.

## Use

1. Install and open the app on the device.
2. Grant read and write access to contacts.
3. Choose a source in **Show contacts from** to filter the list to one account, or leave **All accounts** selected.
4. Choose a destination account. Import destinations include configured contact accounts (even when empty) and the local device account when Android makes it available; existing accounts are also listed.
5. Select the visible contacts and choose **Copy selected** or **Move selected**. **Select all** applies only to the current source filter.

Move asks for confirmation. Each selected contact is copied in a single Contacts Provider batch; for a move, deleting the source is part of that same batch. If that contact's copy fails, its source remains. Contacts in the same account as the destination are skipped.

To delete records, select the visible contacts and choose **Delete selected**. To delete all contacts in one account, choose that account in **Show contacts from**, choose **Select All**, then choose **Delete selected**. This deletes contact records only; it does not remove the account's credentials or configuration, or delete the account itself.

The app operates locally through Android's Contacts Provider and does not request Internet access. Data fields and photos are copied when exposed by the provider. Account-specific group memberships are skipped because their group references belong to the source account.

## VCF import and export

Use **Export .vcf** or **Import .vcf** for portable contact files. vCard 3.0 and 4.0 are accepted for import and export; export defaults to 3.0. Legacy vCard 2.1 is also accepted for import where practical, but is not an export format.

The **Show contacts from** filter controls export scope: **All accounts** exports every listed raw-contact record, while a specific account exports only that account's records. Export does not use the contact checkboxes; checkboxes remain for **Copy selected**, **Move selected**, and **Delete selected**. If one person has records in multiple accounts, an all-accounts export can therefore contain multiple cards.

**Include contact photos** is enabled by default. Enabled exports read the source provider's full-size display-photo bytes and embed them without recompression; the `DATA15` thumbnail is not used. The destination Contacts Provider may downsize an imported photo to its own maximum dimensions. Turn the option off to omit photos and reduce the file size.

Import reads multiple cards and writes each card to the selected destination account. Destination choices can include configured accounts with no existing contacts, existing accounts, and the local device account when available. Imported data is limited to fields Android's Contacts Provider can represent: names, phone numbers, email addresses, postal addresses, organization/title/role where representable, notes, birthdays and anniversaries, nicknames, websites, relationships, instant-messaging or SIP addresses when their type maps to an Android kind, photos, and group categories when matching groups exist in the destination account. Standard types, preferred values, and custom labels (including grouped `X-ABLabel`) are mapped to Android row types and labels where possible. Postal `ADR` is supported; geographic `GEO` coordinates are not.

VCF carries contact data, not Android account ownership, sync identity, or provider-only metadata. Properties and parameters with no Android contact-data mapping are ignored and are not preserved in a sidecar. Another phone's Contacts app may also omit or change fields it does not support. A destination provider may downsize an imported photo; if writing the photo fails, the contact is kept and the import summary reports the photo error.

## Build

With Android SDK 36, Java 17, and Gradle 8.13 installed, run `gradle assembleDebug`. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds the debug APK on pushes, pull requests, and manual runs. Download the `contact-account-transfer-debug` artifact from the workflow run.

### Release APK

To enable signed releases, add these as **GitHub repository Actions secrets** in the repository's Settings:

- `ANDROID_SIGNING_KEYSTORE_BASE64`: Base64-encoded keystore file. Encode it locally with `base64 -w 0 path/to/keystore.jks` (on macOS, use `base64 < path/to/keystore.jks | tr -d '\n'`) and paste the output as the secret. Keep the keystore out of the repository.
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

In Actions, run the Android build workflow manually. Leave the optional `release_tag` blank to build a signed APK artifact named `contact-account-transfer-release`. Enter a tag to publish that APK as a GitHub Release; the workflow creates the tag at the selected commit if it does not exist. You can also publish by pushing a tag, for example `git tag v1.2.0 && git push origin v1.2.0`; the workflow builds and publishes the signed APK for that tag.

