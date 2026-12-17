package io.github.tsiw.bulkmine.client;

import io.github.tsiw.bulkmine.Role;
import io.github.tsiw.bulkmine.config.BulkMineConfig;
import io.github.tsiw.bulkmine.config.ConfigManager;
import io.github.tsiw.bulkmine.dial.DialRequests;
import io.github.tsiw.bulkmine.net.BulkMinePayloads.DialRequest;
import io.github.tsiw.bulkmine.net.BulkMinePayloads.DialState;
import io.github.tsiw.bulkmine.platform.ClientPlatform;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else
/*import net.minecraft.client.gui.GuiGraphics;*/
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The dial V opens when held: six settings round a ring, chosen by pointing
 * and applied as V is let go. Clicking one holds it chosen while the mouse
 * moves on; clicking "add block" also opens the tool list beside the ring.
 * Escape or a right click closes it with nothing changed.
 */
public final class DialScreen extends Screen {
	/** Clockwise from the top. */
	public enum Item {
		SIZE(DialIcons.Icon.SIZE),
		BELOW(DialIcons.Icon.BELOW),
		SAME_KIND(DialIcons.Icon.SAME_KIND),
		SNEAK_ONLY(DialIcons.Icon.SNEAK_ONLY),
		HUD(DialIcons.Icon.HUD),
		ADD_BLOCK(DialIcons.Icon.ADD);

		final DialIcons.Icon icon;

		Item(final DialIcons.Icon icon) {
			this.icon = icon;
		}

		String key() {
			return "bulkmine.dial." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	private static final Item[] ITEMS = Item.values();
	private static final int SECTORS = ITEMS.length;

	/** The side list, top to bottom, with the vanilla item that stands for each. */
	private static final Role[] TOOLS = DialRequests.TOOL_ORDER;

	private static ItemStack toolIcon(final Role role) {
		return new ItemStack(switch (role) {
			case PICKAXE -> Items.DIAMOND_PICKAXE;
			case SHOVEL -> Items.DIAMOND_SHOVEL;
			case AXE -> Items.DIAMOND_AXE;
			case HOE -> Items.DIAMOND_HOE;
			case SHEARS -> Items.SHEARS;
		});
	}

	// Colours, ARGB.
	private static final int SECTOR = 0x8C000000;
	private static final int SECTOR_FOCUS = 0x6BBEE1FF;
	/** The same as any other: the grey icon and text say it cannot be chosen. */
	private static final int SECTOR_DISABLED = SECTOR;
	private static final int TEXT = 0xFFFFFFFF;
	private static final int TEXT_DISABLED = 0xFF8A8A8A;
	private static final int STATE_ON = 0xFF8DFF8D;
	private static final int STATE_OFF = 0xFFB0B0B0;
	private static final int STATE_VALUE = 0xFFFFD27A;
	private static final int HINT = 0xFFC8C8C8;
	private static final int CROSSHAIR = 0xE6FFFFFF;
	private static final int PANEL = 0x8C000000;
	private static final int BUTTON = 0x66000000;
	private static final int BUTTON_ON = 0x6BBEE1FF;
	private static final int BUTTON_HOVER = 0xFFFFFFFF;

	private static final float TEXT_SCALE = 0.8F;

	private final String blockId;
	private final ItemStack held;
	private final int toggleKey;

	private int hovered = -1;
	private int locked = -1;
	/** The tools ticked in the side list, as a role mask; -1 until the list is opened. */
	private int chosen = -1;
	/** Something was clicked and applied already: letting V go then only closes. */
	private boolean clickedAny;
	private boolean done;

	// Ring geometry, in GUI pixels, worked out again whenever the window changes size.
	private int cx;
	private int cy;
	private int outer;
	private int inner;
	private List<int[]> ring = List.of();

	// The side list, when open: its box and one row per tool.
	private int panelX0;
	private int panelY0;
	private int panelX1;
	private int panelY1;
	private int rowsY0;
	private static final int ROW = 20;

	public DialScreen(final String blockId) {
		super(Component.translatable("bulkmine.dial.title"));
		this.blockId = blockId;
		Minecraft minecraft = Minecraft.getInstance();
		ItemStack hand = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem();
		this.held = hand.isEmpty() ? ItemStack.EMPTY : hand.copyWithCount(1);
		this.toggleKey = ClientInput.keyboardKey(ClientKeys.TOGGLE);
	}

	/** The id of the block in the main hand, or empty when it holds no block. */
	public static String heldBlockId(final Minecraft minecraft) {
		if (minecraft.player == null) {
			return "";
		}
		ItemStack stack = minecraft.player.getMainHandItem();
		if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
			return "";
		}
		return BuiltInRegistries.BLOCK.getKey(blockItem.getBlock()).toString();
	}

