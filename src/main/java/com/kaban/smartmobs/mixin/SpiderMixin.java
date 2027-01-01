package com.kaban.smartmobs.mixin;

import com.kaban.smartmobs.Body;
import net.minecraft.world.entity.monster.spider.Spider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Spider.class)
public class SpiderMixin {
	@Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
	private void smartmobs$noClimb(CallbackInfoReturnable<Boolean> cir) {
		if (Integer.bitCount(Body.lost((Spider) (Object) this)) >= 2) cir.setReturnValue(false);
	}
}
