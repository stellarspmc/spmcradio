package boc.spmc.radio.music

import com.sedmelluq.discord.lavaplayer.player.AudioPlayer
import com.sedmelluq.discord.lavaplayer.track.playback.MutableAudioFrame
import net.dv8tion.jda.api.audio.AudioSendHandler
import java.nio.Buffer
import java.nio.ByteBuffer

class MusicSendHandler(private val player: AudioPlayer): AudioSendHandler {
	private val buffer: ByteBuffer = ByteBuffer.allocate(1024)
	private val frame: MutableAudioFrame = MutableAudioFrame()

	init { this.frame.setBuffer(buffer) }
	override fun canProvide() = this.player.provide(this.frame)
	override fun provide20MsAudio() = (this.buffer as Buffer).flip() as ByteBuffer
	override fun isOpus() = true

}
