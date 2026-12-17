import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;

/**
 * Turns the pictures ScreenshotTour took into the mod page's images and
 * animations. Standard library only, run straight from source; the
 * animations also need ffmpeg on the PATH:
 *
 * <pre>
 *   java tools/ComposeShots.java [shots-dir] [out-dir]
 * </pre>
 *
 * The defaults are versions/26.2-fabric/build/bulkmine-shots and
 * curseforge/screenshots.
 */
public final class ComposeShots {
	private static Path shots;
	private static Path out;

	public static void main(final String[] args) throws IOException {
		shots = Path.of(args.length > 0 ? args[0] : "versions/26.2-fabric/build/bulkmine-shots");
		out = Path.of(args.length > 1 ? args[1] : "curseforge/screenshots");
		Files.createDirectories(out);

		// Only what the description shows: each one goes up to the project's
		// gallery and is linked from there (see curseforge/image-urls.txt).
		toggleCycle("toggle-cycle");
		copy("dial", "dial");
		copy("dial-add", "dial-add-block");
		gif("dial", "dial");
		gif("durability", "durability-warning");
		gif("stone", "stone");
		gif("tree", "tree");
	}

	// ------------------------------------------------------------ pictures

	private static void copy(final String shot, final String name) throws IOException {
		write(read(shot), name);
	}

	/** The corner line off, on at 3 and on at 5, with the key press between each. */
	private static void toggleCycle(final String name) throws IOException {
		BufferedImage[] states = {read("hud-off"), frame("toggle", 25), frame("toggle", 45)};
		List<BufferedImage> corners = new ArrayList<>();
		for (BufferedImage state : states) {
			corners.add(corner(state));
		}
		int scale = 3;
		int cw = corners.get(0).getWidth() * scale;
		int ch = corners.get(0).getHeight() * scale;
		int gap = cw / 2;
		int pad = ch / 2;
		int width = pad * 2 + cw * 3 + gap * 3;
		int height = ch + pad * 4;
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = graphics(image);
		g.setColor(new Color(0x20, 0x22, 0x26));
		g.fillRect(0, 0, width, height);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		int x = pad;
		for (int i = 0; i < 3; i++) {
			g.drawImage(corners.get(i), x, pad * 2, cw, ch, null);
			g.setColor(new Color(255, 255, 255, 90));
			g.drawRect(x, pad * 2, cw - 1, ch - 1);
			x += cw;
			// An arrow to the next state; the last one loops back to off.
			arrow(g, x + gap / 6, pad * 2 + ch / 2, x + gap - gap / 6, ch / 6, "V");
			x += gap;
		}
		g.dispose();
		write(image, name);
	}

	// ---------------------------------------------------------- animations

	/** CurseForge takes no image over 2 MB; a little under it, to be safe. */
	private static final long GIF_LIMIT = 1_950_000;
	/** Tried in turn until the animation fits under the limit. */
	private static final int[] GIF_WIDTHS = {1280, 960, 800, 640};
	/** Below this mean change per pixel a frame counts as standing still. */
	private static final double STILL = 1.0;
	/** The most stillness kept in a row, in tenths of a second. */
	private static final int MAX_STILL = 8;
	/** How long the last frame is held before the loop starts again. */
	private static final int HOLD_LAST = 15;

	/**
	 * A scene's frames as an animation, through ffmpeg: long stretches where
	 * nothing moves are cut short and repeated frames are shown once for
	 * longer, then the width comes down until the file is small enough.
	 */
	private static void gif(final String scene, final String name) throws IOException {
		List<Path> files;
		try (Stream<Path> list = Files.list(shots.resolve("frames"))) {
			files = list.filter(p -> p.getFileName().toString().matches(scene + "-\\d{3}\\.png")).sorted().toList();
		}
		if (files.isEmpty()) {
			throw new IOException("no frames for " + scene);
		}

		// Which frames to keep, and for how many tenths of a second each.
		List<Path> kept = new ArrayList<>();
		List<Integer> tenths = new ArrayList<>();
		BufferedImage previous = null;
		int still = 0;
		for (Path file : files) {
			BufferedImage frame = ImageIO.read(file.toFile());
			double change = previous == null ? Double.MAX_VALUE : change(previous, frame);
			previous = frame;
			if (change < STILL) {
				if (++still > MAX_STILL) {
					continue;
				}
				if (change < 0.01) {
					// The same picture again: show the last one longer.
					tenths.set(tenths.size() - 1, tenths.get(tenths.size() - 1) + 1);
					continue;
				}
			} else {
				still = 0;
			}
			kept.add(file);
			tenths.add(1);
		}
		tenths.set(tenths.size() - 1, tenths.get(tenths.size() - 1) + HOLD_LAST);

		// ffmpeg's concat list: each frame with its time, the last one twice
		// as the format wants for its time to count.
		Path list = Files.createTempFile("bulkmine-" + scene, ".txt");
		StringBuilder text = new StringBuilder("ffconcat version 1.0\n");
		for (int i = 0; i < kept.size(); i++) {
			text.append("file '").append(kept.get(i).toAbsolutePath().toString().replace('\\', '/')).append("'\n");
			text.append("duration ").append(tenths.get(i) / 10.0).append('\n');
		}
		text.append("file '").append(kept.get(kept.size() - 1).toAbsolutePath().toString().replace('\\', '/')).append("'\n");
		Files.writeString(list, text);

		Path target = out.resolve(name + ".gif");
		try {
			for (int width : GIF_WIDTHS) {
				ffmpeg(list, target, width);
				long size = Files.size(target);
				System.out.println("[compose] " + target + " (" + files.size() + " frames -> " + kept.size()
						+ ", " + width + " wide, " + size / 1024 + " KB)");
				if (size <= GIF_LIMIT) {
					return;
				}
			}
			throw new IOException(target + " is still over " + GIF_LIMIT / 1000 + " KB at the smallest width");
		} finally {
			Files.deleteIfExists(list);
		}
	}

