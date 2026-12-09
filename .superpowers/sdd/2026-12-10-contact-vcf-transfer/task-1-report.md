# Task 1 report: VCF model, parser, and writer

## Implemented

- Added Android-neutral `VCardModel` types for cards, properties, decoded structured components, binary photo bytes, Android data rows, parse errors, and parse results.
- Added a parser for multiple vCard 2.1, 3.0, and 4.0 cards. It tolerates blank lines, unfolds content lines, recognizes groups and ordered parameter values, handles quoted parameters and v4 caret encoding, and isolates malformed cards in `ParseResult.errors` while retaining valid cards.
- Added v3/v4 text unescaping and structured `N`, `ADR`, and `ORG` component splitting. Legacy quoted-printable values use declared charsets; quoted-printable soft line breaks are joined.
- Added v3 Base64 and v4 `data:` photo decoding, retaining the decoded image bytes without transformation.
- Added v3/v4 UTF-8 writing with escaped text, quoted/caret encoded parameters, version-specific inline photo syntax, and 75-octet line folding that avoids splitting UTF-8 code points.
- Added a small RFC 4648 Base64 codec using Java APIs available at the app's minimum Android API level.

## Validation

- `git diff --check` passed.
- No tests were added or run, and no build command was run, as required by the runtime policy. The repository has no Gradle wrapper and `gradle` is unavailable.

## Review notes and limits

- Parse error card indexes are 1-based and count encountered card starts/ends, including malformed cards.
- Versionless cards default to vCard 3.0. Unsupported declared versions are reported as malformed cards.
- The parser focuses on the requested 2.1 quoted-printable/charset compatibility; it does not attempt to reinterpret arbitrary non-UTF-8 file byte streams beyond property-level quoted-printable decoding.
- The model retains property/parameter syntax for the mapper to select Android-supported fields; it does not persist a VCF sidecar.

## Round 1 fixes

- The writer now omits parsed `VERSION` properties and emits only the selected output version.
- Parameter values containing CR or LF are rejected before serialization, preventing injected content lines.
- Unsupported declared version strings now produce a per-card parse error instead of being treated as vCard 3.0.
- Invalid or incomplete quoted-printable `=` escapes now produce a per-card parse error.
- The requested `VCardParserTest.java` and `VCardWriterTest.java` remain absent, and no tests were added or run, per the runtime policy.

Validation: `git diff --check` passed. No Gradle/build command was run.

## Round 2 fix

- The writer's `VERSION` filter now passes null properties through to the existing null-safe property writer, preserving safe export of cards with null entries.

Validation: `git diff --check` passed. No tests or build were run, per runtime policy.