	@Override
	protected void init() {
		cx = width / 2;
		cy = height / 2;
		outer = Math.max(56, Math.min(100, Math.round(height * 0.33F)));
		inner = Math.round(outer * 0.36F);
		ring = layOutRing(outer, inner);

		int panelWidth = 118;
		int panelHeight = 34 + ROW * TOOLS.length + 14;
		panelX1 = cx - outer - 8;
		panelX0 = Math.max(2, panelX1 - panelWidth);
		panelY0 = cy - panelHeight / 2;
		panelY1 = panelY0 + panelHeight;
		rowsY0 = panelY0 + 32;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------ state

	private static DialState state() {
		return ClientState.dial();
	}

	private boolean below() {
		DialState state = state();
		return state != null && state.has(DialState.FLAG_CUBE_BELOW) && state.has(DialState.FLAG_TREE_BELOW);
	}

	/** On only when both halves are in their narrow setting, as the dial sets them. */
	private boolean sameKind() {
		DialState state = state();
		return state != null && state.has(DialState.FLAG_CUBE_SAME_BLOCK) && !state.has(DialState.FLAG_TREE_OTHER_LEAVES);
	}

	/** Where the server says the held block stands, once it has answered for this block. */
	private DialState blockState() {
		DialState state = state();
		return state != null && !blockId.isEmpty() && blockId.equals(state.block()) ? state : null;
	}

	private boolean canAddBlock() {
		DialState state = blockState();
		return state != null && state.has(DialState.FLAG_CAN_MANAGE);
	}

	private boolean enabled(final int index) {
		return index >= 0 && (ITEMS[index] != Item.ADD_BLOCK || canAddBlock());
	}

	private int focus() {
		int focus = locked >= 0 ? locked : hovered;
		return enabled(focus) ? focus : -1;
	}

	private boolean panelOpen() {
		return focus() == Item.ADD_BLOCK.ordinal();
	}

	/** What the side list starts with: what works now, or failing that what the game calls right. */
	private int initialChoice() {
		DialState state = blockState();
		if (state == null) {
			return 0;
		}
		return state.effective() != 0 ? state.effective() : state.appropriate();
	}

	// ------------------------------------------------------------ input

	/** Polled every frame and tick: V let go, clicks, and where the mouse points. */
	private void poll(final double mouseX, final double mouseY) {
		if (done) {
			return;
		}
		if (!ClientInput.isKeyDown(toggleKey)) {
			apply();
			return;
		}

		if (!(panelOpen() && inPanel(mouseX, mouseY))) {
			hovered = sectorAt(mouseX, mouseY);
		}
		if (locked == Item.ADD_BLOCK.ordinal() && chosen < 0 && blockState() != null) {
			chosen = initialChoice();
		}
	}

	//? if >=1.21.9 {
	@Override
	public boolean mouseClicked(final net.minecraft.client.input.MouseButtonEvent event, final boolean doubleClick) {
		return clicked(event.x(), event.y(), event.button());
	}
	//?} else {
	/*@Override
	public boolean mouseClicked(final double mouseX, final double mouseY, final int button) {
		return clicked(mouseX, mouseY, button);
	}
	*///?}

	/** Left picks, right cancels. Taken as events: a quick click can fall between two frames. */
	private boolean clicked(final double mouseX, final double mouseY, final int button) {
		if (done) {
			return true;
		}
		if (button == 1) {
			close();
		} else if (button == 0) {
			click(mouseX, mouseY, panelOpen() && inPanel(mouseX, mouseY));
		}
		return true;
	}

	private void click(final double mouseX, final double mouseY, final boolean overPanel) {
		if (overPanel) {
			int row = rowAt(mouseY);
			if (row >= 0 && blockState() != null) {
				lockAddBlock();
				chosen ^= 1 << TOOLS[row].ordinal();
				// Applied at once, so several blocks or settings can be set in one go.
				clickedAny = true;
				applyBlock();
			}
			return;
		}
		int sector = sectorAt(mouseX, mouseY);
		if (sector < 0) {
			locked = -1;
		} else if (enabled(sector)) {
			if (ITEMS[sector] == Item.ADD_BLOCK) {
				lockAddBlock();
			} else {
				// Applied at once and the dial stays open for the next change.
				locked = -1;
				clickedAny = true;
				applyItem(ITEMS[sector]);
			}
		}
	}

	private void lockAddBlock() {
		if (locked != Item.ADD_BLOCK.ordinal()) {
			locked = Item.ADD_BLOCK.ordinal();
			chosen = blockState() != null ? initialChoice() : -1;
		}
	}

	/** The sector under the mouse by direction alone, or -1 in the middle. */
	private int sectorAt(final double mouseX, final double mouseY) {
		double dx = mouseX - cx;
		double dy = mouseY - cy;
		if (dx * dx + dy * dy < (double) inner * inner) {
			return -1;
		}
		return sectorOf(dx, dy);
	}

	private static int sectorOf(final double dx, final double dy) {
		double degrees = Math.toDegrees(Math.atan2(dx, -dy));
		if (degrees < 0) {
			degrees += 360;
		}
		return (int) Math.floor((degrees + 30) / 60) % SECTORS;
	}

	private boolean inPanel(final double mouseX, final double mouseY) {
		return mouseX >= panelX0 && mouseX < panelX1 && mouseY >= panelY0 && mouseY < panelY1;
	}

	private int rowAt(final double mouseY) {
		int row = (int) Math.floor((mouseY - rowsY0) / ROW);
		return row >= 0 && row < TOOLS.length && mouseY >= rowsY0 ? row : -1;
	}

	/** Also checked here, in case frames stall while V is let go. */
	@Override
	public void tick() {
		if (!done && !ClientInput.isKeyDown(toggleKey)) {
			apply();
		}
	}

	// ------------------------------------------------------------ applying

	private void close() {
		done = true;
		BulkMineClient.showScreen(Minecraft.getInstance(), null);
	}

	/**
	 * V was let go: close, and do what the focused item says. Once something
	 * was clicked, the clicks were the choice and only the tool list is settled.
	 */
	private void apply() {
		int focus = focus();
		close();
		if (focus < 0 || clickedAny && ITEMS[focus] != Item.ADD_BLOCK) {
			return;
		}
		applyItem(ITEMS[focus]);
	}

	private void applyItem(final Item item) {
		ClientPlatform platform = ClientPlatform.get();
		BulkMineConfig.Client client = ConfigManager.get().client;
		switch (item) {
			case SIZE -> {
				// The dial already shows the size; no action bar message as well.
				BulkMineClient.quietNextState();
				platform.sendToggle();
			}
			case BELOW -> {
				boolean on = !below();
				platform.sendDial(new DialRequest(DialRequest.ACTION_BELOW, on ? 1 : 0, blockId));
			}
			case SAME_KIND -> {
				boolean on = !sameKind();
				platform.sendDial(new DialRequest(DialRequest.ACTION_SAME_KIND, on ? 1 : 0, blockId));
			}
			case SNEAK_ONLY -> {
				client.sneakOnly = !client.sneakOnly;
				ConfigManager.save();
				platform.sendDial(new DialRequest(DialRequest.ACTION_SNEAK_ONLY, client.sneakOnly ? 1 : 0, blockId));
			}
			case HUD -> {
				client.hudVisible = !client.hudVisible;
				ConfigManager.save();
			}
			case ADD_BLOCK -> applyBlock();
		}
	}

	private void applyBlock() {
		DialState state = blockState();
		if (state == null) {
			return;
		}
		int mask;
		if (locked == Item.ADD_BLOCK.ordinal()) {
			// Chosen in the list: whatever it says, an empty list included.
			mask = chosen < 0 ? initialChoice() : chosen;
			if (mask == state.effective()) {
				return;
			}
		} else if (state.effective() != 0 || state.appropriate() == 0) {
			// Only pointed at: leave a block that already works as it is, and
			// one no tool suits for the list to settle.
			return;
		} else {
			mask = state.appropriate();
		}
		ClientPlatform.get().sendDial(new DialRequest(DialRequest.ACTION_BLOCK_TOOLS, mask, blockId));
	}

	// ------------------------------------------------------------ drawing

	//? if >=26.1 {
	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partialTick) {
		poll(mouseX, mouseY);
		draw(new DialGfx(graphics), mouseX, mouseY);
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partialTick) {
		// The world stays in plain view behind the ring.
	}
	//?} else {
	/*@Override
	public void render(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
		poll(mouseX, mouseY);
		draw(new DialGfx(graphics), mouseX, mouseY);
	}
	*///?}

