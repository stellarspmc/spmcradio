package boc.spmc.radio.music

import boc.spmc.radio.*
import boc.spmc.radio.discord.EventHandler
import com.sedmelluq.discord.lavaplayer.player.*
import com.sedmelluq.discord.lavaplayer.source.AudioSourceManagers
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException
import com.sedmelluq.discord.lavaplayer.track.*
import dev.lavalink.youtube.*
import dev.lavalink.youtube.clients.*
import dev.lavalink.youtube.oauth.OauthClient
import net.dv8tion.jda.api.EmbedBuilder
import net.dv8tion.jda.api.entities.*
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent
import net.dv8tion.jda.api.utils.MarkdownUtil
import java.awt.Color

object MusicPlayer {
	private fun createEmbed(item: AudioItem, user: User): MessageEmbed {
		val name: String
		val url: String
		val durationMillis: Long

		if (item is AudioTrack) {
			name = item.info.title
			url = item.info.uri
			durationMillis = item.duration
		} else if (item is AudioPlaylist) {
			val selectedTrack = item.selectedTrack

			if (item.isSearchResult && selectedTrack != null) {
				name = selectedTrack.info.title
				url = selectedTrack.info.uri
				durationMillis = selectedTrack.duration
			} else {
				name = item.name
				val firstTrack = selectedTrack ?: if (item.tracks.isNotEmpty()) item.tracks[0] else null
				url = if (firstTrack != null) firstTrack.info.uri else ""
				durationMillis = item.tracks.stream().mapToLong { it.duration }.sum()
			}
		} else throw java.lang.IllegalArgumentException("Unsupported AudioItem: " + item.javaClass.getCanonicalName())

		return appendEmbed(EmbedBuilder().addField("Queuing Track", MarkdownUtil.maskedLink(name, url), true).addField("Requested By", user.asMention, true)
			.addField("Duration", MarkdownUtil.monospace(getDuration(durationMillis)), true))
	}

	private val manager: AudioPlayerManager = DefaultAudioPlayerManager()

	private val musicManager = MusicManager(manager)
	private val guild = jdaBot.getGuildById(GUILD_ID!!) ?: error("Guild ID not found")
	private val player = musicManager.player

	fun playMusic() {
		val options = YoutubeSourceOptions().setRemoteCipher("https://cipher.kikkia.dev/", "", "")
		val source = YoutubeAudioSourceManager(options, Music(), TvHtml5Simply(), MWeb(), AndroidVr(), Tv())
		if (REFRESH_TOKEN != null) source.useOauth2(OauthClient.TV, REFRESH_TOKEN)
		manager.registerSourceManager(source)

		val channel: VoiceChannel = jdaBot.getVoiceChannelById(MUSIC_CHANNEL_ID!!)!!
		val manager2 = guild.audioManager
		manager2.sendingHandler = musicManager.sendHandler
		if (!manager2.isConnected) {
			manager2.openAudioConnection(channel)
			AudioSourceManagers.registerRemoteSources(manager)
			AudioSourceManagers.registerLocalSource(manager)
			manager2.isSelfDeafened = true
			player.volume = 50
		}

		manager2.isSelfDeafened = true
		if (player.isPaused) player.isPaused = false
		if (player.volume == 0) player.volume = 50
		hashMapPutAll(EventHandler.usersInCall, channel.members, 0L)
	}

	fun loopQueue() {
		val queue = ArrayList(TrackScheduler.arrayQueue)
		if (TrackScheduler.shuffled) queue.shuffle()
		musicManager.scheduler.clearQueue()
		for (track in queue) loadSong(track.info.uri, null)
	}

	fun stopAndLoadSong(url: String, event: SlashCommandInteractionEvent) {
		musicManager.scheduler.clearQueue()
		player.stopTrack()

		TrackScheduler.shuffled = false
		loadSong(url, event)
	}

	fun loadSong(url: String, event: SlashCommandInteractionEvent?) {
		manager.loadItemOrdered(musicManager, url, object: AudioLoadResultHandler {
			override fun trackLoaded(track: AudioTrack) {
				musicManager.scheduler.queue(track)
				event?.replyEmbeds(createEmbed(track, event.user))?.queue()
			}

			override fun playlistLoaded(playlist: AudioPlaylist) {
				if (playlist.isSearchResult) {
					musicManager.scheduler.queue(playlist.tracks[0])
					event?.replyEmbeds(createEmbed(playlist.tracks[0], event.user))?.queue()
				} else {
					playlist.tracks.forEach { musicManager.scheduler.queue(it) }
					event?.replyEmbeds(createEmbed(playlist, event.user))?.queue()
				}
			}

			override fun noMatches() {
				val embedBuilder = EmbedBuilder()
				embedBuilder.setDescription("No matches")
				embedBuilder.setColor(Color(2600572))
				event?.replyEmbeds(embedBuilder.build())?.queue()
			}

			override fun loadFailed(exception: FriendlyException) {
				val embedBuilder = EmbedBuilder()
				embedBuilder.setTitle("Error, please report this to the admins")
				embedBuilder.setDescription(exception.message)
				event?.replyEmbeds(appendEmbed(embedBuilder))?.queue() //log.error(exception.getMessage());
			}
		})
	}
}
