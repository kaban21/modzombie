package com.kaban.smartmobs;

import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Отлетающие части тела у мобов. */
public final class Limbs {
	public static final int HEAD = 1, ARM_L = 2, ARM_R = 4, LEG_L = 8, LEG_R = 16;
	private static final Random RANDOM = new Random();
	private static final Map<String, Integer> HITS = new HashMap<>();
	private static final Map<ItemEntity, Integer> PIECES = new HashMap<>();
	private static final Map<Mob, Integer> HEADLESS = new HashMap<>();

	public static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (!blocked && taken > 0 && entity.isAlive()) hit(entity, source);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			PIECES.entrySet().removeIf(e -> {
				e.setValue(e.getValue() - 1);
				if (e.getValue() > 0) return false;
				e.getKey().discard();
				return true;
			});
			HEADLESS.entrySet().removeIf(e -> {
				Mob m = e.getKey();
				if (!m.isAlive()) return true;
				m.setTarget(null);
				if (e.getValue() % 10 == 0) {
					m.getNavigation().moveTo(m.getX() + RANDOM.nextInt(9) - 4, m.getY(), m.getZ() + RANDOM.nextInt(9) - 4, 0.8);
				}
				e.setValue(e.getValue() - 1);
				if (e.getValue() > 0) return false;
				m.kill((ServerLevel) m.level());
				return true;
			});
		});
	}

	private static void hit(LivingEntity entity, DamageSource source) {
		if (!(entity instanceof Zombie || entity instanceof AbstractSkeleton || entity instanceof Spider || entity instanceof Creeper)) return;
		Mob mob = (Mob) entity;
		Vec3 point;
		if (source.getDirectEntity() instanceof Player player) {
			ItemStack weapon = player.getMainHandItem();
			String name = weapon.getItem().toString();
			if (!(name.endsWith("_sword") || name.endsWith("_axe")) || name.contains("wooden")) return;
			Vec3 eye = player.getEyePosition();
			Vec3 end = eye.add(player.getLookAngle().scale(6));
			point = mob.getBoundingBox().clip(eye, end).orElse(mob.getBoundingBox().getCenter());
		} else if (source.getDirectEntity() instanceof AbstractArrow arrow && mob instanceof AbstractSkeleton) {
			point = arrow.position();
		} else {
			return;
		}
		int part = part(mob, point);
		if (part == 0 || (Body.lost(mob) & part) != 0) return;
		String key = mob.getUUID() + ":" + part;
		int need = 2 + Math.floorMod(key.hashCode(), 2);
		if (HITS.merge(key, 1, Integer::sum) < need) return;
		HITS.remove(key);
		sever(mob, part);
	}

	/** Часть, в которую целились: высота и сторона. */
	private static int part(Mob mob, Vec3 point) {
		double height = (point.y - mob.getY()) / mob.getBbHeight();
		double yaw = Math.toRadians(mob.yBodyRot);
		double side = (point.x - mob.getX()) * Math.cos(yaw) + (point.z - mob.getZ()) * Math.sin(yaw);
		boolean left = side > 0;
		if (mob instanceof Spider) return height < 0.6 || Math.abs(side) > 0.35 ? (left ? freeLeg(mob, true) : freeLeg(mob, false)) : 0;
		if (mob instanceof Creeper) return height < 0.35 ? (left ? LEG_L : LEG_R) : height > 0.7 ? HEAD : 0;
		if (height > 0.75) return HEAD;
		if (height < 0.38) return left ? LEG_L : LEG_R;
		return Math.abs(side) > 0.12 ? (left ? ARM_L : ARM_R) : 0;
	}

	private static int freeLeg(Mob mob, boolean left) {
		int first = left ? LEG_L : LEG_R;
		return (Body.lost(mob) & first) == 0 ? first : (left ? ARM_L : ARM_R);
	}

	private static void sever(Mob mob, int part) {
		ServerLevel level = (ServerLevel) mob.level();
		int lost = Body.lost(mob) | part;
		mob.setAttached(Body.LOST, lost);
		String kind = mob instanceof AbstractSkeleton ? "skeleton" : mob instanceof Spider ? "spider"
				: mob instanceof Creeper ? "creeper" : "zombie";
		String limb = mob instanceof Spider ? "leg" : part == HEAD ? "head" : part == ARM_L || part == ARM_R ? "arm" : "leg";
		ItemStack piece = new ItemStack(Items.STICK);
		piece.set(DataComponents.ITEM_MODEL, Body.id(kind + "_" + limb));
		ItemEntity item = new ItemEntity(level, mob.getX(), mob.getY() + 1, mob.getZ(), piece,
				RANDOM.nextDouble() * 0.4 - 0.2, 0.35, RANDOM.nextDouble() * 0.4 - 0.2);
		item.setNeverPickUp();
		level.addFreshEntity(item);
		PIECES.put(item, 200);
		level.playSound(null, mob.blockPosition(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 0.5f, 1.8f);
		apply(mob);

		if (mob instanceof Spider) return;
		if (part == HEAD) {
			if (RANDOM.nextInt(10) < 3) HEADLESS.put(mob, 60 + RANDOM.nextInt(61));
			else mob.kill(level);
		}
		ItemStack held = mob.getMainHandItem();
		if (part == ARM_R && !held.isEmpty() && !(mob instanceof AbstractSkeleton)) {
			if (RANDOM.nextInt(5) == 0) mob.spawnAtLocation(level, held.copy());
			mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		}
		if (mob instanceof Creeper c && (lost & LEG_L) != 0 && (lost & LEG_R) != 0) c.ignite();
	}

	/** Штрафы за потерянные части. Вызывается и после загрузки мира. */
	public static void apply(Mob mob) {
		int lost = Body.lost(mob);
		if (lost == 0) return;
		int legs = Integer.bitCount(lost & (LEG_L | LEG_R));
		int arms = Integer.bitCount(lost & (ARM_L | ARM_R));
		boolean spider = mob instanceof Spider;
		Health.modify(mob.getAttribute(Attributes.MOVEMENT_SPEED), "lost_legs",
				spider ? -0.12 * (legs + arms) : -0.4 * legs);
		if (!spider) Health.modify(mob.getAttribute(Attributes.ATTACK_DAMAGE), "lost_arms", -0.35 * arms);
	}
}
