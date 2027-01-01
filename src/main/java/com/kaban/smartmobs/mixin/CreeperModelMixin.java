package com.kaban.smartmobs.mixin;

import com.kaban.smartmobs.Client;
import com.kaban.smartmobs.Limbs;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.monster.creeper.CreeperModel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreeperModel.class)
public class CreeperModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)V", at = @At("TAIL"))
	private void smartmobs$hide(LivingEntityRenderState state, CallbackInfo ci) {
		Integer value = ((FabricRenderState) state).getData(Client.LOST);
		int lost = value == null ? 0 : value;
		hide("head", lost, Limbs.HEAD);
		hide("left_front_leg", lost, Limbs.LEG_L);
		hide("right_front_leg", lost, Limbs.LEG_R);
	}

	@Unique
	private void hide(String name, int lost, int part) {
		((Model<?>) (Object) this).root().getChild(name).visible = (lost & part) == 0;
	}
}
