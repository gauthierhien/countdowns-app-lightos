package com.gauthierhien.countdowns

import com.thelightphone.sdk.LightFileShare
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Countdowns live in one JSON file under LightFileShare (files/shared/countdowns/), the only
 * place the Tool Manager and LightOS backups can see, so both can be switched on later
 * without moving the data.
 */
class CountdownStore private constructor(private val fileShare: LightFileShare) {

    @Serializable
    private data class Document(val version: Int = 1, val countdowns: List<Countdown> = emptyList())

    private val _countdowns = MutableStateFlow(load())
    val countdowns: StateFlow<List<Countdown>> = _countdowns.asStateFlow()

    fun find(id: String?): Countdown? = id?.let { wanted -> _countdowns.value.firstOrNull { it.id == wanted } }

    fun upsert(countdown: Countdown) {
        val others = _countdowns.value.filterNot { it.id == countdown.id }
        save(others + countdown)
    }

    fun delete(id: String) = save(_countdowns.value.filterNot { it.id == id })

    /** Removes the countdowns set to delete themselves once past. */
    fun sweep(now: java.time.LocalDateTime) {
        val kept = _countdowns.value.filterNot { it.isReadyForDeletion(now) }
        if (kept.size != _countdowns.value.size) save(kept)
    }

    /** Re-reads the file, e.g. after the Tool Manager replaced it. */
    fun reload() {
        _countdowns.value = load()
    }

    private fun load(): List<Countdown> = runCatching {
        fileShare.read(FILE) { reader -> json.decodeFromString<Document>(reader.readText()).countdowns }
    }.getOrNull().orEmpty()

    private fun save(items: List<Countdown>) {
        val text = json.encodeToString(Document(countdowns = CountdownOrdering.chronological(items)))
        fileShare.writeBytes(FILE, text.toByteArray(Charsets.UTF_8))
        _countdowns.value = items
    }

    companion object {
        const val FILE = "countdowns/countdowns.json"

        private val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        }

        @Volatile private var instance: CountdownStore? = null

        /** The store once a screen has opened it; used by the nightstand view. */
        fun current(): CountdownStore? = instance

        fun get(fileShare: LightFileShare): CountdownStore =
            instance ?: synchronized(this) { instance ?: CountdownStore(fileShare).also { instance = it } }
    }
}