	private static void ffmpeg(final Path list, final Path target, final int width) throws IOException {
		String filter = "scale=" + width + ":-2:flags=lanczos,split[a][b];"
				+ "[a]palettegen=max_colors=256:stats_mode=diff[p];"
				+ "[b][p]paletteuse=dither=bayer:bayer_scale=4:diff_mode=rectangle";
		ProcessBuilder builder = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "concat", "-safe", "0",
				"-i", list.toString(), "-filter_complex", filter, "-fps_mode", "vfr", "-loop", "0", target.toString());
		builder.inheritIO();
		try {
			int exit = builder.start().waitFor();
			if (exit != 0) {
				throw new IOException("ffmpeg failed (" + exit + ") for " + target);
			}
		} catch (IOException e) {
			throw new IOException("ffmpeg is needed for the animations: " + e.getMessage(), e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException(e);
		}
	}

	/** The mean change per pixel and channel between two frames, on every fourth pixel. */
	private static double change(final BufferedImage a, final BufferedImage b) {
		long sum = 0;
		int count = 0;
		for (int y = 0; y < a.getHeight(); y += 4) {
			for (int x = 0; x < a.getWidth(); x += 4) {
				int p = a.getRGB(x, y);
				int q = b.getRGB(x, y);
				sum += Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255))
						+ Math.abs((p & 255) - (q & 255));
				count++;
			}
		}
		return sum / (double) count;
	}

	// -------------------------------------------------------------- helpers

	/**
	 * The bottom right corner, where the status line is drawn: just the line,
	 * since the player's arm reaches in a little further left.
	 */
	private static BufferedImage corner(final BufferedImage image) {
		int w = image.getWidth() * 17 / 200;
		int h = image.getHeight() / 20;
		return image.getSubimage(image.getWidth() - w, image.getHeight() - h, w, h);
	}

	private static void arrow(final Graphics2D g, final int x1, final int y, final int x2, final int head, final String text) {
		g.setColor(Color.WHITE);
		g.setStroke(new BasicStroke(Math.max(2, head / 4f)));
		g.drawLine(x1, y, x2 - head, y);
		g.fillPolygon(new Polygon(new int[] {x2, x2 - head, x2 - head}, new int[] {y, y - head, y + head}, 3));
		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(12, head * 2)));
		FontMetrics metrics = g.getFontMetrics();
		// "V" above the arrow, anything after the colon below it.
		String[] parts = text.split(": ", 2);
		g.drawString(parts[0], (x1 + x2) / 2 - metrics.stringWidth(parts[0]) / 2, y - head * 2);
		if (parts.length > 1) {
			g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, Math.max(10, head * 3 / 2)));
			FontMetrics small = g.getFontMetrics();
			g.drawString(parts[1], (x1 + x2) / 2 - small.stringWidth(parts[1]) / 2, y + head * 2 + small.getAscent());
		}
	}

	private static Graphics2D graphics(final BufferedImage image) {
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		return g;
	}

	private static BufferedImage read(final String shot) throws IOException {
		return ImageIO.read(shots.resolve(shot + ".png").toFile());
	}

	private static BufferedImage frame(final String scene, final int index) throws IOException {
		return ImageIO.read(shots.resolve("frames").resolve(String.format("%s-%03d.png", scene, index)).toFile());
	}

	private static void write(final BufferedImage image, final String name) throws IOException {
		File file = out.resolve(name + ".png").toFile();
		ImageIO.write(image, "png", file);
		System.out.println("[compose] " + file + " (" + image.getWidth() + "x" + image.getHeight() + ")");
	}

	private ComposeShots() {
	}
}
