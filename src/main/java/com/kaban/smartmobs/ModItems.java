package com.kaban.smartmobs;

import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class ModItems {
	public static final Item BANDAGE = add("bandage", p -> p.stacksTo(4));
	public static final Item MEDKIT = add("medkit", p -> p.durability(3));

	private static Item add(String name, UnaryOperator<Item.Properties> props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Body.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(props.apply(new Item.Properties().setId(key))));
	}

	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(tab -> {
			tab.accept(BANDAGE);
			tab.accept(MEDKIT);
		});
	}
}
