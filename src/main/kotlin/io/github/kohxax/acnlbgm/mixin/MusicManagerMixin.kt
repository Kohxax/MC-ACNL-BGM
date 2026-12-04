package io.github.kohxax.acnlbgm.mixin

import io.github.kohxax.acnlbgm.MusicPlayback
import net.minecraft.client.Minecraft
import net.minecraft.client.sounds.MusicManager
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

@Mixin(MusicManager::class)
abstract class MusicManagerMixin {
    @Inject(method = ["tick"], at = [At("HEAD")], cancellable = true)
    private fun acnlBgmTick(info: CallbackInfo) {
        if (MusicPlayback.tick(Minecraft.getInstance())) {
            info.cancel()
        }
    }
}