	//? if >=1.20.2 <26.1 {
	/*@Override
	public void renderBackground(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
		// The world stays in plain view behind the ring.
	}
	*///?}

	private void draw(final DialGfx gfx, final int mouseX, final int mouseY) {
		if (done) {
			return;
		}
		int focus = focus();

		// The ring, in half pixels so its curves are not too coarse.
		gfx.push(cx, cy, 0.5F);
		for (int[] run : ring) {
			int sector = run[3];
			int colour = sector == focus ? SECTOR_FOCUS : enabled(sector) ? SECTOR : SECTOR_DISABLED;
			gfx.fill(run[1], run[0], run[2], run[0] + 1, colour);
		}
		gfx.pop();

		for (int i = 0; i < SECTORS; i++) {
			drawItem(gfx, i);
		}

		// A small crosshair at the centre.
		gfx.fill(cx - 3, cy, cx + 4, cy + 1, CROSSHAIR);
		gfx.fill(cx, cy - 3, cx + 1, cy + 4, CROSSHAIR);

		// Above the ring: below it are the hotbar and the action bar.
		gfx.push(cx, cy - outer - 4 - font.lineHeight * TEXT_SCALE, TEXT_SCALE);
		gfx.centredText(font, Component.translatable("bulkmine.dial.hint"), 0, 0, HINT);
		gfx.pop();

		if (panelOpen()) {
			drawPanel(gfx, mouseX, mouseY);
		}
	}

