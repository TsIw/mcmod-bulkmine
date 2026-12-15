package io.github.tsiw.bulkmine.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The dial's icons, painted in code at 32x32 rather than shipped as
 * textures: drawing them as runs of plain fills is the same call on every
 * version, where texture blitting changed shape several times.
 *
 * <p>Each icon is a list of shapes in 32x32 space. A pixel belongs to the
 * last shape covering its centre; pixels on the icon's edge take the dark
 * outline, pixels where one shape meets another take the lighter inner line,
 * and the rest take their shape's fill. A shape marked as a ghost keeps only
 * a dotted outline in the highlight colour.
 */
public final class DialIcons {
	private DialIcons() {
	}

	public static final int SIZE = 32;

	public enum Icon {
		SIZE, BELOW, SAME_KIND, SNEAK_ONLY, HUD, ADD
	}

	/** One horizontal run of one colour: what a single fill draws. */
	public record Run(int y, int x0, int x1, int argb) {
	}

	private record Palette(int top, int left, int right, int outline, int inner, int highlight) {
		int fill(final char face) {
			return switch (face) {
				case 't' -> top;
				case 'l' -> left;
				case 'r' -> right;
				case 'h' -> highlight;
				default -> inner;
			};
		}
	}

	private static final Palette ON = new Palette(
			0xFFD4F4FF, 0xFFAEE6F8, 0xFF8BD3EC, 0xFF1F6F8B, 0xFF5FB2CF, 0xFFFFB978);
	private static final Palette OFF = new Palette(
			0xFFD6D6D6, 0xFFBCBCBC, 0xFFA2A2A2, 0xFF5A5A5A, 0xFF888888, 0xFFC4C4C4);

	private static final Map<Icon, List<Run>> ON_RUNS = new EnumMap<>(Icon.class);
	private static final Map<Icon, List<Run>> OFF_RUNS = new EnumMap<>(Icon.class);

	/** The icon in its on colours, or in grey. Painted once, then kept. */
	public static synchronized List<Run> runs(final Icon icon, final boolean on) {
		Map<Icon, List<Run>> cache = on ? ON_RUNS : OFF_RUNS;
		return cache.computeIfAbsent(icon, key -> toRuns(paint(shapes(key), on ? ON : OFF)));
	}

	// ------------------------------------------------------------- shapes

	/** A filled polygon. Shapes sharing an id read as one piece: no line between them. */
	private record Shape(String id, char face, boolean ghost, double[][] points) {
	}

	private static List<Shape> shapes(final Icon icon) {
		return switch (icon) {
			case SIZE -> cube(null, -1);
			case BELOW -> cube(null, 0);
			case SAME_KIND -> cube(new int[][] {{2, 2, 2}, {2, 1, 1}, {0, 2, 2}, {1, 2, 0}, {2, 0, 2}, {1, 1, 2}}, -1);
			case SNEAK_ONLY -> List.of(
					new Shape("leg", 'r', false, rect(8, 20, 14, 31)),
					new Shape("body", 'l', false, new double[][] {{7, 22}, {14, 22}, {20, 9}, {13, 9}}),
					new Shape("arm", 't', false, new double[][] {{14, 10}, {19, 10}, {23, 21}, {18, 22}}),
					new Shape("head", 't', false, rect(15, 1, 25, 11)));
			case HUD -> List.of(
					new Shape("screen", 't', false, rect(1, 4, 31, 28)),
					new Shape("corner", 'h', false, rect(20, 20, 29, 24)),
					new Shape("cross", 'i', false, rect(15, 13, 17, 19)),
					new Shape("cross", 'i', false, rect(13, 15, 19, 17)));
			case ADD -> {
				List<Shape> shapes = new ArrayList<>(voxels(List.of(new int[] {0, 0, 0}), 10, 10, 12, 20, -1));
				shapes.add(new Shape("plus", 'h', false, rect(23, 1, 27, 15)));
				shapes.add(new Shape("plus", 'h', false, rect(18, 6, 32, 10)));
				yield shapes;
			}
		};
	}

	/** A 3x3x3 cube of small blocks, less any listed, with one layer as a ghost or none (-1). */
	private static List<Shape> cube(final int[][] missing, final int ghostLayer) {
		List<int[]> blocks = new ArrayList<>();
		for (int x = 0; x < 3; x++) {
			for (int y = 0; y < 3; y++) {
				for (int z = 0; z < 3; z++) {
					if (!isListed(missing, x, y, z)) {
						blocks.add(new int[] {x, y, z});
					}
				}
			}
		}
		return voxels(blocks, 5, 5, 16, 16, ghostLayer);
	}

