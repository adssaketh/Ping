package com.ping.sms.ui.info

import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon

/** `src/utils/policy.ts`: the policy people accept in the setup. Change both whenever the policy changes in a way people should see again. */
object PolicyInfo {
    const val Version = "2026-10-25"
    const val Date = "25 October 2026"
}

sealed interface PolicyBlock {
    /** `**bold**` marks <strong> */
    data class Para(val text: String) : PolicyBlock
    data class Bullets(val items: List<String>, val disc: Boolean) : PolicyBlock
}

class Highlight(val icon: LucideIcon, val title: String, val body: String)
class PolicySection(val icon: LucideIcon, val title: String, val blocks: List<PolicyBlock>)

/**
 * The words of `PrivacyPolicyModal.tsx`, copied as they are (HTML entities written as the characters they stand for).
 * Phase 6c: logos use the network (master prompt A6), so "Nothing leaves your phone" and "does not connect to the internet" are
 * reworded and a "Business logos" section is added. PolicyInfo.Version / Date are NOT bumped here (that would ask everyone to
 * accept again): the user decides.
 */
object PolicyText {
    val Highlights = listOf(
        Highlight(Lucide.WifiOff, "Your messages stay on your phone", "Ping never uploads your messages, phone numbers or contacts. The only things it fetches are logos of banks and brands (using just the brand\u2019s website name) and, later, spam-model updates. Links you tap open in your browser, after Ping asks."),
        Highlight(Lucide.Users, "No account needed", "No sign-in, no profile, nothing to create."),
        Highlight(Lucide.ShieldCheck, "No ads or tracking", "No analytics, no advertising, no data sold."),
        Highlight(Lucide.Trash2, "You are in control", "Remove your data any time from Settings."),
    )

