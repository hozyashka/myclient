package example.client.mixin;

import example.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void client$glow(CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (self == Minecraft.getInstance().player) return;

        boolean glow = (ModuleManager.ESP.isEnabled() && self instanceof Player)
            || (ModuleManager.MOB_ESP.isEnabled() && self instanceof Mob)
            || (ModuleManager.ITEM_ESP.isEnabled() && self instanceof ItemEntity);
        if (glow) cir.setReturnValue(true);
    }
}
