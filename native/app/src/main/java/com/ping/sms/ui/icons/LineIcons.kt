// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Source: core/design/src/main/kotlin/com/dhananjaytech/messages/design/icon/LineIcons.kt
package com.ping.sms.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Our own line icons: 24 dp, 1.75 stroke, with a soft fill of the same colour. Tint them like any icon. */
object LineIcons {
    val Message: ImageVector by icon("Message", duo("M4 6.5A2.5 2.5 0 0 1 6.5 4h11A2.5 2.5 0 0 1 20 6.5v7a2.5 2.5 0 0 1-2.5 2.5H11l-4.5 4v-4A2.5 2.5 0 0 1 4 13.5z"), line("M8.5 8.5h7M8.5 11.5h4"))
    val Bell: ImageVector by icon("Bell", duo("M6 10a6 6 0 0 1 12 0c0 5 2 6.5 2 6.5H4S6 15 6 10z"), line("M10 19.8a2.2 2.2 0 0 0 4 0"))
    val Wallet: ImageVector by icon("Wallet", duo("M4 7.5A2.5 2.5 0 0 1 6.5 5H17v3h1.5A1.5 1.5 0 0 1 20 9.5v8a1.5 1.5 0 0 1-1.5 1.5h-12A2.5 2.5 0 0 1 4 16.5z"), line("M4 7.5C4 8 5 8 6.5 8H17M16 13.5h.01"))
    val Gear: ImageVector by icon("Gear", duo("M10.3 3.8h3.4l.5 2.3 1.9 1.1 2.2-.8 1.7 3-1.7 1.5v2.2l1.7 1.5-1.7 3-2.2-.8-1.9 1.1-.5 2.3h-3.4l-.5-2.3-1.9-1.1-2.2.8-1.7-3 1.7-1.5v-2.2L4 9.4l1.7-3 2.2.8 1.9-1.1z"), line("M9.4 12a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0z"))
    val Search: ImageVector by icon("Search", line("M4.5 11a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0z"), line("M16 16l4 4"))
    val Pencil: ImageVector by icon("Pencil", duo("M5 19l1-4L16 5a2.1 2.1 0 0 1 3 3L9 18z"), line("M14 7l3 3"))
    val Key: ImageVector by icon("Key", duo("M4 14.5a4.5 4.5 0 1 0 9 0a4.5 4.5 0 1 0 -9 0z"), line("M12 11.5L19.5 4M16 7.5l2.5 2.5"))
    /** A one-time code: digits, because the padlock means that something is locked. */
    val Code: ImageVector by icon("Code", duo("M6 6h12a2.8 2.8 0 0 1 2.8 2.8v6.4a2.8 2.8 0 0 1 -2.8 2.8h-12a2.8 2.8 0 0 1 -2.8 -2.8v-6.4a2.8 2.8 0 0 1 2.8 -2.8z"), line("M6.4 10.4l1.2-.9v5M10.4 10.6a1.5 1.5 0 0 1 2.9.5c0 1-2.9 1.9-2.9 3.4h3M16 9.5h2.3l-1.4 1.8a1.6 1.6 0 1 1 -1.2 2.6", 1.4f))
    val Swap: ImageVector by icon("Swap", line("M5 9h13l-3.5-3.5M19 15H6l3.5 3.5"))
    val Rupee: ImageVector by icon("Rupee", duo("M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z"), line("M9 8h6M9 11h6M9 8h1.5a3 3 0 0 1 0 6H9l4 3"))
    val Bill: ImageVector by icon("Bill", duo("M6 3.5h12v17l-2-1.5-2 1.5-2-1.5-2 1.5-2-1.5-2 1.5z"), line("M9 8h6M9 11.5h6"))
    val Bolt: ImageVector by icon("Bolt", duo("M13 3L5.5 13.5H11L10 21l8-11h-5.5z"))
    val Train: ImageVector by icon("Train", duo("M8.5 3.5h7a3 3 0 0 1 3 3v7a3 3 0 0 1 -3 3h-7a3 3 0 0 1 -3 -3v-7a3 3 0 0 1 3 -3z"), line("M5.5 11h13M8 20.5l2-4M16 20.5l-2-4M9 14h.01M15 14h.01"))
    val Box: ImageVector by icon("Box", duo("M4 7.8L12 4l8 3.8v8.4L12 20l-8-3.8z"), line("M4 7.8l8 3.7 8-3.7M12 11.5V20M8 6l8 3.8"))
    val Tag: ImageVector by icon("Tag", duo("M4 5.5A1.5 1.5 0 0 1 5.5 4H12l8 8-7.5 7.5a1 1 0 0 1-1.4 0L4 12.3z"), line("M8.3 8.3h.01"))
    val Cap: ImageVector by icon("Cap", duo("M12 5l9 4-9 4-9-4z"), line("M7 11v4.5c1.5 1.5 3 2 5 2s3.5-.5 5-2V11M21 9v5"))
    val ShieldAlert: ImageVector by icon("ShieldAlert", duo("M12 3.5l7 2.5v5.5c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6z"), line("M9.5 9.5l5 5M14.5 9.5l-5 5"))
    val User: ImageVector by icon("User", duo("M8 8.5a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z"), duo("M4.5 20c.5-4 3.5-6 7.5-6s7 2 7.5 6"))
    val Users: ImageVector by icon("Users", duo("M5.5 8.5a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0z"), duo("M2.5 19c.4-3.6 3-5.3 6.5-5.3s6.1 1.7 6.5 5.3"), line("M15.5 5.3a3.4 3.4 0 0 1 0 6.4M18 14.2c2 .7 3.2 2.3 3.5 4.8"))
    val Film: ImageVector by icon("Film", duo("M4 9V6.5A1.5 1.5 0 0 1 5.5 5h13A1.5 1.5 0 0 1 20 6.5V9a3 3 0 0 0 0 6v2.5a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 17.5V15a3 3 0 0 0 0-6z"), line("M14.5 5v2M14.5 11v2M14.5 17v2"))
    val Health: ImageVector by icon("Health", duo("M12 20S4 15.5 4 9.5A4.5 4.5 0 0 1 12 7a4.5 4.5 0 0 1 8 2.5C20 15.5 12 20 12 20z"), line("M12 10v5M9.5 12.5h5"))
    val Card: ImageVector by icon("Card", duo("M6 5.5h12a2.5 2.5 0 0 1 2.5 2.5v8a2.5 2.5 0 0 1 -2.5 2.5h-12a2.5 2.5 0 0 1 -2.5 -2.5v-8a2.5 2.5 0 0 1 2.5 -2.5z"), line("M3.5 10h17M7 15h3"))
    val ShieldCheck: ImageVector by icon("ShieldCheck", duo("M12 3.5l7 2.5v5.5c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6z"), line("M9 12l2.2 2.2L15.3 10"))
    val Back: ImageVector by icon("Back", line("M19 12H5M11 6l-6 6 6 6"))
    val Phone: ImageVector by icon("Phone", duo("M5 4.5h3.5l1.5 4-2 1.5a11 11 0 0 0 6 6l1.5-2 4 1.5V19a1.5 1.5 0 0 1-1.6 1.5A15.5 15.5 0 0 1 3.5 6.1 1.5 1.5 0 0 1 5 4.5z"))
    val Palette: ImageVector by icon("Palette", duo("M12 3.5a8.5 8.5 0 1 0 0 17c1.3 0 1.8-.9 1.5-1.9-.5-1.5.3-2.6 1.9-2.6h1.9c2 0 3.2-1.4 3.2-3.4 0-5-3.8-9.1-8.5-9.1z"), line("M8 11h.01M11 7.8h.01M15.5 9h.01"))
    val Plus: ImageVector by icon("Plus", line("M12 5v14M5 12h14"))
    val Send: ImageVector by icon("Send", duo("M4.5 5l15.5 7-15.5 7 2-7z"), line("M6.5 12H13"))
    val Copy: ImageVector by icon("Copy", duo("M11 8.5h6a2.5 2.5 0 0 1 2.5 2.5v6a2.5 2.5 0 0 1 -2.5 2.5h-6a2.5 2.5 0 0 1 -2.5 -2.5v-6a2.5 2.5 0 0 1 2.5 -2.5z"), line("M5.5 15A1.5 1.5 0 0 1 4.5 13.5V6A1.5 1.5 0 0 1 6 4.5h7.5A1.5 1.5 0 0 1 15 5.5"))
    val Check: ImageVector by icon("Check", line("M5 12.5l4.5 4.5L19 7.5"))
    val Eye: ImageVector by icon("Eye", duo("M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z"), line("M9.3 12a2.7 2.7 0 1 0 5.4 0a2.7 2.7 0 1 0 -5.4 0z"))
    val EyeOff: ImageVector by icon("EyeOff", line("M4 4l16 16M9.5 5.9A9 9 0 0 1 12 5.5c6 0 9.5 6.5 9.5 6.5a17 17 0 0 1-3 3.7M6 7.7A16.5 16.5 0 0 0 2.5 12S6 18.5 12 18.5c1.5 0 2.8-.4 4-1M10 10.2a2.7 2.7 0 0 0 3.7 3.8"))
    val ChevronRight: ImageVector by icon("ChevronRight", line("M9.5 6l6 6-6 6"))
    val ChevronLeft: ImageVector by icon("ChevronLeft", line("M14.5 6l-6 6 6 6"))
    val ChevronDown: ImageVector by icon("ChevronDown", line("M6 9.5l6 6 6-6"))
    val ChevronUp: ImageVector by icon("ChevronUp", line("M6 14.5l6-6 6 6"))
    val PinFilled: ImageVector by icon("PinFilled", solid("M9 3h6l-.6 6.2L17.5 13v1.5h-11V13l3.1-3.8z"), line("M12 14.5V21"))
    val Pin: ImageVector by icon("Pin", duo("M9 4h6l-.6 5.5 3.1 3.5v1.5h-11V13l3.1-3.5z"), line("M12 14.5V20.5"))
    val Star: ImageVector by icon("Star", duo("M12 4l2.5 5.2 5.7.8-4.1 4 1 5.7-5.1-2.7-5.1 2.7 1-5.7-4.1-4 5.7-.8z"))
    val StarFilled: ImageVector by icon("StarFilled", solid("M12 3.2l2.8 5.7 6.2.9-4.5 4.4 1.1 6.2-5.6-3-5.6 3 1.1-6.2L3 9.8l6.2-.9z"))
    val Trash: ImageVector by icon("Trash", duo("M6 7.5h12l-1 11a1.7 1.7 0 0 1-1.7 1.5H8.7A1.7 1.7 0 0 1 7 18.5z"), line("M4 7.5h16M9.5 7V5A1 1 0 0 1 10.5 4h3a1 1 0 0 1 1 1v2"))
    val Archive: ImageVector by icon("Archive", line("M4.7 4.5h14.6a1.2 1.2 0 0 1 1.2 1.2v2.1a1.2 1.2 0 0 1 -1.2 1.2h-14.6a1.2 1.2 0 0 1 -1.2 -1.2v-2.1a1.2 1.2 0 0 1 1.2 -1.2z"), duo("M5 9v9.5A1.5 1.5 0 0 0 6.5 20h11a1.5 1.5 0 0 0 1.5-1.5V9"), line("M10 13h4"))
    val Move: ImageVector by icon("Move", duo("M3.5 7A1.5 1.5 0 0 1 5 5.5h4.5l2 2.5H19A1.5 1.5 0 0 1 20.5 9.5v8A1.5 1.5 0 0 1 19 19H5a1.5 1.5 0 0 1-1.5-1.5z"), line("M9 13.5h6M12.5 11l2.5 2.5-2.5 2.5"))
    val MailOpen: ImageVector by icon("MailOpen", duo("M4 10l8-5.5L20 10v8a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 18z"), line("M4 10.5l8 5 8-5"))
    val Clock: ImageVector by icon("Clock", duo("M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z"), line("M12 7.5V12l3 2"))
    val Image: ImageVector by icon("Image", duo("M7 4.5h10a3 3 0 0 1 3 3v9a3 3 0 0 1 -3 3h-10a3 3 0 0 1 -3 -3v-9a3 3 0 0 1 3 -3z"), line("M4.5 16.5l4.5-4.5 4 4 2.5-2.5 4 4M15 9h.01"))
    val File: ImageVector by icon("File", duo("M6.5 3.5H14l4.5 4.5v11a1.5 1.5 0 0 1-1.5 1.5H6.5A1.5 1.5 0 0 1 5 19V5a1.5 1.5 0 0 1 1.5-1.5z"), line("M14 3.5V8h4.5"))
    val Place: ImageVector by icon("Place", duo("M12 21s-6.5-6-6.5-11a6.5 6.5 0 0 1 13 0c0 5-6.5 11-6.5 11z"), line("M9.7 10a2.3 2.3 0 1 0 4.6 0a2.3 2.3 0 1 0 -4.6 0z"))
    val Alert: ImageVector by icon("Alert", duo("M12 4l9 15.5H3z"), line("M12 10v4.5M12 17h.01"))
    val Lock: ImageVector by icon("Lock", duo("M7.5 10.5h9a2.5 2.5 0 0 1 2.5 2.5v4.5a2.5 2.5 0 0 1 -2.5 2.5h-9a2.5 2.5 0 0 1 -2.5 -2.5v-4.5a2.5 2.5 0 0 1 2.5 -2.5z"), line("M8 10.5V8a4 4 0 0 1 8 0v2.5"))
    val Cloud: ImageVector by icon("Cloud", duo("M7 18.5a4.3 4.3 0 0 1-.5-8.5 5.8 5.8 0 0 1 11.2 1.3A3.7 3.7 0 0 1 17 18.5z"), line("M12 16v-4.5M10 13.3l2-2 2 2"))
    val SaveToPhone: ImageVector by icon("SaveToPhone", duo("M9 3.5h6a2.5 2.5 0 0 1 2.5 2.5v12a2.5 2.5 0 0 1 -2.5 2.5h-6a2.5 2.5 0 0 1 -2.5 -2.5v-12a2.5 2.5 0 0 1 2.5 -2.5z"), line("M12 7.5v5.5M9.8 11l2.2 2.2 2.2-2.2M10.5 17.3h3"))
    val Swipe: ImageVector by icon("Swipe", duo("M10 5h4a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-4a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z"), line("M5 9l-2.5 3L5 15M19 9l2.5 3-2.5 3"))
    val Tabs: ImageVector by icon("Tabs", duo("M6 9h12a2.5 2.5 0 0 1 2.5 2.5v5.5a2.5 2.5 0 0 1 -2.5 2.5h-12a2.5 2.5 0 0 1 -2.5 -2.5v-5.5a2.5 2.5 0 0 1 2.5 -2.5z"), line("M5 5.5h4M12 5.5h3M18.5 5.5h.5"))
    val Sim: ImageVector by icon("Sim", duo("M6.5 3.5h7.5L18.5 8v11a1.5 1.5 0 0 1-1.5 1.5H7A1.5 1.5 0 0 1 5.5 19V4.5z"), line("M9 12h6v5H9zM12 12v5"))
    val Basket: ImageVector by icon("Basket", duo("M4 9.5h16l-1.6 8.7a1.6 1.6 0 0 1-1.6 1.3H7.2a1.6 1.6 0 0 1-1.6-1.3z"), line("M8 9.5l2.5-5M16 9.5l-2.5-5M9.5 13v3M14.5 13v3"))
    val Bowl: ImageVector by icon("Bowl", duo("M3.5 11.5h17a8.5 8.5 0 0 1-5 7.5h-7a8.5 8.5 0 0 1-5-7.5z"), line("M9 8.5c-1.2-1.5 1-2.5 0-4M13 8.5c-1.2-1.5 1-2.5 0-4"))
    val Car: ImageVector by icon("Car", duo("M4 13l1.8-5.3A2 2 0 0 1 7.7 6.3h8.6a2 2 0 0 1 1.9 1.4L20 13v4.5H4z"), line("M4.5 12.5h15M7.5 15h.01M16.5 15h.01M6 17.5v2M18 17.5v2"))
    val Spark: ImageVector by icon("Spark", duo("M11 4l1.8 5.2L18 11l-5.2 1.8L11 18l-1.8-5.2L4 11l5.2-1.8z"), line("M18.5 16v4M16.5 18h4"))
    val Help: ImageVector by icon("Help", duo("M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z"), line("M9.7 9.7a2.4 2.4 0 1 1 3.3 2.2c-.7.3-1 .8-1 1.6M12 16.5h.01"))
    val Close: ImageVector by icon("Close", line("M6.5 6.5l11 11M17.5 6.5l-11 11"))
    val Calendar: ImageVector by icon("Calendar", duo("M6.5 5.5h11a2.5 2.5 0 0 1 2.5 2.5v9.5a2.5 2.5 0 0 1 -2.5 2.5h-11a2.5 2.5 0 0 1 -2.5 -2.5v-9.5a2.5 2.5 0 0 1 2.5 -2.5z"), line("M4 10h16M8.5 3.5v3.5M15.5 3.5v3.5"))
    val ArrowUpRight: ImageVector by icon("ArrowUpRight", line("M7 17L17 7M9 7h8v8"))
    val ArrowDownLeft: ImageVector by icon("ArrowDownLeft", line("M17 7L7 17M15 17H7V9"))
    val OpenExternal: ImageVector by icon("OpenExternal", line("M9 6.5H6A1.5 1.5 0 0 0 4.5 8v10A1.5 1.5 0 0 0 6 19.5h10a1.5 1.5 0 0 0 1.5-1.5v-3M13.5 4.5h6v6M19 5l-8 8"))
    val Sun: ImageVector by icon("Sun", duo("M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z"), line("M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6L7 7M17 17l1.4 1.4M5.6 18.4L7 17M17 7l1.4-1.4"))
    val Moon: ImageVector by icon("Moon", duo("M19.5 14.5A8 8 0 0 1 9.5 4.5a8 8 0 1 0 10 10z"))
    val Chart: ImageVector by icon("Chart", duo("M12 3.5a8.5 8.5 0 1 0 8.5 8.5H12z"), line("M15.5 3.8a8.5 8.5 0 0 1 4.7 4.7h-4.7z"))
    val Reset: ImageVector by icon("Reset", line("M5 5v4.5h4.5M5.5 9.5A7.5 7.5 0 1 1 4.5 13"))
    val Grid: ImageVector by icon("Grid", duo("M5.8 4h2.9a1.8 1.8 0 0 1 1.8 1.8v2.9a1.8 1.8 0 0 1 -1.8 1.8h-2.9a1.8 1.8 0 0 1 -1.8 -1.8v-2.9a1.8 1.8 0 0 1 1.8 -1.8z"), duo("M15.3 4h2.9a1.8 1.8 0 0 1 1.8 1.8v2.9a1.8 1.8 0 0 1 -1.8 1.8h-2.9a1.8 1.8 0 0 1 -1.8 -1.8v-2.9a1.8 1.8 0 0 1 1.8 -1.8z"), duo("M5.8 13.5h2.9a1.8 1.8 0 0 1 1.8 1.8v2.9a1.8 1.8 0 0 1 -1.8 1.8h-2.9a1.8 1.8 0 0 1 -1.8 -1.8v-2.9a1.8 1.8 0 0 1 1.8 -1.8z"), duo("M15.3 13.5h2.9a1.8 1.8 0 0 1 1.8 1.8v2.9a1.8 1.8 0 0 1 -1.8 1.8h-2.9a1.8 1.8 0 0 1 -1.8 -1.8v-2.9a1.8 1.8 0 0 1 1.8 -1.8z"))
    val Up1: ImageVector by icon("Up1", line("M12 19V5M6 11l6-6 6 6"))
    val Dn1: ImageVector by icon("Dn1", line("M12 5v14M6 13l6 6 6-6"))
    val List: ImageVector by icon("List", line("M9 6.5h11M9 12h11M9 17.5h11"), line("M4.5 6.5h.01M4.5 12h.01M4.5 17.5h.01"))
    val More: ImageVector by icon("More", line("M12 5.5h.01M12 12h.01M12 18.5h.01", 2.6f))
    val Globe: ImageVector by icon("Globe", duo("M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z"), line("M3.5 12h17M12 3.5c3 2.5 3 14.5 0 17M12 3.5c-3 2.5-3 14.5 0 17"))
    val Finger: ImageVector by icon("Finger", line("M6 9.5a6.5 6.5 0 0 1 12.5 2c0 3-.3 5-1 7M5.5 13c0 2-.3 3.3-1 4.5M8.8 19.5c1-2 1.2-4.5 1.2-7.5a2 2 0 0 1 4 0c0 3.5-.4 6-1.3 8.5"))
    val Grip: ImageVector by icon("Grip", line("M5 9h14M5 15h14"))
    val Link: ImageVector by icon("Link", line("M10 14a4 4 0 0 0 5.7 0l3-3A4 4 0 0 0 13 5.3l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3A4 4 0 0 0 11 18.7l1-1"))
    val Flag: ImageVector by icon("Flag", duo("M6 4.5h11l-2 4 2 4H6z"), line("M6 20.5v-16"))
    val Info: ImageVector by icon("Info", duo("M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z"), line("M12 11.5V16M12 8h.01"))
    val Reply: ImageVector by icon("Reply", line("M9.5 6L4.5 11l5 5M5 11h8.5a6 6 0 0 1 6 6v1"))
    val Mute: ImageVector by icon("Mute", duo("M6 10a6 6 0 0 1 12 0c0 5 2 6.5 2 6.5H4S6 15 6 10z"), line("M4 4l16 16"))
    val Share: ImageVector by icon("Share", line("M12 15V4.5M8.5 7.5L12 4l3.5 3.5M6 11.5v7A1.5 1.5 0 0 0 7.5 20h9a1.5 1.5 0 0 0 1.5-1.5v-7"))
    val Home: ImageVector by icon("Home", duo("M4 11l8-6.5 8 6.5v7.5a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 18.5z"))
    val Work: ImageVector by icon("Work", duo("M5.5 8h13a2 2 0 0 1 2 2v7.5a2 2 0 0 1 -2 2h-13a2 2 0 0 1 -2 -2v-7.5a2 2 0 0 1 2 -2z"), line("M9 8V6.5A1.5 1.5 0 0 1 10.5 5h3A1.5 1.5 0 0 1 15 6.5V8M3.5 13h17"))
    val Minus: ImageVector by icon("Minus", line("M5 12h14"))
    val Plane: ImageVector by icon("Plane", duo("M10.4 9V4.9a1.6 1.6 0 0 1 3.2 0V9l7 4.3v2l-7-2.1v4.3l2.1 1.6v1.5L12 19.6l-3.7 1v-1.5l2.1-1.6v-4.3l-7 2.1v-2z"))
    val Bus: ImageVector by icon("Bus", duo("M7 4h10a2.5 2.5 0 0 1 2.5 2.5V17h-15V6.5A2.5 2.5 0 0 1 7 4z"), line("M4.5 11.5h15M7 17v2.5M17 17v2.5M8 14.3h.01M16 14.3h.01"))
    val Ship: ImageVector by icon("Ship", duo("M4 13.5l8-2.5 8 2.5-2 5H6z"), line("M7 12.5v-5h10v5M12 7.5v-3M3.5 21c1.5 0 1.5-1 3-1s1.5 1 3 1 1.5-1 3-1 1.5 1 3 1 1.5-1 3-1"))
    val Camera: ImageVector by icon("Camera", duo("M4 9a2 2 0 0 1 2-2h2l1.5-2.5h5L16 7h2a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z"), line("M8.6 13a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0-6.8 0"))
    val Play: ImageVector by icon("Play", duo("M8 5.5l11 6.5-11 6.5z"))
    val TextSelect: ImageVector by icon("TextSelect", line("M9 4h6M12 4v16M9 20h6"))

