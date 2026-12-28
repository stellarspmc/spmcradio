package boc.spmc.radio.features

import com.sedmelluq.discord.lavaplayer.track.AudioTrack
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.slf4j.LoggerFactory
import java.io.File
import java.io.FileReader
import java.io.FileWriter

object SongToTitleCacher {
	private val log = LoggerFactory.getLogger(SongToTitleCacher::class.java)
	private val cacheFile = File("config/song_title.json")
	private val data = JSONObject()

	init {
		try {
			if (cacheFile.exists()) {
				val parsed = JSONParser().parse(FileReader(cacheFile)) as JSONObject
				data.putAll(parsed)
			}
		} catch (e: Exception) { log.error("Failed to load song_title.json", e) }
	}

	@Synchronized
	fun addSongData(track: AudioTrack) {
		val id = track.info.identifier ?: return
		if (!data.containsKey(id)) {
			data[id] = track.info.title
			save()
		}
	}

	@Synchronized
	fun containsSongData(identifier: String) = data.containsKey(identifier)

	@Synchronized
	fun fetchSongData(identifier: String) = data.getOrDefault(identifier, "") as String

	@Synchronized
	private fun save() {
		try { FileWriter(cacheFile).use { it.write(data.toString()) } }
		catch (ex: Exception) { log.error("Failed to save song_title.json", ex) }
	}
}