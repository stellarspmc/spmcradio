package boc.spmc.radio.features

import com.sedmelluq.discord.lavaplayer.track.AudioTrack
import net.dv8tion.jda.api.entities.User
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.File
import java.io.FileReader
import java.io.FileWriter
import java.util.*
import java.util.concurrent.atomic.AtomicLong

object SPMCWrapped {
	private val log: Logger = LoggerFactory.getLogger(SPMCWrapped::class.java)
	private var wrappedFile = File("config/wrapped.json")
	private var file = JSONObject()

	init {
		try {
			if (!wrappedFile.exists()) wrappedFile.createNewFile()
			else file = JSONParser().parse(FileReader(wrappedFile)) as JSONObject
		} catch (e: Exception) { error(e) }
	}

	@JvmStatic
	fun addUserData(user: User, track: AudioTrack?, joinDuration: Long) {
		val userSongList = HashMap(fetchUserSongList(user))
		if (track == null) return
		val duration = track.position - joinDuration
		if (duration <= 0) return
		if (user.isBot) return

		if (userSongList.containsKey(track.info.identifier)) userSongList[track.info.identifier] = userSongList[track.info.identifier]!! + duration
		else userSongList[track.info.identifier] = duration
		file[user.id] = userSongList
	}

	@JvmStatic
	fun fetchPlaytime(user: User): Long {
		val userSongList = fetchUserSongList(user)
		val total = AtomicLong()
		userSongList.forEach { total.addAndGet(it.value) }
		return total.get()
	}

	private fun fetchUserSongList(user: User): HashMap<String, Long> {
		return file.getOrDefault(user.id, HashMap<String, Long>()) as HashMap<String, Long> // shut up!
	}

	@JvmStatic
	fun save() {
		try {
			val myWriter = FileWriter(wrappedFile)
			myWriter.write(file.toString())
			myWriter.close()
		} catch (ex: Exception) { log.error(ex.message) }
	}

	@JvmStatic
	fun topFiveSongs(user: User): MutableList<MutableMap.MutableEntry<String, Long>> {
		val userSongList = HashMap(fetchUserSongList(user))
		val list = ArrayList<Long>()
		for (entry in userSongList.entries) list.add(entry.value)

		list.sortWith(Collections.reverseOrder())
		var sortedArray: MutableList<MutableMap.MutableEntry<String, Long>> = ArrayList()
		for (str in list) for (entry in userSongList.entries) if (entry.value == str) sortedArray.add(entry)
		if (sortedArray.size > 5) sortedArray = sortedArray.subList(0, 5)
		return sortedArray
	}
}
