package boc.spmc.radio.music

import com.sedmelluq.discord.lavaplayer.player.AudioPlayer
import com.sedmelluq.discord.lavaplayer.player.event.AudioEventAdapter
import com.sedmelluq.discord.lavaplayer.track.AudioTrack
import com.sedmelluq.discord.lavaplayer.track.AudioTrackEndReason
import java.util.concurrent.BlockingQueue
import java.util.concurrent.LinkedBlockingQueue

class TrackScheduler(private val player: AudioPlayer, private val onTrackEnd: (AudioTrack) -> Unit, private val onQueueEmpty: () -> Unit): AudioEventAdapter() {

	private val queue: BlockingQueue<AudioTrack> = LinkedBlockingQueue()
	val arrayQueue: ArrayList<AudioTrack> = ArrayList()

	var shuffled: Boolean = false
		private set

	// set by skip() / stopAndClear() so onTrackEnd doesn't auto-advance
	private var manualStop: Boolean = false

	fun queue(track: AudioTrack) {
		val clone = track.makeClone()
		arrayQueue.add(clone)
		// startTrack returns true if it actually started playing (nothing was playing)
		if (!player.startTrack(clone, true)) queue.offer(clone)
	}

	override fun onTrackEnd(player: AudioPlayer, track: AudioTrack, reason: AudioTrackEndReason) {
		onTrackEnd(track)

		val shouldAdvance = when (reason) {
			AudioTrackEndReason.FINISHED,
			AudioTrackEndReason.LOAD_FAILED -> true
			AudioTrackEndReason.STOPPED,
			AudioTrackEndReason.CLEANUP -> !manualStop
			AudioTrackEndReason.REPLACED -> false
		}
		manualStop = false
		if (!shouldAdvance) return

		val next = queue.poll()
		if (next == null) onQueueEmpty()
		else player.startTrack(next, false)
	}

	fun skip() {
		manualStop = true
		player.stopTrack()
	}

	fun stopAndClear() {
		manualStop = true
		queue.clear()
		arrayQueue.clear()
		player.stopTrack()
	}

	fun clear() {
		queue.clear()
		arrayQueue.clear()
	}

	fun shuffle() {
		val playing = player.playingTrack ?: return
		queue.clear()

		val remaining = arrayQueue.filter { it !== playing }.shuffled()
		arrayQueue.clear()
		arrayQueue.add(playing)
		arrayQueue.addAll(remaining)
		remaining.forEach { queue.offer(it) }

		shuffled = !shuffled
	}

	fun setVolume(volume: Int) { player.volume = volume }
}