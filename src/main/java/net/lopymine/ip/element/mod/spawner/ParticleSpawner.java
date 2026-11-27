package net.lopymine.ip.element.mod.spawner;

import java.util.*;
import java.util.function.*;
import lombok.*;
import net.lopymine.ip.config.InventoryParticlesConfig;
import net.lopymine.ip.element.color.IColorProvider;
import net.lopymine.ip.config.particle.*;
import net.lopymine.ip.config.range.IntegerRange;
import net.lopymine.ip.element.controller.color.ColorController;
import net.lopymine.ip.element.base.TickElement;
import net.lopymine.ip.element.mod.*;
import net.lopymine.ip.element.predicate.ISpawnPredicate;
import net.lopymine.ip.element.mod.spawner.context.ParticleSpawnContext;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

@Getter
@Setter
@AllArgsConstructor
public class ParticleSpawner extends TickElement implements IParticleSpawner {

	private final RandomSource random = RandomSource.create();

	@Nullable
	private IParticleSpawnArea spawnArea;
	private IntegerRange countRange;
	private IntegerRange frequencyRange;
	private double speedCoefficient;
	private IColorProvider colorType;
	private ISpawnPredicate spawnCondition;
	private Function<ParticleSpawnContext, InventoryParticle> function;
	private int nextSpawnTicks = 0;

	public ParticleSpawner(ParticleSpawnAreaId spawnArea, IntegerRange countRange, IntegerRange frequencyRange, double speedCoefficient, IColorProvider colorType, ISpawnPredicate spawnCondition, Function<ParticleSpawnContext, InventoryParticle> function) {
		this.spawnArea        = spawnArea.getArea();
		this.countRange       = countRange;
		this.frequencyRange   = frequencyRange;
		this.speedCoefficient = speedCoefficient;
		this.colorType        = colorType;
		this.spawnCondition   = spawnCondition;
		this.function         = function;
	}

	public List<InventoryParticle> spawnFromCursor(InventoryCursor cursor) {
		int spawnCount = (int) (this.random.nextIntBetweenInclusive(this.countRange.getMin(), this.countRange.getMax()) * this.speedCoefficient * (Math.sqrt(cursor.getSpeed()) * 1.0F));
		return this.createParticles(spawnCount, cursor, (particle) -> this.spawnParticleAtCursorDeltaPath(particle, cursor));
	}

	private void spawnParticleAtCursorDeltaPath(InventoryParticle particle, InventoryCursor cursor) {
		RandomSource random = particle.getRandom();
		double deltaX = cursor.getX() - cursor.getLastX();
		double deltaY = cursor.getY() - cursor.getLastY();
		float progress = random.nextIntBetweenInclusive(0, 100) / 100F;
		int pathX = (int) (deltaX * progress);
		int pathY = (int) (deltaY * progress);
		particle.setX(particle.getX() - pathX + random.nextIntBetweenInclusive(0, 2));
		particle.setY(particle.getY() - pathY + random.nextIntBetweenInclusive(0, 2));
	}

	public List<InventoryParticle> tickAndSpawn(ParticleSpawnContext context) {
		this.tick();

		if (this.nextSpawnTicks == 0) {
			int ticks = this.random.nextIntBetweenInclusive(this.frequencyRange.getMin(), this.frequencyRange.getMax());
			int ticksToWaitForNextSpawn = (int) ((((float) ticks) * context.getCooldownCoefficient()) * InventoryParticlesConfig.getInstance().getCoefficientsConfig().getGlobalConfig().getCooldownCoefficient());
			this.nextSpawnTicks = this.ticks + ticksToWaitForNextSpawn;
		}

		if (this.ticks < this.nextSpawnTicks) {
			return List.of();
		}

		this.nextSpawnTicks = 0;

		return this.spawn(context);
	}

	@Override
	public List<InventoryParticle> spawn(ParticleSpawnContext context) {
		return this.createParticles(this.random.nextIntBetweenInclusive(this.countRange.getMin(), this.countRange.getMax()), context, (particle) -> {});
	}

	public List<InventoryParticle> spawnOne(ParticleSpawnContext context) {
		return this.createParticles(1, context, (particle) -> {});
	}

	private List<InventoryParticle> createParticles(int spawnCount, InventoryCursor cursor, Consumer<InventoryParticle> consumer) {
		return this.createParticles(spawnCount, ParticleSpawnContext.cursor(cursor), consumer);
	}

	private List<InventoryParticle> createParticles(int spawnCount, ParticleSpawnContext context, Consumer<InventoryParticle> consumer) {
		if (spawnCount == 0) {
			if (context == ParticleSpawnContext.GUI_ACTION_SLOT) {
				spawnCount = 1;
			} else {
				return List.of();
			}
		}

		float count = (float) ((((float) spawnCount) * context.getCountCoefficient()) * InventoryParticlesConfig.getInstance().getCoefficientsConfig().getGlobalConfig().getCountCoefficient());
		int countOfParticles = count > 0.0F && count < 1.0F ? 1 : (int) count;
		if (countOfParticles <= 0) {
			return List.of();
		}

		IResolvedSpawnArea area = this.spawnArea == null ? null : this.spawnArea.resolve(context.getStack());
		List<InventoryParticle> particles = new ArrayList<>();
		for (int i = 0; i < countOfParticles; i++) {
			InventoryParticle particle = this.function.apply(context);
			consumer.accept(particle);

			this.offsetParticlePos(particle, area);
			this.setParticleColorController(particle, context);

			particles.add(particle);
		}

		return particles;
	}

	private void setParticleColorController(InventoryParticle particle, ParticleSpawnContext context) {
		ItemStack currentItem = context.getStack();
		IColorProvider type = this.colorType.copy();
		type.compile(currentItem, particle.getRandom());
		particle.setColorController(new ColorController<>(type));
	}

	private void offsetParticlePos(InventoryParticle particle, @Nullable IResolvedSpawnArea area) {
		IParticleSpawnPos particleSpawnPos = area == null ? null : area.getRandomPos(particle.getRandom());
		particle.setX(particle.getX() - 8D);
		particle.setY(particle.getY() - 8D);
		if (particleSpawnPos != null) {
			particle.setX(particle.getX() + particleSpawnPos.getDetailedX() - (particle.getWidth() / 2));
			particle.setY(particle.getY() + particleSpawnPos.getDetailedY() - (particle.getHeight() / 2));
		}
		particle.setLastX(particle.getX());
		particle.setLastY(particle.getY());
	}
}
