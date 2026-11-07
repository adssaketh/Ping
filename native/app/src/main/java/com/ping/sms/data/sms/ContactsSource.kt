package com.ping.sms.data.sms

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.ContactsContract
import java.io.ByteArrayOutputStream

/** Reads the phone's contacts and their pictures. Needs READ_CONTACTS. Blocking: call from a background dispatcher. */
interface ContactsSource {
    fun read(): List<RawContact>
    /** Small square JPEGs (96-256 px) for the given contact ids; contacts without a readable picture are left out. */
    fun readPhotos(ids: List<String>, size: Int = 128): List<ContactPhoto>
}

class PhoneContactsSource(private val context: Context) : ContactsSource {
    override fun read(): List<RawContact> {
        val out = ArrayList<RawContact>()
        val p = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        context.contentResolver.query(
            p,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                ContactsContract.CommonDataKinds.Phone.PHOTO_FILE_ID,
                ContactsContract.CommonDataKinds.Phone.TYPE,
            ),
            null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC",
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val iName = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val iNumber = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val iPhoto = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
            val iFile = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_FILE_ID)
            while (c.moveToNext()) {
                val number = c.getString(iNumber)
                if (number.isNullOrBlank()) continue
                val photoUri = c.getString(iPhoto)
                val fileId = if (iFile >= 0 && !c.isNull(iFile)) c.getString(iFile) else ""
                out.add(
                    RawContact(
                        id = c.getString(iId) ?: "",
                        name = c.getString(iName) ?: number,
                        phoneNumber = number.replace(Regex("\\s+"), ""), // same as the old app (JS replaceAll /\s+/)
                        hasPhoto = !photoUri.isNullOrEmpty() || fileId.isNotEmpty(),
                        photoFileId = fileId,
                    )
                )
            }
        }
        return out
    }

    override fun readPhotos(ids: List<String>, size: Int): List<ContactPhoto> {
        val target = size.coerceIn(48, 256)
        val cr = context.contentResolver
        val out = ArrayList<ContactPhoto>()
        for (id in ids) {
            if (id.isEmpty()) continue
            var source: Bitmap? = null
            var square: Bitmap? = null
            var scaled: Bitmap? = null
            try {
                val contactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id.toLong())
                val data = ContactsContract.Contacts.openContactPhotoInputStream(cr, contactUri, true)?.use { input ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(chunk)
                        if (read == -1) break
                        total += read
                        if (total > 4L * 1024 * 1024) break
                        buffer.write(chunk, 0, read)
                    }
                    buffer.toByteArray()
                } ?: continue
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= target && bounds.outHeight / (sample * 2) >= target) sample *= 2
                source = BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: continue
                val side = minOf(source.width, source.height)
                square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
                scaled = Bitmap.createScaledBitmap(square, target, target, true)
                val bytes = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, bytes)
                out.add(ContactPhoto(id, bytes.toByteArray()))
            } catch (_: Exception) {
                // a contact whose photo cannot be read just keeps its initials
            } finally {
                if (scaled != null && scaled !== square) scaled.recycle()
                if (square != null && square !== source) square.recycle()
                source?.recycle()
            }
        }
        return out
    }
}
