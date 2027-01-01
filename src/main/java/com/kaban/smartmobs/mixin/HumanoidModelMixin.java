package com.kaban.smartmobs.mixin;

import com.kaban.smartmobs.Client;
import com.kaban.smartmobs.Limbs;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public class HumanoidModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void smartmobs$hide(HumanoidRenderState state, CallbackInfo ci) {
		HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
		Integer value = ((FabricRenderState) state).getData(Client.LOST);
		int lost = value == null ? 0 : value;
		model.head.visible = (lost & Limbs.HEAD) == 0;
		model.leftArm.visible = (lost & Limbs.ARM_L) == 0;
		model.rightArm.visible = (lost & Limbs.ARM_R) == 0;
		model.leftLeg.visible = (lost & Limbs.LEG_L) == 0;
		model.rightLeg.visible = (lost & Limbs.LEG_R) == 0;
		// без ног моб волочится по земле
		if ((lost & (Limbs.LEG_L | Limbs.LEG_R)) != 0) {
			model.root().y += 10;
		}
	}
}
