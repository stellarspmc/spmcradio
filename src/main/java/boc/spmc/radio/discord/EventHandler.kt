package boc.spmc.radio.discord

import boc.spmc.radio.MUSIC_CHANNEL_ID
import boc.spmc.radio.appendEmbed
import boc.spmc.radio.discord.EventHandler.Companion.nothingPlaying
import boc.spmc.radio.features.SPMCWrapped
import boc.spmc.radio.features.SongToTitleCacher
import boc.spmc.radio.getDuration
import boc.spmc.radio.jdaBot
import boc.spmc.radio.music.MusicPlayer
import boc.spmc.radio.music.TrackScheduler
import net.dv8tion.jda.api.EmbedBuilder
import net.dv8tion.jda.api.entities.*
import net.dv8tion.jda.api.events.guild.GuildReadyEvent
import net.dv8tion.jda.api.events.guild.voice.GuildVoiceUpdateEvent
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent
import net.dv8tion.jda.api.hooks.ListenerAdapter
import net.dv8tion.jda.api.interactions.commands.OptionType
import net.dv8tion.jda.api.interactions.commands.build.Commands
import net.dv8tion.jda.api.utils.MarkdownUtil
import java.awt.Color
import java.net.URI

class EventHandler: ListenerAdapter() {
	override fun onGuildReady(e: GuildReadyEvent) {
		e.getGuild().updateCommands().addCommands(
			Commands.slash("play", "Play a song you want to listen! It can be from YouTube or SoundCloud!")
				.addOption(OptionType.STRING, "song", "The song you want to play.", true, true),
			Commands.slash("queue", "Queue a song you want to listen! It can be from YouTube or SoundCloud!")
				.addOption(OptionType.STRING, "song", "The song you want to queue.", true, true),
			Commands.slash("nowplaying", "Check what song is playing!"),
			Commands.slash("queuelist", "Get the queue list of songs!"),
			Commands.slash("volume", "Change the volume of the bot.")
				.addOption(OptionType.INTEGER, "volume", "Volume", true, false),
			Commands.slash("shuffle", "Shuffles the queue!"),
			Commands.slash("skip", "Skip the song playing."),
			Commands.slash("spmcwrapped", "How long have you been here...")
				.addOption(OptionType.USER, "user", "Who do you want to check? Leave blank if yourself", false)
		).queue()
	}

	override fun onSlashCommandInteraction(e: SlashCommandInteractionEvent) {
		when (e.name) {
			"play" -> { // should change to avoid confusion...
				val url = e.getOption("song")?.asString ?: return
				MusicPlayer.stopAndLoadSong(if (isValidURL(url)) url else "ytmsearch:$url", e)
			}
			"queue" -> {
				val url = e.getOption("song")?.asString ?: return
				MusicPlayer.loadSong(if (isValidURL(url)) url else "ytmsearch:$url", e)
			}

			"nowplaying" -> e.replyEmbeds(nowPlayingEmbed).queue()
			"queuelist" -> e.replyEmbeds(queueListEmbed).queue()
			"spmcwrapped" -> e.replyEmbeds(getTotalTimeEmbed(e.getOption("user")?.getAsUser() ?: e.user)).queue()
			"volume" -> {
				val volume = (e.getOption("volume")?.asInt ?: return).coerceIn(0, 100)
				TrackScheduler.setVolume(volume)
				e.replyEmbeds(getVolumeEmbed(volume)).queue()
			}

			"shuffle" -> {
				TrackScheduler.shuffle()
				e.replyEmbeds(shuffleEmbed).queue()
			}

			"skip" -> {
				TrackScheduler.skipTrack()
				e.replyEmbeds(skipEmbed).queue()
			}
		}
	}

	override fun onGuildVoiceUpdate(event: GuildVoiceUpdateEvent) {
		val durationNow = TrackScheduler.playingTrack.position

		if (event.channelJoined == jdaBot.getVoiceChannelById(MUSIC_CHANNEL_ID!!)) usersInCall[event.entity] = durationNow
		else if (event.channelLeft == jdaBot.getVoiceChannelById(MUSIC_CHANNEL_ID)) {
			SPMCWrapped.addUserData(event.entity.user, TrackScheduler.playingTrack, usersInCall[event.entity] ?: return)
			SPMCWrapped.save()
			usersInCall.remove(event.entity)
		}
	}

