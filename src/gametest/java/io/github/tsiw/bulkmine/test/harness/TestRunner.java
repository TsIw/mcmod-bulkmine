package io.github.tsiw.bulkmine.test.harness;

import io.github.tsiw.bulkmine.BulkMine;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Runs every {@link BulkTest}, one after another, from inside a single game
 * test that each loader registers its own way.
 *
 * <p>Fabric, Forge and NeoForge each have their own way of declaring game
 * tests, and each has changed it across Minecraft versions. Registering one
 * test per loader, and running the rest from here, keeps the tests
 * themselves identical everywhere.
 *
 * <p>Each test gets its own patch of the world, cleared first because the
 * test world is saved between runs. Results go to the log and to a JUnit
 * report at {@code bulkmine.test.report}.
 */
public final class TestRunner {
	private TestRunner() {
	}

	/** How far apart the tests' patches are, and how much of each is cleared. */
	private static final int SPACING = 48;
	private static final int CLEAR = 40;

	/**
	 * @param survey run the tree survey instead of the tests
	 * @return a summary of the failures, or null when everything passed
	 */
	public static String runAll(final GameTestHelper host, final List<Class<?>> classes, final boolean survey) {
		List<Method> tests = new ArrayList<>();
		for (Class<?> type : classes) {
			Arrays.stream(type.getDeclaredMethods())
					.filter(method -> method.isAnnotationPresent(BulkTest.class))
					.filter(method -> method.getAnnotation(BulkTest.class).survey() == survey)
					.sorted(Comparator.comparing(Method::getName))
					.forEach(tests::add);
		}

		BlockPos base = host.absolutePos(BlockPos.ZERO).offset(0, 0, SPACING);
		List<Result> results = new ArrayList<>();
		for (int i = 0; i < tests.size(); i++) {
			Method method = tests.get(i);
			BlockPos origin = base.offset((i % 10) * SPACING, 0, (i / 10) * SPACING);
			clear(host.getLevel(), origin);
			results.add(run(method, new TestContext(host, origin)));
		}

		List<Result> failed = results.stream().filter(result -> result.failure != null).toList();
		for (Result result : failed) {
			BulkMine.LOGGER.error("[test] FAILED {}: {}", result.name, result.failure);
		}
		BulkMine.LOGGER.info("[test] {} of {} {} passed", results.size() - failed.size(), results.size(),
				survey ? "survey runs" : "tests");
		writeReport(results);

		if (tests.isEmpty()) {
			return "no tests were found";
		}
		if (failed.isEmpty()) {
			return null;
		}
		return failed.size() + " of " + results.size() + " tests failed, first: "
				+ failed.get(0).name + ": " + failed.get(0).failure;
	}

	private static Result run(final Method method, final TestContext context) {
		String name = method.getDeclaringClass().getSimpleName() + "." + method.getName();
		long start = System.nanoTime();
		try {
			Object instance = method.getDeclaringClass().getDeclaredConstructor().newInstance();
			method.setAccessible(true);
			method.invoke(instance, context);
			return new Result(name, null, null, System.nanoTime() - start);
		} catch (InvocationTargetException e) {
			Throwable cause = e.getCause();
			if (cause instanceof TestContext.TestFailure) {
				return new Result(name, cause.getMessage(), null, System.nanoTime() - start);
			}
			return new Result(name, String.valueOf(cause), trace(cause), System.nanoTime() - start);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return new Result(name, String.valueOf(e), trace(e), System.nanoTime() - start);
		}
	}

	private static void clear(final ServerLevel level, final BlockPos origin) {
		BlockState air = Blocks.AIR.defaultBlockState();
		for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, -4, -4), origin.offset(CLEAR, CLEAR + 8, CLEAR))) {
			if (!level.getBlockState(pos).isAir()) {
				level.setBlock(pos, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
		AABB box = new AABB(origin.getX() - 8, origin.getY() - 8, origin.getZ() - 8,
				origin.getX() + CLEAR + 8, origin.getY() + CLEAR + 16, origin.getZ() + CLEAR + 8);
		for (Entity entity : level.getEntitiesOfClass(Entity.class, box,
				entity -> entity instanceof ItemEntity || entity instanceof ExperienceOrb)) {
			entity.discard();
		}
	}

	private static String trace(final Throwable throwable) {
		StringWriter out = new StringWriter();
		throwable.printStackTrace(new PrintWriter(out));
		return out.toString();
	}

	private static void writeReport(final List<Result> results) {
		String target = System.getProperty("bulkmine.test.report");
		if (target == null) {
			return;
		}
		StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		long failures = results.stream().filter(result -> result.failure != null).count();
		xml.append("<testsuite name=\"bulkmine\" tests=\"").append(results.size())
				.append("\" failures=\"").append(failures).append("\">\n");
		for (Result result : results) {
			xml.append("  <testcase name=\"").append(escape(result.name)).append("\" time=\"")
					.append(result.nanos / 1.0e9).append("\"");
			if (result.failure == null) {
				xml.append("/>\n");
			} else {
				xml.append(">\n    <failure message=\"").append(escape(result.failure)).append("\">")
						.append(escape(result.trace == null ? result.failure : result.trace))
						.append("</failure>\n  </testcase>\n");
			}
		}
		xml.append("</testsuite>\n");
		try {
			Path path = Path.of(target);
			Files.createDirectories(path.toAbsolutePath().getParent());
			Files.writeString(path, xml, StandardCharsets.UTF_8);
		} catch (IOException e) {
			BulkMine.LOGGER.error("[test] could not write {}", target, e);
		}
	}

	private static String escape(final String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}

	private record Result(String name, String failure, String trace, long nanos) {
	}
}
