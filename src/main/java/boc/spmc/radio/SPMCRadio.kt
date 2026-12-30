package boc.spmc.radio

import boc.spmc.radio.SPMCRadio.jda
import boc.spmc.radio.SPMCRadio.log
import boc.spmc.radio.SPMCRadio.music
import boc.spmc.radio.discord.*
import boc.spmc.radio.music.*
import moe.kyokobot.libdave.NativeDaveFactory
import moe.kyokobot.libdave.jda.LDJDADaveSessionFactory
import net.dv8tion.jda.api.EmbedBuilder
import net.dv8tion.jda.api.JDABuilder
import net.dv8tion.jda.api.audio.AudioModuleConfig
import net.dv8tion.jda.api.requests.GatewayIntent
import net.dv8tion.jda.api.utils.MemberCachePolicy
import org.apache.commons.configuration2.builder.fluent.Configurations
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.awt.Color
import java.nio.file.*
import java.time.Instant
import java.util.*
import kotlin.time.DurationUnit
import kotlin.time.toDuration

data class BotConfig(val token: String, val musicChannelId: String, val guildId: String, val refreshToken: String?)

object SPMCRadio {
	val log: Logger by lazy { LoggerFactory.getLogger(this.javaClass) }
	val config by lazy {
		log.info("Initializing config...")
		val dir = Paths.get("config")
		if (Files.notExists(dir)) Files.createDirectories(dir)
		val file = dir.resolve("config.properties").toFile()
		if (!file.exists()) {
			file.writeText("token=\nmusic.channel.id=\nguild.id=\nrefresh.token=\n")
			error("Created default config at ${file.absolutePath}. Please fill it in!")
		}

		val cfg = Configurations().properties(file)
		BotConfig(cfg.getString("token"), cfg.getString("music.channel.id"), cfg.getString("guild.id"), cfg.getString("refresh.token")?.takeIf { it.isNotBlank() })
	} // the sequence here doesn't matter since all is by lazy
	val music by lazy { MusicPlayer(config) }
	val jda by lazy {
		log.info("Initializing JDA...")
		JDABuilder.createDefault(config.token).setMemberCachePolicy(MemberCachePolicy.ALL)
			.enableIntents(GatewayIntent.DIRECT_MESSAGE_TYPING, GatewayIntent.GUILD_MEMBERS, GatewayIntent.GUILD_MESSAGE_REACTIONS, GatewayIntent.MESSAGE_CONTENT, GatewayIntent.GUILD_VOICE_STATES)
			.addEventListeners(EventHandler(config, music)).setAudioModuleConfig(AudioModuleConfig().withDaveSessionFactory(LDJDADaveSessionFactory(NativeDaveFactory()))).build()
	}
}

fun main() {
	log.info("Starting...")
	jda.awaitReady()
	log.info("JDA Await Ready")
	music.start()
	log.info("Started! Playing Music")
}

// helper functions
fun getDuration(ms: Long) = ms.toDuration(DurationUnit.MILLISECONDS).toComponents { h, m, s, _ -> if (h == 0L) "%02d:%02d".format(m, s) else "%02d:%02d:%02d".format(h, m, s) } // see if theres any optimization

private const val BRAND_COLOR = 2600572
private const val BRAND_IMAGE = "https://media1.tenor.com/images/b3b66ace65470cba241193b62366dfee/tenor.gif"
private val APP_VERSION by lazy {
	val props = Properties()
	SPMCRadio::class.java.getResourceAsStream("/version.properties")?.use { props.load(it) }
	props.getProperty("app.version", "v0.0?")
}

fun brandEmbed(block: EmbedBuilder.() -> Unit) = EmbedBuilder().apply(block).brand().build()
fun plainEmbed(description: String) = EmbedBuilder().setDescription(description).setColor(Color(BRAND_COLOR)).build()
private fun EmbedBuilder.brand() = apply {
	setImage(BRAND_IMAGE)
	setColor(Color(BRAND_COLOR))
	setFooter("SPMCRadio $APP_VERSION") // change the version accordingly!!!
	setTimestamp(Instant.now())
}