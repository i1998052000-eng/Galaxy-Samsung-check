# Galaxy Check

An Android app for checking a second-hand Samsung Galaxy phone. Install it on the phone you want to buy.

## Get the APK (no coding needed)

1. Make a free account at github.com and create a new repository (any name, private is fine).
2. Click "uploading an existing file", drag in everything from this folder (including the hidden `.github` folder), and commit.
3. Open the Actions tab, choose "Build APK", press "Run workflow". It takes about 5 minutes.
4. Open the finished run and download the `GalaxyCheck-apk` file. Unzip it to get `app-debug.apk`.
5. Copy the APK to the phone you are testing (for example with a cable or Bluetooth), open it and allow "Install unknown apps" when asked.

Or open this folder in Android Studio and choose Build, Build APK.

This build was not compiled or tried on a phone before it was written out. If the build fails, send the error text back and it can be fixed.

## What it checks by itself

| Area | What it reads |
|---|---|
| Identity | Maker, model code, region, build fingerprint, Samsung software marker, whether the system partitions agree on the model, match against what the seller said |
| Software | Verified boot state, bootloader lock, Knox warranty bit, build signing keys, root files and root apps, USB debugging, security patch age, screen lock, device administrator apps |
| Battery | Android battery status, temperature, voltage, health percent and cycle count (Android 14 and newer), battery manufacture and first-use dates, estimated capacity against design capacity |
| Hardware | RAM, storage, chip, cores, 64-bit, fingerprint hardware, core sensors, barometer, cameras and megapixels, screen size and refresh rates |

## Tests you do

Touch grid and multi-touch, five-colour screen test, sensor test (proximity, light, motion), seal test with the barometer, vibration, speaker, flashlight, charger speed, and a 5-minute battery drain test.

## What it cannot do

- Name a replaced screen or board. Android gives no way to read part numbers. The app finds the effects of a replacement: dead touch zones, bad colours, missing sensors, a broken fingerprint reader, a reset battery counter.
- Prove the phone was never opened or measure IP67/IP68 resistance. The seal test is a hint only.
- Read the IMEI, the seller's accounts, or a lender's lock. Dial *#06# and check the IMEI with PTA, and have the seller factory reset the phone in front of you.
- Read battery health or cycle count on phones below Android 14. It shows an estimate, and Settings, Battery, Battery information has the real numbers.
- Some values may show "not readable" on some phones or Android versions.
