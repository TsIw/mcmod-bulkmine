package io.github.tsiw.bulkmine.test.forge;

import io.github.tsiw.bulkmine.test.BulkMineGameTests;
import io.github.tsiw.bulkmine.test.TestHost;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;

/**
 * Registers {@link TestHost}'s one game test with Forge: the function here,
 * and the test that runs it in data/bulkmine_gametest/test_instance.
 * Development only.
 */
@Mod("bulkmine_gametest")
public class ForgeTestMod {
	//? if >=1.21.5 {
	private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
			DeferredRegister.create(Registries.TEST_FUNCTION, "bulkmine_gametest");

	static {
		FUNCTIONS.register("all_tests", () -> helper -> new TestHost().allTests(helper));
	}
	//?}

	// Forge hands the loading context to the constructor from 1.21.1; before,
	// the constructor takes nothing and asks for it.
	//? if >=1.21.1 {
	public ForgeTestMod(final FMLJavaModLoadingContext context) {
	//?} else {
	/*public ForgeTestMod() {
		FMLJavaModLoadingContext context = FMLJavaModLoadingContext.get();
	*///?}
		//? if >=1.21.6 {
		FUNCTIONS.register(context.getModBusGroup());
		//?} else if >=1.21.5 {
		/*FUNCTIONS.register(context.getModEventBus());
		*///?}
		// Before 1.21.5 Forge finds TestHost by its @GameTestHolder.

		// The claim plugin stand-in some tests break against.
		//? if >=1.21.6 {
		BlockEvent.BreakEvent.BUS.addListener(
				(Predicate<BlockEvent.BreakEvent>) event -> BulkMineGameTests.Guard.vetoes(event.getPos()));
		//?} else {
		/*MinecraftForge.EVENT_BUS.addListener((BlockEvent.BreakEvent event) -> {
			if (BulkMineGameTests.Guard.vetoes(event.getPos())) {
				event.setCanceled(true);
			}
		});
		*///?}

		// Forge 1.21.6 and 1.21.7 start an ordinary server for the game test
		// run, which never runs a test. There the test is started by command
		// once the server is up, and TestHost stops the server after it.
		if (Boolean.getBoolean("bulkmine.test.byCommand")) {
			//? if >=1.21.6 {
			ServerStartedEvent.BUS.addListener(event -> event.getServer().getCommands().performPrefixedCommand(
					event.getServer().createCommandSourceStack(), "test run bulkmine_gametest:all_tests"));
			//?} else {
			/*MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent event) -> event.getServer().getCommands().performPrefixedCommand(
					event.getServer().createCommandSourceStack(), "test run bulkmine_gametest:all_tests"));
			*///?}
		}

		if (FMLEnvironment.dist.isClient()) {
			ForgeClientTests.init();
		}
	}
}
