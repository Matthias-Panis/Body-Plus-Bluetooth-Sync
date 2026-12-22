# Body+ Bluetooth Sync: notes for Claude Code

The code still uses the first name, Scale Sync (`com.scalesync.app`): Android sees another package name as another app, without your weigh-ins.

Android app (Java, no Gradle, no libraries) that reads a Withings Body+ (WBS05, firmware 1651) over
Bluetooth LE and writes weigh-ins to Health Connect. See README.md for what it does.

## Commands

- `npm run apk`: build and sign `android/build/body-plus-bluetooth-sync-<version>.apk`
- `npm run install-apk`: build and install over adb
- `npm run release`, `npm run install-release`: the same for an official build. The others are test builds: version `<version>-preview`, with a
  preview label on Home
- `sh test/run-tests.sh`: tests of the protocol and the weigh-in rules, no phone needed (Git Bash on Windows). With `OPENWITHINGS=<clone of github.com/totruok/openwithings>` and python3 it also compares messages with that project.

## Code (android/src/com/scalesync/app)

One package per part. Keep it that way: small files with one job, no big ones. Each may only use the ones above it.

- `protocol`: what the scale speaks. No Android imports, so the tests can run it. `Wpp` message format, `Conversation` one talk
  with the scale, `StoredReader` reads the weigh-ins, `FrameLog` log lines without secrets,
  `SerialFraming` the wrapper used over classic Bluetooth, `Profile`, `WeighIn`.
- `weighins`: `Entry` a weigh-in as kept, `Rules` whose it is and which one of a session counts. No Android imports either.
- `storage`: `Store` settings and log, `WeighInStore` the weigh-ins. `Backup` both in one file, `Vault` locks it with a password (no Android imports).
- `bluetooth`: `BleLink` the Low Energy connection (setup mode), `ClassicServer` and `ClassicLink` the classic one (after a weigh-in), `FrameQueue`. `ScaleScanner` access, and looking for the scale.
- `health`: `HealthWriter` makes Health Connect match the list: writes and removes. `HealthCheck` finds weigh-ins that were
  deleted in Health Connect itself (other apps cannot delete our records). `Answer` waits for Health Connect.
- `sync`: `Sync` runs one sync at a time and retries. `ListenService` answers the scale when it calls over classic Bluetooth. `ScaleWatcher` decides when it listens:
  only while the app is open plus a minute, or always with "Sync in the background" on (off at first, as it needs a lasting
  notification). `PresenceService`, `ScanReceiver`, `BootReceiver` wake the app after a weigh-in, only with that on. `SyncService` the notification during a sync. `Saver` keeps what a talk brings. `Notifier` and `AnswerReceiver`
  tell you about it and ask "Is this you?". `Edits` your own changes to the list.
- `ui`: `MainActivity` shows one page at a time: `HomePage` (with `SetupCard` and `WeighInCards`), `SettingsPage`, `ScalePage`, `HealthPage`,
  `BackupPage`, `ColorPage`. `Screen` is what pages can ask of it. `ProfileDialog`, `WeighInDialog`, `PasswordDialog`, `ScalePicker`, `AppVersion`.
  The look follows the Better Health app (github.com/Matthias-Panis/Better-Health-App), with the phone's accent color or the one picked on `ColorPage`
  (`Palette`). Ask `ui.color(R.color.accent)` for it, the resource itself is only Android's version: Samsung gives apps duller
  colors than its own buttons have, so `PhoneColors` reads the real ones from its `wallpapertheme_color` setting. Show dialogs with `ui.show`. `Ui` makes every
  card, text, icon and button, `Rows` the title bar, menu rows, switches and tiles: change the look there and in `res/values*`.

## Rules

- Java 8 without lambdas or method references: the first build used the old `dx` tool, which cannot handle them.
- Never add the INTERNET permission: having no network access is the point of the app.
- Save a weigh-in before deleting it from the scale, and delete only after the scale's end marker, with a weight for each one.
- When switching, send the key before the profile, so a refused key leaves the scale's users alone. (openwithings sends the profile first; this order worked on a real scale.)
- Restoring a backup never replaces the key of a scale that is set up here: an old key would lock the app out.
- TEST mode must not change the scale, except its clock.
- Always end a conversation with SYNC_OK, or the scale ignores the next connection.
- Do not call `createBond()`: the scale goes silent when paired before it refuses a request.
- Keep keys and the scale's secret out of the log. Never commit `android/keystore.jks`, `android/keystore.pass` or the zips they came in.
- Test builds show their build date and time as the preview number, official ones only in the shared log: the build script puts it in versionCode. For a new version, raise only versionName in the manifest.

## How the scale calls after a weigh-in

A scale that was set up with the Withings app is paired over classic Bluetooth too. After a weigh-in it does not go on the air over
Low Energy, but calls the phone and looks for a Withings service within 0.1 s. Without one it hangs up after about 7 s. It does not
look for the standard serial port (0x1101): tried, it hung up. The IDs in `ClassicServer` are the ones the Withings app offers;
this Body+ used the first one, `00000001-E1BA-…`, and the whole talk took 2.4 s. Seen in the phone's log. The Withings app must not run, or it may answer first.

## Status

Version 0.1-rc1. Tests pass against a simulated scale. Tried on a Samsung phone (Android 17) and a real Body+:
Test and Switch work. The scale took a new key over its Withings one (key before profile), answered the profile and turned its
Wi-Fi off. A weigh-in after the switch synced over classic Bluetooth, with body fat, and so did older ones still on the scale.
Syncing with the phone locked and deleting a weigh-in work too. Not proven: syncing after a restart of the phone or after
many hours locked, the "Is this you?" question, and noticing a weigh-in deleted in Health Connect itself. Update this section as they are tried.
