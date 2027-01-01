package com.kaban.smartmobs;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record HealPayload(int target, int part) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<HealPayload> TYPE = new CustomPacketPayload.Type<>(Body.id("heal"));
	public static final StreamCodec<RegistryFriendlyByteBuf, HealPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, HealPayload::target, ByteBufCodecs.VAR_INT, HealPayload::part, HealPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