	private void drawItem(final DialGfx gfx, final int index) {
		Item item = ITEMS[index];
		double angle = Math.toRadians(60.0 * index);
		float middle = (inner + outer) / 2.0F;
		float x = cx + (float) (middle * Math.sin(angle));
		float y = cy - (float) (middle * Math.cos(angle));

		Component state = stateText(item);
		int stateColour = stateColour(item);
		boolean enabled = enabled(index);

		float iconSize = iconSize();
		float lineHeight = font.lineHeight * TEXT_SCALE;
		float total = iconSize + 2 + lineHeight * 2;
		float top = y - total / 2;

		drawIcon(gfx, item.icon, iconOn(item), x - iconSize / 2, top, iconSize);

		gfx.push(x, top + iconSize + 2, TEXT_SCALE);
		gfx.centredText(font, Component.translatable(item.key()), 0, 0, enabled ? TEXT : TEXT_DISABLED);
		gfx.centredText(font, state, 0, font.lineHeight, enabled ? stateColour : TEXT_DISABLED);
		gfx.pop();
	}

	/** The icon's size in GUI pixels: about 20, at a whole number of screen pixels per icon pixel. */
	private float iconSize() {
		double scale = Minecraft.getInstance().getWindow().getGuiScale();
		long perPixel = Math.max(1, Math.round(scale * 20.0 / DialIcons.SIZE));
		return (float) (perPixel * DialIcons.SIZE / scale);
	}

