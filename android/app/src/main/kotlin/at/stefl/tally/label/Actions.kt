package at.stefl.tally.label

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.PersistableBundle
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import at.stefl.tally.explain.CalendarEntry
import at.stefl.tally.explain.ContactCard
import at.stefl.tally.explain.Wifi
import java.io.File
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Hands things over to other apps, always in a form that the person sees and confirms there. The
 * app needs no permission for any of it. False when no app takes it.
 */
class Actions(private val context: Context) {
    private fun start(intent: Intent): Boolean =
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }

    fun open(url: String): Boolean = start(Intent(Intent.ACTION_VIEW, url.toUri()))

    /** Private text is marked, so that Android and keyboards don't show it. */
    fun copy(text: String, isPrivate: Boolean) {
        val clip = ClipData.newPlainText("", text)
        if (isPrivate) {
            val name =
                if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE
                else "android.content.extra.IS_SENSITIVE"
            clip.description.extras = PersistableBundle().apply { putBoolean(name, true) }
        }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    }

    /** With the search app of the phone, else in the browser. */
    fun search(words: String): Boolean =
        start(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, words)) ||
            open("https://duckduckgo.com/?q=" + Uri.encode(words))

    fun addToCalendar(entry: CalendarEntry): Boolean {
        val intent =
            Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, entry.title)
                .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, entry.isAllDay)
        var (start, end) = entry.start to entry.end
        if (entry.isAllDay) {
            // Whole days are counted in UTC, and end with the start of the next one.
            val here = ZoneId.systemDefault()
            start = start.atZone(here).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC)
            val last = end.atZone(here).toLocalDate().plusDays(1)
            end = last.atStartOfDay().toInstant(ZoneOffset.UTC)
        }
        intent
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start.toEpochMilli())
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end.toEpochMilli())
        if (!entry.isAllDay && entry.zone != null) {
            intent.putExtra(CalendarContract.Events.EVENT_TIMEZONE, entry.zone.id)
        }
        if (entry.place.isNotEmpty()) {
            intent.putExtra(CalendarContract.Events.EVENT_LOCATION, entry.place)
        }
        if (entry.notes.isNotEmpty()) {
            intent.putExtra(CalendarContract.Events.DESCRIPTION, entry.notes)
        }
        if (entry.repeatsDaily) intent.putExtra(CalendarContract.Events.RRULE, "FREQ=DAILY")
        return start(intent)
    }

    fun add(card: ContactCard): Boolean {
        fun row(type: String, vararg values: Pair<String, String>) =
            ContentValues().apply {
                put(ContactsContract.Data.MIMETYPE, type)
                values.forEach { put(it.first, it.second) }
            }
        val rows =
            card.phones.map {
                row(
                    CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                    CommonDataKinds.Phone.NUMBER to it,
                )
            } +
                card.mails.map {
                    row(
                        CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                        CommonDataKinds.Email.ADDRESS to it,
                    )
                } +
                card.websites.map {
                    row(
                        CommonDataKinds.Website.CONTENT_ITEM_TYPE,
                        CommonDataKinds.Website.URL to it,
                    )
                }
        val name =
            card.fullName.ifEmpty {
                listOf(card.givenName, card.familyName).filter { it.isNotEmpty() }.joinToString(" ")
            }
        val intent =
            Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
                .putExtra(ContactsContract.Intents.Insert.NAME, name)
                .putExtra(ContactsContract.Intents.Insert.COMPANY, card.organization)
                .putExtra(ContactsContract.Intents.Insert.POSTAL, card.address)
                .putParcelableArrayListExtra(
                    ContactsContract.Intents.Insert.DATA,
                    ArrayList(rows),
                )
        return start(intent)
    }

    /** The dialog of Android that saves a network. Null when it can't take this one. */
    fun joinIntent(wifi: Wifi): Intent? {
        if (Build.VERSION.SDK_INT < 30 || wifi.security == "WEP") return null
        return try {
            Intent(Settings.ACTION_WIFI_ADD_NETWORKS)
                .putParcelableArrayListExtra(
                    Settings.EXTRA_WIFI_NETWORK_LIST,
                    arrayListOf(suggestion(wifi)),
                )
        } catch (_: IllegalArgumentException) {
            // Such as a password that is too short.
            null
        }
    }

    @RequiresApi(30)
    private fun suggestion(wifi: Wifi): WifiNetworkSuggestion {
        val builder =
            WifiNetworkSuggestion.Builder().setSsid(wifi.name).setIsHiddenSsid(wifi.isHidden)
        val password = wifi.password ?: return builder.build()
        val isNew = wifi.security == "SAE" || wifi.security == "WPA3"
        return (if (isNew) builder.setWpa3Passphrase(password)
            else builder.setWpa2Passphrase(password))
            .build()
    }

    fun openWifiSettings(): Boolean = start(Intent(Settings.ACTION_WIFI_SETTINGS))

    fun share(text: String): Boolean =
        choose(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text))

    fun share(image: Bitmap): Boolean =
        share("code.png", "image/png") { image.compress(Bitmap.CompressFormat.PNG, 100, it) }

    fun shareTable(name: String, text: String): Boolean =
        share("$name.csv", "text/csv") { it.write(text.toByteArray()) }

    /** The file is deleted later (AppModel.refresh). */
    private fun share(
        name: String,
        type: String,
        write: (java.io.OutputStream) -> Unit,
    ): Boolean {
        val file = File(context.cacheDir, "shared/$name")
        file.parentFile?.mkdirs()
        file.outputStream().use(write)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val intent = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
        intent.clipData = ClipData.newRawUri("", uri)
        return choose(intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    private fun choose(intent: Intent) = start(Intent.createChooser(intent, null))
}