    /** The same icon with a stronger fill, for the selected tab. */
    fun strong(icon: ImageVector): ImageVector = strongCache.getOrPut(icon.name) {
        specs[icon.name]?.let { build(icon.name + "Strong", it, 0.42f) } ?: icon
    }

    /** The same icon without any fill, for users who chose thin lines. */
    fun plain(icon: ImageVector): ImageVector = plainCache.getOrPut(icon.name) {
        specs[icon.name]?.let { build(icon.name + "Plain", it, 0f) } ?: icon
    }

    /** Icons by the short names that the prototype uses, so settings can store an icon as text. */
    val byKey: Map<String, () -> ImageVector> = mapOf(
        "msg" to { Message },
        "bell" to { Bell },
        "wallet" to { Wallet },
        "gear" to { Gear },
        "search" to { Search },
        "pencil" to { Pencil },
        "key" to { Key },
        "code" to { Code },
        "swap" to { Swap },
        "rupee" to { Rupee },
        "bill" to { Bill },
        "bolt" to { Bolt },
        "train" to { Train },
        "box" to { Box },
        "tag" to { Tag },
        "cap" to { Cap },
        "shield" to { ShieldAlert },
        "user" to { User },
        "users" to { Users },
        "film" to { Film },
        "doc" to { Health },
        "card" to { Card },
        "bike" to { ShieldCheck },
        "back" to { Back },
        "phone" to { Phone },
        "pal" to { Palette },
        "plus" to { Plus },
        "send" to { Send },
        "copy" to { Copy },
        "check" to { Check },
        "eye" to { Eye },
        "eyeoff" to { EyeOff },
        "r" to { ChevronRight },
        "dn" to { ChevronDown },
        "up" to { ChevronUp },
        "pin" to { PinFilled },
        "pinl" to { Pin },
        "star" to { Star },
        "starf" to { StarFilled },
        "trash" to { Trash },
        "arch" to { Archive },
        "move" to { Move },
        "open" to { MailOpen },
        "clock" to { Clock },
        "img" to { Image },
        "file" to { File },
        "place" to { Place },
        "alert" to { Alert },
        "lock" to { Lock },
        "cloud" to { Cloud },
        "save" to { SaveToPhone },
        "swipe" to { Swipe },
        "tabs" to { Tabs },
        "sim" to { Sim },
        "cart" to { Basket },
        "bowl" to { Bowl },
        "car" to { Car },
        "spark" to { Spark },
        "ask" to { Help },
        "x" to { Close },
        "cal" to { Calendar },
        "out" to { ArrowUpRight },
        "inn" to { ArrowDownLeft },
        "ext" to { OpenExternal },
        "sun" to { Sun },
        "moon" to { Moon },
        "chart" to { Chart },
        "reset" to { Reset },
        "grid" to { Grid },
        "up1" to { Up1 },
        "dn1" to { Dn1 },
        "list" to { List },
        "more" to { More },
        "globe" to { Globe },
        "finger" to { Finger },
        "grip" to { Grip },
        "link" to { Link },
        "flag" to { Flag },
        "info" to { Info },
        "reply" to { Reply },
        "mute" to { Mute },
        "share" to { Share },
        "home" to { Home },
        "work" to { Work },
        "minus" to { Minus },
        "plane" to { Plane },
        "bus" to { Bus },
        "ship" to { Ship },
        "camera" to { Camera },
        "play" to { Play },
    )
}

