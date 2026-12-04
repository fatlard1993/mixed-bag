package justfatlard.mixed_bag.gametest;

import justfatlard.mixed_bag.MixSettings;
import justfatlard.mixed_bag.Mixing;
import justfatlard.mixed_bag.MixingScreen;
import justfatlard.pandorical.api.PandoricalApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Mixing comes the way an ordinary enchantment comes: a bundle is enchantable, and Mixing is in the
 * table's, the loot's and the librarians' lists. A bundle with it places what is in it, a block a
 * click, as many of each as it held, until it is empty; one without it places nothing; and the use
 * a vanilla client sends behind the click does not tip the rest out.
 */
public final class MixedBag implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			server.runCommand("gamemode survival @a");
			BlockPos feet = server.computeOnServer(s -> connection.getServerPlayer().blockPosition());

			check(new ItemStack(Items.BUNDLE).isEnchantable(), "a bundle is not enchantable");
			check(server.computeOnServer(s -> {
				Holder<Enchantment> mixing = mixing(s.overworld());
				return mixing.is(EnchantmentTags.IN_ENCHANTING_TABLE) && mixing.is(EnchantmentTags.ON_RANDOM_LOOT) && mixing.is(EnchantmentTags.TRADEABLE);
			}), "Mixing is not offered by the table, the loot and the librarians all three");
			// And the table's own pick, for a bundle at a full bookshelf's level, comes up with it.
			check(server.computeOnServer(s -> {
				var table = s.overworld().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(EnchantmentTags.IN_ENCHANTING_TABLE);
				return net.minecraft.world.item.enchantment.EnchantmentHelper.selectEnchantment(s.overworld().getRandom(), new ItemStack(Items.BUNDLE), 30,
					table.stream().map(holder -> (Holder<Enchantment>) holder)).stream().anyMatch(chosen -> chosen.enchantment().is(Mixing.MIXING));
			}), "the enchanting table does not offer Mixing for a bundle");

			// A plain bundle places nothing.
			BlockPos row = feet.east(2);
			hold(server, connection, bag(server, false, 3, 1));
			click(server, connection, row);
			check(server.computeOnServer(s -> s.overworld().getBlockState(row.above()).isAir()), "a bundle without Mixing placed a block");

			// Three stone and a dirt: four clicks, four blocks, and exactly those four.
			hold(server, connection, bag(server, true, 3, 1));
			for (int i = 0; i < 4; i++) click(server, connection, row.south(i));
			int stone = 0, dirt = 0;
			for (int i = 0; i < 4; i++) {
				BlockPos placed = row.south(i).above();
				if (server.computeOnServer(s -> s.overworld().getBlockState(placed).is(Blocks.STONE))) stone++;
				if (server.computeOnServer(s -> s.overworld().getBlockState(placed).is(Blocks.DIRT))) dirt++;
			}
			check(stone == 3 && dirt == 1, "the bag did not place its three stone and one dirt: " + stone + " stone, " + dirt + " dirt");
			check(server.computeOnServer(s -> contents(connection.getServerPlayer()).isEmpty()), "the bag is not empty after placing all it held");

			// The use a vanilla client sends straight after the click is refused: the bag keeps the rest.
			hold(server, connection, bag(server, true, 3, 1));
			click(server, connection, row.north(2));
			server.runOnServer(s -> {
				ServerPlayer player = connection.getServerPlayer();
				player.gameMode.useItem(player, s.overworld(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
			});
			context.waitTicks(10);
			int left = server.computeOnServer(s -> contents(connection.getServerPlayer()).itemCopies().mapToInt(ItemStack::getCount).sum());
			check(left == 3, "the use behind the click tipped the bag: " + left + " left of 3");
			int tipped = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(feet).inflate(6)).size());
			check(tipped == 0, "the bag tipped out " + tipped + " stacks");
			patterns(context, server, connection, feet.north(12));
			System.out.println("[mixed-bag-test] passed");
			wall(context, server, connection, feet);
			settings(context, server, connection);
		}
	}

	/**
	 * A bag set to a pattern lays it in order, looping, and skips a step whose block it has run out of.
	 * Sneaking and using it in the air opens its screen, where blocks in the bag are added to the
	 * pattern, taken out and cleared, and the bag itself is left as it was.
	 */
	private static void patterns(ClientGameTestContext context, TestServerContext server, TestServerConnection connection, BlockPos row) {
		ItemStack bag = bag(server, true, 4, 2);
		new MixSettings(true, List.of(Items.DIRT, Items.STONE, Items.STONE), 0).write(bag);
		hold(server, connection, bag);
		for (int i = 0; i < 6; i++) click(server, connection, row.south(i));
		StringBuilder laid = new StringBuilder();
		for (int i = 0; i < 6; i++) {
			BlockPos placed = row.south(i).above();
			laid.append(server.computeOnServer(s -> s.overworld().getBlockState(placed).is(Blocks.DIRT)) ? 'D' : 'S');
		}
		check(laid.toString().equals("DSSDSS"), "the pattern dirt, stone, stone laid " + laid);

		// Out of dirt: the dirt step is skipped and stone goes on being laid.
		ItemStack stoneOnly = bag(server, true, 2, 0);
		new MixSettings(true, List.of(Items.DIRT, Items.STONE), 0).write(stoneOnly);
		hold(server, connection, stoneOnly);
		click(server, connection, row.west());
		check(server.computeOnServer(s -> s.overworld().getBlockState(row.west().above()).is(Blocks.STONE)), "a step out of its block was not skipped");

		// The screen: sneak-use in the air opens it on a bag of stone and dirt, once the last click's
		// window for a vanilla client's use behind it has passed.
		context.waitTicks(10);
		hold(server, connection, bag(server, true, 3, 1));
		server.runOnServer(s -> {
			ServerPlayer player = connection.getServerPlayer();
			player.setShiftKeyDown(true);
			player.gameMode.useItem(player, s.overworld(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
			player.setShiftKeyDown(false);
		});
		context.waitTicks(2);
		check(server.computeOnServer(s -> MixingScreen.openId(connection.getServerPlayer()) != null), "sneaking and using the bag did not open its screen");
		check(server.computeOnServer(s -> contents(connection.getServerPlayer()).itemCopies().mapToInt(ItemStack::getCount).sum() == 4), "opening the screen tipped the bag");
		// Dirt from the blocks in the bag, then stone twice, and the mode switched off and on again.
		for (String button : List.of("add:minecraft:dirt", "add:minecraft:stone", "add:minecraft:stone", "random", "pattern")) press(server, connection, button);
		MixSettings set = server.computeOnServer(s -> MixSettings.read(connection.getServerPlayer().getMainHandItem()));
		check(set.patterned() && set.pattern().equals(List.of(Items.DIRT, Items.STONE, Items.STONE)), "the screen did not build the pattern: " + set);
		press(server, connection, "step:0");
		set = server.computeOnServer(s -> MixSettings.read(connection.getServerPlayer().getMainHandItem()));
		check(set.pattern().equals(List.of(Items.STONE, Items.STONE)), "a click on a pattern step did not take it out: " + set);
		// A block that is not in the bag cannot be added by naming it.
		press(server, connection, "add:minecraft:diamond_block");
		press(server, connection, "clear");
		set = server.computeOnServer(s -> MixSettings.read(connection.getServerPlayer().getMainHandItem()));
		check(set.pattern().isEmpty(), "clear left the pattern: " + set);
		check(server.computeOnServer(s -> contents(connection.getServerPlayer()).itemCopies().mapToInt(ItemStack::getCount).sum() == 4), "the screen took blocks out of the bag");
		server.runOnServer(s -> PandoricalApi.screens().close(connection.getServerPlayer(), MixingScreen.openId(connection.getServerPlayer())));
	}

	/** Press a button on the open settings screen, as a click arrives from the client. */
	private static void press(TestServerContext server, TestServerConnection connection, String button) {
		server.runOnServer(s -> {
			ServerPlayer player = connection.getServerPlayer();
			String id = MixingScreen.openId(player);
			if (id == null) throw new AssertionError("the settings screen closed before " + button);
			justfatlard.pandorical.screen.ScreenRegistry.INSTANCE.handleAction(player, new justfatlard.pandorical.protocol.ScreenActionC2S(id, button, "click", java.util.Map.of()));
		});
	}

	/** A wall laid from one bag of half stone and a quarter each of cobblestone and mossy cobblestone, to look at by eye. */
	private static void wall(ClientGameTestContext context, TestServerContext server, TestServerConnection connection, BlockPos feet) {
		ItemStack bag = server.computeOnServer(s -> {
			ItemStack mixed = new ItemStack(Items.BUNDLE);
			mixed.set(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY.copyWithContents(List.of(
				new ItemStack(Items.STONE, 32), new ItemStack(Items.COBBLESTONE, 16), new ItemStack(Items.MOSSY_COBBLESTONE, 16)).stream()));
			mixed.enchant(mixing(s.overworld()), 1);
			return mixed;
		});
		hold(server, connection, bag);
		BlockPos start = feet.south(8).west(4).below();
		for (int x = 0; x < 8; x++) {
			for (int y = 0; y < 4; y++) {
				BlockPos on = start.east(x).above(y);
				server.runOnServer(s -> {
					ServerPlayer player = connection.getServerPlayer();
					player.gameMode.useItemOn(player, s.overworld(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
						new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false));
				});
			}
		}
		server.runCommand("gamemode spectator @a");
		Vec3 middle = Vec3.atBottomCenterOf(start.east(4).above(3)).add(-0.5, 0, 0);
		justfatlard.pandorical.gametest.Pictures.look(server, middle.add(0, -1.2, -7.5), middle);
		context.waitTicks(20);
		justfatlard.pandorical.gametest.Pictures.frame(context, connection, "wall");
	}

	/** The settings screen for the README, open on a bag of the wall's blocks with a pattern set. */
	private static void settings(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		if (!justfatlard.pandorical.gametest.Pictures.wanted()) return;
		server.runCommand("gamemode creative @a");
		ItemStack bag = server.computeOnServer(s -> {
			ItemStack mixed = new ItemStack(Items.BUNDLE);
			mixed.set(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY.copyWithContents(List.of(
				new ItemStack(Items.STONE, 32), new ItemStack(Items.COBBLESTONE, 16), new ItemStack(Items.MOSSY_COBBLESTONE, 16)).stream()));
			mixed.enchant(mixing(s.overworld()), 1);
			new MixSettings(true, List.of(Items.STONE, Items.STONE, Items.MOSSY_COBBLESTONE, Items.STONE, Items.STONE, Items.COBBLESTONE), 0).write(mixed);
			return mixed;
		});
		justfatlard.pandorical.gametest.Pictures.carry(server, connection, bag, new ItemStack(Items.STONE, 64),
			new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.MOSSY_COBBLESTONE, 64), new ItemStack(Items.STONE_BRICKS, 64));
		server.runOnServer(s -> {
			ServerPlayer player = connection.getServerPlayer();
			player.getInventory().setSelectedSlot(0);
			player.setShiftKeyDown(true);
			player.gameMode.useItem(player, s.overworld(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
			player.setShiftKeyDown(false);
		});
		context.waitFor(client -> client.gui.screen() != null);
		context.waitTicks(10);
		justfatlard.pandorical.gametest.Pictures.shootScreen(context, connection, "settings");
	}

	private static Holder<Enchantment> mixing(ServerLevel level) {
		return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Mixing.MIXING);
	}

	private static ItemStack bag(TestServerContext server, boolean enchanted, int stone, int dirt) {
		return server.computeOnServer(s -> {
			ItemStack bag = new ItemStack(Items.BUNDLE);
			bag.set(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY.copyWithContents(
				List.of(new ItemStack(Items.STONE, stone), new ItemStack(Items.DIRT, dirt)).stream()));
			if (enchanted) bag.enchant(mixing(s.overworld()), 1);
			return bag;
		});
	}

	private static void hold(TestServerContext server, TestServerConnection connection, ItemStack stack) {
		server.runOnServer(s -> connection.getServerPlayer().setItemInHand(InteractionHand.MAIN_HAND, stack));
	}

	private static void click(TestServerContext server, TestServerConnection connection, BlockPos on) {
		server.runOnServer(s -> {
			s.overworld().setBlockAndUpdate(on, Blocks.SMOOTH_STONE.defaultBlockState());
			s.overworld().setBlockAndUpdate(on.above(), Blocks.AIR.defaultBlockState());
			ServerPlayer player = connection.getServerPlayer();
			player.gameMode.useItemOn(player, s.overworld(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false));
		});
	}

	private static BundleContents contents(ServerPlayer player) {
		BundleContents contents = player.getMainHandItem().get(DataComponents.BUNDLE_CONTENTS);
		return contents == null ? BundleContents.EMPTY : contents;
	}

	private static void check(boolean holds, String otherwise) {
		if (!holds) throw new AssertionError(otherwise);
	}
}
