package io.github.kohxax.acnlbgm

import java.time.LocalTime
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.resources.sounds.AbstractSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.client.sounds.SoundEngine
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.levelgen.Heightmap
import kotlin.math.abs

object MusicPlayback {
    private const val FADE_TICKS = 60
    private const val WEATHER_TICKS = 40
    private var lastLevel: ClientLevel? = null
    private var weather = "sunny"
    private var pendingWeather = weather
    private var weatherTicks = 0
    private var current: Track? = null
    private var outgoing: Track? = null
    private var retryTicks = 0
    private var ownsMusic = false

    fun tick(client: Minecraft): Boolean {
        val sound = client.soundManager
        current = current?.takeIf(sound::isActive)
        outgoing = outgoing?.takeIf(sound::isActive)
        val next = select(client)
        val active = current
        if (next != active?.id) {
            if (next == null) {
                if (active != null) moveToOutgoing(client, active)
            } else if (active != null || retryTicks == 0) {
                val track = Track(next)
                if (sound.play(track) == SoundEngine.PlayResult.NOT_STARTED) {
                    retryTicks = 20
                    if (active != null) moveToOutgoing(client, active)
                } else {
                    if (active != null) moveToOutgoing(client, active)
                    else if (outgoing == null) client.musicManager.stopPlaying()
                    current = track
                    retryTicks = 0
                }
            }
        }
        if (retryTicks > 0) retryTicks--

        val volumeChanged = current?.fadeTowards(1f) == true
        val outgoingChanged = outgoing?.fadeTowards(0f) == true
        outgoing?.let {
            if (it.isSilent()) {
                sound.stop(it)
                outgoing = null
            }
        }
        // Normal tickable sounds are suspended in the single-player pause menu.
        // Refresh the gain here so music transitions also work while paused.
        val playing = current != null || outgoing != null
        if (playing && (volumeChanged || outgoingChanged || !ownsMusic)) {
            sound.updateCategoryVolume(SoundSource.MUSIC, 1f)
        } else if (!playing && ownsMusic) {
            sound.updateCategoryVolume(SoundSource.MUSIC, client.musicVolume)
        }
        ownsMusic = playing
        return playing
    }

    private fun moveToOutgoing(client: Minecraft, track: Track) {
        outgoing?.let(client.soundManager::stop)
        outgoing = track
        current = null
    }

    private fun select(client: Minecraft): Identifier? {
        val level = client.level
        if (level == null) {
            lastLevel = null
            val screen = client.gui.screen()
            if (!Settings.title || screen == null) return null
            if (screen is SelectWorldScreen) {
                available(client, "loading")?.let { return it }
            }
            return available(client, "title")
        }
        val player = client.player ?: return null
        val dimension = level.dimension().identifier().toString()
        if (!Settings.enabled(dimension)) return null

        val surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition())
        val observed = if (!level.isRaining) "sunny" else {
            when (level.getBiome(surface).value().getPrecipitationAt(surface, level.seaLevel)) {
                Biome.Precipitation.RAIN -> "rainy"
                Biome.Precipitation.SNOW -> "snowy"
                else -> "sunny"
            }
        }
        if (lastLevel !== level) {
            lastLevel = level
            weather = observed
            pendingWeather = observed
            weatherTicks = 0
        } else if (observed != pendingWeather) {
            pendingWeather = observed
            weatherTicks = 1
        } else if (weather != pendingWeather && ++weatherTicks >= WEATHER_TICKS) {
            weather = pendingWeather
        }

        val hour = LocalTime.now().hour.toString().padStart(2, '0')
        return available(client, "$weather/$hour")
            ?: if (weather != "sunny") available(client, "sunny/$hour") else null
    }

    private fun available(client: Minecraft, name: String): Identifier? {
        val id = Identifier.fromNamespaceAndPath("acnl_bgm", name)
        val file = Identifier.fromNamespaceAndPath("acnl_bgm", "sounds/$name.ogg")
        return id.takeIf {
            client.soundManager.getSoundEvent(id) != null && client.resourceManager.getResource(file).isPresent
        }
    }

    private class Track(val id: Identifier) :
        AbstractSoundInstance(id, SoundSource.MUSIC, RandomSource.create()) {
        init {
            volume = 0f
            looping = true
            relative = true
            attenuation = SoundInstance.Attenuation.NONE
        }

        override fun canStartSilent() = true

        fun isSilent() = volume == 0f

        fun fadeTowards(target: Float): Boolean {
            if (volume == target) return false
            val step = 1f / FADE_TICKS
            volume = if (abs(target - volume) <= step) target
                else if (target > volume) volume + step
                else volume - step
            return true
        }
    }
}
