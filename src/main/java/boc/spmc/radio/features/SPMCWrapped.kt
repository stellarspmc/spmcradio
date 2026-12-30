package boc.spmc.radio.features

import com.sedmelluq.discord.lavaplayer.track.AudioTrack
import net.dv8tion.jda.api.entities.User
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.slf4j.LoggerFactory
import java.io.File
import java.io.FileReader
import java.io.FileWriter
import java.util.concurrent.atomic.AtomicLong

object SPMCWrapped {
	private val log by lazy { LoggerFactory.getLogger(this.javaClass) }
	private val wrappedFile by lazy { File("config/wrapped.json") }
	private var data = JSONObject()

	init {
		try { if (wrappedFile.exists()) data = JSONParser().parse(FileReader(wrappedFile)) as JSONObject }
		catch (e: Exception) { log.error("Failed to load wrapped.json", e) }
	}

	@Synchronized
	fun addUserData(user: User, track: AudioTrack?, joinDuration: Long) {
		if (track == null || user.isBot) return
		val duration = track.position - joinDuration
		if (duration <= 0) return

		@Suppress("UNCHECKED_CAST")
		val songs = data.computeIfAbsent(user.id) { HashMap<String, Long>() } as MutableMap<String, Long>
		songs.merge(track.info.identifier, duration, Long::plus)
	}

	@Synchronized
	fun fetchPlaytime(user: User): Long {
		val total = AtomicLong()
		fetchUserSongList(user).forEach { total.addAndGet(it.value) }
		return total.get()
	}

	@Synchronized fun topFiveSongs(user: User) = fetchUserSongList(user).entries.sortedByDescending { it.value }.take(5)
	@Suppress("UNCHECKED_CAST") private fun fetchUserSongList(user: User) = data.getOrDefault(user.id, emptyMap<String, Long>()) as Map<String, Long>

	@Synchronized
	fun save() {
		try { FileWriter(wrappedFile).use { it.write(data.toString()) } }
		catch (ex: Exception) { log.error("Failed to save wrapped.json", ex) }
	}
}