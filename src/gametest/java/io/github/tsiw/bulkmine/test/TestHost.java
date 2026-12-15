package io.github.tsiw.bulkmine.test;

import io.github.tsiw.bulkmine.test.harness.TestRunner;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
//? if fabric && >=1.21.5 {
import net.fabricmc.fabric.api.gametest.v1.GameTest;
//?} else if <1.21.5 {
/*import net.minecraft.gametest.framework.GameTest;
*///?}

/**
 * The one game test each loader registers. It runs all of BulkMine's own
 * tests through {@link TestRunner} and fails if any of them did.
 */
//? if forge && <1.20.6 {
/*@net.minecraftforge.gametest.GameTestHolder("bulkmine_gametest")
@net.minecraftforge.gametest.PrefixGameTestTemplate(false)
*///?} else if forge && <1.21.5 {
/*@net.minecraftforge.gametest.GameTestHolder("bulkmine_gametest")
*///?} else if neoforge && <1.21.5 {
/*@net.neoforged.neoforge.gametest.GameTestHolder("bulkmine_gametest")
@net.neoforged.neoforge.gametest.PrefixGameTestTemplate(false)
*///?}
public class TestHost {
	static final List<Class<?>> TESTS = List.of(
			BulkMineGameTests.class, TreeGameTests.class, ToolRoleGameTests.class, DialGameTests.class,
			TreeSurvey.class);

	/** The tree survey replaces the tests when it is asked for. */
	static final boolean SURVEY = Boolean.getBoolean("bulkmine.survey");

	// From 1.21.5 the loaders register the test as data (NeoForge and Forge)
	// or by this annotation (Fabric). Before, every loader reads the game's
	// own annotation, and the test stands on an empty structure: Fabric's,
	// or for Forge and NeoForge data/bulkmine_gametest/structure(s)/empty.nbt.
	// Forge keeps only tests whose name starts with an enabled namespace,
	// which the @GameTestHolder prefix gives. NeoForge, and Forge before
	// 1.20.6 (which never reads a namespace in the template), need the
	// template left unprefixed instead.
	//? if fabric && >=1.21.5 {
	@GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 20)
	//?} else if fabric {
	/*@GameTest(template = "fabric-gametest-api-v1:empty", timeoutTicks = 20)
	*///?} else if forge && >=1.20.6 && <1.21.5 {
	/*@GameTest(template = "bulkmine_gametest:empty", timeoutTicks = 20)
	*///?} else if <1.21.5 {
	/*@GameTest(template = "empty", timeoutTicks = 20)
	*///?}
	public void allTests(final GameTestHelper helper) {
		String failure = TestRunner.runAll(helper, TESTS, SURVEY);
		// Run by command on a server that is not a game test server (Forge
		// 1.21.6 and 1.21.7): nothing else will stop it.
		if (Boolean.getBoolean("bulkmine.test.byCommand")) {
			helper.getLevel().getServer().halt(false);
		}
		if (failure != null) {
			//? if >=1.21.5 {
			helper.fail(Component.literal(failure));
			//?} else
			/*helper.fail(failure);*/
		}
		helper.succeed();
	}
}
