package justfatlard.mixed_bag;

import justfatlard.pandorical.api.Capabilities;
import justfatlard.pandorical.api.ComponentType;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.api.ScreenApi;
import justfatlard.pandorical.api.ScreenBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The bag's settings: Random or Pattern, the pattern as a row of its blocks, and the blocks in the
 * bag below to add to it. Rebuilt after every press, so what it shows is always the bag as it is.
 */
public final class MixingScreen {
	private MixingScreen() {}

	static final String TYPE = Main.MOD_ID + ":settings";
	private static final String RANDOM = "random";
	private static final String PATTERN = "pattern";
	private static final String CLEAR = "clear";
	private static final String STEP = "step:";
	private static final String ADD = "add:";

	private static final int PAD = 8;
	private static final int CELL = 18;
	private static final int COLUMNS = 9;
	private static final int WIDTH = PAD * 2 + COLUMNS * CELL;
	private static final int MODE_Y = PAD + 14;
	private static final int PATTERN_LABEL_Y = MODE_Y + 20 + 10;
	private static final int PATTERN_Y = PATTERN_LABEL_Y + 12;
	private static final int BAG_LABEL_Y = PATTERN_Y + 2 * CELL + 8;
	private static final int BAG_Y = BAG_LABEL_Y + 12;

	private static final String DARK = "#404040";
	private static final String GREY = "#707070";
	private static final String NEXT = "#3FB950";
	private static final String MISSING = "#D04040";
	/** A step not filled yet: a flat well, quieter than the buttons that fill it. */
	private static final Map<String, String> EMPTY_STEP = Map.of(ComponentType.PROP_BORDER, "flat",
		ComponentType.PROP_COLOR, "#8B8B8B", ComponentType.PROP_BORDER_COLOR, "#6B6B6B");

	/** Which hand's bag each player has open, and on which screen. */
	private record Open(InteractionHand hand, String screenId) {}

	private static final Map<UUID, Open> open = new ConcurrentHashMap<>();

	public static void register() {
		PandoricalApi.screens().onActionFallback(TYPE, (player, data) -> press(player, data.get(ScreenApi.FALLBACK_COMPONENT_ID_KEY)));
		PandoricalApi.screens().onClose(TYPE, player -> open.remove(player.getUUID()));
	}

	public static void forget(UUID player) {
		open.remove(player);
	}

	public static void forgetAll() {
		open.clear();
	}

	/** The screen this player has open, or null: for a test pressing its buttons as a click would. */
	public static String openId(ServerPlayer player) {
		Open shown = open.get(player.getUUID());
		return shown == null ? null : shown.screenId();
	}

	public static void open(ServerPlayer player, InteractionHand hand) {
		if (!PandoricalApi.hasCapability(player, Capabilities.SCREENS)) {
			player.sendOverlayMessage(Component.translatableWithFallback("message." + Main.MOD_ID + ".needs_pandorical",
				"Setting a bag's pattern needs Pandorical installed"));
			return;
		}
		show(player, hand);
	}

