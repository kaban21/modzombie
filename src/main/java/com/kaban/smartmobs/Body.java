package com.kaban.smartmobs;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

/** Данные о частях тела. Здоровье хранится в половинках сердца. */
public final class Body {
	public static final int HEAD = 0, TORSO = 1, ARM_L = 2, ARM_R = 3, LEG_L = 4, LEG_R = 5, FOOT_L = 6, FOOT_R = 7;
	public static final int[] MAX = {6, 6, 4, 4, 4, 4, 4, 4};

	private static final StreamCodec<ByteBuf, List<Integer>> LIST = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list());

	public static final AttachmentType<List<Integer>> PARTS = AttachmentRegistry.create(id("parts"),
			b -> b.persistent(Codec.INT.listOf()).syncWith(LIST, AttachmentSyncPredicate.all()));
	/** Сколько тиков осталось в нокауте. */
	public static final AttachmentType<Integer> DOWN = AttachmentRegistry.create(id("down"),
			b -> b.persistent(Codec.INT).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	/** Отбитые части моба: биты. */
	public static final AttachmentType<Integer> LOST = AttachmentRegistry.create(id("lost"),
			b -> b.persistent(Codec.INT).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("smartmobs", path);
	}

	public static int hp(Entity e, int part) {
		List<Integer> l = e.getAttached(PARTS);
		return l == null || l.size() != 8 ? MAX[part] : l.get(part);
	}

	public static void set(Entity e, int part, int value) {
		Integer[] a = new Integer[8];
		for (int i = 0; i < 8; i++) a[i] = hp(e, i);
		a[part] = Math.max(0, Math.min(MAX[part], value));
		e.setAttached(PARTS, List.of(a));
	}

	public static boolean down(Entity e) {
		return e.hasAttached(DOWN);
	}

	public static int lost(Entity e) {
		Integer v = e.getAttached(LOST);
		return v == null ? 0 : v;
	}
}
