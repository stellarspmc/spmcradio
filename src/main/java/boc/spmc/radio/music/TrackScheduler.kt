package boc.spmc.radio.music

import com.sedmelluq.discord.lavaplayer.player.AudioPlayer
import com.sedmelluq.discord.lavaplayer.player.event.AudioEventAdapter
import com.sedmelluq.discord.lavaplayer.track.AudioTrack
import com.sedmelluq.discord.lavaplayer.track.AudioTrackEndReason
import boc.spmc.radio.discord.EventHandler
import boc.spmc.radio.features.SPMCWrapped
import boc.spmc.radio.features.SongToTitleCacher
import boc.spmc.radio.hashMapSetAll
import java.util.concurrent.BlockingQueue
import java.util.concurrent.LinkedBlockingQueue

class TrackScheduler(player: AudioPlayer): AudioEventAdapter() {
	var lastTrack: AudioTrack? = null
	init {
		Companion.player = player
		queue = LinkedBlockingQueue()
		arrayQueue = ArrayList()
	}

	fun queue(track: AudioTrack) {
		val clonedTrack = track.makeClone()
		if (arrayQueue.isNotEmpty()) queue.offer(clonedTrack)
		startTrack(clonedTrack, true)
		arrayQueue.add(clonedTrack)
	}

	override fun onTrackEnd(player: AudioPlayer, track: AudioTrack, endReason: AudioTrackEndReason) {
		this.lastTrack = track
		EventHandler.usersInCall.forEach { [a, b] -> SPMCWrapped.addUserData(a.user, track, b) }
		hashMapSetAll(EventHandler.usersInCall, 0L)
		SPMCWrapped.save()

		SongToTitleCacher.addSongData(track)

		if (endReason.mayStartNext || endReason == AudioTrackEndReason.CLEANUP || endReason == AudioTrackEndReason.STOPPED) {
			val track2: AudioTrack = queue.poll()
			if (!startTrack(track2.makeClone(), false)) MusicPlayer.loopQueue()
		}
	}

	fun clearQueue() {
		queue.clear()
		arrayQueue.clear()
	}

	companion object {
		private var player: AudioPlayer? = null // maybe do something about this, instead of using null?
		private lateinit var queue: BlockingQueue<AudioTrack> // maybe do something about this, instead of using null?
		lateinit var arrayQueue: ArrayList<AudioTrack> // maybe do something about this, instead of using null?
		var shuffled = false

		@JvmStatic
		fun shuffle() {
			val playing = player?.playingTrack ?: return
			val tempArray = arrayQueue
			val array = ArrayList<AudioTrack>()

			queue.clear()
			tempArray.shuffle()
			tempArray.forEach { if (it.info.uri != playing.info.uri) array.add(it.makeClone()) }
			array.forEach { queue.offer(it.makeClone()) }
			array.add(0, playing)

			shuffled = !shuffled
			arrayQueue = array
		}

		fun startTrack(track: AudioTrack, bool: Boolean) = player!!.startTrack(track, bool)
		@JvmStatic val playingTrack: AudioTrack get() = player!!.playingTrack
		@JvmStatic fun skipTrack() { player!!.stopTrack() }
		@JvmStatic fun setVolume(volume: Int) { player!!.volume = volume }
	}
}