	private static void drawIcon(final DialGfx gfx, final DialIcons.Icon icon, final boolean on,
			final float x, final float y, final float size) {
		double scale = Minecraft.getInstance().getWindow().getGuiScale();
		// Start on a whole screen pixel, so every icon pixel comes out the same size.
		float left = (float) (Math.round(x * scale) / scale);
		float top = (float) (Math.round(y * scale) / scale);
		gfx.push(left, top, size / DialIcons.SIZE);
		for (DialIcons.Run run : DialIcons.runs(icon, on)) {
			gfx.fill(run.x0(), run.y(), run.x1(), run.y() + 1, run.argb());
		}
		gfx.pop();
	}

	private boolean iconOn(final Item item) {
		BulkMineConfig.Client client = ConfigManager.get().client;
		return switch (item) {
			case SIZE -> ClientState.isEnabled();
			case BELOW -> below();
			case SAME_KIND -> sameKind();
			case SNEAK_ONLY -> client.sneakOnly;
			case HUD -> client.hudVisible;
			case ADD_BLOCK -> canAddBlock();
		};
	}

	private Component stateText(final Item item) {
		if (item == Item.SIZE) {
			return ClientState.isEnabled()
					? Component.literal(Integer.toString(ClientState.cubeSize()))
					: Component.translatable("bulkmine.dial.off");
		}
		if (item == Item.ADD_BLOCK) {
			return blockText();
		}
		return Component.translatable(iconOn(item) ? "bulkmine.dial.on" : "bulkmine.dial.off");
	}

	private int stateColour(final Item item) {
		if (item == Item.SIZE) {
			return ClientState.isEnabled() ? STATE_VALUE : STATE_OFF;
		}
		if (item == Item.ADD_BLOCK) {
			DialState state = blockState();
			return state != null && state.effective() != 0 ? STATE_ON : STATE_OFF;
		}
		return iconOn(item) ? STATE_ON : STATE_OFF;
	}

	/** Under "add block": which tools work on the held block now, or why it cannot be set. */
	private Component blockText() {
		if (blockId.isEmpty()) {
			return Component.translatable("bulkmine.dial.block.not_a_block");
		}
		DialState state = blockState();
		if (state == null) {
			return Component.translatable("bulkmine.dial.block.waiting");
		}
		if (!state.has(DialState.FLAG_CAN_MANAGE)) {
			return Component.translatable("bulkmine.dial.block.op_only");
		}
		return toolSummary(state.effective());
	}

	/** Up to two tool names; past that, only how many. */
	static Component toolSummary(final int mask) {
		List<Role> roles = new ArrayList<>(Role.fromMask(mask));
		roles.sort((a, b) -> Integer.compare(indexOf(a), indexOf(b)));
		if (roles.isEmpty()) {
			return Component.translatable("bulkmine.dial.block.none");
		}
		if (roles.size() > 2) {
			return Component.translatable("bulkmine.dial.block.kinds", roles.size());
		}
		Component names = Component.translatable("bulkmine.tool." + roles.get(0).serialized());
		if (roles.size() == 2) {
			names = Component.translatable("bulkmine.dial.block.two", names,
					Component.translatable("bulkmine.tool." + roles.get(1).serialized()));
		}
		return names;
	}

	private static int indexOf(final Role role) {
		for (int i = 0; i < TOOLS.length; i++) {
			if (TOOLS[i] == role) {
				return i;
			}
		}
		return TOOLS.length;
	}

