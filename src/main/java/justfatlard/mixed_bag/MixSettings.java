package justfatlard.mixed_bag;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;

/**
 * How one bag mixes: at random, or through a pattern of blocks in order, looping. Kept on the bag
 * itself in vanilla's custom data, so a vanilla client carries it without knowing it is there.
 */
public record MixSettings(boolean patterned, List<Item> pattern, int next) {
	public static final int MAX_PATTERN = 18;
	public static final MixSettings RANDOM = new MixSettings(false, List.of(), 0);

	private static final String KEY = Main.MOD_ID;

	public MixSettings {
		pattern = List.copyOf(pattern);
		next = pattern.isEmpty() ? 0 : Math.floorMod(next, pattern.size());
	}

	/** A pattern with nothing in it lays nothing, so it mixes at random until it has something. */
	public boolean followsPattern() {
		return patterned && !pattern.isEmpty();
	}

	public MixSettings withPatterned(boolean patterned) {
		return new MixSettings(patterned, pattern, next);
	}

	public MixSettings withPattern(List<Item> pattern) {
		return new MixSettings(patterned, pattern, 0);
	}

	public MixSettings withNext(int next) {
		return new MixSettings(patterned, pattern, next);
	}

	public static MixSettings read(ItemStack bag) {
		CompoundTag tag = bag.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty(KEY);
		if (tag.isEmpty()) return RANDOM;
		List<Item> pattern = new ArrayList<>();
		for (var entry : tag.getListOrEmpty("pattern")) {
			entry.asString().map(Identifier::tryParse)
				.flatMap(BuiltInRegistries.ITEM::getOptional)
				.filter(item -> item instanceof BlockItem)
				.ifPresent(pattern::add);
		}
		return new MixSettings("pattern".equals(tag.getStringOr("mode", "random")), pattern, tag.getIntOr("next", 0));
	}

	public void write(ItemStack bag) {
		CustomData.update(DataComponents.CUSTOM_DATA, bag, root -> {
			if (equals(RANDOM)) {
				root.remove(KEY);
				return;
			}
			CompoundTag tag = new CompoundTag();
			tag.putString("mode", patterned ? "pattern" : "random");
			ListTag list = new ListTag();
			for (Item item : pattern) list.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(item).toString()));
			tag.put("pattern", list);
			tag.putInt("next", next);
			root.put(KEY, tag);
		});
	}
}