	companion object {
		val usersInCall = HashMap<Member, Long>()
		private fun isValidURL(urlString: String): Boolean {
			try {
				URI(urlString)
				return true
			} catch (_: Exception) { return false }
		}

		private val nowPlayingEmbed: MessageEmbed get() {
			val playingTrack = TrackScheduler.playingTrack?: return nothingPlaying
			val embedBuilder = EmbedBuilder()
			embedBuilder.addField("Now Playing", MarkdownUtil.maskedLink(playingTrack.info.title, playingTrack.info.uri), true)
			embedBuilder.addField("Author", MarkdownUtil.monospace(playingTrack.info.author), true)
			embedBuilder.addField("Duration", MarkdownUtil.monospace("${getDuration(playingTrack.position)} - ${getDuration(playingTrack.duration)}"), true)
			return appendEmbed(embedBuilder)
		}

		val nothingPlaying = EmbedBuilder().setDescription("No matches").setColor(Color(2600572)).build()

		private fun getVolumeEmbed(volume: Int): MessageEmbed {
			val embedBuilder = EmbedBuilder()
			embedBuilder.setDescription("Changed volume to ${MarkdownUtil.monospace(volume.toString())}%.")
			embedBuilder.setColor(Color(2600572))
			return embedBuilder.build()
		}

		private val shuffleEmbed: MessageEmbed
			get() {
				val embedBuilder = EmbedBuilder()
				embedBuilder.setDescription("Shuffled queue.")
				embedBuilder.setColor(Color(2600572))
				return embedBuilder.build()
			}

		private fun getTotalTimeEmbed(user: User): MessageEmbed {
			val embedBuilder = EmbedBuilder()
			embedBuilder.setTitle("${user.name}'s Top 5 Songs")
			val string = StringBuilder()
			val topSongs: MutableList<MutableMap.MutableEntry<String, Long>> = SPMCWrapped.topFiveSongs(user)
			var i = 1
			for ((key, value) in topSongs) {
				string.append("$i. ${SongToTitleCacher.fetchSongData(key)} (${getDuration(value)})\n")
				i++
			}

			embedBuilder.setDescription(string.toString())
			embedBuilder.addField("Total Playtime", MarkdownUtil.monospace(getDuration(SPMCWrapped.fetchPlaytime(user))), true)
			return appendEmbed(embedBuilder)
		}

		private val skipEmbed: MessageEmbed
			get() {
				val embedBuilder = EmbedBuilder()
				embedBuilder.setDescription("Skipped track.")
				embedBuilder.setColor(Color(2600572))
				return embedBuilder.build()
			}

		private val queueListEmbed: MessageEmbed
			get() {
				val embedBuilder = EmbedBuilder()
				embedBuilder.setTitle("Queue List")

				val array = TrackScheduler.arrayQueue
				val oldString = StringBuilder()
				val string = StringBuilder()

				for (track in array) {
					oldString.append(if (track.identifier == TrackScheduler.playingTrack.identifier) "→ " else "")
					oldString.append("${array.indexOf(track) + 1}. ${track.info.title} - ${track.info.author} (${getDuration(track.duration)})\n")
					if (oldString.toString().length + string.toString().length > 4096) break
					string.append(oldString)
					oldString.setLength(0)
				}

				embedBuilder.setDescription(string.toString())
				embedBuilder.addField("Total Track Count", MarkdownUtil.monospace(array.size.toString()), true)
				embedBuilder.addField("Total Time", MarkdownUtil.monospace(getDuration(array.stream().mapToLong { it.duration }.sum())), true)
				embedBuilder.addField("Now Playing", MarkdownUtil.maskedLink(TrackScheduler.playingTrack.info.title, TrackScheduler.playingTrack.info.uri), true)
				return appendEmbed(embedBuilder)
			}
	}
}