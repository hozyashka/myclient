package example.client.mixin;

import example.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
    private void client$label(Entity entity, double distanceSq, CallbackInfoReturnable<Boolean> cir) {
        if (ModuleManager.NAME_TAGS.isEnabled() && entity instanceof Player
                && entity != Minecraft.getInstance().player) {
            cir.setReturnValue(true);
        }
    }
}
