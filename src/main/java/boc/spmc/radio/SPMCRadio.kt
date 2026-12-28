package boc.spmc.radio

import boc.spmc.radio.discord.*
import boc.spmc.radio.music.*
import moe.kyokobot.libdave.NativeDaveFactory
import moe.kyokobot.libdave.jda.LDJDADaveSessionFactory
import net.dv8tion.jda.api.EmbedBuilder
import net.dv8tion.jda.api.JDABuilder
import net.dv8tion.jda.api.audio.AudioModuleConfig
import net.dv8tion.jda.api.entities.*
import net.dv8tion.jda.api.requests.GatewayIntent
import net.dv8tion.jda.api.utils.MemberCachePolicy
import org.apache.commons.configuration2.*
import org.apache.commons.configuration2.builder.FileBasedConfigurationBuilder
import org.apache.commons.configuration2.builder.fluent.Configurations
import java.awt.Color
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths
import java.time.Instant
import kotlin.collections.forEach
import kotlin.time.DurationUnit
import kotlin.time.toDuration

//data class BotConfig(val token: String, val musicChannelId: String, val guildId: String, val refreshToken: String?, )

private val configs = Configurations()
private val configFile = File("config/config.properties")

val builder: FileBasedConfigurationBuilder<PropertiesConfiguration> = configs.propertiesBuilder(configFile)
val config: BaseConfiguration = try { builder.getConfiguration() } catch (_: Exception) { createConfig(); error("Failed to build configuration!") } // either file dne / folder

val BOT_TOKEN: String? = config.getString("token")
val MUSIC_CHANNEL_ID: String? = config.getString("music.channel.id")
val GUILD_ID: String? = config.getString("guild.id")
val REFRESH_TOKEN: String? = config.getString("refresh.token")

private val daveFactory = NativeDaveFactory()
private val daveSessionFactory = LDJDADaveSessionFactory(daveFactory)
val jdaBot = JDABuilder.createDefault(BOT_TOKEN).setMemberCachePolicy(MemberCachePolicy.ALL)
	.enableIntents(GatewayIntent.DIRECT_MESSAGE_TYPING, GatewayIntent.GUILD_MEMBERS, GatewayIntent.GUILD_MESSAGE_REACTIONS, GatewayIntent.MESSAGE_CONTENT, GatewayIntent.GUILD_VOICE_STATES)
	.addEventListeners(EventHandler()).setAudioModuleConfig(AudioModuleConfig().withDaveSessionFactory(daveSessionFactory)).build()

fun main() {
	jdaBot.awaitReady()
	MusicPlayer.playMusic()
}

private fun createConfig() {
	if (Files.notExists(Paths.get("config"))) Files.createDirectories(Paths.get("config"))
	if (!configFile.exists()) configFile.createNewFile()
	if (BOT_TOKEN == null || MUSIC_CHANNEL_ID == null || GUILD_ID == null) {
		config.addProperty("token", "")
		config.addProperty("music.channel.id", "")
		config.addProperty("guild.id", "")
		config.addProperty("refresh.token", "")
		builder.save()
		error("The bot token and music channel id are not set.")
	}
}

fun getDuration(long: Long) = long.toDuration(DurationUnit.MILLISECONDS).toComponents { h, m, s, _ -> if (h == 0L) String.format("%02d:%02d", m, s) else String.format("%02d:%02d:%02d", h, m, s) }
fun appendEmbed(builder: EmbedBuilder): MessageEmbed {
	builder.setImage("https://media1.tenor.com/images/b3b66ace65470cba241193b62366dfee/tenor.gif")
	builder.setColor(Color(2600572))
	builder.setFooter("SPMCRadio v3.4") // find a way to embed version!!!
	builder.setTimestamp(Instant.ofEpochMilli(System.currentTimeMillis()))
	return builder.build()
}

fun hashMapSetAll(hashMap: HashMap<Member, Long>, value: Long) { hashMap.forEach { hashMap[it.key] = value } }
fun hashMapPutAll(hashMap: HashMap<Member, Long>, members: List<Member>, value: Long) { members.forEach { hashMap[it] = value } }