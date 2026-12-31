# Third-party notices and credits

Ping is open source: https://github.com/adssaketh/Ping

## Spam protection data

Ping's on-device spam model is trained at build time from the **Indian Telecom SMS Spam Collection**,
created and shared by **junioralive**:

- GitHub: https://github.com/junioralive/india-spam-sms-classification
- Kaggle: https://www.kaggle.com/datasets/junioralive/india-spam-sms-classification
- Data file used: `dataset/spam_ham_india.csv`

The dataset is used under the terms in that repository's LICENSE file. Only word statistics derived from it ship
inside the app (`native/app/src/main/assets/spam-model.json`); the raw messages are not included. The model is combined with a small
hand-written seed set (`scripts/spam-seed.csv`) and a list of scam patterns (`scripts/spam-rules.mjs`) written for
Ping. On the phone it also adapts to the user's own "Not spam" and "Report spam" choices.

## Business logos

Logos of banks, brands and services shown in avatars (the files in `native/app/src/main/assets/logos/`, rebuilt by
`native/tools/logos/build-pack.mjs` from the sources listed in `native/tools/logos/pack.json`). **The logos and names are
trademarks of their owners**; Ping shows them only to identify the sender of a message. Nothing here means a company
endorses Ping.

- **Simple Icons** (https://simpleicons.org, version 16.37.0): Axis Bank, HDFC Bank, ICICI Bank, PhonePe, Paytm, Google Pay,
  Jio, Airtel, Zerodha, Swiggy, Zomato, bigbasket, Razorpay. The collection is released under CC0 1.0; Simple Icons states that
  this does not make every icon's artwork CC0, and it carries no licence data for these icons, so the artwork stays with the brands.
- **Wikimedia Commons** (files marked "Public domain" by their uploaders; the labels are the uploaders' claims, not checked
  independently): State Bank of India, SBI Card, Yes Bank, Punjab National Bank, Canara Bank, Union Bank of India, IDFC FIRST
  Bank, BSNL, Flipkart, Blinkit, Myntra, Groww. Exact file titles are in `native/tools/logos/pack.json`.
- **Logo.dev** (https://logo.dev, free plan) and **Google's favicon service** are used at run time for logos that are not bundled.
  Logo.dev's free plan needs no attribution for personal projects.

## Software

Ping is built with open-source projects, each used under its own licence: Kotlin, Jetpack Compose and other AndroidX libraries,
Haze and Lucide icons.

## Ping's own license

Ping itself is licensed under the GNU General Public License v3.0 (see the LICENSE file).

## Taar

Some scam signs in `native/app/src/main/java/com/ping/sms/domain/ScamSigns.kt` are adapted from Taar by Dhananjay Bhosale
(https://github.com/DhananjayBhosale/taar), GNU General Public License 3.0.

## Taar (motion, icons and pictures)

Ping ports behaviour, values, line icons, category pictures and settings tiles from **Taar** by **Dhananjay Bhosale**
(https://github.com/DhananjayBhosale/taar, version 0.3.6, commit 6a4a9ec), used under the **GNU GPL 3.0**, the same licence as Ping.
Ported Kotlin files name their Taar source in a header. Changed for Ping; Taar's name, launcher and shortcut icons are not used.

- `native/app/src/main/res/drawable-nodpi/ic_cat_*.webp`: from `core/design/src/main/res/drawable-nodpi` (in Taar's words,
  from Dhananjay Tech's app SpendSense, under the GPL there).
- `native/app/src/main/res/drawable/ic_tile_*.xml`: from `core/design/src/main/res/drawable`. Their symbols are
  **Material Symbols** by Google, **Apache License 2.0** (https://www.apache.org/licenses/LICENSE-2.0).
