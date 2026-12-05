package justfatlard.mixed_bag;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.enchantment.Enchantable;

/**
 * Mixed Bag: Mixing, an enchantment for bundles, which places the blocks in one at random. From the
 * enchanting table, as treasure, and from librarians, the way any ordinary enchantment comes.
 */
public class Main implements ModInitializer {
	public static final String MOD_ID = "mixed-bag-justfatlard";

	/**
	 * Pandorical is only suggested: it draws the settings screen, and nothing else here needs it.
	 * {@link MixingScreen} is the one class that names its types, and every use of it waits on this,
	 * so a server without Pandorical never loads it.
	 */
	public static final boolean PANDORICAL = FabricLoader.getInstance().isModLoaded("pandorical");

	/** How readily a bundle takes an enchantment at the table: a book's worth. */
	private static final int ENCHANTABILITY = 1;

	@Override
	public void onInitialize() {
		// The table only offers enchantments to an item that is enchantable at all, which a bundle is not.
		DefaultItemComponentEvents.MODIFY.register(context -> context.modify(item -> item instanceof BundleItem,
			(builder, item) -> builder.set(DataComponents.ENCHANTABLE, new Enchantable(ENCHANTABILITY))));
		UseBlockCallback.EVENT.register(Mixing::onUseBlock);
		UseItemCallback.EVENT.register(Mixing::onUseItem);
		if (PANDORICAL) MixingScreen.register();
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Mixing.forget(handler.getPlayer().getUUID());
			if (PANDORICAL) MixingScreen.forget(handler.getPlayer().getUUID());
		});
		// Singleplayer runs each world on a fresh server in the same JVM, whose tick count starts
		// again from nothing, so a swallow window kept from the last one could outlast the visit.
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			Mixing.forgetAll();
			if (PANDORICAL) MixingScreen.forgetAll();
		});
	}
}
