package com.kaban.smartmobs;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class SmokeTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			context.waitTicks(60);
			var s = game.getServer();
			s.runCommand("time set 6000");
			s.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 20");
			String[] mobs = {"zombie", "skeleton", "creeper", "spider"};
			int[] lost = {2 | 8, 4 | 16, 8, 8 | 2};
			String[] limbs = {"zombie_head", "zombie_arm", "skeleton_leg", "creeper_leg", "spider_leg"};
			for (int i = 0; i < mobs.length; i++) {
				s.runCommand("execute at @p run summon minecraft:" + mobs[i] + " ~" + (3 - i * 2) + " ~ ~5 {NoAI:1b,Rotation:[180f,0f],\"fabric:attachments\":{\"smartmobs:lost\":" + lost[i] + "}}");
			}
			for (int i = 0; i < limbs.length; i++) {
				s.runCommand("execute at @p run summon minecraft:item ~" + (2 - i) + " ~ ~3 {PickupDelay:32767,Item:{id:\"minecraft:stick\",components:{\"minecraft:item_model\":\"smartmobs:" + limbs[i] + "\"}}}");
			}
			context.waitTicks(60);
			context.takeScreenshot("limbs");
		}
	}
}
