package io.github.kohxax.acnlbgm

import java.io.IOException
import java.nio.file.Files
import java.util.Properties
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory

internal object Settings {
    private val path = FabricLoader.getInstance().configDir.resolve("acnl_bgm.properties")
    private val logger = LoggerFactory.getLogger("ACNL BGM")
    private val values = Properties().apply {
        try {
            if (Files.exists(path)) Files.newInputStream(path).use { load(it) }
        } catch (error: IOException) {
            logger.warn("Could not load ACNL BGM settings", error)
        } catch (error: IllegalArgumentException) {
            logger.warn("Invalid ACNL BGM settings", error)
        }
    }

    var title: Boolean
        get() = values.getProperty("title")?.toBooleanStrictOrNull() ?: true
        set(value) = save("title", value)

    fun enabled(dimension: String): Boolean =
        values.getProperty(dimension)?.toBooleanStrictOrNull() ?: (dimension == "minecraft:overworld")

    fun setEnabled(dimension: String, enabled: Boolean) = save(dimension, enabled)

    fun dimensions(): Set<String> = values.stringPropertyNames() - "title"

    private fun save(key: String, enabled: Boolean) {
        values.setProperty(key, enabled.toString())
        try {
            Files.createDirectories(path.parent)
            Files.newOutputStream(path).use { values.store(it, "ACNL BGM") }
        } catch (error: IOException) {
            logger.warn("Could not save ACNL BGM settings", error)
        }
    }
}