	private static boolean isListed(final int[][] list, final int x, final int y, final int z) {
		if (list == null) {
			return false;
		}
		for (int[] entry : list) {
			if (entry[0] == x && entry[1] == y && entry[2] == z) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Blocks seen from above, front-left and front-right: each shows its top
	 * and two sides, drawn back to front so nearer blocks cover farther ones.
	 */
	private static List<Shape> voxels(final List<int[]> blocks, final double a, final double h,
			final double cx, final double cy, final int ghostLayer) {
		List<int[]> sorted = new ArrayList<>(blocks);
		sorted.sort((p, q) -> (p[0] + p[1] + p[2]) - (q[0] + q[1] + q[2]));

		List<Shape> shapes = new ArrayList<>();
		for (int n = 0; n < sorted.size(); n++) {
			int x = sorted.get(n)[0];
			int y = sorted.get(n)[1];
			int z = sorted.get(n)[2];
			String id = "v" + n;
			boolean ghost = y == ghostLayer;
			shapes.add(new Shape(id, 't', ghost, new double[][] {
					project(x, y + 1, z, a, h, cx, cy), project(x + 1, y + 1, z, a, h, cx, cy),
					project(x + 1, y + 1, z + 1, a, h, cx, cy), project(x, y + 1, z + 1, a, h, cx, cy)}));
			shapes.add(new Shape(id, 'l', ghost, new double[][] {
					project(x, y + 1, z + 1, a, h, cx, cy), project(x + 1, y + 1, z + 1, a, h, cx, cy),
					project(x + 1, y, z + 1, a, h, cx, cy), project(x, y, z + 1, a, h, cx, cy)}));
			shapes.add(new Shape(id, 'r', ghost, new double[][] {
					project(x + 1, y + 1, z, a, h, cx, cy), project(x + 1, y + 1, z + 1, a, h, cx, cy),
					project(x + 1, y, z + 1, a, h, cx, cy), project(x + 1, y, z, a, h, cx, cy)}));
		}
		return shapes;
	}

	private static double[] project(final double x, final double y, final double z,
			final double a, final double h, final double cx, final double cy) {
		return new double[] {cx + (x - z) * a, cy + (x + z) * a / 2 - y * h};
	}

	private static double[][] rect(final double x0, final double y0, final double x1, final double y1) {
		return new double[][] {{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}};
	}

	// ------------------------------------------------------------ painting

	private static int[][] paint(final List<Shape> shapes, final Palette palette) {
		String[][] ids = new String[SIZE][SIZE];
		char[][] faces = new char[SIZE][SIZE];
		boolean[][] ghosts = new boolean[SIZE][SIZE];
		for (Shape shape : shapes) {
			for (int y = 0; y < SIZE; y++) {
				for (int x = 0; x < SIZE; x++) {
					if (contains(shape.points, x + 0.5, y + 0.5)) {
						ids[y][x] = shape.id;
						faces[y][x] = shape.face;
						ghosts[y][x] = shape.ghost;
					}
				}
			}
		}

		int[][] argb = new int[SIZE][SIZE];
		for (int y = 0; y < SIZE; y++) {
			for (int x = 0; x < SIZE; x++) {
				String id = ids[y][x];
				if (id == null) {
					continue;
				}
				boolean edge = at(ids, x + 1, y) == null || at(ids, x - 1, y) == null
						|| at(ids, x, y + 1) == null || at(ids, x, y - 1) == null;
				boolean seam = differs(ids, id, x + 1, y) || differs(ids, id, x, y + 1);
				if (ghosts[y][x]) {
					if ((edge || seam) && (x + y) % 2 == 0) {
						argb[y][x] = palette.highlight;
					}
					continue;
				}
				argb[y][x] = edge ? palette.outline : seam ? palette.inner : palette.fill(faces[y][x]);
			}
		}
		return argb;
	}

	private static String at(final String[][] ids, final int x, final int y) {
		return x < 0 || y < 0 || x >= SIZE || y >= SIZE ? null : ids[y][x];
	}

	private static boolean differs(final String[][] ids, final String id, final int x, final int y) {
		String other = at(ids, x, y);
		return other != null && !other.equals(id);
	}

	/** Even-odd test, so a shape may have holes. */
	private static boolean contains(final double[][] points, final double x, final double y) {
		boolean inside = false;
		for (int i = 0, j = points.length - 1; i < points.length; j = i++) {
			double xi = points[i][0];
			double yi = points[i][1];
			double xj = points[j][0];
			double yj = points[j][1];
			if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
				inside = !inside;
			}
		}
		return inside;
	}

	private static List<Run> toRuns(final int[][] argb) {
		List<Run> runs = new ArrayList<>();
		for (int y = 0; y < SIZE; y++) {
			int x = 0;
			while (x < SIZE) {
				int colour = argb[y][x];
				int end = x + 1;
				while (end < SIZE && argb[y][end] == colour) {
					end++;
				}
				if (colour != 0) {
					runs.add(new Run(y, x, end, colour));
				}
				x = end;
			}
		}
		return List.copyOf(runs);
	}
}
