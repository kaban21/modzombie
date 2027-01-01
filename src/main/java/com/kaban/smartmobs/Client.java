package com.kaban.smartmobs;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class Client implements ClientModInitializer {
	public static final RenderStateDataKey<Integer> LOST = RenderStateDataKey.create(() -> "smartmobs:lost");

	@Override
	public void onInitializeClient() {
		HudElementRegistry.removeElement(VanillaHudElements.HEALTH_BAR);
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Body.id("body"), (g, delta) -> hud(g));
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || !medicine(player.getItemInHand(hand))) return InteractionResult.PASS;
			Minecraft.getInstance().setScreenAndShow(new HealScreen(player));
			return InteractionResult.SUCCESS;
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(entity instanceof Player other)
					|| !medicine(player.getItemInHand(hand))) return InteractionResult.PASS;
			Minecraft.getInstance().setScreenAndShow(new HealScreen(other));
			return InteractionResult.SUCCESS;
		});
	}

	private static boolean medicine(ItemStack s) {
		return s.is(ModItems.BANDAGE) || s.is(ModItems.MEDKIT);
	}

	public static int color(Player p, int part) {
		int hp = Body.hp(p, part), max = Body.MAX[part];
		if (hp == 0) return 0xFF151515;
		if (hp == max) return 0xFF3FBF4F;
		return hp * 2 > max ? 0xFFE8C12E : 0xFFD9412F;
	}

	/** x, y, ширина, высота каждой части человечка. */
	public static final int[][] SHAPE = {
			{9, 0, 12, 12}, {8, 13, 14, 22}, {0, 13, 7, 22}, {23, 13, 7, 22},
			{8, 36, 6, 17}, {16, 36, 6, 17}, {8, 54, 6, 6}, {16, 54, 6, 6}};

	private static void hud(GuiGraphicsExtractor g) {
		Player p = Minecraft.getInstance().player;
		if (p == null || p.isCreative() || p.isSpectator()) return;
		int head = Body.MAX[Body.HEAD] - Body.hp(p, Body.HEAD);
		if (head > 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.min(170, head * 28) << 24);
		int x = g.guiWidth() - 38, y = 8;
		for (int i = 0; i < 8; i++) {
			int[] s = SHAPE[i];
			g.fill(x + s[0] - 1, y + s[1] - 1, x + s[0] + s[2] + 1, y + s[1] + s[3] + 1, 0xFF000000);
			g.fill(x + s[0], y + s[1], x + s[0] + s[2], y + s[1] + s[3], color(p, i));
		}
	}
}
