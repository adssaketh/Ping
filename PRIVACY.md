# Ping Privacy Policy

**Last updated: 25 October 2026**

Ping is an open-source SMS app for Android, developed by Saketh (adsaketh@gmail.com). This page explains, in plain words, what Ping can see and what it does with it.

## The short version

- Ping never uploads your messages, contacts or pictures anywhere.
- Ping never uploads your messages, phone numbers or contacts. It uses the internet to look up the logo of a bank or brand (see "Business logos" below). If you tap a link in a message, Ping asks first and only then hands it to your browser.
- There is no account, no sign-in and no profile on a server.
- There are no ads, no analytics and no tracking.
- Spam detection runs entirely on your phone.
- You can erase Ping's data at any time.

## What Ping can access, and why

| Permission                        | Why                                                                                                                                   |
|-----------------------------------|---------------------------------------------------------------------------------------------------------------------------------------|
| SMS and MMS (read, receive, send) | To show your conversations, deliver new messages and send the messages you write.                                                     |
| Contacts (read only)              | To show a name and picture instead of a bare phone number. Ping never changes your contacts.                                          |
| Notifications                     | To alert you to new messages and to offer a Copy OTP button.                                                                          |
| Vibrate, keep awake               | To make notifications work reliably.                                                                                                  |
| Default SMS app role (optional)   | Lets Ping receive messages and keep Android's own message store up to date, for example when you delete a message or mark it as read. |

Ping declares Android's internet permission to look up business logos (see "Business logos" below). It does not use it to send your messages, phone numbers or contacts anywhere.

## What stays on your device

Your messages already live in Android's own message store. To open quickly, Ping also keeps a working copy of your conversations, contacts, starred messages, drafts and settings in the app's private storage on your phone. This includes:

- your profile picture and name, if you add them,
- the pictures your phone already has for your contacts (for example from Google Contacts),
- senders you marked "Not spam" or reported as spam,
- a short list of single words with a small score, learned from your Not spam / Report spam choices (not your messages).

Ping is excluded from Android cloud backup, so this copy is not uploaded with your phone backup. "Reset" in Settings erases the learned spam list. Clearing Ping's storage in Android settings or uninstalling Ping removes everything it stored.

## Spam protection

Ping checks incoming texts for spam and scams on your phone, using a small model built into the app. The model was trained before the app was released, from a public collection of Indian SMS messages (see Credits), so nothing you receive is uploaded or used to train anything. Suspected spam is moved to a Spam folder and is never deleted.

## Sending messages

Text messages are sent through your mobile carrier, like in any SMS app. Your carrier and the person you message receive them as normal SMS, and your carrier's own privacy policy and charges apply. SMS is not end-to-end encrypted, so avoid sending secrets by text.

## One-time codes and the clipboard

When a message looks like a one-time code, Ping finds the code on your phone and shows a Copy OTP button. Tapping it copies the code to your clipboard (marked as sensitive where Android supports it). Nothing is sent anywhere. Notifications can show message text on your lock screen depending on your Android settings.

## Links in messages

Web addresses in messages can be tapped. Before opening one, Ping shows an "Open this link?" prompt with the address, and only if you choose Open does it pass the address to your phone's browser. Ping never loads link previews or visits links in the background.

Once your browser opens a link, the website can see your phone's IP address and the address you opened, and some links contain a code that identifies you. That is between you and the website, and its own privacy policy applies. Links in text messages are a common way for scams to reach people, so only open links you expected, from senders you trust. If a chat looks like spam, the prompt warns you. You can turn tappable links off in Settings, under SMS & Messaging, or on the privacy step of the setup. Links then stay plain text.

## Backup and restore

If you use Back up SMS, the file is saved where you choose. It contains your messages in plain, unencrypted text, so keep it somewhere safe.

## Add to contacts

"Add to contacts" opens Android's own contacts app with the number filled in. The contacts app does the saving; Ping does not need permission to change contacts.

## Your choices

- Turn permissions off, or change the default SMS app, at any time in Android settings.
- Deleting a message or conversation in Ping removes it from your phone when Ping is the default SMS app.
- Use Reset in Ping settings, or clear Ping's storage in Android settings, to erase its working copy.
- Uninstalling Ping removes everything it stored.

## Children

Ping is a general-purpose messaging app and does not knowingly collect any information from anyone.

## Open source

Ping is open source. Its code is public at [https://github.com/adssaketh/Ping](https://github.com/adssaketh/Ping), so anyone can check that it does what this policy says.

## Credits

Spam protection is built from the Indian Telecom SMS Spam Collection by junioralive: [https://github.com/junioralive/india-spam-sms-classification](https://github.com/junioralive/india-spam-sms-classification)

## Accepting this policy

When you first set up Ping, a screen shows a short summary of this policy and asks you to accept it. Your choice, and the date of the policy you accepted, are saved on your phone only.

## Changes to this policy

If Ping's handling of data ever changes, this page will be updated and the date at the top will change. Ping will not start collecting data without telling you here first.

## Contact and grievance officer

**Developer and Grievance Officer:** Saketh

**Email:** [adsaketh@gmail.com](mailto:adsaketh@gmail.com)

You can write to this address with any question about privacy, to ask about or complain about how Ping handles data, or to report a problem with the app. We will acknowledge your message within 3 working days and aim to resolve it within one month.

Questions that are not private can also be raised as an issue at [https://github.com/adssaketh/Ping/issues](https://github.com/adssaketh/Ping/issues). Please do not post personal information there; use the email address above for anything private.

## Business logos

Ping shows the logo of a bank or brand instead of its initials. Some logos are bundled with the app. For other brands Ping asks **Logo.dev** and, if that has nothing, **Google's favicon service** over the internet.

- **What is sent:** only the brand's website name (for example the website of a bank), plus what any internet request carries, such as your phone's IP address. Ping's Logo.dev key is sent as well.
- **What is never sent:** message text, phone numbers, contacts, or the sender code itself. Phone numbers are never looked up; only senders in Ping's own brand table are.
- **How long:** a downloaded logo is kept on your phone for 24 hours (what Logo.dev's cache rules allow); a "no logo found" answer is remembered for 24 hours.
- **Your control:** Settings > Message Organization > "Fetch business logos" turns the lookup off (bundled logos still show). "Clear logo cache" deletes the saved logos.
- Their privacy policies apply to those requests: https://www.logo.dev/privacy and https://policies.google.com/privacy.
