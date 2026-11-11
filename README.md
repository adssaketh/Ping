# Ping 💌

Ping is an open-source SMS app for Android with Material You colours, swipeable message categories, copy-OTP
shortcuts, on-device spam protection and local backup and restore.

<img width="8192" height="8192" alt="1000124943" src="https://github.com/user-attachments/assets/32253691-cb5d-420c-abea-fd367c2b81a1" />
<img width="8192" height="8192" alt="1000124944" src="https://github.com/user-attachments/assets/5bf0c023-46e3-4027-b362-ed76d8fee0d1" />
<img width="8192" height="8192" alt="1000124946" src="https://github.com/user-attachments/assets/12468195-8bb6-472d-9843-2f7a618a0bfe" />
<img width="8192" height="8192" alt="1000124945" src="https://github.com/user-attachments/assets/6d2ddafb-2108-4746-b4c3-f090388d36f5" />


- **Open source:** the code in this repository is everything the app does.
- **Private:** Ping never sends your messages, phone numbers or contacts off your phone. The only internet use is looking up the logo of a bank or brand (just the brand's website name is sent, and you can turn it off in Settings) and, later, downloading spam-model updates.
- **Spam protection:** runs on your phone, learns from your own Not spam / Report spam choices.

## Credits

Spam protection is built from the **Indian Telecom SMS Spam Collection** by **junioralive**:
https://github.com/junioralive/india-spam-sms-classification (see that repository's LICENSE for its terms).
The model is trained during the GitHub Actions build by `scripts/train-spam-model.mjs`. See
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for details.

## Building

Ping is a native Android app (Kotlin, Jetpack Compose, Material 3, Room, WorkManager) in `native/`. The old web/Capacitor
version (`src/`, `android/`) is kept only until the switch-over is finished. See [ANDROID_BUILD_GUIDE.md](ANDROID_BUILD_GUIDE.md)
and [SIGNING.md](SIGNING.md). The GitHub Action `native-build.yml` builds the signed APKs.

Ping is a private project for its owner and family: the repository is private and the app is not published anywhere.
If this repository is ever made public, first remove `KnownAccountsData.kt` (the owner's own account names).

## License

Ping is free software, licensed under the [GNU General Public License v3.0](LICENSE). Copyright (C) 2026 Saketh.
You may use, study, share and change it. If you share a changed version, you must share its source code under the
same license. Third-party credits are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
