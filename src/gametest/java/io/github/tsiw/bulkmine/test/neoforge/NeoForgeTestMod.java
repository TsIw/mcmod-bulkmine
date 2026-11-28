package io.github.tsiw.bulkmine.test.neoforge;

import io.github.tsiw.bulkmine.test.BulkMineGameTests;
import io.github.tsiw.bulkmine.test.TestHost;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
//? if >=1.21.5 {
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
//?}
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
//? if >=26.1.2 {
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
//?} else
/*import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;*/
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers {@link TestHost}'s one game test with NeoForge. Development only. */
@Mod("bulkmine_gametest")
public class NeoForgeTestMod {
	private static final String ID = "bulkmine_gametest";

	//? if >=1.21.5 {
	private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
			DeferredRegister.create(Registries.TEST_FUNCTION, ID);

	static {
		FUNCTIONS.register("all_tests", () -> helper -> new TestHost().allTests(helper));
	}
	//?}

	public NeoForgeTestMod(final IEventBus modBus) {
		//? if >=1.21.5 {
		FUNCTIONS.register(modBus);
		modBus.addListener(NeoForgeTestMod::registerTests);
		//?}
		// Before 1.21.5 NeoForge finds TestHost by its @GameTestHolder.

		//? if <1.20.5 {
		/*if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
			NeoForgeClientTestMod.init();
		}
		*///?}

		// The claim plugin stand-in some tests break against.
		//? if >=26.1.2 {
		NeoForge.EVENT_BUS.addListener((BreakBlockEvent event) -> {
		//?} else
		/*NeoForge.EVENT_BUS.addListener((BreakEvent event) -> {*/
			if (BulkMineGameTests.Guard.vetoes(event.getPos())) {
				event.setCanceled(true);
			}
		});
	}

	//? if >=1.21.5 {
	private static void registerTests(final RegisterGameTestsEvent event) {
		//? if >=26.1 {
		Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(Identifier.fromNamespaceAndPath(ID, "default"));
		//?} else
		/*Holder<TestEnvironmentDefinition> environment = event.registerEnvironment(Identifier.fromNamespaceAndPath(ID, "default"));*/
		ResourceKey<Consumer<GameTestHelper>> function =
				ResourceKey.create(Registries.TEST_FUNCTION, Identifier.fromNamespaceAndPath(ID, "all_tests"));
		event.registerTest(Identifier.fromNamespaceAndPath(ID, "all_tests"), new FunctionGameTestInstance(function,
				new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 20, 0, true)));
	}
	//?}
}
