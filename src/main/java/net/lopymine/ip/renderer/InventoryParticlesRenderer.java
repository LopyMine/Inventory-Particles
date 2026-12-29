package net.lopymine.ip.renderer;

import java.util.*;
import lombok.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.config.InventoryParticlesConfig;
import net.lopymine.ip.config.sub.*;
import net.lopymine.ip.element.mod.*;
import net.lopymine.ip.element.mod.spawner.*;
import net.lopymine.ip.element.mod.spawner.context.ParticleSpawnContext;
import net.lopymine.ip.utils.NativeImageUtils;
import net.lopymine.mossylib.logger.MossyLogger;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.*;

@Getter
@Setter
public class InventoryParticlesRenderer extends AbstractInventoryElementsRenderer<InventoryParticle> {

	private static final InventoryParticlesRenderer INSTANCE = new InventoryParticlesRenderer();

	private final MovingItems movingItems = new MovingItems();

	private InventoryCursor cursor = new InventoryCursor();

	private InventoryParticlesRenderer() { }

	public static InventoryParticlesRenderer getInstance() {
		return INSTANCE;
	}

	@Override
	protected MossyLogger getLogger() {
		return InventoryParticles.LOGGER;
	}

	@Override
	protected String getModName() {
		return InventoryParticles.MOD_NAME;
	}

	public void init() {
		this.movingItems.clear();
		this.cursor = new InventoryCursor();
		//? if >=26.4 {
		double mouseX = Minecraft.getInstance().mouseHandler.getScaledXPos(Minecraft.getInstance().getWindow());
		double mouseY = Minecraft.getInstance().mouseHandler.getScaledYPos(Minecraft.getInstance().getWindow());
		//?} else {
		/*double mouseX = Minecraft.getInstance().mouseHandler.xpos() * Minecraft.getInstance().getWindow().getGuiScaledWidth() / Minecraft.getInstance().getWindow().getScreenWidth();
		double mouseY = Minecraft.getInstance().mouseHandler.ypos() * Minecraft.getInstance().getWindow().getGuiScaledHeight() / Minecraft.getInstance().getWindow().getScreenHeight();
		*///?}

		this.cursor.setMouseX(mouseX);
		this.cursor.setX(mouseX);
		this.cursor.setLastX(mouseX);

		this.cursor.setMouseY(mouseY);
		this.cursor.setY(mouseY);
		this.cursor.setLastY(mouseY);

		super.init();
	}

	@Override
	protected void renderElements(GuiGraphicsExtractor context, float tickProgress) {
		for (InventoryParticle particle : this.getScreenElements()) {
			if (particle == null) {
				continue;
			}
			particle.render(context, this.cursor, tickProgress, this.isStoppedTicking());
			if (particle.isHovered()) {
				this.setHoveredElement(particle);
			}
		}
		OptimizedDrawer.endDrawing();
	}

	public void tick(@Nullable AbstractContainerMenu handler, @Nullable Integer inventoryX, @Nullable Integer inventoryY) {
		if (!this.shouldTick()){
			return;
		}

		this.runSoft(() -> {
			this.cursor.tick();

			InventoryParticleConfig config = InventoryParticlesConfig.getInstance().getParticleConfig();
			if (config.isGuiSlotsSpawnEnabled() && inventoryX != null && inventoryY != null && handler != null) {
				this.spawnAllSlotsParticles(handler, inventoryX, inventoryY);
			}
			if (config.isHoveredSlotSpawnEnabled() && inventoryX != null && inventoryY != null) {
				this.spawnHoveredSlotParticles(inventoryX, inventoryY);
			}
			if (config.isCursorSpawnEnabled()) {
				this.spawnCursorParticles();
			}
			this.movingItems.tick((movingItem) -> {
				if (config.isGuiActionsSpawnEnabled() && config.isGuiActionMovingItemsSpawnEnabled()) {
					this.spawnMovingItemParticles(movingItem);
				}
			});

			this.pushPendingElements();
			this.tickElements();
		}, "ticking_inventory_particles");
	}

