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
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

/**
 * Turns the pictures ScreenshotTour took into the mod page's images and
 * animations. Standard library only, run straight from source:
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

		copy("hud-off", "01-initial");
		copy("hud-on-3", "02-toggle-on");
		toggleCycle("03-toggle-cycle");
		copy("durability-warning", "04-durability-warning");
		command("05-add-block");
		beforeAfter("stone", "06-stone");
		beforeAfter("dirt", "07-dirt");
		beforeAfter("tree", "08-tree");

		gif("toggle", "toggle");
		gif("durability", "durability-warning");
		gif("stone", "stone");
		gif("dirt", "dirt");
		gif("tree", "tree");
	}

	// ------------------------------------------------------------ pictures

	private static void copy(final String shot, final String name) throws IOException {
		write(read(shot), name);
	}

	/**
	 * The middle half of the before and after pictures side by side, at full
	 * size: the swing happens at the crosshair, so the middle is what counts.
	 */
	private static void beforeAfter(final String scene, final String name) throws IOException {
		BufferedImage before = read(scene + "-before");
		BufferedImage after = read(scene + "-after");
		int w = before.getWidth();
		int h = before.getHeight();
		int half = w / 2;
		BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = graphics(image);
		g.drawImage(before.getSubimage(w / 4, 0, half, h), 0, 0, null);
		g.drawImage(after.getSubimage(w / 4, 0, half, h), half, 0, null);
		g.setColor(Color.WHITE);
		g.setStroke(new BasicStroke(Math.max(2, w / 480f)));
		g.drawLine(half, 0, half, h);
		g.dispose();
		write(image, name);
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

	/** Chat typed, then the command's answer, one above the other. */
	private static void command(final String name) throws IOException {
		BufferedImage typed = read("command-typed");
		BufferedImage result = read("command-result-chat");
		int w = typed.getWidth();
		int h = typed.getHeight();
		// The chat sits in the lower left.
		int cropW = w * 5 / 8;
		int cropH = h / 5;
		BufferedImage image = new BufferedImage(cropW, cropH * 2, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = graphics(image);
		g.drawImage(typed.getSubimage(0, h - cropH, cropW, cropH), 0, 0, null);
		g.drawImage(result.getSubimage(0, h - cropH, cropW, cropH), 0, cropH, null);
		g.setColor(Color.WHITE);
		g.setStroke(new BasicStroke(Math.max(2, w / 480f)));
		g.drawLine(0, cropH, cropW, cropH);
		g.dispose();
		write(image, name);
	}

	// ---------------------------------------------------------- animations

	/** Every frame of a scene, at half size, ten a second, the last one held. */
	private static void gif(final String scene, final String name) throws IOException {
		List<Path> files;
		try (Stream<Path> list = Files.list(shots.resolve("frames"))) {
			files = list.filter(p -> p.getFileName().toString().matches(scene + "-\\d{3}\\.png")).sorted().toList();
		}
		if (files.isEmpty()) {
			throw new IOException("no frames for " + scene);
		}
		ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
		Path target = out.resolve(name + ".gif");
		Files.deleteIfExists(target);
		try (ImageOutputStream stream = ImageIO.createImageOutputStream(target.toFile())) {
			writer.setOutput(stream);
			writer.prepareWriteSequence(null);
			for (int i = 0; i < files.size(); i++) {
				BufferedImage frame = half(ImageIO.read(files.get(i).toFile()));
				int delay = i == files.size() - 1 ? 150 : 10;
				writer.writeToSequence(new IIOImage(frame, null, gifMetadata(writer, frame, delay, i == 0)), null);
			}
			writer.endWriteSequence();
		}
		System.out.println("[compose] " + target + " (" + files.size() + " frames, "
				+ Files.size(target) / 1024 + " KB)");
	}

	private static IIOMetadata gifMetadata(final ImageWriter writer, final BufferedImage frame,
			final int delayHundredths, final boolean first) throws IOException {
		ImageWriteParam param = writer.getDefaultWriteParam();
		IIOMetadata metadata = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(frame), param);
		String format = metadata.getNativeMetadataFormatName();
		IIOMetadataNode root = (IIOMetadataNode) metadata.getAsTree(format);
		IIOMetadataNode control = child(root, "GraphicControlExtension");
		control.setAttribute("disposalMethod", "none");
		control.setAttribute("userInputFlag", "FALSE");
		control.setAttribute("transparentColorFlag", "FALSE");
		control.setAttribute("delayTime", Integer.toString(delayHundredths));
		control.setAttribute("transparentColorIndex", "0");
		if (first) {
			// Loops forever.
			IIOMetadataNode app = child(child(root, "ApplicationExtensions"), "ApplicationExtension");
			app.setAttribute("applicationID", "NETSCAPE");
			app.setAttribute("authenticationCode", "2.0");
			app.setUserObject(new byte[] {1, 0, 0});
		}
		metadata.setFromTree(format, root);
		return metadata;
	}

	private static IIOMetadataNode child(final IIOMetadataNode parent, final String name) {
		for (int i = 0; i < parent.getLength(); i++) {
			if (parent.item(i).getNodeName().equals(name)) {
				return (IIOMetadataNode) parent.item(i);
			}
		}
		IIOMetadataNode node = new IIOMetadataNode(name);
		parent.appendChild(node);
		return node;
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

	private static BufferedImage half(final BufferedImage image) {
		BufferedImage small = new BufferedImage(image.getWidth() / 2, image.getHeight() / 2, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = graphics(small);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(image, 0, 0, small.getWidth(), small.getHeight(), null);
		g.dispose();
		return small;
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
