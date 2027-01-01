package com.kaban.smartmobs.mixin;

import com.kaban.smartmobs.Body;
import com.kaban.smartmobs.Health;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerMixin {
	@Unique
	private DamageSource smartmobs$source;

	@Inject(method = "actuallyHurt", at = @At("HEAD"))
	private void smartmobs$remember(ServerLevel level, DamageSource source, float damage, CallbackInfo ci) {
		smartmobs$source = source;
	}

	@Redirect(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
	private void smartmobs$parts(Player player, float health) {
		float damage = player.getHealth() - health;
		if (!(player instanceof ServerPlayer p) || damage <= 0) {
			player.setHealth(health);
		} else if (Health.hurt(p, smartmobs$source, damage)) {
			player.setHealth(0);
		}
	}

	@Inject(method = "getDesiredPose", at = @At("HEAD"), cancellable = true)
	private void smartmobs$crawl(CallbackInfoReturnable<Pose> cir) {
		if (Body.down((Player) (Object) this)) cir.setReturnValue(Pose.SWIMMING);
	}
}
