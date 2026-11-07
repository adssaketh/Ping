package com.ping.sms.data.sms

/** One message as the phone's SMS store has it (old `NativeSmsMessage`). `isSent` = type 2; every other type counts as received, like before. */
data class RawSms(
    val id: String,
    val threadId: String,
    val address: String,
    val body: String,
    val date: Long,
    val isRead: Boolean,
    val isSent: Boolean,
    /** SIM subscription id (`sub_id`), null when the phone did not record one (-1 or absent) */
    val subscriptionId: Int? = null,
)

data class YearCount(val year: Int, val count: Int)

/** A contact as read from the phone (old `NativeContact`, one per number). */
data class RawContact(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val hasPhoto: Boolean,
    /** changes whenever the contact's photo changes */
    val photoFileId: String,
)

/** A contact photo: small square JPEG bytes. */
class ContactPhoto(val contactId: String, val jpeg: ByteArray)

sealed interface WriteResult {
    data class Done(val count: Int = 1) : WriteResult
    /** The `dev` build is read-only (master prompt A1b): the action keeps its UI but changes nothing on the phone. */
    data object NotAvailableInTestBuild : WriteResult
    data class Failed(val reason: String) : WriteResult
    data object NotDefaultSmsApp : WriteResult
}

const val NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE = "Not available in the test build"