	private void spawnHoveredSlotParticles(int inventoryX, int inventoryY) {
		Slot hoveredSlot = this.cursor.getHoveredSlot();
		if (hoveredSlot == null) {
			return;
		}
		ItemStack stack = hoveredSlot.getItem();
		if (stack.isEmpty() || this.getWhitelists().getHoveredSlotConfig().cannotProcess(stack.getItem())) {
			return;
		}
		List<IParticleSpawner> spawners = StackSpawnersResolver.resolve(stack);
		if (spawners.isEmpty()) {
			return;
		}
		ParticleSpawnContext context = ParticleSpawnContext.hoveredSlot(hoveredSlot, inventoryX, inventoryY);
		for (IParticleSpawner spawner : spawners) {
			for (InventoryParticle particle : spawner.tickAndSpawn(context)) {
				this.addPendingElement(particle);
			}
		}
	}

	private void spawnAllSlotsParticles(AbstractContainerMenu handler, int inventoryX, int inventoryY) {
		for (Slot slot : handler.slots) {
			if (this.cursor.getHoveredSlot() != null && this.cursor.getHoveredSlot().index == slot.index) {
				continue;
			}
			ItemStack stack = slot.getItem();
			if (stack.isEmpty() || this.getWhitelists().getGuiSlotsConfig().cannotProcess(stack.getItem())) {
				continue;
			}
			List<IParticleSpawner> particleSpawners = StackSpawnersResolver.resolve(stack);
			if (particleSpawners.isEmpty()) {
				continue;
			}
			ParticleSpawnContext context = ParticleSpawnContext.slots(slot, inventoryX, inventoryY);
			for (IParticleSpawner spawner : particleSpawners) {
				for (InventoryParticle particle : spawner.tickAndSpawn(context)) {
					this.addPendingElement(particle);
				}
			}
		}
	}

	private void spawnCursorParticles() {
		ItemStack stack = this.cursor.getCurrentStack();
		if (stack.isEmpty() || this.getWhitelists().getCursorConfig().cannotProcess(stack.getItem())) {
			return;
		}
		List<InventoryParticle> particles = new ArrayList<>();
		for (IParticleSpawner spawner : StackSpawnersResolver.resolve(stack)) {
			particles.addAll(spawner.tickAndSpawn(ParticleSpawnContext.cursor(this.cursor)));
			particles.addAll(spawner.spawnFromCursor(this.cursor));
		}
		particles.forEach(this::addPendingElement);
	}

	private void spawnMovingItemParticles(InventoryCursor movingItem) {
		ItemStack stack = movingItem.getCurrentStack();
		if (stack.isEmpty() || this.getWhitelists().getGuiActionConfig().cannotProcess(stack.getItem())) {
			return;
		}
		for (IParticleSpawner spawner : StackSpawnersResolver.resolve(stack)) {
			spawner.tickAndSpawn(ParticleSpawnContext.cursor(movingItem)).forEach(this::addPendingElement);
			spawner.spawnFromCursor(movingItem).forEach(this::addPendingElement);
		}
	}

	private InventoryParticlesItemWhitelistsConfig getWhitelists() {
		return InventoryParticlesConfig.getInstance().getWhitelistsConfig();
	}

	public void onGuiAction(Slot slot, ItemStack stack, int inventoryX, int inventoryY) {
		if (stack.isEmpty() && !slot.hasItem()){
			return;
		}
		if (this.getWhitelists().getGuiActionConfig().cannotProcess((stack.isEmpty() ? slot.getItem() : stack).getItem())) {
			return;
		}
		int chanceOfSpawn = 100 - (int) Math.ceil(InventoryParticlesConfig.getInstance().getCoefficientsConfig().getGuiActionConfig().getCooldownCoefficient());
		int r = this.getRandom().nextIntBetweenInclusive(0, 100);
		if (r < chanceOfSpawn) {
			return;
		}
		this.runSoft(() -> {
			ItemStack actionStack = stack.isEmpty() ? slot.getItem() : stack;
			List<IParticleSpawner> spawners = StackSpawnersResolver.resolve(actionStack);
			if (spawners.isEmpty()) {
				return;
			}
			ParticleSpawnContext context = ParticleSpawnContext.guiActionSlot(slot, inventoryX, inventoryY);
			context.setStack(actionStack);
			for (IParticleSpawner spawner : spawners) {
				for (InventoryParticle particle : spawner.spawn(context)) {
					this.addPendingElement(particle);
				}
			}
		}, "put_in_slot");
	}
}
