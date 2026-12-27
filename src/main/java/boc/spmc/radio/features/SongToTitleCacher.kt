package boc.spmc.radio.features

import com.sedmelluq.discord.lavaplayer.track.AudioTrack
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import java.io.File
import java.io.FileReader
import java.io.FileWriter

object SongToTitleCacher {
	private var cache = File("config/song_title.json")
	private var file = JSONObject()

	init {
		try {
			if (!cache.exists()) cache.createNewFile()
			else file = JSONParser().parse(FileReader(cache)) as JSONObject
		} catch (e: Exception) { error(e) }
	}

	fun addSongData(track: AudioTrack) {
		if (!containsSongData(track.info.identifier)) {
			file[track.info.identifier] = track.info.title
			save()
		}
	}

	fun containsSongData(identifier: String) = file.containsKey(identifier)
	fun fetchSongData(identifier: String) = file.getOrDefault(identifier, "") as String
	fun save() {
		try {
			val myWriter = FileWriter(cache)
			myWriter.write(file.toString())
			myWriter.close()
		} catch (ex: Exception) { error(ex.message?: "no message?") }
	}
}
