package boc.spmc.radio.music

import com.sedmelluq.discord.lavaplayer.player.AudioPlayer
import com.sedmelluq.discord.lavaplayer.player.AudioPlayerManager

class MusicManager(manager: AudioPlayerManager) {
	@JvmField val player: AudioPlayer = manager.createPlayer()
	@JvmField val scheduler: TrackScheduler = TrackScheduler(player)

	init { player.addListener(scheduler) }

	val sendHandler: MusicSendHandler get() = MusicSendHandler(player)
}