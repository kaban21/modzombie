package com.kaban.smartmobs;

import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Урон по частям тела, лечение и нокаут игрока. */
public final class Health {
	private static final int BLEED_OUT = 800;
	private static final Random RANDOM = new Random();
	private static final Map<UUID, Treatment> TREATMENTS = new HashMap<>();

	private record Treatment(UUID target, int part, int left, Vec3 start, boolean medkit) {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(HealPayload.TYPE, HealPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(HealPayload.TYPE, (payload, context) -> start(context.player(), payload));
		ServerTickEvents.END_SERVER_TICK.register(Health::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof Player p && Body.down(p) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)));
		AttackEntityCallback.EVENT.register((p, level, hand, target, hit) -> blockIfDown(p));
		AttackBlockCallback.EVENT.register((p, level, hand, pos, side) -> blockIfDown(p));
		UseBlockCallback.EVENT.register((p, level, hand, hit) -> blockIfDown(p));
	}

	private static InteractionResult blockIfDown(Player p) {
		return Body.down(p) ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	/** Вызывается вместо уменьшения обычного здоровья. Возвращает true, если игрок должен умереть. */
	public static boolean hurt(ServerPlayer p, DamageSource source, float damage) {
		TREATMENTS.remove(p.getUUID());
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return damage >= p.getHealth();
		int amount = Math.max(1, Math.round(damage));
		if (source.is(DamageTypeTags.IS_EXPLOSION)) {
			for (int i = 0; i < 8; i++) take(p, i, Math.max(1, amount / 4));
		} else if (source.is(DamageTypeTags.IS_FALL)) {
			for (int i = Body.LEG_L; i <= Body.FOOT_R; i++) take(p, i, Math.max(1, amount / 2));
		} else {
			take(p, where(p, source), amount);
		}
		if (Body.hp(p, Body.HEAD) > 0 && Body.hp(p, Body.TORSO) > 0) return false;
		if (p.level().getServer().getPlayerList().getPlayerCount() < 2) return true;
		p.setAttached(Body.DOWN, BLEED_OUT);
		return false;
	}

	private static void take(Entity p, int part, int amount) {
		Body.set(p, part, Body.hp(p, part) - amount);
	}

	private static int oneOf(int... parts) {
		return parts[RANDOM.nextInt(parts.length)];
	}

	/** Куда пришёлся удар: по высоте. */
	private static int where(ServerPlayer p, DamageSource source) {
		Entity direct = source.getDirectEntity();
		if (direct == null) return RANDOM.nextInt(8);
		double height;
		if (direct instanceof Projectile) {
			height = (direct.getY() - p.getY()) / p.getBbHeight();
		} else if (direct instanceof Player attacker) {
			Vec3 eye = attacker.getEyePosition();
			double y = eye.y + attacker.getLookAngle().y * eye.distanceTo(p.position().add(0, 1, 0));
			height = (y - p.getY()) / p.getBbHeight();
		} else {
			double diff = direct.getY() - p.getY();
			height = diff > 0.8 ? 0.6 + RANDOM.nextDouble() * 0.4
					: diff < -0.8 ? RANDOM.nextDouble() * 0.4 : 0.15 + RANDOM.nextDouble() * 0.7;
		}
		if (height > 0.75) return Body.HEAD;
		if (height > 0.4) return oneOf(Body.TORSO, Body.TORSO, Body.ARM_L, Body.ARM_R);
		if (height > 0.12) return oneOf(Body.LEG_L, Body.LEG_R);
		return oneOf(Body.FOOT_L, Body.FOOT_R);
	}

	private static void start(ServerPlayer healer, HealPayload payload) {
		Entity target = healer.level().getEntity(payload.target());
		ItemStack stack = healer.getMainHandItem();
		boolean medkit = stack.is(ModItems.MEDKIT);
		int part = payload.part();
		if (!(target instanceof ServerPlayer p) || Body.down(healer) || healer.distanceTo(p) > 4 || part < 0 || part > 7) return;
		if (!medkit && !stack.is(ModItems.BANDAGE)) return;
		if (Body.hp(p, part) >= Body.MAX[part]) return;
		boolean critical = Body.down(p) && (part == Body.HEAD || part == Body.TORSO);
		if (!medkit && !critical && Body.hp(p, part) == 0) {
			healer.sendOverlayMessage(Component.literal("Тут поможет только аптечка"));
			return;
		}
		TREATMENTS.put(healer.getUUID(), new Treatment(p.getUUID(), part, medkit ? 120 : 60, healer.position(), medkit));
	}

	private static void tick(MinecraftServer server) {
		Set<UUID> treated = new HashSet<>();
		for (var it = TREATMENTS.entrySet().iterator(); it.hasNext(); ) {
			var entry = it.next();
			Treatment t = entry.getValue();
			ServerPlayer healer = server.getPlayerList().getPlayer(entry.getKey());
			ServerPlayer target = server.getPlayerList().getPlayer(t.target());
			if (healer == null || target == null || !healer.isAlive() || !target.isAlive() || healer.isSprinting()
					|| healer.position().distanceTo(t.start()) > 1 || healer.distanceTo(target) > 4
					|| !healer.getMainHandItem().is(t.medkit() ? ModItems.MEDKIT : ModItems.BANDAGE)) {
				it.remove();
				continue;
			}
			treated.add(t.target());
			if (t.left() > 1) {
				entry.setValue(new Treatment(t.target(), t.part(), t.left() - 1, t.start(), t.medkit()));
				if (t.left() % 20 == 0) healer.sendOverlayMessage(Component.literal("Лечение: " + t.left() / 20 + " с"));
				continue;
			}
			it.remove();
			take(target, t.part(), -4);
			ItemStack stack = healer.getMainHandItem();
			if (!healer.isCreative()) {
				if (!t.medkit()) stack.shrink(1);
				else if (stack.getDamageValue() >= stack.getMaxDamage() - 1) stack.shrink(1);
				else stack.setDamageValue(stack.getDamageValue() + 1);
			}
			healer.sendOverlayMessage(Component.literal("Готово"));
			if (Body.down(target) && Body.hp(target, Body.HEAD) > 0 && Body.hp(target, Body.TORSO) > 0) {
				target.removeAttached(Body.DOWN);
			}
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			penalties(p);
			Integer left = p.getAttached(Body.DOWN);
			if (left == null || !p.isAlive()) continue;
			if (left % 20 == 0) p.sendOverlayMessage(Component.literal("Нокаут: " + left / 20 + " с"));
			if (treated.contains(p.getUUID())) continue;
			if (left > 1) p.setAttached(Body.DOWN, left - 1);
			else {
				p.removeAttached(Body.DOWN);
				p.kill((ServerLevel) p.level());
			}
		}
	}

	private static void penalties(ServerPlayer p) {
		int legs = 0, arms = 0;
		for (int i = Body.LEG_L; i <= Body.FOOT_R; i++) if (Body.hp(p, i) == 0) legs++;
		for (int i = Body.ARM_L; i <= Body.ARM_R; i++) if (Body.hp(p, i) == 0) arms++;
		boolean down = Body.down(p);
		modify(p.getAttribute(Attributes.MOVEMENT_SPEED), "legs", down ? -0.7 : -0.15 * legs);
		modify(p.getAttribute(Attributes.JUMP_STRENGTH), "down", down ? -1 : 0);
		modify(p.getAttribute(Attributes.ATTACK_DAMAGE), "arms", -0.35 * arms);
	}

	static void modify(AttributeInstance a, String name, double amount) {
		if (a == null) return;
		var id = Body.id(name);
		AttributeModifier old = a.getModifier(id);
		if (old != null && old.amount() == amount) return;
		a.removeModifier(id);
		if (amount != 0) a.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}
}
