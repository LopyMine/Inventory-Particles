package net.lopymine.ip.editor.field;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.i2o.Integer2DynamicParticleSize;
import net.lopymine.ip.config.misc.CachedItem;
import net.lopymine.ip.config.particle.*;
import net.lopymine.ip.config.range.*;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.EditorSpriteSources.Source;
import net.lopymine.ip.editor.EditorSpriteSources.Workspace;
import net.lopymine.ip.editor.field.FieldValues.Variant;
import net.lopymine.ip.editor.nbt.EditorSamples;
import net.lopymine.ip.editor.screen.*;
import net.lopymine.ip.editor.screen.SpriteGridWidget.SpriteChoice;
import net.lopymine.ip.element.mod.spawner.ParticleSpawnAreaId;
import net.lopymine.ip.element.size.*;
import net.lopymine.ip.element.texture.*;
import net.lopymine.ip.utils.ItemStackUtils;
import net.lopymine.mossylib.utils.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class ConfigFieldsBuilder {

	private static final Map<String, String> ROOT_KEYS = Map.of(
			"lifeTimeTicks", "life_time",
			"animationType", "animation_type",
			"animationSpeed", "animation_speed",
			"size", "size",
			"textures", "textures",
			"holders", "holders",
			"physics", "physics"
	);

	private static final Map<ParticleHolder, Item> LAST_ITEMS = new WeakHashMap<>();

	private final FieldsPanelWidget panel;
	private final Runnable onChange;
	private final Runnable rebuild;
	@Nullable
	private final EditedConfig edited;
	@Nullable
	private final String lockedItemId;

	private final List<FieldRowWidget> rows = new ArrayList<>();
	private final Map<FieldRowWidget, Runnable> defaultResets = new IdentityHashMap<>();
	private final Map<FieldRowWidget, Runnable> originalResets = new IdentityHashMap<>();
	private final List<GroupRowWidget> objectGroups = new ArrayList<>();

	@Nullable
	private ParticleHolder currentHolder;

	public ConfigFieldsBuilder(FieldsPanelWidget panel, Runnable onChange, Runnable rebuild, @Nullable EditedConfig edited, @Nullable String lockedItemId) {
		this.panel = panel;
		this.onChange = onChange;
		this.rebuild = rebuild;
		this.edited = edited;
		this.lockedItemId = lockedItemId;
	}

	public List<FieldRowWidget> build(ParticleConfig config) {
		this.rows.clear();
		this.defaultResets.clear();
		this.originalResets.clear();
		this.objectGroups.clear();

		this.walkObject(config, null, 0, "", new Scope(null, false));
		this.addGroupResets();

		return List.copyOf(this.rows);
	}

	private void walkObject(Object object, @Nullable GroupRowWidget group, int indent, String path, Scope scope) {
		ParticleHolder previousHolder = this.currentHolder;
		if (object instanceof ParticleHolder holder) {
			this.currentHolder = holder;
		}
		for (Field field : getOrderedFields(object.getClass())) {
			String name = field.getName();
			if (name.equals("copyVisualFrom")) {
				continue;
			}

			FieldAccess access = field.getType() == Optional.class ? FieldAccess.ofOptional(object, field) : FieldAccess.of(object, field);
			String fieldPath = path.isEmpty() ? name : "%s.%s".formatted(path, name);
			Scope fieldScope = indent == 0 ? new Scope(ROOT_KEYS.get(name), scope.locked()) : scope;

			this.addField(access, group, indent, fieldPath, fieldScope, getLabel(name));
			if (object instanceof ParticleHolder holder && name.equals("nbtCondition")) {
				this.addNbtAction(holder, fieldPath, fieldScope);
			}
		}
		this.currentHolder = previousHolder;
	}

	private static List<Field> getOrderedFields(Class<?> type) {
		List<Field> fields = FieldAccess.getFields(type);
		if (type != ParticleHolder.class) {
			return fields;
		}
		List<String> order = List.of("name", "itemOrTag", "spawnArea", "spawnCount", "spawnFrequency", "speedCoefficient", "color", "match", "nbtCondition");
		List<Field> ordered = new ArrayList<>(fields);
		ordered.sort(Comparator.comparingInt((field) -> {
			int index = order.indexOf(field.getName());
			return index == -1 ? order.size() : index;
		}));
		return ordered;
	}

	private void addField(FieldAccess access, @Nullable GroupRowWidget group, int indent, String path, Scope scope, Component label) {
		Class<?> type = access.type();
		Object value = access.get();

		if (FieldValues.isBoolean(type)) {
			this.addValueRow(this.createBooleanRow(access, group, indent, label), access, scope, path);
			return;
		}

		if (type.isEnum()) {
			this.addValueRow(this.createEnumRow(access, group, indent, label), access, scope, path);
			return;
		}

		if (type == IntegerRange.class || type == DoubleRange.class) {
			if (value == null) {
				return;
			}
			this.addValueRow(this.createRangeRow(value, group, indent, label), access, scope, path);
			return;
		}

		if (type == Either.class) {
			this.addItemOrTag(access, group, indent, path, scope, label);
			return;
		}

		if (type == DynamicSizeInterpolation.class) {
			this.addValueRow(this.createInterpolationRow(access, group, indent, label, path.contains(".sizes[")), access, scope, path);
			return;
		}

		if (type == ParticleSpawnAreaId.class) {
			TextRowWidget row = new TextRowWidget(indent, group, label, access, this.onChange);
			if (!this.isDisabled(scope)) {
				row.addAction(FieldAction.pickSpawnArea(() -> this.openSpawnAreaPicker(access)));
			}
			this.addValueRow(row, access, scope, path);
			return;
		}

		if (FieldValues.isText(type)) {
			this.addValueRow(new TextRowWidget(indent, group, label, access, this.onChange), access, scope, path);
			return;
		}

		if (Collection.class.isAssignableFrom(type)) {
			this.addCollection(access, group, indent, path, scope, label);
			return;
		}

		if (value == null) {
			return;
		}

		if (value instanceof DynamicSizesWithInterpolation size) {
			this.addSize(access, size, group, indent, path, scope, label);
			return;
		}

		if (FieldValues.isVariantOnly(value.getClass())) {
			FieldRowWidget row = this.createVariantRow(access, group, indent, label);
			if (row != null) {
				this.addRow(row, scope);
			}
			return;
		}

		if (!FieldValues.getVariants(value.getClass()).isEmpty()) {
			this.addVariant(access, group, indent, path, scope, label);
			return;
		}

		if (!hasCodec(value.getClass())) {
			return;
		}

		GroupRowWidget nested = this.createGroup(group, indent, label, path, scope);
		nested.addAction(this.createFieldAction(scope));
		this.addRow(nested, scope);
		this.objectGroups.add(nested);
		this.walkObject(value, nested, indent + 1, path, scope);
	}

	private void addCollection(FieldAccess access, @Nullable GroupRowWidget group, int indent, String path, Scope scope, Component label) {
		Object value = access.get();
		if (!(value instanceof Collection<?> collection)) {
			return;
		}

		Class<?> elementType = access.elementType();
		List<Object> elements = new ArrayList<>(collection);
		if (Set.class.isAssignableFrom(access.type())) {
			FieldPath.sort(elements);
		}

		Runnable sync = () -> {
			applyCollection(access, elements);
			this.onChange.run();
		};

		GroupRowWidget listGroup = this.createGroup(group, indent, label, path, scope);
		listGroup.addAction(this.createFieldAction(scope));
		if (elementType != null && !this.isDisabled(scope)) {
			listGroup.addPermanentAction(FieldAction.add(() -> {
				Object created = createInstance(elementType);
				if (created == null) {
					return;
				}
				elements.add(created);
				sync.run();
				this.panel.toggleGroup(path, true);
				this.rebuild.run();
			}));
		}
		if (elementType != null && ITexture.class.isAssignableFrom(elementType) && !this.isDisabled(scope)) {
			listGroup.addPermanentAction(FieldAction.pickTextures(() -> this.openSpritePicker(null, true, (choices) -> {
				for (SpriteChoice choice : choices) {
					elements.add(new AtlasTexture(choice.sprite(), choice.atlas()));
				}
				sync.run();
				this.panel.toggleGroup(path, true);
			})));
		}
		this.addRow(listGroup, scope);

		for (int i = 0; i < elements.size(); i++) {
			Object element = elements.get(i);
			if (element == null) {
				continue;
			}

			int index = i;
			String elementPath = "%s[%s]".formatted(path, i);
			FieldAccess elementAccess = FieldAccess.ofElement(elements, i, element.getClass(), sync);
			Scope elementScope = scope.withLocked(scope.locked() || this.isLockedHolder(path, element));

			if (FieldValues.isText(element.getClass())) {
				this.addRow(new TextRowWidget(indent + 1, listGroup, Component.literal("[%s]".formatted(i)), elementAccess, this.onChange), elementScope);
				continue;
			}

			GroupRowWidget elementGroup = this.createGroup(listGroup, indent + 1, Component.literal("[%s]".formatted(i)), elementPath, elementScope);
			elementGroup.setIcon(createIcon(element));
			if (element instanceof ParticleHolder holder) {
				holder.getItemOrTag().ifRight((tag) -> EditorSamples.prefill(holder, tag, EditorItems.getTagStacks(tag)));
				elementGroup.setSamplesHolder(holder);
				elementGroup.addAction(FieldAction.pickSamples(() -> ItemSelectionScreen.openSamples(holder, this.getItemsIndex())));
			}
			if (!this.isDisabled(elementScope)) {
				this.addTexturePickAction(elementGroup, element, sync);

				elementGroup.addAction(FieldAction.duplicate(() -> {
					Object copy = copyElement(element);
					if (copy == null) {
						return;
					}
					elements.add(index + 1, copy);
					sync.run();
					this.rebuild.run();
				}));

				elementGroup.addAction(FieldAction.delete(() -> {
					elements.remove(index);
					sync.run();
					this.rebuild.run();
				}));
			}
			this.addRow(elementGroup, elementScope);

			FieldRowWidget variantRow = this.createVariantRow(elementAccess, elementGroup, indent + 2, getLabel("variant"));
			if (variantRow != null) {
				this.addRow(variantRow, elementScope);
			}

			this.walkObject(element, elementGroup, indent + 2, elementPath, elementScope);
		}
	}

	private void addNbtAction(ParticleHolder holder, String path, Scope scope) {
		boolean editable = !this.isDisabled(scope);
		for (FieldRowWidget row : this.rows) {
			if (row instanceof GroupRowWidget group && group.getKey().equals(path)) {
				group.addPermanentAction(FieldAction.editNbt(() -> ScreenUtils.set(new NbtConditionsScreen(ScreenUtils.current(), holder, editable, this.onChange))));
				return;
			}
		}
	}

	private void addTexturePickAction(GroupRowWidget elementGroup, Object element, Runnable sync) {
		if (element instanceof AtlasTexture texture) {
			elementGroup.addAction(FieldAction.pickTexture(() -> this.openSpritePicker(SpriteChoice.of(texture.getSprite(), texture.getAtlas()), false, (choices) -> {
				SpriteChoice choice = choices.get(0);
				texture.setSprite(choice.sprite());
				texture.setAtlas(choice.atlas());
				texture.clear();
				sync.run();
			})));
			return;
		}
		if (element instanceof ItemTexture texture) {
			elementGroup.addAction(FieldAction.pickItem(() -> this.openItemPicker(texture.getCachedItem().getItem(), (item) -> {
				texture.setCachedItem(new CachedItem(item));
				texture.clear();
				sync.run();
			})));
		}
	}

	private void addItemOrTag(FieldAccess access, @Nullable GroupRowWidget group, int indent, String path, Scope scope, Component label) {
		Either<CachedItem, Identifier> value = getItemOrTag(access);
		if (value == null) {
			return;
		}

		GroupRowWidget itemGroup = this.createGroup(group, indent, label, path, scope);
		itemGroup.addAction(this.createFieldAction(scope));
		this.addWholeResets(itemGroup, access, path, scope);
		this.addRow(itemGroup, scope);

		int itemMode = 0;
		int tagMode = 1;
		int anyMode = 2;
		ParticleHolder holder = this.currentHolder;
		int mode = value.map((cachedItem) -> cachedItem.isAny() ? anyMode : itemMode, (tag) -> tagMode);

		List<CycleRowWidget.Option> options = List.of(
				new CycleRowWidget.Option(getLabel("item"), InventoryParticles.text("editor.field.item.description").withStyle(ChatFormatting.GRAY), () -> this.setItemOrTagMode(access, itemMode, holder)),
				new CycleRowWidget.Option(getLabel("tag"), InventoryParticles.text("editor.field.tag.description").withStyle(ChatFormatting.GRAY), () -> this.setItemOrTagMode(access, tagMode, holder)),
				new CycleRowWidget.Option(getLabel("any"), InventoryParticles.text("editor.field.any.description").withStyle(ChatFormatting.GRAY), () -> this.setItemOrTagMode(access, anyMode, holder), () -> getAnyDetails(holder))
		);
		this.addRow(new CycleRowWidget(indent + 1, itemGroup, getLabel("variant"), options, mode, this.onChange), scope);

		if (mode == itemMode) {
			TextRowWidget row = new TextRowWidget(indent + 1, itemGroup, getLabel("item"), itemAccess(access), this.onChange);
			if (!this.isDisabled(scope)) {
				row.addAction(FieldAction.pickItem(() -> this.openItemPicker(value.left().map(CachedItem::getItem).orElse(null), (item) -> {
					access.set(Either.left(new CachedItem(item)));
					this.onChange.run();
				})));
			}
			this.addRow(row, scope);
		} else if (mode == tagMode) {
			TextRowWidget row = new TextRowWidget(indent + 1, itemGroup, getLabel("tag"), tagAccess(access), this.onChange);
			if (!this.isDisabled(scope)) {
				row.addAction(FieldAction.pickTag(() -> this.openTagPicker(value.right().orElse(null), this.getFilterItem(holder), (tag) -> {
					access.set(Either.right(tag));
					this.onChange.run();
				})));
			}
			this.addRow(row, scope);
		}
	}

	@Nullable
	private Item getFilterItem(@Nullable ParticleHolder holder) {
		if (holder == null) {
			return null;
		}
		ItemStack sample = EditorSamples.get(holder);
		return sample != null ? sample.getItem() : LAST_ITEMS.get(holder);
	}

	private void openTagPicker(@Nullable Identifier initial, @Nullable Item filterItem, Consumer<Identifier> onPick) {
		Screen parent = ScreenUtils.current();
		ScreenUtils.set(new TagSelectionScreen(parent, initial, filterItem, (tag) -> {
			onPick.accept(tag);
			ScreenUtils.set(parent);
		}));
	}

	private void setItemOrTagMode(FieldAccess access, int mode, @Nullable ParticleHolder holder) {
		Either<CachedItem, Identifier> value = getItemOrTag(access);
		if (value == null) {
			return;
		}

		int itemMode = 0;
		int tagMode = 1;
		Item item = value.left().filter((cachedItem) -> !cachedItem.isAny() && !EditorItems.isNothing(cachedItem) && !EditorItems.isUnknown(cachedItem)).map(CachedItem::getItem).orElse(null);
		if (item != null && holder != null) {
			LAST_ITEMS.put(holder, item);
		}

		if (mode == itemMode) {
			Item lastItem = holder == null ? null : LAST_ITEMS.get(holder);
			List<Item> tagItems = value.right().map(EditorItems::getTagItems).orElse(List.of());
			access.set(Either.left(new CachedItem(!tagItems.isEmpty() ? tagItems.get(0) : lastItem != null ? lastItem : Items.STONE)));
		} else if (mode == tagMode) {
			Identifier tag = item == null ? null : EditorItems.findNarrowestTag(item);
			access.set(Either.right(tag != null ? tag : InventoryParticles.parseId("minecraft:logs")));
		} else {
			if (holder != null) {
				List<ItemStack> stacks = value.map((cachedItem) -> item == null ? List.<ItemStack>of() : List.of(ItemStackUtils.create(item)), EditorItems::getTagStacks);
				EditorSamples.prefill(holder, CachedItem.ANY_ID, stacks);
			}
			access.set(Either.left(CachedItem.any()));
		}
		this.rebuild.run();
	}

	private static List<Component> getAnyDetails(@Nullable ParticleHolder holder) {
		if (holder == null || !holder.getNbtCondition().isEmpty()) {
			return List.of();
		}
		return List.of(InventoryParticles.text("editor.field.any.no_conditions").withStyle(ChatFormatting.RED));
	}

	@Nullable
	@SuppressWarnings("unchecked")
	private static Either<CachedItem, Identifier> getItemOrTag(FieldAccess access) {
		return access.get() instanceof Either<?, ?> either ? (Either<CachedItem, Identifier>) either : null;
	}

	private static FieldAccess itemAccess(FieldAccess access) {
		return new FieldAccess() {
			@Override
			public String name() {
				return access.name();
			}

			@Override
			public Class<?> type() {
				return CachedItem.class;
			}

			@Override
			@Nullable
			public Object get() {
				Either<CachedItem, Identifier> value = getItemOrTag(access);
				return value == null ? null : value.left().orElse(null);
			}

			@Override
			public void set(@Nullable Object value) {
				if (value instanceof CachedItem cachedItem) {
					access.set(Either.left(cachedItem));
				}
			}
		};
	}

	private static FieldAccess tagAccess(FieldAccess access) {
		return new FieldAccess() {
			@Override
			public String name() {
				return access.name();
			}

			@Override
			public Class<?> type() {
				return Identifier.class;
			}

			@Override
			@Nullable
			public Object get() {
				Either<CachedItem, Identifier> value = getItemOrTag(access);
				return value == null ? null : value.right().orElse(null);
			}

			@Override
			public void set(@Nullable Object value) {
				if (value instanceof Identifier tag) {
					access.set(Either.right(tag));
				}
			}
		};
	}

	private FieldRowWidget createInterpolationRow(FieldAccess access, @Nullable GroupRowWidget group, int indent, Component label, boolean keyframe) {
		String currentId = access.get() instanceof DynamicSizeInterpolation interpolation ? interpolation.getId() : "";
		Component description = InventoryParticles.text(keyframe ? "editor.field.interpolation.keyframe.description" : "editor.field.interpolation.group.description").withStyle(ChatFormatting.GRAY);

		List<DynamicSizeInterpolation> values = new ArrayList<>();
		values.add(DynamicSizeInterpolation.NO_INTERPOLATION);
		values.addAll(DynamicSizeInterpolation.getRegistered());

		int index = 0;
		List<CycleRowWidget.Option> options = new ArrayList<>();
		for (int i = 0; i < values.size(); i++) {
			DynamicSizeInterpolation value = values.get(i);
			if (value.getId().equals(currentId)) {
				index = i;
			}
			Component title = value == DynamicSizeInterpolation.NO_INTERPOLATION
					? InventoryParticles.text(keyframe ? "editor.field.interpolation.inherit" : "editor.field.interpolation.none")
					: Component.literal(value.getId());
			options.add(new CycleRowWidget.Option(title, description, () -> access.set(value)));
		}

		return new CycleRowWidget(indent, group, label, options, index, this.onChange);
	}

	private void openSpawnAreaPicker(FieldAccess access) {
		SpriteChoice initial = access.get() instanceof ParticleSpawnAreaId spawnArea ? new SpriteChoice(spawnArea.getId(), EditorSpriteSources.SPAWN_AREAS_ID) : null;
		Screen parent = ScreenUtils.current();
		PackEditSession session = this.edited == null ? null : this.edited.getSession();
		EditorPackResources resources = session == null ? null : session.getResources();
		Workspace workspace = this.createWorkspace(session, ParticlesPackLayout::spawnAreasFolder, "editor.spawn_areas.open_folder.tooltip", () -> EditorSpriteSources.createSpawnAreas(resources));
		ScreenUtils.set(new SpriteSelectionScreen(parent, InventoryParticles.text("editor.spawn_areas.title"), EditorSpriteSources.createSpawnAreas(resources), workspace, initial, false, (choices) -> {
			access.set(new ParticleSpawnAreaId(choices.get(0).sprite()));
			this.onChange.run();
			ScreenUtils.set(parent);
		}));
	}

	@Nullable
	private Workspace createWorkspace(@Nullable PackEditSession session, Function<String, String> folder, String descriptionKey, Supplier<List<Source>> sources) {
		if (session == null) {
			return null;
		}
		String path = folder.apply(session.getNamespace());
		return new Workspace(
				InventoryParticles.text(descriptionKey, path),
				() -> session.openWorkFolder(path),
				() -> session.reloadResources().thenApply((ignored) -> sources.get())
		);
	}

	private void addWholeResets(FieldRowWidget row, FieldAccess access, String path, Scope scope) {
		if (this.isDisabled(scope)) {
			return;
		}
		this.addReset(row, this.originalResets, this.createReset(access, () -> this.edited == null ? null : this.edited.getOriginalValue(path)), FieldAction::resetOriginal);
		this.addReset(row, this.defaultResets, this.createReset(access, access::defaultValue), FieldAction::resetDefault);
	}

	@Nullable
	private Supplier<List<Component>> createColorDetails(Variant variant) {
		ParticleHolder holder = this.currentHolder;
		if (holder == null || !variant.name().equals("nbt_color") && !variant.name().equals("nbt_list_color")) {
			return null;
		}
		boolean list = variant.name().equals("nbt_list_color");
		return () -> EditorColors.getNbtColorsTooltip(holder, list);
	}

	private void openSpritePicker(@Nullable SpriteChoice initial, boolean multiple, Consumer<List<SpriteChoice>> onPick) {
		Screen parent = ScreenUtils.current();
		PackEditSession session = this.edited == null ? null : this.edited.getSession();
		EditorPackResources resources = session == null ? null : session.getResources();
		Workspace workspace = this.createWorkspace(session, ParticlesPackLayout::particleTexturesFolder, "editor.sprites.open_folder.tooltip", () -> EditorSpriteSources.create(resources));
		ScreenUtils.set(new SpriteSelectionScreen(parent, InventoryParticles.text("editor.sprites.title"), EditorSpriteSources.create(resources), workspace, initial, multiple, (choices) -> {
			onPick.accept(choices);
			ScreenUtils.set(parent);
		}));
	}

	private void openItemPicker(@Nullable Item initial, Consumer<Item> onPick) {
		Screen parent = ScreenUtils.current();
		ItemSelectionScreen screen = new ItemSelectionScreen(parent, InventoryParticles.text("editor.items.select_one"), this.getItemsIndex(), false, false, (item) -> {
			onPick.accept(item);
			ScreenUtils.set(parent);
		});
		screen.setInitialItem(initial);
		ScreenUtils.set(screen);
	}

	private EditorItemsIndex getItemsIndex() {
		return this.edited == null ? EditorItemsIndex.create() : this.edited.getSession().getItemsIndex();
	}

	@Nullable
	private static GroupRowWidget.RowIcon createIcon(Object element) {
		if (element instanceof ParticleHolder holder) {
			return GroupRowWidget.itemIcon(holder);
		}
		if (element instanceof ITexture texture) {
			return GroupRowWidget.textureIcon(texture);
		}
		return null;
	}

	private boolean isLockedHolder(String path, Object element) {
		String holdersPath = "holders";
		if (this.lockedItemId == null || !path.equals(holdersPath) || !(element instanceof ParticleHolder holder)) {
			return false;
		}
		return !holder.getItemOrTag().left()
				.map((cachedItem) -> cachedItem.getId().toString().equals(this.lockedItemId))
				.orElse(false);
	}

	private void addSize(FieldAccess access, DynamicSizesWithInterpolation size, @Nullable GroupRowWidget group, int indent, String path, Scope scope, Component label) {
		GroupRowWidget sizeGroup = this.createGroup(group, indent, label, path, scope);
		sizeGroup.addAction(this.createFieldAction(scope));
		this.addRow(sizeGroup, scope);
		this.objectGroups.add(sizeGroup);

		StaticSize staticSize = size.toStatic();
		List<CycleRowWidget.Option> options = List.of(
				new CycleRowWidget.Option(getLabel("static_size"), null, () -> this.setSizeMode(access, size, true)),
				new CycleRowWidget.Option(getLabel("dynamic_size"), null, () -> this.setSizeMode(access, size, false))
		);
		this.addRow(new CycleRowWidget(indent + 1, sizeGroup, getLabel("variant"), options, staticSize == null ? 1 : 0, this.onChange), scope);

		if (staticSize == null) {
			this.walkObject(size, sizeGroup, indent + 1, path, scope);
			return;
		}

		DynamicSize value = size.getSizes().get(0).getObject();
		for (Field field : FieldAccess.getFields(DynamicSize.class)) {
			if (field.getName().equals("interpolation")) {
				continue;
			}
			this.addField(FieldAccess.of(value, field), sizeGroup, indent + 1, "%s.sizes[0].object.%s".formatted(path, field.getName()), scope, getLabel(field.getName()));
		}
	}

	private void setSizeMode(FieldAccess access, DynamicSizesWithInterpolation size, boolean toStatic) {
		StaticSize staticSize = size.toStatic();
		if (toStatic == (staticSize != null)) {
			return;
		}

		if (toStatic) {
			DynamicSize first = size.getSizes().isEmpty() ? new DynamicSize() : size.getSizes().get(0).getObject();
			access.set(DynamicSizesWithInterpolation.fromStatic(new StaticSize(first.getWidth(), first.getHeight())));
		} else {
			DynamicSize first = new DynamicSize(staticSize.getWidth(), staticSize.getHeight());
			List<Integer2DynamicParticleSize> sizes = new ArrayList<>(List.of(new Integer2DynamicParticleSize(0, first)));
			access.set(new DynamicSizesWithInterpolation(sizes, DynamicSizeInterpolation.LINEAR_INTERPOLATION));
		}

		this.rebuild.run();
	}

	private void addVariant(FieldAccess access, @Nullable GroupRowWidget group, int indent, String path, Scope scope, Component label) {
		Object value = access.get();
		if (value == null) {
			return;
		}

		GroupRowWidget variantGroup = this.createGroup(group, indent, label, path, scope);
		variantGroup.addAction(this.createFieldAction(scope));
		this.addWholeResets(variantGroup, access, path, scope);
		this.addRow(variantGroup, scope);

		FieldRowWidget variantRow = this.createVariantRow(access, variantGroup, indent + 1, getLabel("variant"));
		if (variantRow != null) {
			this.addRow(variantRow, scope);
		}

		this.walkObject(value, variantGroup, indent + 1, path, scope);
	}

	@Nullable
	private FieldRowWidget createVariantRow(FieldAccess access, @Nullable GroupRowWidget group, int indent, Component label) {
		Object value = access.get();
		if (value == null) {
			return null;
		}

		List<Variant> variants = FieldValues.getVariants(value.getClass());
		if (variants.isEmpty()) {
			return null;
		}

		int index = 0;
		List<CycleRowWidget.Option> options = new ArrayList<>();
		for (int i = 0; i < variants.size(); i++) {
			Variant variant = variants.get(i);
			if (variant.type().isInstance(value)) {
				index = i;
			}
			options.add(new CycleRowWidget.Option(getLabel(variant.name()), null, () -> {
				if (variant.type().isInstance(access.get())) {
					return;
				}
				access.set(variant.factory().create());
				this.rebuild.run();
			}, this.createColorDetails(variant)));
		}

		return new CycleRowWidget(indent, group, label, options, index, this.onChange);
	}

	private FieldRowWidget createBooleanRow(FieldAccess access, @Nullable GroupRowWidget group, int indent, Component label) {
		boolean current = Boolean.TRUE.equals(access.get());
		List<CycleRowWidget.Option> options = List.of(
				new CycleRowWidget.Option(InventoryParticles.text("editor.field.boolean.false"), null, () -> access.set(false)),
				new CycleRowWidget.Option(InventoryParticles.text("editor.field.boolean.true"), null, () -> access.set(true))
		);
		return new CycleRowWidget(indent, group, label, options, current ? 1 : 0, this.onChange);
	}

	private FieldRowWidget createEnumRow(FieldAccess access, @Nullable GroupRowWidget group, int indent, Component label) {
		Object[] constants = access.type().getEnumConstants();
		Object current = access.get();

		int index = 0;
		List<CycleRowWidget.Option> options = new ArrayList<>();
		for (int i = 0; i < constants.length; i++) {
			Object constant = constants[i];
			if (constant.equals(current)) {
				index = i;
			}
			options.add(new CycleRowWidget.Option(Component.literal(constant.toString().toLowerCase(Locale.ROOT)), null, () -> access.set(constant)));
		}

		return new CycleRowWidget(indent, group, label, options, index, this.onChange);
	}

	private FieldRowWidget createRangeRow(Object range, @Nullable GroupRowWidget group, int indent, Component label) {
		List<Field> fields = FieldAccess.getFields(range.getClass());
		FieldAccess min = FieldAccess.of(range, fields.get(0));
		FieldAccess max = FieldAccess.of(range, fields.get(1));
		return new RangeRowWidget(indent, group, label, min, max, this.onChange);
	}

	private GroupRowWidget createGroup(@Nullable GroupRowWidget group, int indent, Component label, String path, Scope scope) {
		boolean expanded = this.isDisabled(scope) ? this.panel.isExpanded(path) : !this.panel.isCollapsed(path);
		GroupRowWidget row = new GroupRowWidget(indent, group, label, path, expanded);
		row.setExpandAction(() -> {
			this.panel.toggleGroup(path, row.isExpanded());
			this.panel.layoutRows();
		});
		return row;
	}

	private void addRow(FieldRowWidget row, Scope scope) {
		row.setInherited(this.isInherited(scope.inheritedKey()));
		row.setLocked(scope.locked());
		this.rows.add(row);
	}

	private void addValueRow(FieldRowWidget row, FieldAccess access, Scope scope, String path) {
		row.addAction(this.createFieldAction(scope));
		this.addRow(row, scope);

		if (this.isDisabled(scope)) {
			return;
		}

		this.addReset(row, this.originalResets, this.createReset(access, () -> this.getOriginalValue(access, path)), FieldAction::resetOriginal);
		this.addReset(row, this.defaultResets, this.createReset(access, access::defaultValue), FieldAction::resetDefault);
	}

	@Nullable
	private Runnable createReset(FieldAccess access, Supplier<Object> value) {
		Object current = value.get();
		if (current == null) {
			return null;
		}

		return () -> {
			Object reset = value.get();
			if (reset == null) {
				return;
			}
			access.set(reset);
			this.onChange.run();
		};
	}

	private void addReset(FieldRowWidget row, Map<FieldRowWidget, Runnable> resets, @Nullable Runnable reset, Function<Runnable, FieldAction> action) {
		if (reset == null) {
			return;
		}

		resets.put(row, reset);
		row.addAction(action.apply(() -> {
			reset.run();
			this.rebuild.run();
		}));
	}

	@Nullable
	private Object getOriginalValue(FieldAccess access, String path) {
		if (this.edited == null) {
			return null;
		}

		Object original = this.edited.getOriginalValue(path);
		Object current = access.get();
		if (original == null || current != null && original.getClass() != current.getClass()) {
			return null;
		}

		return original;
	}

	private void addGroupResets() {
		for (GroupRowWidget group : this.objectGroups) {
			this.addGroupReset(group, this.originalResets, FieldAction::resetOriginal);
			this.addGroupReset(group, this.defaultResets, FieldAction::resetDefault);
		}
	}

	private void addGroupReset(GroupRowWidget group, Map<FieldRowWidget, Runnable> resets, Function<Runnable, FieldAction> action) {
		List<Runnable> groupResets = new ArrayList<>();
		for (FieldRowWidget row : this.rows) {
			Runnable reset = resets.get(row);
			if (reset != null && isDescendant(row, group)) {
				groupResets.add(reset);
			}
		}

		if (groupResets.isEmpty()) {
			return;
		}

		group.addAction(action.apply(() -> {
			groupResets.forEach(Runnable::run);
			this.rebuild.run();
		}));
	}

	private static boolean isDescendant(FieldRowWidget row, GroupRowWidget group) {
		for (GroupRowWidget current = row.getGroup(); current != null; current = current.getGroup()) {
			if (current == group) {
				return true;
			}
		}
		return false;
	}

	private boolean isDisabled(Scope scope) {
		return scope.locked() || this.isInherited(scope.inheritedKey());
	}

	private boolean isInherited(@Nullable String key) {
		return key != null && this.edited != null && this.edited.isInherited(key);
	}

	@Nullable
	private FieldAction createFieldAction(Scope scope) {
		String key = scope.inheritedKey();
		if (key == null || this.edited == null || scope.locked()) {
			return null;
		}

		if (this.isInherited(key)) {
			return FieldAction.override(() -> {
				this.edited.overrideKey(key);
				this.rebuild.run();
			});
		}

		if (this.edited.isOverridden(key)) {
			return FieldAction.reset(() -> {
				this.edited.resetKey(key);
				this.rebuild.run();
			});
		}

		return null;
	}

	private static void applyCollection(FieldAccess access, List<Object> elements) {
		Class<?> type = access.type();
		if (Set.class.isAssignableFrom(type)) {
			access.set(new LinkedHashSet<>(elements));
			return;
		}
		if (List.class.isAssignableFrom(type)) {
			access.set(new ArrayList<>(elements));
		}
	}

	@Nullable
	private static Object copyElement(Object element) {
		if (element instanceof ParticleHolder holder) {
			return holder.copy();
		}

		Object copy = FieldValues.copy(element);
		if (copy != null) {
			return copy;
		}

		copy = copyWithCodec(element);
		return copy == null ? createInstance(element.getClass()) : copy;
	}

	@Nullable
	@SuppressWarnings("unchecked")
	private static Object copyWithCodec(Object element) {
		try {
			Codec<Object> codec = (Codec<Object>) getCodec(element.getClass());
			if (codec == null) {
				return null;
			}
			return codec.decode(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, element)/*? if >=1.20.5 {*/.getOrThrow()/*?} else {*//*.getOrThrow(false, InventoryParticlesClient.LOGGER::error)*//*?}*/)/*? if >=1.20.5 {*/.getOrThrow()/*?} else {*//*.getOrThrow(false, InventoryParticlesClient.LOGGER::error)*//*?}*/.getFirst();
		} catch (Exception ignored) {
			return null;
		}
	}

	@Nullable
	private static Codec<?> getCodec(Class<?> type) {
		for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
			try {
				Field field = current.getDeclaredField("CODEC");
				field.setAccessible(true);
				return field.get(null) instanceof Codec<?> codec ? codec : null;
			} catch (ReflectiveOperationException ignored) {
				continue;
			}
		}
		return null;
	}

	@Nullable
	private static Object createInstance(Class<?> type) {
		if (type == String.class) {
			return "";
		}

		List<Variant> variants = FieldValues.getVariants(type);
		if (!variants.isEmpty()) {
			return variants.get(0).factory().create();
		}

		try {
			return type.getDeclaredConstructor().newInstance();
		} catch (Exception ignored) {
			return createFromCodec(type);
		}
	}

	@Nullable
	private static Object createFromCodec(Class<?> type) {
		Codec<?> codec = getCodec(type);
		if (codec == null) {
			return null;
		}
		try {
			return CodecUtils.parseNewInstanceHacky(codec);
		} catch (Exception ignored) {
			return null;
		}
	}

	private static boolean hasCodec(Class<?> type) {
		return getCodec(type) != null;
	}

	private static Component getLabel(String name) {
		return Component.translatableWithFallback("%s.editor.field.%s".formatted(InventoryParticles.MOD_ID, toSnakeCase(name)), prettify(name));
	}

	private static String toSnakeCase(String name) {
		StringBuilder builder = new StringBuilder();
		for (char c : name.toCharArray()) {
			if (Character.isUpperCase(c)) {
				builder.append('_').append(Character.toLowerCase(c));
				continue;
			}
			builder.append(c);
		}
		return builder.toString();
	}

	private static String prettify(String name) {
		String snake = toSnakeCase(name).replace('_', ' ');
		return Character.toUpperCase(snake.charAt(0)) + snake.substring(1);
	}

	private record Scope(@Nullable String inheritedKey, boolean locked) {

		private Scope withLocked(boolean locked) {
			return new Scope(this.inheritedKey, locked);
		}
	}
}
