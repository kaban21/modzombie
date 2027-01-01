package com.kaban.smartmobs;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** Панель выбора части тела. */
public class HealScreen extends Screen {
	private static final String[] NAMES = {"Голова", "Торс", "Левая рука", "Правая рука", "Левая нога", "Правая нога", "Левая ступня", "Правая ступня"};
	private final Player target;

	public HealScreen(Player target) {
		super(Component.literal("Что лечить?"));
		this.target = target;
	}

	@Override
	protected void init() {
		for (int i = 0; i < 8; i++) {
			int part = i;
			String text = NAMES[i] + " " + Body.hp(target, i) / 2.0 + "/" + Body.MAX[i] / 2;
			Button button = Button.builder(Component.literal(text), b -> {
				ClientPlayNetworking.send(new HealPayload(target.getId(), part));
				onClose();
			}).bounds(width / 2 - 154 + (i % 2) * 158, height / 2 - 50 + (i / 2) * 24, 150, 20).build();
			button.active = Body.hp(target, i) < Body.MAX[i];
			addRenderableWidget(button);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