    val Sections = listOf(
        PolicySection(
            Lucide.Smartphone, "What Ping can access, and why",
            listOf(
                PolicyBlock.Bullets(
                    listOf(
                        "**SMS and MMS** (read, receive, send): to show your conversations, deliver new messages to you and send the messages you write.",
                        "**Contacts** (read only): to show a name and picture (the photo your phone already has from Google Contacts) instead of a bare phone number. Ping never changes your contacts.",
                        "**Notifications**: to alert you to new messages and to offer a Copy OTP button.",
                        "**Default SMS app role** (optional): lets Ping receive messages and keep Android\u2019s own message store up to date, for example when you delete or mark a message as read.",
                    ),
                    disc = false,
                ),
            ),
        ),
        PolicySection(
            Lucide.Lock, "What stays on your device",
            listOf(
                PolicyBlock.Para(
                    "Your messages already live in Android\u2019s own message store. To open quickly, Ping also keeps a working copy of your conversations, contacts, starred messages, drafts, settings, your profile picture (if you add one), your contacts' pictures and pictures you add for businesses in the app\u2019s private storage on this phone. Ping is excluded from Android cloud backup, so this copy is not uploaded with your phone backup. If you use Back up SMS in Settings, the file is saved where you choose. It contains your messages in plain, unencrypted text, so keep it somewhere safe.",
                ),
            ),
        ),
        PolicySection(
            Lucide.WifiOff, "What Ping never does",
            listOf(
                PolicyBlock.Bullets(
                    listOf(
                        "It does not collect, upload or share your messages, contacts or phone number.",
                        "It does not use analytics, advertising or tracking tools.",
                        "It does not read your messages out to any online service, including AI services.",
                        "It does not sell or rent any information.",
                    ),
                    disc = true,
                ),
            ),
        ),
        PolicySection(
            Lucide.ShieldCheck, "Spam protection",
            listOf(
                PolicyBlock.Para(
                    "Ping checks incoming texts for spam and scams on your phone, using a small model that is built into the app. It was trained before the app was released on a public collection of Indian SMS messages, so nothing you receive is uploaded or used to train anything. Suspected spam is moved to a Spam folder, never deleted. When you mark a sender as \u201CNot spam\u201D or report it as spam, Ping remembers that sender and slightly adjusts a list of word scores learned from those messages. This list holds single words with a small number each, not the messages, and it never leaves your phone. You can erase it with Reset in Settings.",
                ),
            ),
        ),
        PolicySection(
            Lucide.Send, "Sending messages",
            listOf(
                PolicyBlock.Para(
                    "Text messages are sent through your mobile carrier, the same as in any other SMS app. Your carrier and the person you message receive them as normal SMS, and your carrier\u2019s own privacy policy and charges apply. SMS is not end-to-end encrypted, so avoid sending secrets by text.",
                ),
            ),
        ),
        PolicySection(
            Lucide.Bell, "Notifications and one-time codes",
            listOf(
                PolicyBlock.Para(
                    "When a message looks like a one-time code, Ping finds the code on your phone and shows a Copy OTP button. Tapping it copies the code to your clipboard (marked as sensitive where Android supports it) and nothing is sent anywhere. Notifications can show message text on your lock screen depending on your Android settings.",
                ),
            ),
        ),
        PolicySection(
            Lucide.ExternalLink, "Links in messages",
            listOf(
                PolicyBlock.Para(
                    "Web addresses in messages can be tapped. Ping first asks \u201COpen this link?\u201D and, only if you choose Open, hands the address to your browser. Ping never loads link previews and never visits links in the background. Once your browser opens a link, that website can see your phone\u2019s IP address and the address you opened, and its own privacy policy applies. Links in text messages are a common way for scams to reach people, so open only links you expected from senders you trust. You can turn tappable links off in Settings, under SMS & Messaging, or on the privacy step of the setup; links then stay plain text.",
                ),
            ),
        ),
        PolicySection(
            Lucide.Sparkles, "Business logos",
            listOf(
                PolicyBlock.Para(
                    "Ping shows the logo of a bank or brand instead of its initials. Some logos come with the app. For others, Ping asks a logo service (Logo.dev, and Google\u2019s favicon service as a fallback) over the internet. Only the brand\u2019s website name, for example the website of your bank, is sent, together with your phone\u2019s IP address as with any internet request. Your messages, phone numbers, contacts and the sender codes you receive are never sent. Phone numbers are never looked up. Logos are kept on your phone for 24 hours. You can turn the lookup off, or clear the saved logos, in Settings under Message Organization. The logos that come with Ping always show.",
                ),
            ),
        ),
        PolicySection(
            Lucide.Trash2, "Your choices",
            listOf(
                PolicyBlock.Bullets(
                    listOf(
                        "Turn permissions off or change the default SMS app at any time in Android settings.",
                        "Deleting a message or conversation in Ping removes it from your phone when Ping is the default SMS app.",
                        "Use Reset in Ping settings, or clear Ping\u2019s storage in Android settings, to erase its working copy.",
                        "Uninstalling Ping removes everything it stored.",
                    ),
                    disc = true,
                ),
            ),
        ),
        PolicySection(
            Lucide.Baby, "Children",
            listOf(PolicyBlock.Para("Ping is a general-purpose messaging app and does not knowingly collect any information from anyone.")),
        ),
        PolicySection(
            Lucide.RefreshCw, "Changes to this policy",
            listOf(
                PolicyBlock.Para(
                    "If Ping\u2019s handling of data ever changes, this page will be updated and the date at the top will change. Ping will not start collecting data without telling you here first.",
                ),
            ),
        ),
        PolicySection(
            Lucide.Code, "Open source",
            listOf(
                PolicyBlock.Para(
                    "Ping is open source. Its code is public at github.com/adssaketh/Ping, so anyone can check that it does what this policy says. Its spam protection is built from the Indian Telecom SMS Spam Collection by junioralive (github.com/junioralive/india-spam-sms-classification), used under the terms of that repository. Full credits are in the README and THIRD_PARTY_NOTICES.md of that repository.",
                ),
            ),
        ),
        PolicySection(
            Lucide.Mail, "Contact",
            listOf(PolicyBlock.Para("Questions about privacy? Reach the developer through the Ping project page on GitHub (github.com/adssaketh/Ping).")),
        ),
    )
}
