package io.github.tsiw.bulkmine.test;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
//? if >=26.3 {
/*import net.minecraft.world.level.levelgen.feature.Feature;
*///?} else {
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
//?}

/**
 * One of the game's own tree generators, as the tree tests use it. 26.3
 * folded {@code ConfiguredFeature} into {@code Feature}; this class holds the
 * only lines that differ, so the tests name neither.
 */
public final class GrownTree {
	//? if >=26.3 {
	/*private final Feature feature;
	*///?} else {
	private final ConfiguredFeature<?, ?> feature;
	//?}

	/** The registry name, e.g. {@code warped_fungus}. */
	public final String path;

	private GrownTree(final ResourceKey<?> key, final ServerLevel level) {
		this.path = key.identifier().getPath();
		//? if >=1.21.2 {
		this.feature = level.registryAccess().lookupOrThrow(REGISTRY).getValueOrThrow(cast(key));
		//?} else
		/*this.feature = level.registryAccess().lookupOrThrow(REGISTRY).getOrThrow(cast(key)).value();*/
	}

	//? if >=26.3 {
	/*private static final ResourceKey<net.minecraft.core.Registry<Feature>> REGISTRY = Registries.FEATURE;

	@SuppressWarnings("unchecked")
	private static ResourceKey<Feature> cast(final ResourceKey<?> key) {
		return (ResourceKey<Feature>) key;
	}
	*///?} else {
	private static final ResourceKey<net.minecraft.core.Registry<ConfiguredFeature<?, ?>>> REGISTRY =
			Registries.CONFIGURED_FEATURE;

	@SuppressWarnings("unchecked")
	private static ResourceKey<ConfiguredFeature<?, ?>> cast(final ResourceKey<?> key) {
		return (ResourceKey<ConfiguredFeature<?, ?>>) key;
	}
	//?}

	/** The generator behind a key such as {@code TreeFeatures.OAK}. */
	public static GrownTree of(final ServerLevel level, final ResourceKey<?> key) {
		return new GrownTree(key, level);
	}

	/** Every generator in the game, sorted by name. */
	public static List<GrownTree> all(final ServerLevel level) {
		return level.registryAccess().lookupOrThrow(REGISTRY).listElements()
				.map(ref -> new GrownTree(ref.key(), level))
				.sorted(Comparator.comparing(tree -> tree.path))
				.toList();
	}

	/**
	 * The generator's class name: TreeFeature, HugeFungusFeature and so on.
	 * By name so the tests can sort trees without importing each class.
	 */
	public String kind() {
		//? if >=26.3 {
		/*return feature.getClass().getSimpleName();
		*///?} else {
		return feature.feature().getClass().getSimpleName();
		//?}
	}

	/** Grows it at {@code pos}; false if the generator declined. */
	public boolean place(final ServerLevel level, final long seed, final BlockPos pos) {
		return feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), pos);
	}
}
