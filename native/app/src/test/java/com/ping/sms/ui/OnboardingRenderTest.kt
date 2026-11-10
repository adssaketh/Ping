package com.ping.sms.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.platform.SetupStatus
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.ui.info.PolicyInfo
import com.ping.sms.ui.onboarding.OnboardingCallbacks
import com.ping.sms.ui.onboarding.OnboardingContent
import com.ping.sms.ui.onboarding.OnboardingUi
import com.ping.sms.ui.onboarding.StepId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Every setup step as a PNG, light and dark (build/renders/onboarding-*.png). The blobs are drawn as gradients, so they show here too. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h892dp-xxhdpi", sdk = [35])
class OnboardingRenderTest {
    @get:Rule val rule = createComposeRule()

    private fun render(name: String, step: StepId, dark: Boolean, status: SetupStatus, accepted: Boolean = false, restrictedAck: Boolean = false, busy: Boolean = false) {
        rule.mainClock.autoAdvance = false // infinite animations (blobs, ring) never go idle
        rule.setContent {
            CompositionLocalProvider(LocalPingColors provides PingColors(PingSlots.Baseline, dark)) {
                Box(Modifier.size(412.dp, 892.dp)) {
                    OnboardingContent(
                        step, 1,
                        OnboardingUi(PingSettings(privacyAcceptedVersion = if (accepted) PolicyInfo.Version else null), status, restrictedAck, busy, reduceMotion = false),
                        OnboardingCallbacks(),
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(1500)
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "onboarding-$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val none = SetupStatus(sdkInt = 35)
    private val all = SetupStatus(sms = true, contacts = true, notifications = true, sdkInt = 35)

    @Test fun welcomeLight() = render("welcome-light", StepId.Welcome, false, none)
    @Test fun welcomeDark() = render("welcome-dark", StepId.Welcome, true, none)
    @Test fun privacyLight() = render("privacy-light", StepId.Privacy, false, none)
    @Test fun privacyAcceptedDark() = render("privacy-accepted-dark", StepId.Privacy, true, none, accepted = true)
    @Test fun themeLight() = render("theme-light", StepId.Theme, false, none, accepted = true)
    @Test fun restrictedLight() = render("restricted-light", StepId.Restricted, false, none, accepted = true)
    @Test fun smsLight() = render("sms-light", StepId.Sms, false, none, accepted = true)
    @Test fun smsBlockedDark() = render("sms-blocked-dark", StepId.Sms, true, SetupStatus(smsBlocked = true, sdkInt = 35), accepted = true)
    @Test fun notificationsGrantedLight() = render("notifications-granted-light", StepId.Notifications, false, all, accepted = true)
    @Test fun summaryMissingLight() = render("summary-missing-light", StepId.Summary, false, SetupStatus(sms = true, sdkInt = 35), accepted = true)
    @Test fun summaryDoneDark() = render("summary-done-dark", StepId.Summary, true, all, accepted = true, restrictedAck = true)
}