	private void drawPanel(final DialGfx gfx, final int mouseX, final int mouseY) {
		gfx.fill(panelX0, panelY0, panelX1, panelY1, PANEL);

		// The block in hand, with its name.
		gfx.item(held, panelX0 + 6, panelY0 + 6);
		Component name = held.isEmpty() ? Component.empty() : held.getHoverName();
		gfx.push(panelX0 + 26, panelY0 + 10, TEXT_SCALE);
		gfx.text(font, name, 0, 0, TEXT);
		gfx.pop();
		gfx.fill(panelX0 + 4, panelY0 + 27, panelX1 - 4, panelY0 + 28, 0x40FFFFFF);

		int mask = locked == Item.ADD_BLOCK.ordinal() && chosen >= 0 ? chosen : initialChoice();
		boolean overPanel = inPanel(mouseX, mouseY);
		int hoveredRow = overPanel ? rowAt(mouseY) : -1;
		for (int row = 0; row < TOOLS.length; row++) {
			Role role = TOOLS[row];
			boolean on = (mask & (1 << role.ordinal())) != 0;
			int x0 = panelX0 + 4;
			int x1 = panelX1 - 4;
			int y0 = rowsY0 + row * ROW;
			int y1 = y0 + ROW - 2;
			gfx.fill(x0, y0, x1, y1, on ? BUTTON_ON : BUTTON);
			if (row == hoveredRow) {
				gfx.fill(x0, y0, x1, y0 + 1, BUTTON_HOVER);
				gfx.fill(x0, y1 - 1, x1, y1, BUTTON_HOVER);
				gfx.fill(x0, y0, x0 + 1, y1, BUTTON_HOVER);
				gfx.fill(x1 - 1, y0, x1, y1, BUTTON_HOVER);
			}
			gfx.item(toolIcon(role), x0 + 2, y0 + 1);
			gfx.push(x0 + 22, y0 + 6, TEXT_SCALE);
			gfx.text(font, Component.translatable("bulkmine.tool." + role.serialized()), 0, 0, TEXT);
			gfx.pop();
			Component mark = Component.translatable(on ? "bulkmine.dial.on" : "bulkmine.dial.off");
			gfx.push(x1 - 4, y0 + 6, TEXT_SCALE);
			gfx.text(font, mark, -font.width(mark), 0, on ? STATE_ON : STATE_OFF);
			gfx.pop();
		}

		Component hint = Component.translatable(mask == 0 ? "bulkmine.dial.block.hint_remove" : "bulkmine.dial.block.hint");
		gfx.push((panelX0 + panelX1) / 2.0F, panelY1 - 11, 0.7F);
		gfx.centredText(font, hint, 0, 0, HINT);
		gfx.pop();
	}

	/**
	 * The ring as horizontal runs in half pixels round the centre, each
	 * {@code {y, x0, x1, sector}}, with a thin gap between sectors. Worked
	 * out once per window size: pointing changes only the colours.
	 */
	private static List<int[]> layOutRing(final int outer, final int inner) {
		List<int[]> runs = new ArrayList<>();
		double outerHalf = outer * 2.0;
		double innerHalf = inner * 2.0;
		double gap = 3.0;
		int extent = (int) Math.ceil(outerHalf);
		for (int y = -extent; y < extent; y++) {
			int start = 0;
			int current = -1;
			for (int x = -extent; x <= extent; x++) {
				int sector = -1;
				if (x < extent) {
					double px = x + 0.5;
					double py = y + 0.5;
					double r2 = px * px + py * py;
					if (r2 <= outerHalf * outerHalf && r2 >= innerHalf * innerHalf) {
						double degrees = Math.toDegrees(Math.atan2(px, -py));
						if (degrees < 0) {
							degrees += 360;
						}
						double within = ((degrees + 30) % 60) - 30;
						double distance = Math.sqrt(r2) * Math.abs(Math.sin(Math.toRadians(Math.abs(within) - 30)));
						if (distance >= gap) {
							sector = (int) Math.floor((degrees + 30) / 60) % SECTORS;
						}
					}
				}
				if (sector != current) {
					if (current >= 0) {
						runs.add(new int[] {y, start, x, current});
					}
					current = sector;
					start = x;
				}
			}
		}
		return List.copyOf(runs);
	}

	/** For tests: the middle of an item of the ring, in GUI pixels. */
	public double[] itemCentre(final int index) {
		double angle = Math.toRadians(60.0 * index);
		double middle = (inner + outer) / 2.0;
		return new double[] {cx + middle * Math.sin(angle), cy - middle * Math.cos(angle)};
	}

	/** For tests: the middle of a row of the tool list, in GUI pixels. */
	public double[] toolRowCentre(final int row) {
		return new double[] {(panelX0 + panelX1) / 2.0, rowsY0 + row * ROW + (ROW - 2) / 2.0};
	}

	/** For tests: which item is focused now, -1 for none. */
	public int focusedIndex() {
		return focus();
	}
}
