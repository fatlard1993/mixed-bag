package justfatlard.mixed_bag;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A bundle with Mixing on it places the blocks in it at random, as many of each as it holds against
 * the rest: thirty-two stone, sixteen cobble and sixteen mossy cobble lay a wall half stone and a
 * quarter each of the others. Or, set on its screen, it lays a pattern of them in order, looping.
 * Every block placed comes out of the bag.
 *
 * <p>A vanilla client does not know the bag places anything: it sends the click on the block, then
 * goes on to use the bundle as a bundle, which tips it out. That second click, arriving a moment
 * behind the first, is refused, so the rest of the bag stays in it.
 */
public final class Mixing {
	private Mixing() {}

	public static final ResourceKey<Enchantment> MIXING = ResourceKey.create(Registries.ENCHANTMENT,
		Identifier.fromNamespaceAndPath(Main.MOD_ID, "mixing"));

	/** Long enough for a vanilla client's use of the bundle to arrive behind its click on the block. */
	private static final int SWALLOW_TICKS = 4;
	private static final Map<UUID, Integer> swallowUntil = new ConcurrentHashMap<>();

	public static boolean isMixing(Level level, ItemStack stack) {
		if (!(stack.getItem() instanceof BundleItem)) return false;
		Optional<Holder.Reference<Enchantment>> mixing = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(MIXING);
		return mixing.isPresent() && EnchantmentHelper.getItemEnchantmentLevel(mixing.get(), stack) > 0;
	}

	public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		ItemStack bag = player.getItemInHand(hand);
		if (player.isSpectator() || !isMixing(level, bag)) return InteractionResult.PASS;
		BundleContents contents = bag.get(DataComponents.BUNDLE_CONTENTS);
		if (contents == null || contents.itemCopies().noneMatch(stack -> stack.getItem() instanceof BlockItem)) return InteractionResult.PASS;
		// A client with this mod knows what is coming and uses nothing after.
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer placer)) return InteractionResult.SUCCESS;

		swallowUntil.put(placer.getUUID(), server.getServer().getTickCount() + SWALLOW_TICKS);
		MixSettings settings = MixSettings.read(bag);
		Drawn drawn = settings.followsPattern() ? next(contents, settings) : new Drawn(draw(contents, server), -1);
		if (drawn == null) {
			placer.sendOverlayMessage(Component.translatableWithFallback("message." + Main.MOD_ID + ".pattern_missing",
				"None of the pattern's blocks are in the bag"));
			return InteractionResult.FAIL;
		}
		ItemStack one = drawn.stack().copyWithCount(1);
		InteractionResult placed = ((BlockItem) one.getItem()).place(new BlockPlaceContext(placer, hand, one, hit));
		if (!placed.consumesAction()) return InteractionResult.FAIL;
		if (!placer.hasInfiniteMaterials()) bag.set(DataComponents.BUNDLE_CONTENTS, without(contents, drawn.stack()));
		if (drawn.step() >= 0) settings.withNext(drawn.step() + 1).write(bag);
		return InteractionResult.SUCCESS;
	}

	/**
	 * The bundle used as a bundle straight after it placed a block: refused, so it does not tip out.
	 * Used in the air while sneaking, it opens its settings instead.
	 */
	public static InteractionResult onUseItem(Player player, Level level, InteractionHand hand) {
		if (player.isSpectator() || !isMixing(level, player.getItemInHand(hand))) return InteractionResult.PASS;
		if (!(level instanceof ServerLevel server)) return player.isSecondaryUseActive() ? InteractionResult.SUCCESS : InteractionResult.PASS;
		Integer until = swallowUntil.get(player.getUUID());
		if (until != null && server.getServer().getTickCount() <= until) return InteractionResult.FAIL;
		if (!player.isSecondaryUseActive() || !(player instanceof ServerPlayer opener)) return InteractionResult.PASS;
		if (Main.PANDORICAL) MixingScreen.open(opener, hand);
		else needsPandorical(opener);
		return InteractionResult.SUCCESS;
	}

	/** Said to a player who asked for the settings screen and has no Pandorical to draw it. */
	static void needsPandorical(ServerPlayer player) {
		player.sendOverlayMessage(Component.translatableWithFallback("message." + Main.MOD_ID + ".needs_pandorical",
			"Setting a bag's pattern needs Pandorical installed"));
	}

	public static void forget(UUID player) {
		swallowUntil.remove(player);
	}

	public static void forgetAll() {
		swallowUntil.clear();
	}

	/** A block from the bag, and the step of the pattern it was, or -1 when it was drawn at random. */
	record Drawn(ItemStack stack, int step) {}

	/** The pattern's next block that is in the bag, skipping those that are not; null if none of them are. */
	static Drawn next(BundleContents contents, MixSettings settings) {
		List<ItemStack> blocks = contents.itemCopies().filter(stack -> stack.getItem() instanceof BlockItem).toList();
		List<Item> pattern = settings.pattern();
		for (int i = 0; i < pattern.size(); i++) {
			int step = (settings.next() + i) % pattern.size();
			for (ItemStack stack : blocks) {
				if (stack.is(pattern.get(step))) return new Drawn(stack, step);
			}
		}
		return null;
	}

	/** One of the blocks in the bag, at random, each kind as likely as its share of them. */
	static ItemStack draw(BundleContents contents, ServerLevel level) {
		List<ItemStack> blocks = contents.itemCopies().filter(stack -> stack.getItem() instanceof BlockItem).toList();
		int total = blocks.stream().mapToInt(ItemStack::getCount).sum();
		int pick = level.getRandom().nextInt(total);
		for (ItemStack stack : blocks) {
			pick -= stack.getCount();
			if (pick < 0) return stack;
		}
		return blocks.get(blocks.size() - 1);
	}

	/** The bag with one of this taken out. */
	static BundleContents without(BundleContents contents, ItemStack drawn) {
		boolean[] taken = {false};
		return contents.copyWithContents(contents.itemCopies().map(stack -> {
			if (!taken[0] && ItemStack.isSameItemSameComponents(stack, drawn)) {
				taken[0] = true;
				stack.shrink(1);
			}
			return stack;
		}).filter(stack -> !stack.isEmpty()));
	}
}
