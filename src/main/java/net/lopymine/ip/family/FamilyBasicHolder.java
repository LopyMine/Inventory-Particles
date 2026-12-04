package net.lopymine.ip.family;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import java.util.function.Supplier;
import lombok.*;
import net.lopymine.ip.config.misc.CachedItem;
import net.lopymine.ip.config.particle.ParticleHolder;
import net.lopymine.ip.config.range.IntegerRange;
import net.lopymine.ip.element.color.*;
import net.lopymine.ip.element.mod.spawner.ParticleSpawnAreaId;
import net.lopymine.ip.element.predicate.nbt.*;
import net.minecraft.world.item.Item;
import static net.lopymine.mossylib.utils.CodecUtils.*;

@Getter
@Setter
@AllArgsConstructor
public class FamilyBasicHolder {

	public static final Codec<FamilyBasicHolder> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			option("spawn_area", (Supplier<ParticleSpawnAreaId>) () -> new ParticleSpawnAreaId(ParticleSpawnAreaId.AUTO_SPAWN_AREA), ParticleSpawnAreaId.CODEC, FamilyBasicHolder::getSpawnArea),
			option("spawn_count", (Supplier<IntegerRange>) () -> new IntegerRange(1, 20), IntegerRange.CODEC, FamilyBasicHolder::getSpawnCount),
			option("spawn_frequency", (Supplier<IntegerRange>) () -> new IntegerRange(20, 60), IntegerRange.CODEC, FamilyBasicHolder::getSpawnFrequency),
			option("speed_coefficient", 1.0D, Codec.DOUBLE, FamilyBasicHolder::getSpeedCoefficient),
			option("color", (Supplier<IColorProvider>) StandardColorProvider::new, ParticleHolder.STANDARD_AND_ADVANCED_COLOR_TYPE_CODEC, FamilyBasicHolder::getColor),
			option("nbt_conditions_match", NbtNodeMatch.ANY, NbtNodeMatch.CODEC, FamilyBasicHolder::getMatch),
			option("nbt_conditions", new HashSet<>(), NbtNode.CODEC, FamilyBasicHolder::getNbtCondition)
	).apply(instance, FamilyBasicHolder::new));

	private ParticleSpawnAreaId spawnArea;
	private IntegerRange spawnCount;
	private IntegerRange spawnFrequency;
	private double speedCoefficient;
	private IColorProvider color;
	private NbtNodeMatch match;
	private HashSet<NbtNode> nbtCondition;

	public static FamilyBasicHolder create() {
		return parseNewInstanceHacky(CODEC);
	}

	public FamilyBasicHolder copy() {
		return new FamilyBasicHolder(
				this.spawnArea.copy(),
				new IntegerRange(this.spawnCount.getMin(), this.spawnCount.getMax()),
				new IntegerRange(this.spawnFrequency.getMin(), this.spawnFrequency.getMax()),
				this.speedCoefficient,
				this.color.copy(),
				this.match,
				new HashSet<>(this.nbtCondition)
		);
	}

	public ParticleHolder toHolder(String name, Item item, ParticleSpawnAreaId spawnArea) {
		return new ParticleHolder(
				name,
				Either.left(new CachedItem(item)),
				this.match,
				new HashSet<>(this.nbtCondition),
				spawnArea,
				this.spawnCount,
				this.spawnFrequency,
				this.color,
				this.speedCoefficient
		);
	}
}
