package boc.spmc.radio.music

import boc.spmc.radio.*
import boc.spmc.radio.features.*
import com.sedmelluq.discord.lavaplayer.player.*
import com.sedmelluq.discord.lavaplayer.source.AudioSourceManagers
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException
import com.sedmelluq.discord.lavaplayer.track.*
import dev.lavalink.youtube.*
import dev.lavalink.youtube.clients.*
import dev.lavalink.youtube.oauth.OauthClient
import net.dv8tion.jda.api.entities.*
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent
import net.dv8tion.jda.api.utils.MarkdownUtil
import java.util.concurrent.ConcurrentHashMap

class MusicPlayer(private val config: BotConfig) {
	private val manager: AudioPlayerManager = DefaultAudioPlayerManager()
	private val audioPlayer = manager.createPlayer()
	private val sendHandler = MusicSendHandler(audioPlayer)
	private val scheduler = TrackScheduler(
		player = audioPlayer,
		onTrackEnd = ::handleTrackEnd,
		onQueueEmpty = ::loopQueue,
	)

	val usersInCall = ConcurrentHashMap<Member, Long>()
	val playingTrack: AudioTrack? get() = audioPlayer.playingTrack
	val arrayQueue: List<AudioTrack> get() = scheduler.arrayQueue

	init { audioPlayer.addListener(scheduler); registerSources() }

	private fun registerSources() {
		val options = YoutubeSourceOptions()
			.setRemoteCipher("https://cipher.kikkia.dev/", "", "")
		val source = YoutubeAudioSourceManager(options, Music(), TvHtml5Simply(), MWeb(), AndroidVr(), Tv())
		config.refreshToken?.let { source.useOauth2(OauthClient.TV, it) }

		manager.registerSourceManager(source)
		AudioSourceManagers.registerRemoteSources(manager)
		AudioSourceManagers.registerLocalSource(manager)
	}

	fun start() {
		val channel = SPMCRadio.jda.getVoiceChannelById(config.musicChannelId) ?: error("Music channel not found: ${config.musicChannelId}")

		val audioManager = channel.guild.audioManager
		audioManager.sendingHandler = sendHandler

		if (!audioManager.isConnected) audioManager.openAudioConnection(channel)
		audioManager.isSelfDeafened = true
		audioPlayer.volume = 50
		audioPlayer.isPaused = false

		usersInCall.clear()
		channel.members.filterNot { it.user.isBot }.forEach { usersInCall[it] = 0L }

		// since a minecraft server, loading minecraft songs for now, TODO: do something ref
		loadSong("https://youtube.com/playlist?list=PLefKpFQ8Pvy5aCLAGHD8Zmzsdljos-t2l")
	}

	fun loopQueue() {
		val snapshot = ArrayList(scheduler.arrayQueue)
		if (scheduler.shuffled) snapshot.shuffle()
		scheduler.clear()
		snapshot.forEach { loadSong(it.info.uri) }
	}

	fun stopAndLoadSong(url: String, event: SlashCommandInteractionEvent) {
		scheduler.stopAndClear()
		loadSong(url, event)
	}

	fun skip() = scheduler.skip()
	fun shuffle() = scheduler.shuffle()
	fun setVolume(v: Int) = scheduler.setVolume(v)

	fun loadSong(url: String, event: SlashCommandInteractionEvent? = null) {
		println("Loading song $url")

		manager.loadItemOrdered(this, url, object: AudioLoadResultHandler {
			override fun trackLoaded(track: AudioTrack) {
				scheduler.queue(track)
				event?.replyEmbeds(createEmbed(track, event.user))?.queue()
			}

			override fun playlistLoaded(playlist: AudioPlaylist) {
				if (playlist.isSearchResult) {
					val track = playlist.tracks.firstOrNull() ?: return
					scheduler.queue(track)
					event?.replyEmbeds(createEmbed(track, event.user))?.queue()
				} else {
					playlist.tracks.forEach { scheduler.queue(it) }
					event?.replyEmbeds(createEmbed(playlist, event.user))?.queue()
				}
			}

			override fun noMatches() { event?.replyEmbeds(plainEmbed("No matches"))?.queue() }
			override fun loadFailed(exception: FriendlyException) {
				event?.replyEmbeds(
					brandEmbed {
						setTitle("Error, please report this to the admins")
						setDescription(exception.message)
					}
				)?.queue()
			}
		})
	}

	// called by the scheduler when a track finishes (including skips)
	private fun handleTrackEnd(track: AudioTrack) {
		usersInCall.forEach { [member, joinedAt] -> SPMCWrapped.addUserData(member.user, track, joinedAt) }
		usersInCall.replaceAll { _, _ -> 0L }
		SPMCWrapped.save()
		SongToTitleCacher.addSongData(track)
	}

	private fun createEmbed(item: AudioItem, user: User): MessageEmbed {
		val [name, url, durationMillis] = when (item) {
			is AudioTrack -> Triple(item.info.title, item.info.uri, item.duration)
			is AudioPlaylist -> {
				val selected = item.selectedTrack // could merge but would look extremely ugly
				if (item.isSearchResult && selected != null) Triple(selected.info.title, selected.info.uri, selected.duration)
				else Triple(item.name, (selected ?: item.tracks.firstOrNull())?.info?.uri ?: "", item.tracks.sumOf { it.duration })
			}
			else -> error("Unsupported AudioItem: ${item.javaClass.canonicalName}")
		}

		return brandEmbed {
			addField("Queuing Track", MarkdownUtil.maskedLink(name, url), true)
			addField("Requested By", user.asMention, true)
			addField("Duration", MarkdownUtil.monospace(getDuration(durationMillis)), true)
		}
	}
}
