package com.kaban.smartmobs;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class SmartMobs implements ModInitializer {
	private static final String DONE = "smartmobs", BUILDER = "smartmobs_builder";
	private static final double RANGE = 40;

	private final List<Monster> fresh = new ArrayList<>();
	private final List<AbstractArrow> arrows = new ArrayList<>();
	private final Map<UUID, Integer> cooldown = new HashMap<>();
	private final Map<UUID, Integer> hiding = new HashMap<>();
	private final Map<UUID, Integer> blocksLeft = new HashMap<>();
	private final Map<UUID, Integer> door = new HashMap<>();
	private final Random random = new Random();

	@Override
	public void onInitialize() {
		ModItems.init();
		Health.init();
		Limbs.init();
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Monster m && isOurs(m)) Limbs.apply(m);
			if (entity instanceof Monster mob && isOurs(mob) && !mob.entityTags().contains(DONE)) fresh.add(mob);
			if (entity instanceof AbstractArrow arrow && arrow.tickCount == 0
					&& arrow.getOwner() instanceof AbstractSkeleton) arrows.add(arrow);
		});
		ServerTickEvents.END_LEVEL_TICK.register(this::tick);
	}

	private static boolean isOurs(Monster m) {
		return m instanceof Zombie || m instanceof AbstractSkeleton || m instanceof Spider || m instanceof Creeper;
	}

	private static boolean bloodNight(ServerLevel level) {
		long time = level.getOverworldClockTime();
		long t = time % 24000;
		return level.dimension() == Level.OVERWORLD && (time / 24000 + 1) % 5 == 0 && t >= 13000 && t < 23000;
	}

	private void tick(ServerLevel level) {
		setupNewMobs(level);
		aimArrows(level);
		boolean blood = bloodNight(level);
		if (blood) {
			for (ServerPlayer p : level.players()) {
				if (p.isSleeping()) p.stopSleeping();
			}
		}
		List<Monster> mobs = new ArrayList<>();
		for (Entity e : level.getAllEntities()) {
			if (e instanceof Monster m && m.isAlive() && isOurs(m)) mobs.add(m);
		}
		for (Monster m : mobs) {
			int clock = m.tickCount + m.getId();
			if (m.getTarget() != null && Body.down(m.getTarget())) m.setTarget(null);
			if ((Body.lost(m) & Limbs.HEAD) != 0) continue;
			if (clock % 20 == 0) chooseTarget(level, m, mobs);
			if (m.getTarget() == null) {
				if (clock % 60 == 0) goToLight(level, m);
				continue;
			}
			if (m instanceof Zombie z) zombie(level, z, clock, mobs);
			else if (m instanceof Creeper c) creeper(level, c, clock);
			else if (m instanceof Spider s) spider(level, s);
			else if (m instanceof AbstractSkeleton s) skeleton(level, s, clock);
		}
	}

	private void setupNewMobs(ServerLevel level) {
		if (fresh.isEmpty()) return;
		List<Monster> batch = new ArrayList<>();
		for (Iterator<Monster> it = fresh.iterator(); it.hasNext(); ) {
			Monster m = it.next();
			if (m.level() == level) {
				batch.add(m);
				it.remove();
			}
		}
		for (Monster m : batch) {
			if (!m.isAlive()) continue;
			m.addTag(DONE);
			var follow = m.getAttribute(Attributes.FOLLOW_RANGE);
			if (follow != null) follow.setBaseValue(RANGE);
			if (m instanceof Zombie z) equip(z);
			if (bloodNight(level)) {
				Entity twin = m.getType().create(level, EntitySpawnReason.EVENT);
				if (twin instanceof Monster t) {
					t.setPos(m.getX(), m.getY(), m.getZ());
					t.addTag(DONE);
					var range = t.getAttribute(Attributes.FOLLOW_RANGE);
					if (range != null) range.setBaseValue(RANGE);
					if (t instanceof Zombie tz) equip(tz);
					if (t instanceof AbstractSkeleton) t.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
					level.addFreshEntity(t);
				}
			}
		}
	}

	private Item pick(Item... items) {
		return items[random.nextInt(items.length)];
	}

	private void equip(Zombie z) {
		if (random.nextInt(6) == 0) {
			int kind = random.nextInt(5);
			Item[] head = {Items.LEATHER_HELMET, Items.CHAINMAIL_HELMET, Items.IRON_HELMET, Items.GOLDEN_HELMET, Items.DIAMOND_HELMET};
			Item[] chest = {Items.LEATHER_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE, Items.IRON_CHESTPLATE, Items.GOLDEN_CHESTPLATE, Items.DIAMOND_CHESTPLATE};
			Item[] legs = {Items.LEATHER_LEGGINGS, Items.CHAINMAIL_LEGGINGS, Items.IRON_LEGGINGS, Items.GOLDEN_LEGGINGS, Items.DIAMOND_LEGGINGS};
			Item[] feet = {Items.LEATHER_BOOTS, Items.CHAINMAIL_BOOTS, Items.IRON_BOOTS, Items.GOLDEN_BOOTS, Items.DIAMOND_BOOTS};
			z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(head[kind]));
			z.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chest[random.nextInt(5)]));
			if (random.nextBoolean()) z.setItemSlot(EquipmentSlot.LEGS, new ItemStack(legs[random.nextInt(5)]));
			if (random.nextBoolean()) z.setItemSlot(EquipmentSlot.FEET, new ItemStack(feet[random.nextInt(5)]));
		}
		if (random.nextInt(5) == 0) {
			Item weapon = random.nextInt(3) == 0 ? Items.FISHING_ROD
					: pick(Items.WOODEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD, Items.GOLDEN_SWORD, Items.DIAMOND_SWORD);
			z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon));
		}
		if (random.nextInt(10) == 0) {
			z.addTag(BUILDER);
			z.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(random.nextBoolean() ? Items.DIRT : Items.OAK_PLANKS));
		}
	}

	/** Ближе и слабее: расстояние плюс здоровье. Заодно зовём соседей на помощь. */
	private void chooseTarget(ServerLevel level, Monster m, List<Monster> mobs) {
		if (m.getTarget() == null) return;
		ServerPlayer best = null;
		double bestScore = Double.MAX_VALUE;
		for (ServerPlayer p : level.players()) {
			if (p.isCreative() || p.isSpectator() || !p.isAlive() || Body.down(p)) continue;
			double d = m.distanceTo(p);
			if (d > RANGE) continue;
			double score = d + p.getHealth();
			if (score < bestScore) {
				bestScore = score;
				best = p;
			}
		}
		if (best == null) return;
		m.setTarget(best);
		for (Monster other : mobs) {
			if (other.getTarget() == null && other.distanceToSqr(m) < RANGE * RANGE) other.setTarget(best);
		}
	}

	private void goToLight(ServerLevel level, Monster m) {
		BlockPos best = null;
		int bestLight = 7;
		for (int i = 0; i < 24; i++) {
			BlockPos pos = m.blockPosition().offset(random.nextInt(81) - 40, random.nextInt(9) - 4, random.nextInt(81) - 40);
			if (!level.isLoaded(pos)) continue;
			int light = level.getBrightness(LightLayer.BLOCK, pos);
			if (light > bestLight) {
				bestLight = light;
				best = pos;
			}
		}
		if (best != null) m.getNavigation().moveTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, 1.0);
	}

	private boolean ready(Entity e, int ticks) {
		int left = cooldown.getOrDefault(e.getUUID(), ticks / 2);
		if (left > 0) {
			cooldown.put(e.getUUID(), left - 1);
			return false;
		}
		return true;
	}

	private void zombie(ServerLevel level, Zombie z, int clock, List<Monster> mobs) {
		var target = z.getTarget();
		double dist = z.distanceTo(target);
		double up = target.getY() - z.getY();

		// удочка: притягивает и стаскивает с высоты
		if (z.getMainHandItem().is(Items.FISHING_ROD) && ready(z, 100) && dist > 3 && dist < 14 && z.hasLineOfSight(target)) {
			Vec3 pull = z.position().subtract(target.position()).normalize();
			target.setDeltaMovement(pull.x * 1.1, 0.4, pull.z * 1.1);
			if (target instanceof ServerPlayer sp) sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(sp));
			for (int i = 1; i < 10; i++) {
				Vec3 p = z.getEyePosition().lerp(target.position().add(0, 1, 0), i / 10.0);
				level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			}
			level.playSound(null, z.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.HOSTILE, 1f, 1f);
			cooldown.put(z.getUUID(), 100);
		}

		// деревянные двери ломаются на любой сложности
		if (clock % 10 == 0) {
			BlockPos front = z.blockPosition().relative(z.getDirection());
			if (level.getBlockState(front).is(BlockTags.WOODEN_DOORS)) {
				int hits = door.merge(z.getUUID(), 1, Integer::sum);
				level.playSound(null, front, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1f, 1f);
				if (hits >= 8) {
					level.destroyBlock(front, true);
					door.remove(z.getUUID());
				}
			}
		}

		// лезут друг на друга
		if (up > 1.2 && flat(z, target) < 16) {
			for (Monster other : mobs) {
				if (other != z && other instanceof Zombie && other.distanceToSqr(z) < 1.0 && other.getY() <= z.getY() + 0.2) {
					Vec3 v = z.getDeltaMovement();
					z.setDeltaMovement(v.x, 0.25, v.z);
					z.fallDistance = 0;
					break;
				}
			}
		}

		if (z.entityTags().contains(BUILDER) && clock % 12 == 0) build(level, z, up);
	}

	private void build(ServerLevel level, Zombie z, double up) {
		int left = blocksLeft.getOrDefault(z.getUUID(), 20);
		if (left <= 0 || !z.onGround()) return;
		var target = z.getTarget();
		Path path = z.getNavigation().createPath(target, 0);
		if (path != null && path.canReach()) return;
		Block block = z.getOffhandItem().is(Items.OAK_PLANKS) ? Blocks.OAK_PLANKS : Blocks.DIRT;
		BlockPos feet = z.blockPosition();
		if (up > 1.5 && flat(z, target) < 16) {
			// столб под себя
			if (!level.getBlockState(feet).canBeReplaced() || !level.getBlockState(feet.above(2)).canBeReplaced()) return;
			z.setPos(z.getX(), feet.getY() + 1.05, z.getZ());
			level.setBlockAndUpdate(feet, block.defaultBlockState());
		} else {
			// мост или ступенька в сторону игрока
			double dx = target.getX() - z.getX(), dz = target.getZ() - z.getZ();
			BlockPos ahead = Math.abs(dx) > Math.abs(dz)
					? feet.offset((int) Math.signum(dx), 0, 0) : feet.offset(0, 0, (int) Math.signum(dz));
			BlockPos place = up > 0.5 ? ahead : ahead.below();
			if (!level.getBlockState(place).canBeReplaced()) return;
			level.setBlockAndUpdate(place, block.defaultBlockState());
		}
		blocksLeft.put(z.getUUID(), left - 1);
	}

	private void creeper(ServerLevel level, Creeper c, int clock) {
		var target = c.getTarget();
		if (clock % 20 != 0 || c.distanceTo(target) > 24 || c.hasLineOfSight(target)) return;
		Path path = c.getNavigation().createPath(target, 0);
		if (path != null && path.canReach()) return;
		Vec3 dir = target.position().subtract(c.position()).multiply(1, 0, 1).normalize();
		for (double d = 0.8; d <= 1.6; d += 0.8) {
			BlockPos wall = BlockPos.containing(c.getX() + dir.x * d, c.getY() + 1, c.getZ() + dir.z * d);
			BlockState state = level.getBlockState(wall);
			if (!state.getCollisionShape(level, wall).isEmpty()) {
				c.ignite();
				return;
			}
		}
	}

	private void spider(ServerLevel level, Spider s) {
		var target = s.getTarget();
		if (!ready(s, 600) || s.distanceTo(target) > 14 || !s.hasLineOfSight(target)) return;
		BlockPos pos = target.blockPosition();
		if (!level.getBlockState(pos).canBeReplaced()) return;
		level.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
		level.playSound(null, pos, SoundEvents.SPIDER_HURT, SoundSource.HOSTILE, 1f, 1.5f);
		cooldown.put(s.getUUID(), 600);
	}

	private void skeleton(ServerLevel level, AbstractSkeleton s, int clock) {
		int left = hiding.getOrDefault(s.getUUID(), 0);
		if (left <= 0) return;
		hiding.put(s.getUUID(), left - 1);
		if (clock % 5 != 0 || !s.hasLineOfSight(s.getTarget())) return;
		Vec3 eye = s.getTarget().getEyePosition();
		for (int i = 0; i < 16; i++) {
			BlockPos pos = s.blockPosition().offset(random.nextInt(11) - 5, 0, random.nextInt(11) - 5);
			Vec3 head = Vec3.atBottomCenterOf(pos).add(0, 1.6, 0);
			var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, head,
					net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, s));
			if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS && level.getBlockState(pos).canBeReplaced()) {
				s.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.2);
				return;
			}
		}
	}

	/** Стрельба на опережение и уход в укрытие после выстрела. */
	private void aimArrows(ServerLevel level) {
		for (Iterator<AbstractArrow> it = arrows.iterator(); it.hasNext(); ) {
			AbstractArrow arrow = it.next();
			if (arrow.level() != level) continue;
			it.remove();
			if (!(arrow.getOwner() instanceof AbstractSkeleton s) || s.getTarget() == null) continue;
			var target = s.getTarget();
			double flight = arrow.distanceTo(target) / 1.6;
			Vec3 move = target.getKnownMovement();
			double dx = target.getX() + move.x * flight - arrow.getX();
			double dz = target.getZ() + move.z * flight - arrow.getZ();
			double dy = target.getY(0.33) - arrow.getY() + Math.sqrt(dx * dx + dz * dz) * 0.16;
			arrow.shoot(dx, dy, dz, 1.6f, 3f);
			hiding.put(s.getUUID(), 30);
		}
	}

	private static double flat(Entity a, Entity b) {
		double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
		return dx * dx + dz * dz;
	}
}