private enum class PathKind { Line, Duo, Solid }

private class IconPath(val kind: PathKind, val data: String, val width: Float = 1.75f)

private fun line(data: String, width: Float = 1.75f) = IconPath(PathKind.Line, data, width)
private fun duo(data: String) = IconPath(PathKind.Duo, data)
private fun solid(data: String) = IconPath(PathKind.Solid, data)

private val specs = HashMap<String, List<IconPath>>()
private val strongCache = HashMap<String, ImageVector>()
private val plainCache = HashMap<String, ImageVector>()

private fun icon(name: String, vararg paths: IconPath): Lazy<ImageVector> {
    specs[name] = paths.toList()
    return lazy(LazyThreadSafetyMode.NONE) { build(name, paths.toList(), 0.24f) }
}

/** They point along the text, so they turn round in Urdu and other languages that start at the right. */
private val mirrored = setOf("Back", "ChevronRight", "ChevronLeft", "Send", "Reply", "OpenExternal", "Move")

private fun build(name: String, paths: List<IconPath>, fill: Float): ImageVector {
    val ink = SolidColor(Color.Black)
    return ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = name in mirrored).apply {
        for (path in paths) {
            val nodes = addPathNodes(path.data)
            if (path.kind == PathKind.Solid || (path.kind == PathKind.Duo && fill > 0f)) addPath(nodes, fill = ink, fillAlpha = if (path.kind == PathKind.Solid) 1f else fill)
            if (path.kind != PathKind.Solid) {
                addPath(nodes, stroke = ink, strokeLineWidth = path.width, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            }
        }
    }.build()
}
