package net.lopymine.ip.editor.family;

import com.mojang.datafixers.util.Either;
import java.util.*;
import net.lopymine.ip.config.misc.CachedItem;
import net.lopymine.ip.config.particle.ParticleHolder;
import net.lopymine.ip.family.FamilyBasicHolder;

public class FamilyNbtHolders {

	private static final Map<FamilyBasicHolder, ParticleHolder> HOLDERS = new WeakHashMap<>();

	public static ParticleHolder get(FamilyBasicHolder basicHolder) {
		ParticleHolder holder = HOLDERS.computeIfAbsent(basicHolder, (key) -> new ParticleHolder(
				"Family",
				Either.left(CachedItem.any()),
				key.getMatch(),
				key.getNbtCondition(),
				key.getSpawnArea(),
				key.getSpawnCount(),
				key.getSpawnFrequency(),
				key.getColor(),
				key.getSpeedCoefficient()
		));
		holder.setMatch(basicHolder.getMatch());
		holder.setNbtCondition(basicHolder.getNbtCondition());
		holder.setColor(basicHolder.getColor());
		return holder;
	}

	public static void apply(FamilyBasicHolder basicHolder) {
		ParticleHolder holder = HOLDERS.get(basicHolder);
		if (holder == null) {
			return;
		}
		basicHolder.setMatch(holder.getMatch());
		basicHolder.setNbtCondition(holder.getNbtCondition());
	}
}
