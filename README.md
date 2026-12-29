# Split Buddy

Split Buddy is an Android app for sharing expenses with friends, roommates or a travel group. One person manages the group on their phone, so nobody else has to install anything or sign up.

## Features

- Create groups and add members
- Split equally, by exact amount, by percentage or by shares
- See who owes whom, with as few payments as possible
- Record full or part payments
- Add expenses in different currencies, with the rate saved for each entry
- Sort spending into categories and view charts
- Search and filter expenses
- Attach receipt photos
- Show a UPI QR code for payments in INR
- Export a group summary as PDF or CSV
- Tap and hold to select and delete items, with undo
- Back up and restore your data

## Design

Material 3 Expressive with Material You colours (Android 12 and later), light and dark themes, a themed app icon (Android 13 and later) and smooth animations.

## Privacy

There are no accounts and no AI features. Your data is stored on your device. The app uses the internet to fetch exchange rates from [Frankfurter](https://frankfurter.dev).

## Download

Get the latest APK from the [Releases page](https://github.com/samfoundsus/Split-Buddy/releases). Android may ask you to allow installs from your browser or file manager.

## Built with

- Kotlin
- Jetpack Compose
- Google AI Studio

## Building it yourself

```bash
git clone https://github.com/samfoundsus/Split-Buddy.git
```

Open the folder in Android Studio and run the `app` module.

Release builds need your own signing key. Never commit the keystore or its passwords.

## Feedback

Found a bug or have an idea? [Open an issue](https://github.com/samfoundsus/Split-Buddy/issues).
