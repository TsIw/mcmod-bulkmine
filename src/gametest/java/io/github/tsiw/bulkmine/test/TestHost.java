package io.github.tsiw.bulkmine.test;

import io.github.tsiw.bulkmine.test.harness.TestRunner;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
//? if fabric {
import net.fabricmc.fabric.api.gametest.v1.GameTest;
//?}

/**
 * The one game test each loader registers. It runs all of BulkMine's own
 * tests through {@link TestRunner} and fails if any of them did.
 */
public class TestHost {
	static final List<Class<?>> TESTS = List.of(BulkMineGameTests.class, TreeGameTests.class, TreeSurvey.class);

	/** The tree survey replaces the tests when it is asked for. */
	static final boolean SURVEY = Boolean.getBoolean("bulkmine.survey");

	//? if fabric {
	@GameTest(structure = "fabric-gametest-api-v1:empty", maxTicks = 20)
	//?}
	public void allTests(final GameTestHelper helper) {
		String failure = TestRunner.runAll(helper, TESTS, SURVEY);
		// Run by command on a server that is not a game test server (Forge
		// 1.21.6 and 1.21.7): nothing else will stop it.
		if (Boolean.getBoolean("bulkmine.test.byCommand")) {
			helper.getLevel().getServer().halt(false);
		}
		if (failure != null) {
			helper.fail(Component.literal(failure));
		}
		helper.succeed();
	}
}
