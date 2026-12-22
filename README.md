# Body+ Bluetooth Sync

Reads a Withings Body+ (WBS05, firmware 1651) over Bluetooth and writes weigh-ins to Health Connect.
Android 14 or newer. No internet permission, so it cannot send data anywhere.

> **Before you tap Switch:** it replaces the key and the user profiles on your scale and turns its Wi-Fi off, so the Withings app no longer
> gets your weigh-ins. To undo it, set the scale up again in the Withings app. This has only been tried on one Body+ (WBS05, firmware 1651),
> so with another scale or firmware it may not work. Use it at your own risk.

**Status: first version. Test, Switch and syncing a weigh-in worked on a real phone and scale.** The protocol code is tested against a
simulated scale that follows the documented protocol (`test/`).

## How it works

1. **Test** (setup mode): reads the scale's name, firmware and stored weigh-ins, and sets its clock. Nothing else changes.
2. **Switch** (setup mode): gives the scale this app's own random key and your profile, then turns its Wi-Fi off.
3. **Sync**: after a weigh-in the scale calls the phone over classic Bluetooth. The app listens for that while
   it is open, or all the time with **Sync in the background** on (off at first; Android then shows a lasting notification). It reads the weigh-in, saves it, lets the scale delete it and writes it to Health Connect.
   A notification with a sound tells you it arrived (it vibrates when your phone is on vibrate). Change or mute that under **Settings > Notifications**.
   Keep the Withings app closed, or it may answer first.

Of weigh-ins within 5 minutes of each other only the best goes to Health Connect: one with body fat, then the latest.
When the scale did not say who it was and the weight is within 5 kg of your last, the app asks you. Others wait in the
list until you tap them. Deleting one there also takes it out of Health Connect. One you delete in Health Connect is marked as removed in the list.

**Save backup** puts your weigh-ins, details and the scale's key in one file, locked with a password you choose. Without the
password it cannot be opened. To undo everything, set the scale up again in the Withings app.

## Build

`npm run release` or `npm run install-release` (`npm run apk` and `npm run install-apk` make a test build, which shows when it was made), as in Better Health (Node, JDK 17, Android SDK 34+).
Updates need the same signing key: `android/keystore.jks` and `android/keystore.pass`. Never put them in git.

Tests: `sh test/run-tests.sh` (set `OPENWITHINGS` to a clone of totruok/openwithings to also compare with it)

## Credits

Protocol: [openwithings](https://github.com/totruok/openwithings) (MIT). Profile format:
[YourOwnWeigh](https://github.com/TomAnthony/YourOwnWeigh) (MIT). Not affiliated with Withings.

## License

[MIT](LICENSE)
