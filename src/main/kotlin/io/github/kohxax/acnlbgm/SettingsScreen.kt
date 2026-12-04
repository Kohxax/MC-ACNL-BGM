package io.github.kohxax.acnlbgm

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

internal class SettingsScreen(private val parent: Screen, private val page: Int = 0) :
    Screen(Component.literal("ACNL BGM")) {
    val fromTitle = parent is TitleScreen

    override fun init() {
        val client = Minecraft.getInstance()
        val dimensions = linkedSetOf("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end")
        dimensions.addAll(Settings.dimensions().sorted())
        client.connection?.levels()?.forEach { dimensions.add(it.identifier().toString()) }

        val left = width / 2 - 105
        val heading = StringWidget(title, font)
        heading.setPosition(width / 2 - font.width(title) / 2, 12)
        addRenderableWidget(heading)
        addToggle(Component.translatable("acnl_bgm.title"), left, 28, { Settings.title }) { Settings.title = it }
        val pageSize = ((height - 82) / 23).coerceAtLeast(1)
        val lastPage = (dimensions.size - 1) / pageSize
        val index = page.coerceIn(0, lastPage)
        dimensions.drop(index * pageSize).take(pageSize).forEachIndexed { row, dimension ->
            addToggle(Component.literal(dimension), left, 52 + row * 23, { Settings.enabled(dimension) }) {
                Settings.setEnabled(dimension, it)
            }
        }

        if (lastPage > 0) {
            addRenderableWidget(Button.builder(Component.literal("←")) {
                client.gui.setScreen(SettingsScreen(parent, index - 1))
            }.bounds(left, height - 25, 24, 20).build()).active = index > 0
            addRenderableWidget(Button.builder(Component.literal("→")) {
                client.gui.setScreen(SettingsScreen(parent, index + 1))
            }.bounds(left + 186, height - 25, 24, 20).build()).active = index < lastPage
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE) { onClose() }
            .bounds(left + 30, height - 25, 150, 20).build())
    }

    private fun addToggle(label: Component, x: Int, y: Int, enabled: () -> Boolean, set: (Boolean) -> Unit) {
        addRenderableWidget(Button.builder(CommonComponents.optionStatus(label, enabled())) { button ->
            set(!enabled())
            button.message = CommonComponents.optionStatus(label, enabled())
        }.bounds(x, y, 210, 20).build())
    }

    override fun onClose() {
        Minecraft.getInstance().gui.setScreen(parent)
    }
}
