package boc.spmc.radio.discord

import boc.spmc.radio.BotConfig
import boc.spmc.radio.brandEmbed
import boc.spmc.radio.features.SPMCWrapped
import boc.spmc.radio.features.SongToTitleCacher
import boc.spmc.radio.getDuration
import boc.spmc.radio.music.MusicPlayer
import boc.spmc.radio.plainEmbed
import net.dv8tion.jda.api.entities.MessageEmbed
import net.dv8tion.jda.api.entities.User
import net.dv8tion.jda.api.events.guild.GuildReadyEvent
import net.dv8tion.jda.api.events.guild.voice.GuildVoiceUpdateEvent
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent
import net.dv8tion.jda.api.hooks.ListenerAdapter
import net.dv8tion.jda.api.interactions.commands.OptionType
import net.dv8tion.jda.api.interactions.commands.build.Commands
import net.dv8tion.jda.api.utils.MarkdownUtil
import java.net.URI

class EventHandler(private val config: BotConfig, private val music: MusicPlayer): ListenerAdapter() {

	override fun onGuildReady(e: GuildReadyEvent) {
		e.guild.updateCommands().addCommands(
			Commands.slash("play", "Play a song you want to listen! It can be from YouTube or SoundCloud!")
				.addOption(OptionType.STRING, "song", "The song you want to play.", true, true),
			Commands.slash("queue", "Queue a song you want to listen! It can be from YouTube or SoundCloud!") // todo: change to prevent confusion
				.addOption(OptionType.STRING, "song", "The song you want to queue.", true, true),
			Commands.slash("nowplaying", "Check what song is playing!"),
			Commands.slash("queuelist", "Get the queue list of songs!"),
			Commands.slash("volume", "Change the volume of the bot.")
				.addOption(OptionType.INTEGER, "volume", "Volume", true, false),
			Commands.slash("shuffle", "Shuffles the queue!"),
			Commands.slash("skip", "Skip the song playing."),
			Commands.slash("spmcwrapped", "How long have you been here...")
				.addOption(OptionType.USER, "user", "Who do you want to check? Leave blank if yourself", false),
		).queue()
	}

	override fun onSlashCommandInteraction(e: SlashCommandInteractionEvent) {
		when (e.name) {
			"play" -> {
				val url = e.getOption("song")?.asString ?: return
				music.stopAndLoadSong(if (isValidURL(url)) url else "ytmsearch:$url", e)
			}
			"queue" -> {
				val url = e.getOption("song")?.asString ?: return
				music.loadSong(if (isValidURL(url)) url else "ytmsearch:$url", e)
			}
			"nowplaying" -> e.replyEmbeds(nowPlayingEmbed()).queue()
			"queuelist" -> e.replyEmbeds(queueListEmbed()).queue()
			"spmcwrapped" -> {
				val target = e.getOption("user")?.getAsUser() ?: e.user
				e.replyEmbeds(totalTimeEmbed(target)).queue()
			}
			"volume" -> {
				val volume = (e.getOption("volume")?.asInt ?: return).coerceIn(0, 100)
				music.setVolume(volume)
				e.replyEmbeds(plainEmbed("Changed volume to ${MarkdownUtil.monospace(volume.toString())}%.")).queue()
			}
			"shuffle" -> {
				music.shuffle()
				e.replyEmbeds(plainEmbed("Shuffled queue.")).queue()
			}
			"skip" -> {
				music.skip()
				e.replyEmbeds(plainEmbed("Skipped track.")).queue()
			}
		}
	}

	override fun onGuildVoiceUpdate(event: GuildVoiceUpdateEvent) {
		val musicChannel = event.guild.getVoiceChannelById(config.musicChannelId) ?: return
		val playing = music.playingTrack

		if (event.channelJoined == musicChannel) music.usersInCall[event.entity] = playing?.position ?: 0L
		else if (event.channelLeft == musicChannel) {
			val joinedAt = music.usersInCall.remove(event.entity) ?: return
			if (playing != null) {
				SPMCWrapped.addUserData(event.entity.user, playing, joinedAt)
				SPMCWrapped.save()
			}
		}
	}

	private fun nowPlayingEmbed(): MessageEmbed {
		val track = music.playingTrack ?: return plainEmbed("Nothing playing.")
		return brandEmbed {
			addField("Now Playing", MarkdownUtil.maskedLink(track.info.title, track.info.uri), true)
			addField("Author", MarkdownUtil.monospace(track.info.author), true)
			addField(
				"Duration",
				MarkdownUtil.monospace("${getDuration(track.position)} - ${getDuration(track.duration)}"),
				true,
			)
		}
	}

	private fun queueListEmbed(): MessageEmbed {
		val array = music.arrayQueue
		val playing = music.playingTrack

		val sb = StringBuilder()
		array.forEachIndexed { i, track ->
			val prefix = if (track === playing) "→ " else ""
			val line = "$prefix${i + 1}. ${track.info.title} - ${track.info.author} (${getDuration(track.duration)})\n"
			if (sb.length + line.length > 4096) return@forEachIndexed
			sb.append(line)
		}

		return brandEmbed {
			setTitle("Queue List")
			setDescription(sb.toString())
			addField("Total Track Count", MarkdownUtil.monospace(array.size.toString()), true)
			addField("Total Time", MarkdownUtil.monospace(getDuration(array.sumOf { it.duration })), true)
			addField("Now Playing", playing?.let { MarkdownUtil.maskedLink(it.info.title, it.info.uri) } ?: "—", true)
		}
	}

	private fun totalTimeEmbed(user: User): MessageEmbed {
		val sb = StringBuilder()
		SPMCWrapped.topFiveSongs(user).forEachIndexed { i, [id, ms] ->
			sb.append("${i + 1}. ${SongToTitleCacher.fetchSongData(id)} (${getDuration(ms)})\n")
		}
		return brandEmbed {
			setTitle("${user.name}'s Top 5 Songs")
			setDescription(sb.toString())
			addField("Total Playtime", MarkdownUtil.monospace(getDuration(SPMCWrapped.fetchPlaytime(user))), true)
		}
	}

	private companion object { fun isValidURL(s: String): Boolean = try { val uri = URI(s); uri.scheme != null && uri.host != null } catch (_: Exception) { false } }
}