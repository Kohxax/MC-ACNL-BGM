package io.github.kohxax.acnlbgm

import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.chat.Component

object AcnlBgm : ClientModInitializer {
    override fun onInitializeClient() {
        ScreenEvents.AFTER_INIT.register { client, screen, width, height ->
            if (screen is TitleScreen || screen is PauseScreen) {
                Screens.getWidgets(screen).add(
                    Button.builder(Component.literal("ACNL BGM")) {
                        client.gui.setScreen(SettingsScreen(screen))
                    }.bounds(width - 96, height - 39, 92, 20).build()
                )
            }
        }
    }
}
