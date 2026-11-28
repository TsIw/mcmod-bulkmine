package io.github.tsiw.bulkmine.test;

import io.github.tsiw.bulkmine.test.harness.TestRunner;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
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
		if (failure != null) {
			helper.fail(failure);
		}
		helper.succeed();
	}
}
