package com.kaban.smartmobs;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class SmokeTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			context.waitTicks(60);
			var server = game.getServer();
			server.runCommand("gamemode survival @p");
			server.runCommand("time set 109000");
			for (String mob : new String[] {"zombie", "skeleton", "spider", "creeper", "zombie", "zombie"}) {
				server.runCommand("execute at @p run summon minecraft:" + mob + " ~4 ~ ~4");
			}
			server.runCommand("give @p smartmobs:bandage 4");
			server.runCommand("give @p smartmobs:medkit");
			server.runCommand("recipe give @p smartmobs:medkit");
			context.waitTicks(100);
			context.takeScreenshot("night");
			context.waitTicks(500);
			context.takeScreenshot("later");
		}
	}
}
