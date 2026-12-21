# Akasha (Android, standalone)

Akasha is a private timeline for notes, memories, and money in/out — one
stream where a money entry is just a note with an amount and a direction.
Capture in under three seconds, nothing mandatory beyond the thing itself.

This is the **standalone** Android app: no account, no server, no sync,
and no INTERNET permission — the app makes zero network calls. Everything
lives in a local Room database on your phone. If you run the web version
of Akasha, you can migrate your entries over with export/import (below);
after that, this app is fully self-contained.

## Features

- **Home:** current month at a glance — net / earned / spent, month
  switcher, mini daily bars — with a capture dock at the bottom:
  sliding Spend | Earn pill, amount, optional one-line note, save.
  A quick note with no amount saves as a note.
- **Note tiles:** Random thoughts, Important (auto-pinned), Memory
  (auto-pinned), Daily journal.
- **Index:** full archive with search, Notes (default) / Money / Pinned
  and category filters with counts, grouped by month and day. Tap an
  entry to edit or delete it.
- **Daily journal:** one entry per day, plain-text editor with autosave
  and word count.
- **Settings:** currency symbol/code (default $ / USD), Export JSON,
  Import JSON.
- Dark liquid-glass UI, Bangla + English friendly, large numerals.

No folders, no mandatory categories, no budgets, no ads, no accounts.

## Export / import

Settings → **Export JSON** saves everything (entries + journals,
including delete tombstones) to a JSON file you choose.
Settings → **Import JSON** merges a file back in by UUID +
`updated_at`, last-write-wins — importing the same file twice changes
nothing, and a newer delete beats an older copy.

The format is shared with web Akasha: export from web Akasha's Settings,
import here, and your existing entries and journals come over. Export
regularly — since there is no server, the export file is your backup.

## Build

Requirements: JDK 17, Android SDK (compileSdk 35). minSdk 29
(Android 10+), targetSdk 35, package `app.akasha`.

```bash
./gradlew testReleaseUnitTest   # unit tests
./gradlew assembleRelease       # APK: app/build/outputs/apk/release/
```

Release signing is optional: drop a `signing.properties` in the project
root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) and it
will be used; it is gitignored. Without it, `assembleRelease` produces
an unsigned APK. Sideload the APK; no Play Store needed.

## License

MIT — see [LICENSE](LICENSE).
