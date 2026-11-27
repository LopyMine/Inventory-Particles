package net.lopymine.ip.config.misc;

import com.mojang.serialization.*;
import lombok.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.InventoryParticlesConfig;
import net.lopymine.mossylib.loader.MossyLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.*;

@Getter
@Setter
@AllArgsConstructor
public class CachedItem {

	public static final String ANY_KEYWORD = "*";
	public static final Identifier ANY_ID = InventoryParticles.id("any");
	public static final Identifier AIR_ID = BuiltInRegistries.ITEM.getKey(Items.AIR);

	public static final Codec<CachedItem> CODEC = Codec.STRING.comapFlatMap(
			(string) -> ANY_KEYWORD.equals(string) ? DataResult.success(any()) : Identifier.read(string).map(CachedItem::new),
			(cachedItem) -> cachedItem.isAny() ? ANY_KEYWORD : cachedItem.getId().toString()
	);

	private Identifier id;
	@Nullable
	private Item item;

	public CachedItem(Identifier id) {
		this.id = id;
	}

	public CachedItem(@NotNull Item item) {
		this.id = BuiltInRegistries.ITEM.getKey(item);
		this.item = item;
	}

	public CachedItem() {
		this.id = BuiltInRegistries.ITEM.getKey(Items.AIR);
	}

	public static CachedItem any() {
		return new CachedItem(ANY_ID, Items.AIR);
	}

	public boolean isAny() {
		return ANY_ID.equals(this.id);
	}

	public @NotNull Item getItem() {
		if (this.item == null && this.isAny()) {
			this.item = Items.AIR;
		}
		if (this.item == null) {
			//? if >=1.21.4 {
			this.item = BuiltInRegistries.ITEM.getValue(this.id);
			//?} else {
			/*this.item = BuiltInRegistries.ITEM.get(this.id);
			*///?}
			if (this.item == Items.AIR && !this.id.toString().equals("minecraft:air")) {
				if (InventoryParticlesConfig.getInstance().getMainConfig().isDebugModeEnabled() || MossyLoader.isDevelopmentEnvironment()) {
					InventoryParticlesClient.LOGGER.error("Failed to find item with id \"{}\"", id);
				}
			}
			return this.item;
		}
		return this.item;
	}
}