	private static void show(ServerPlayer player, InteractionHand hand) {
		ItemStack bag = player.getItemInHand(hand);
		MixSettings settings = MixSettings.read(bag);
		Map<Item, Integer> held = held(bag);
		List<Item> pattern = settings.pattern();
		int bagRows = Math.max(1, (held.size() + COLUMNS - 1) / COLUMNS);
		int height = BAG_Y + bagRows * CELL + PAD;

		String title = bag.getHoverName().getString();
		ScreenBuilder screen = new ScreenBuilder(TYPE).size(WIDTH, height).title(title);
		screen.panel("frame", 0, 0, WIDTH, height, Map.of());
		screen.text("title", PAD, PAD, Map.of(ComponentType.PROP_TEXT, title, ComponentType.PROP_COLOR, DARK));

		int half = (WIDTH - PAD * 2 - 4) / 2;
		screen.button(RANDOM, PAD, MODE_Y, half, 20, mode(text("random", "Random"),
			text("random.about", "Each block as likely as its share of the bag"), !settings.patterned()));
		screen.button(PATTERN, PAD + half + 4, MODE_Y, half, 20, mode(text("pattern", "Pattern"),
			text("pattern.about", "The pattern's blocks in order, looping"), settings.patterned()));

		screen.text("pattern_label", PAD, PATTERN_LABEL_Y, Map.of(
			ComponentType.PROP_TEXT, text("pattern.label", "Pattern, %s of %s", pattern.size(), MixSettings.MAX_PATTERN),
			ComponentType.PROP_COLOR, DARK));
		if (!pattern.isEmpty()) {
			screen.button(CLEAR, WIDTH - PAD - 40, PATTERN_LABEL_Y - 3, 40, 13, Map.of(
				ComponentType.PROP_LABEL, text("clear", "Clear"),
				ComponentType.PROP_TOOLTIP, text("clear.about", "Take every block out of the pattern")));
		}
		for (int i = 0; i < MixSettings.MAX_PATTERN; i++) {
			int x = PAD + (i % COLUMNS) * CELL;
			int y = PATTERN_Y + (i / COLUMNS) * CELL;
			if (i >= pattern.size()) {
				screen.panel("empty:" + i, x, y, CELL, CELL, EMPTY_STEP);
				continue;
			}
			Item item = pattern.get(i);
			String name = new ItemStack(item).getHoverName().getString();
			Map<String, String> props = new HashMap<>();
			if (!held.containsKey(item)) {
				props.put(ComponentType.PROP_ACCENT, MISSING);
				props.put(ComponentType.PROP_TOOLTIP, text("step.missing", "%s, none in the bag, so skipped. Click to take it out", name));
			} else if (settings.followsPattern() && i == settings.next()) {
				props.put(ComponentType.PROP_ACCENT, NEXT);
				props.put(ComponentType.PROP_TOOLTIP, text("step.next", "%s, laid next. Click to take it out", name));
			} else {
				props.put(ComponentType.PROP_TOOLTIP, text("step", "%s. Click to take it out", name));
			}
			screen.button(STEP + i, x, y, CELL, CELL, props);
			screen.itemIcon("step_icon:" + i, x + 1, y + 1, id(item), 1);
		}

		screen.text("bag_label", PAD, BAG_LABEL_Y, Map.of(
			ComponentType.PROP_TEXT, text("bag.label", "In the bag"), ComponentType.PROP_COLOR, DARK));
		if (held.isEmpty()) {
			screen.text("bag_empty", PAD, BAG_Y + 5, Map.of(
				ComponentType.PROP_TEXT, text("bag.empty", "No blocks: fill the bag to add them"), ComponentType.PROP_COLOR, GREY));
		}
		int at = 0;
		boolean full = pattern.size() >= MixSettings.MAX_PATTERN;
		for (var entry : held.entrySet()) {
			int x = PAD + (at % COLUMNS) * CELL;
			int y = BAG_Y + (at / COLUMNS) * CELL;
			String name = new ItemStack(entry.getKey()).getHoverName().getString();
			screen.button(ADD + id(entry.getKey()), x, y, CELL, CELL, Map.of(
				ComponentType.PROP_ENABLED, String.valueOf(!full),
				ComponentType.PROP_TOOLTIP, full ? text("add.full", "The pattern is full")
					: text("add", "%s, %s in the bag. Click to add it to the pattern", name, entry.getValue())));
			screen.itemIcon("add_icon:" + at, x + 1, y + 1, id(entry.getKey()), entry.getValue());
			at++;
		}

		open.put(player.getUUID(), new Open(hand, screen.screenId()));
		PandoricalApi.screens().open(player, screen.build());
	}

	private static void press(ServerPlayer player, String id) {
		Open shown = open.get(player.getUUID());
		if (shown == null || id == null) return;
		ItemStack bag = player.getItemInHand(shown.hand());
		if (!Mixing.isMixing(player.level(), bag)) {
			PandoricalApi.screens().close(player, shown.screenId());
			return;
		}
		MixSettings settings = MixSettings.read(bag);
		List<Item> pattern = new ArrayList<>(settings.pattern());
		if (id.equals(RANDOM)) settings = settings.withPatterned(false);
		else if (id.equals(PATTERN)) settings = settings.withPatterned(true);
		else if (id.equals(CLEAR)) settings = settings.withPattern(List.of());
		else if (id.startsWith(STEP)) {
			int step;
			try {
				step = Integer.parseInt(id.substring(STEP.length()));
			} catch (NumberFormatException e) {
				return;
			}
			if (step < 0 || step >= pattern.size()) return;
			pattern.remove(step);
			settings = settings.withPattern(pattern);
		} else if (id.startsWith(ADD)) {
			Optional<Item> item = Optional.ofNullable(Identifier.tryParse(id.substring(ADD.length())))
				.flatMap(BuiltInRegistries.ITEM::getOptional).filter(held(bag)::containsKey);
			if (item.isEmpty() || pattern.size() >= MixSettings.MAX_PATTERN) return;
			pattern.add(item.get());
			// Building a pattern is asking for one.
			settings = settings.withPattern(pattern).withPatterned(true);
		} else return;
		settings.write(bag);
		player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.3F, 1.0F);
		show(player, shown.hand());
	}

	/** Each kind of block in the bag, in the bag's order, with how many of it there are. */
	private static Map<Item, Integer> held(ItemStack bag) {
		Map<Item, Integer> held = new LinkedHashMap<>();
		bag.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).itemCopies()
			.filter(stack -> stack.getItem() instanceof BlockItem)
			.forEach(stack -> held.merge(stack.getItem(), stack.getCount(), Integer::sum));
		return held;
	}

	private static Map<String, String> mode(String label, String about, boolean chosen) {
		return Map.of(ComponentType.PROP_LABEL, label, ComponentType.PROP_TOOLTIP, about,
			ComponentType.PROP_STYLE, chosen ? "pressed" : "default");
	}

	private static String id(Item item) {
		return BuiltInRegistries.ITEM.getKey(item).toString();
	}

	private static String text(String key, String fallback, Object... args) {
		return Component.translatableWithFallback("screen." + Main.MOD_ID + "." + key, fallback, args).getString();
	}
}
