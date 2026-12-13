package net.lopymine.ip.editor.field;

import com.google.gson.*;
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
import net.lopymine.ip.editor.family.FamilyNbtHolders;
import net.lopymine.ip.family.*;
import net.lopymine.ip.family.FamilyMatcher.RuleType;
import net.lopymine.ip.family.ItemFilters.WhitelistAndBlacklist;
import net.lopymine.ip.family.generation.TextureGenerationManager;
import net.lopymine.ip.editor.nbt.EditorSamples;
import net.lopymine.ip.editor.screen.*;
import net.lopymine.ip.editor.screen.SpriteGridWidget.SpriteChoice;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.ip.element.color.CustomColorProvider;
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
	private static final Map<ParticleHolder, Identifier> LAST_TAGS = new WeakHashMap<>();
	private static final Map<Object, Map<String, Object>> VARIANT_MEMORY = new WeakHashMap<>();

	private final FieldsPanelWidget panel;
	private final Runnable onChange;
	private final Runnable rebuild;
	@Nullable
	private final EditedSource edited;
	@Nullable
	private final String lockedItemId;

	private final List<FieldRowWidget> rows = new ArrayList<>();
	private final Map<FieldRowWidget, Runnable> defaultResets = new IdentityHashMap<>();
	private final Map<FieldRowWidget, Runnable> originalResets = new IdentityHashMap<>();
	private final List<GroupRowWidget> objectGroups = new ArrayList<>();

	@Nullable
	private ParticleHolder currentHolder;
	@Nullable
	private FamilyParticle currentFamilyParticle;

	public ConfigFieldsBuilder(FieldsPanelWidget panel, Runnable onChange, Runnable rebuild, @Nullable EditedSource edited, @Nullable String lockedItemId) {
		this.panel = panel;
		this.onChange = onChange;
		this.rebuild = rebuild;
		this.edited = edited;
		this.lockedItemId = lockedItemId;
	}

	public List<FieldRowWidget> build(Object config) {
		this.rows.clear();
		this.defaultResets.clear();
		this.originalResets.clear();
		this.objectGroups.clear();

		this.walkObject(config, null, 0, "", new Scope(null, false, this.edited));
		this.addGroupResets();
		this.addEmptyRows();

		return List.copyOf(this.rows);
	}

	private void addEmptyRows() {
		for (int i = 0; i < this.rows.size(); i++) {
			if (!(this.rows.get(i) instanceof GroupRowWidget group)) {
				continue;
			}
			boolean empty = i + 1 >= this.rows.size() || !isDescendant(this.rows.get(i + 1), group);
			if (empty) {
				this.rows.add(i + 1, new EmptyRowWidget(group.getIndent() + 1, group));
			}
		}
	}

	private void walkObject(Object object, @Nullable GroupRowWidget group, int indent, String path, Scope scope) {
		if (object instanceof FamilyParticle particle) {
			this.walkFamilyParticle(particle, group, indent, path, scope);
			return;
		}

		boolean familyVisual = this.currentFamilyParticle != null && object instanceof ParticleConfig;
		Set<String> hiddenFields = familyVisual ? Set.of("copyVisualFrom", "palette", "holders") : Set.of("copyVisualFrom", "palette");
		ParticleHolder previousHolder = this.currentHolder;
		if (object instanceof ParticleHolder holder) {
			this.currentHolder = holder;
		}
		if (object instanceof FamilyBasicHolder basicHolder) {
			this.currentHolder = FamilyNbtHolders.get(basicHolder);
		}
		for (Field field : getOrderedFields(object.getClass())) {
			String name = field.getName();
			if (hiddenFields.contains(name)) {
				continue;
			}

			FieldAccess access = field.getType() == Optional.class ? FieldAccess.ofOptional(object, field) : FieldAccess.of(object, field);
			String fieldPath = path.isEmpty() ? name : "%s.%s".formatted(path, name);
			Scope fieldScope = object instanceof ParticleConfig ? scope.withKey(ROOT_KEYS.get(name)) : scope;

			if (object instanceof CustomColorProvider && name.equals("original")) {
				this.addColorRow(access, group, indent, fieldPath, fieldScope, getLabel(name));
				continue;
			}

			if (familyVisual && name.equals("textures")) {
				this.addFamilyTextures((ParticleConfig) object, access, group, indent, fieldPath, fieldScope);
				continue;
			}

			this.addField(access, group, indent, fieldPath, fieldScope, getLabel(name));
			if (object instanceof ParticleHolder holder && name.equals("nbtCondition")) {
				this.addNbtAction(holder, fieldPath, fieldScope);
			}
			if (object instanceof FamilyBasicHolder basicHolder && name.equals("nbtCondition")) {
				this.addNbtAction(FamilyNbtHolders.get(basicHolder), fieldPath, fieldScope, () -> FamilyNbtHolders.apply(basicHolder));
			}
		}
		this.currentHolder = previousHolder;
	}

	private void walkFamilyParticle(FamilyParticle particle, @Nullable GroupRowWidget group, int indent, String path, Scope scope) {
		FamilyParticle previousFamilyParticle = this.currentFamilyParticle;
		this.currentFamilyParticle = particle;

		FieldAccess parentAccess = this.createParentAccess(particle);
		TextRowWidget parentRow = new TextRowWidget(indent, group, getLabel("copyVisualFrom"), parentAccess, this.onChange);
		if (!this.isDisabled(scope)) {
			parentRow.addAction(FieldAction.pickParticle(() -> this.openParticlePicker(parentAccess)));
			if (particle.getCopyVisualFrom() != null) {
				parentRow.addAction(FieldAction.delete(() -> {
					parentAccess.set(null);
					this.onChange.run();
					this.rebuild.run();
				}));
			}
		}
		this.addValueRow(parentRow, parentAccess, scope, "%s.copyVisualFrom".formatted(path));

		this.walkObject(particle.getVisual(), group, indent, "%s.visual".formatted(path), scope.withInheritance(this.createInheritance(particle)));

		Field basicHolder = findField(FamilyParticle.class, "basicHolder");
		if (basicHolder != null) {
			this.addField(FieldAccess.of(particle, basicHolder), group, indent, "%s.basicHolder".formatted(path), scope, getLabel("basicHolder"));
		}

		this.currentFamilyParticle = previousFamilyParticle;
	}

	private FieldAccess createParentAccess(FamilyParticle particle) {
		return new FieldAccess() {
			@Override
			public String name() {
				return "copyVisualFrom";
			}

			@Override
			public Class<?> type() {
				return Identifier.class;
			}

			@Override
			@Nullable
			public Object get() {
				return particle.getCopyVisualFrom();
			}

			@Override
			public void set(@Nullable Object value) {
				particle.setCopyVisualFrom(value instanceof Identifier id && !id.getPath().isEmpty() ? ParticleConfig.withModNamespace(id) : null);
				ConfigFieldsBuilder.this.applyParent(particle);
			}
		};
	}

	private KeyInheritance createInheritance(FamilyParticle particle) {
		return new KeyInheritance() {
			@Override
			public boolean isInherited(String key) {
				return particle.isInherited(key);
			}

			@Override
			public boolean isOverridden(String key) {
				return particle.getCopyVisualFrom() != null && particle.getKeys().contains(key);
			}

			@Override
			public void overrideKey(String key) {
				particle.getKeys().add(key);
				ConfigFieldsBuilder.this.onChange.run();
			}

			@Override
			public void resetKey(String key) {
				particle.getKeys().remove(key);
				ConfigFieldsBuilder.this.applyParent(particle);
				ConfigFieldsBuilder.this.onChange.run();
			}
		};
	}

	private void applyParent(FamilyParticle particle) {
		if (this.edited != null) {
			EditorFamiliesIndex.applyParent(this.edited.getSession(), particle);
		}
	}

	private void addFamilyTextures(ParticleConfig visual, FieldAccess access, @Nullable GroupRowWidget group, int indent, String path, Scope scope) {
		PaletteTextures palette = visual.getPalette();
		Function<GroupRowWidget, FieldRowWidget> header = (texturesGroup) -> {
			List<CycleRowWidget.Option> options = List.of(
					new CycleRowWidget.Option(getLabel("static_textures"), InventoryParticles.text("editor.field.static_textures.description").withStyle(ChatFormatting.GRAY), () -> this.setTexturesMode(visual, false)),
					new CycleRowWidget.Option(getLabel("palette_textures"), InventoryParticles.text("editor.field.palette_textures.description").withStyle(ChatFormatting.GRAY), () -> this.setTexturesMode(visual, true))
			);
			return new CycleRowWidget(indent + 1, texturesGroup, getLabel("variant"), options, palette == null ? 0 : 1, this.onChange);
		};

		if (palette == null) {
			this.addCollection(access, group, indent, path, scope, getLabel("textures"), header);
			return;
		}

		GroupRowWidget texturesGroup = this.createGroup(group, indent, getLabel("textures"), path, scope);
		texturesGroup.addAction(this.createFieldAction(scope));
		this.addRow(texturesGroup, scope);
		this.objectGroups.add(texturesGroup);
		this.addRow(header.apply(texturesGroup), scope);
		String palettePath = "%spalette".formatted(path.substring(0, path.length() - "textures".length()));
		this.walkObject(palette, texturesGroup, indent + 1, palettePath, scope);
	}

	private void setTexturesMode(ParticleConfig visual, boolean toPalette) {
		if (toPalette == (visual.getPalette() != null)) {
			return;
		}
		Map<String, Object> memory = VARIANT_MEMORY.computeIfAbsent(visual, (key) -> new HashMap<>());
		if (toPalette) {
			memory.put("static_textures", visual.getTextures());
			visual.setPalette(memory.remove("palette_textures") instanceof PaletteTextures palette ? palette : PaletteTextures.create());
			visual.setTextures(new ArrayList<>());
		} else {
			memory.put("palette_textures", visual.getPalette());
			visual.setPalette(null);
			if (memory.remove("static_textures") instanceof ArrayList<?> textures) {
				visual.setTextures(new ArrayList<>(textures.stream().filter(ITexture.class::isInstance).map(ITexture.class::cast).toList()));
			}
		}
		this.rebuild.run();
	}

	@Nullable
	private static Field findField(Class<?> type, String name) {
		for (Field field : FieldAccess.getFields(type)) {
			if (field.getName().equals(name)) {
				return field;
			}
		}
		return null;
	}

	private static List<Field> getOrderedFields(Class<?> type) {
		List<Field> fields = FieldAccess.getFields(type);
		Map<Class<?>, List<String>> orders = Map.of(
				ParticleHolder.class, List.of("name", "itemOrTag", "spawnArea", "spawnCount", "spawnFrequency", "speedCoefficient", "color", "match", "nbtCondition"),
				FamilyParticleConfig.class, List.of("priority", "itemFilters", "particles"),
				ItemFilters.class, List.of("idKeywords", "tags", "mods"),
				FamilyBasicHolder.class, List.of("spawnArea", "spawnCount", "spawnFrequency", "speedCoefficient", "color", "match", "nbtCondition"),
				PaletteTextures.class, List.of("templates", "paletteFrom", "paletteMatching"),
				WhitelistAndBlacklist.class, List.of("whitelist", "blacklist")
		);
		List<String> order = orders.get(type);
		if (order == null) {
			return fields;
		}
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
			this.addSpawnArea(access, group, indent, path, scope, label, null);
			return;
		}

		if (FieldValues.isText(type)) {
			TextRowWidget row = new TextRowWidget(indent, group, label, access, this.onChange);
			row.setWide(isTexturePath(path));
			this.addValueRow(row, access, scope, path);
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
		this.setObjectClipboard(nested, access, scope);
		this.addRow(nested, scope);
		this.objectGroups.add(nested);
		this.walkObject(value, nested, indent + 1, path, scope);
	}

	private void addCollection(FieldAccess access, @Nullable GroupRowWidget group, int indent, String path, Scope scope, Component label) {
		this.addCollection(access, group, indent, path, scope, label, null);
	}

	private void addCollection(FieldAccess access, @Nullable GroupRowWidget group, int indent, String path, Scope scope, Component label, @Nullable Function<GroupRowWidget, FieldRowWidget> header) {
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
		if (FieldClipboard.isSupported(elementType)) {
			listGroup.setClipboard(this.createListClipboard(elementType, elements, sync, path, scope));
		}
		if (elementType != null && !this.isDisabled(scope) && createInstance(elementType) != null) {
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
		RuleType ruleType = getRuleType(path);
		Consumer<Object> addElement = (element) -> {
			elements.add(element);
			sync.run();
			this.panel.toggleGroup(path, true);
		};
		if (ruleType != null && !this.isDisabled(scope)) {
			listGroup.addPermanentAction(this.createRulePickAction(ruleType, addElement));
		}
		if (this.currentFamilyParticle != null && access.name().equals("templates") && !this.isDisabled(scope)) {
			listGroup.addPermanentAction(FieldAction.pickTextures(() -> this.openTemplatePicker((templates) -> templates.forEach(addElement))));
		}
		this.addRow(listGroup, scope);
		if (header != null) {
			this.addRow(header.apply(listGroup), scope);
		}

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
				TextRowWidget row = new TextRowWidget(indent + 1, listGroup, Component.literal("[%s]".formatted(i)), elementAccess, this.onChange);
				row.setWide(isTexturePath(elementPath));
				if (!this.isDisabled(elementScope)) {
					if (ruleType != null && element instanceof String) {
						row.addAction(FieldAction.togglePartial(() -> {
							elements.set(index, FamilyMatcher.togglePartial(String.valueOf(elements.get(index))));
							sync.run();
							this.rebuild.run();
						}));
					}
					row.addAction(FieldAction.delete(() -> {
						elements.remove(index);
						sync.run();
						this.rebuild.run();
					}));
				}
				this.addRow(row, elementScope);
				continue;
			}

			GroupRowWidget elementGroup = this.createGroup(listGroup, indent + 1, Component.literal("[%s]".formatted(i)), elementPath, elementScope);
			elementGroup.setIcon(createIcon(element));
			if (FieldClipboard.isSupported(elementType)) {
				elementGroup.setClipboard(this.createElementClipboard(elementType, elements, index, sync, elementScope));
			}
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
					this.panel.remapGroups(path, (other) -> other > index ? other + 1 : other);
					if (this.panel.isExpanded(elementPath) || this.panel.isCollapsed(elementPath)) {
						this.panel.toggleGroup("%s[%s]".formatted(path, index + 1), this.panel.isExpanded(elementPath));
					}
					this.rebuild.run();
				}));

				elementGroup.addAction(FieldAction.delete(() -> {
					elements.remove(index);
					sync.run();
					this.panel.remapGroups(path, (other) -> other == index ? -1 : other > index ? other - 1 : other);
					this.rebuild.run();
				}));

				if (List.class.isAssignableFrom(access.type()) || element instanceof ParticleHolder) {
					elementGroup.setReorder(new GroupRowWidget.Reorder(elements, index, (from, to) -> {
						int target = to > from ? to - 1 : to;
						elements.add(target, elements.remove((int) from));
						sync.run();
						this.panel.remapGroups(path, (other) -> getMovedIndex(other, from, target));
						this.rebuild.run();
					}));
				}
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
		this.addNbtAction(holder, path, scope, () -> {});
	}

	private void addNbtAction(ParticleHolder holder, String path, Scope scope, Runnable apply) {
		boolean editable = !this.isDisabled(scope);
		Runnable onChange = () -> {
			apply.run();
			this.onChange.run();
		};
		for (FieldRowWidget row : this.rows) {
			if (row instanceof GroupRowWidget group && group.getKey().equals(path)) {
				group.addPermanentAction(FieldAction.editNbt(() -> ScreenUtils.set(new NbtConditionsScreen(ScreenUtils.current(), holder, editable, onChange))));
				return;
			}
		}
	}

	@Nullable
	private static RuleType getRuleType(String path) {
		for (RuleType type : RuleType.values()) {
			String prefix = "itemFilters.%s.".formatted(type.getFieldName());
			if (path.equals(prefix + "whitelist") || path.equals(prefix + "blacklist")) {
				return type;
			}
		}
		return null;
	}

	private FieldAction createRulePickAction(RuleType type, Consumer<Object> addElement) {
		return switch (type) {
			case TAG -> FieldAction.pickTag(() -> this.openTagPicker(null, null, (tag) -> addElement.accept(tag.toString())));
			case NAMESPACE -> FieldAction.pickNamespace(() -> this.openChoicePicker(
					InventoryParticles.text("editor.family.pick_namespace"),
					this.getItemsIndex().getNamespaces(),
					addElement::accept
			));
			case KEYWORD -> FieldAction.pickKeyword(() -> this.openKeywordPicker(addElement));
		};
	}

	private void openKeywordPicker(Consumer<Object> addElement) {
		Screen parent = ScreenUtils.current();
		EditorItemsIndex index = this.getItemsIndex();
		ScreenUtils.set(new ItemSelectionScreen(parent, InventoryParticles.text("editor.family.pick_keyword"), index, false, false, (item) -> {
			String path = index.getId(item).getPath();
			List<String> keywords = new ArrayList<>(FamilyMatcher.getKeys(path));
			keywords.add(FamilyMatcher.PARTIAL_PREFIX + path);
			ScreenUtils.set(new ChoiceScreen(parent, InventoryParticles.text("editor.family.pick_keyword"), keywords, (keyword) -> {
				addElement.accept(keyword);
				ScreenUtils.set(parent);
			}));
		}));
	}

	private void openChoicePicker(Component title, List<String> options, Consumer<String> onPick) {
		Screen parent = ScreenUtils.current();
		ScreenUtils.set(new ChoiceScreen(parent, title, options, (choice) -> {
			onPick.accept(choice);
			ScreenUtils.set(parent);
		}));
	}

	private void openParticlePicker(FieldAccess access) {
		if (this.edited == null) {
			return;
		}
		Screen parent = ScreenUtils.current();
		ScreenUtils.set(new ConfigSelectionScreen(parent, InventoryParticles.text("editor.family.pick_particle"), this.edited.getSession(), null, (entry) -> {
			access.set(InventoryParticles.id(entry.namespace(), entry.path()));
			this.onChange.run();
			ScreenUtils.set(parent);
		}));
	}

	private void openTemplatePicker(Consumer<List<Identifier>> onPick) {
		Screen parent = ScreenUtils.current();
		PackEditSession session = this.edited == null ? null : this.edited.getSession();
		EditorPackResources resources = session == null ? null : session.getResources();
		Workspace workspace = this.createWorkspace(session, ParticlesPackLayout::familyTexturesFolder, "editor.family.templates.open_folder.tooltip", () -> EditorSpriteSources.createFamilyTemplates(resources));
		ScreenUtils.set(new SpriteSelectionScreen(parent, InventoryParticles.text("editor.family.templates.title"), EditorSpriteSources.createFamilyTemplates(resources), workspace, null, true, (choices) -> {
			onPick.accept(choices.stream().map(SpriteChoice::sprite).toList());
			ScreenUtils.set(parent);
		}));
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

		if (!this.panel.isExpanded(path) && !this.panel.isCollapsed(path)) {
			this.panel.toggleGroup(path, true);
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
					if (holder != null) {
						EditorSamples.prefill(holder, tag, EditorItems.getTagStacks(tag));
					}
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
		value.right().ifPresent((tag) -> {
			if (holder != null) {
				LAST_TAGS.put(holder, tag);
			}
		});

		Item lastItem = holder == null ? null : LAST_ITEMS.get(holder);
		if (mode == itemMode) {
			if (holder != null) {
				EditorSamples.clearPrefilled(holder);
			}
			List<Item> tagItems = value.right().map(EditorItems::getTagItems).orElse(List.of());
			access.set(Either.left(new CachedItem(lastItem != null ? lastItem : !tagItems.isEmpty() ? tagItems.get(0) : Items.STONE)));
		} else if (mode == tagMode) {
			Identifier lastTag = holder == null ? null : LAST_TAGS.get(holder);
			Identifier tag = lastTag != null ? lastTag : item == null ? null : EditorItems.findNarrowestTag(item);
			tag = tag != null ? tag : InventoryParticles.parseId("minecraft:logs");
			if (holder != null) {
				EditorSamples.prefill(holder, tag, EditorItems.getTagStacks(tag));
			}
			access.set(Either.right(tag));
		} else {
			if (holder != null) {
				ItemStack stack = lastItem == null ? null : ItemStackUtils.create(lastItem);
				EditorSamples.prefill(holder, CachedItem.ANY_ID, stack == null ? List.of() : List.of(stack));
				EditorSamples.setActive(holder, findSample(holder, lastItem));
			}
			access.set(Either.left(CachedItem.any()));
		}
		this.rebuild.run();
	}

	@Nullable
	private static ItemStack findSample(ParticleHolder holder, @Nullable Item item) {
		if (item == null) {
			return null;
		}
		for (ItemStack stack : EditorSamples.getAll(holder)) {
			if (stack.is(item)) {
				return stack;
			}
		}
		return null;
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

	private void addSpawnArea(FieldAccess access, @Nullable GroupRowWidget group, int indent, String path, Scope scope, Component label, @Nullable Runnable remove) {
		if (!(access.get() instanceof ParticleSpawnAreaId spawnArea)) {
			return;
		}

		boolean editable = !this.isDisabled(scope);
		FieldAccess primaryAccess = primaryAreaAccess(access);
		boolean hasFallback = spawnArea.getFallback() != null;
		GroupRowWidget areaGroup = null;
		if (hasFallback) {
			areaGroup = this.createGroup(group, indent, label, path, scope);
			areaGroup.addAction(this.createFieldAction(scope));
			if (editable && remove != null) {
				areaGroup.addAction(FieldAction.delete(remove));
			}
			this.addWholeResets(areaGroup, access, path, scope);
			this.addRow(areaGroup, scope);
		}

		TextRowWidget row = new TextRowWidget(hasFallback ? indent + 1 : indent, hasFallback ? areaGroup : group, hasFallback ? getLabel("area") : label, primaryAccess, this.onChange);
		if (editable) {
			row.addAction(FieldAction.pickSpawnArea(() -> this.openSpawnAreaPicker(primaryAccess)));
			if (!hasFallback) {
				row.addAction(FieldAction.addFallback(() -> {
					if (access.get() instanceof ParticleSpawnAreaId current) {
						current.setFallback(new ParticleSpawnAreaId(ParticleSpawnAreaId.STANDARD_SPAWN_AREA));
					}
					this.onChange.run();
					this.panel.toggleGroup(path, true);
					this.rebuild.run();
				}));
				if (remove != null) {
					row.addAction(FieldAction.delete(remove));
				}
			}
		}
		if (hasFallback) {
			this.addRow(row, scope);
		} else {
			this.addValueRow(row, primaryAccess, scope, path);
			return;
		}

		FieldAccess fallbackAccess = fallbackAreaAccess(access);
		this.addSpawnArea(fallbackAccess, areaGroup, indent + 1, "%s.fallback".formatted(path), scope, getLabel("fallback"), () -> {
			if (access.get() instanceof ParticleSpawnAreaId current && current.getFallback() != null) {
				current.setFallback(current.getFallback().getFallback());
			}
			this.onChange.run();
			this.rebuild.run();
		});
	}

	private static FieldAccess primaryAreaAccess(FieldAccess access) {
		return new FieldAccess() {
			@Override
			public String name() {
				return access.name();
			}

			@Override
			public Class<?> type() {
				return ParticleSpawnAreaId.class;
			}

			@Override
			@Nullable
			public Object get() {
				return access.get();
			}

			@Override
			public void set(@Nullable Object value) {
				if (value instanceof ParticleSpawnAreaId area && access.get() instanceof ParticleSpawnAreaId current) {
					area.setFallback(current.getFallback());
				}
				access.set(value);
			}

			@Override
			@Nullable
			public Object defaultValue() {
				return access.defaultValue();
			}
		};
	}

	private static FieldAccess fallbackAreaAccess(FieldAccess access) {
		return new FieldAccess() {
			@Override
			public String name() {
				return "fallback";
			}

			@Override
			public Class<?> type() {
				return ParticleSpawnAreaId.class;
			}

			@Override
			@Nullable
			public Object get() {
				return access.get() instanceof ParticleSpawnAreaId current ? current.getFallback() : null;
			}

			@Override
			public void set(@Nullable Object value) {
				if (access.get() instanceof ParticleSpawnAreaId current) {
					current.setFallback(value instanceof ParticleSpawnAreaId area ? area : null);
				}
			}
		};
	}

	private void openSpawnAreaPicker(FieldAccess access) {
		SpriteChoice initial = access.get() instanceof ParticleSpawnAreaId spawnArea ? new SpriteChoice(spawnArea.getId(), EditorSpriteSources.SPAWN_AREAS_ID) : null;
		Screen parent = ScreenUtils.current();
		PackEditSession session = this.edited == null ? null : this.edited.getSession();
		EditorPackResources resources = session == null ? null : session.getResources();
		boolean family = this.currentFamilyParticle != null;
		Workspace workspace = this.createWorkspace(session, ParticlesPackLayout::spawnAreasFolder, "editor.spawn_areas.open_folder.tooltip", () -> EditorSpriteSources.createSpawnAreas(resources, family));
		ScreenUtils.set(new SpriteSelectionScreen(parent, InventoryParticles.text("editor.spawn_areas.title"), EditorSpriteSources.createSpawnAreas(resources, family), workspace, initial, false, (choices) -> {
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
				() -> session.openPackFolder(path),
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
		if (element instanceof FamilyParticle particle) {
			PaletteTextures palette = particle.getVisual().getPalette();
			if (palette != null && !palette.getTemplates().isEmpty()) {
				int iconSize = 16;
				Identifier texture = palette.getTemplates().get(0).withPrefix(TextureGenerationManager.FAMILY_TEXTURES_PREFIX);
				return (context, x, y) -> DrawUtils.drawTexture(context, texture, x, y, 0, 0, iconSize, iconSize, iconSize, iconSize);
			}
			List<ITexture> textures = particle.getVisual().getTextures();
			return textures.isEmpty() ? null : GroupRowWidget.textureIcon(textures.get(0));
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
		this.setObjectClipboard(sizeGroup, access, scope);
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
			access.set(switchVariant(size, "dynamic_size", "static_size", () -> DynamicSizesWithInterpolation.fromStatic(new StaticSize(first.getWidth(), first.getHeight()))));
		} else {
			DynamicSize first = new DynamicSize(staticSize.getWidth(), staticSize.getHeight());
			List<Integer2DynamicParticleSize> sizes = new ArrayList<>(List.of(new Integer2DynamicParticleSize(0, first)));
			access.set(switchVariant(size, "static_size", "dynamic_size", () -> new DynamicSizesWithInterpolation(sizes, DynamicSizeInterpolation.LINEAR_INTERPOLATION)));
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
		this.setObjectClipboard(variantGroup, access, scope);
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
				Object current = access.get();
				if (current == null || variant.type().isInstance(current)) {
					return;
				}
				String currentName = variants.stream().filter((other) -> other.type().isInstance(current)).map(Variant::name).findFirst().orElse(current.getClass().getName());
				access.set(switchVariant(current, currentName, variant.name(), variant.factory()::create));
				this.rebuild.run();
			}, this.createColorDetails(variant)));
		}

		return new CycleRowWidget(indent, group, label, options, index, this.onChange);
	}

	private static Object switchVariant(Object current, String currentKey, String targetKey, Supplier<Object> factory) {
		Map<String, Object> memory = new HashMap<>(VARIANT_MEMORY.getOrDefault(current, Map.of()));
		memory.put(currentKey, current);
		Object next = memory.remove(targetKey);
		if (next == null) {
			next = factory.get();
		}
		VARIANT_MEMORY.put(next, memory);
		return next;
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
			options.add(new CycleRowWidget.Option(getEnumLabel(constant), null, () -> access.set(constant)));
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
		boolean expanded = this.panel.isExpanded(path);
		GroupRowWidget row = new GroupRowWidget(indent, group, label, path, expanded);
		row.setExpandAction(() -> {
			this.panel.toggleGroup(path, row.isExpanded());
			this.panel.layoutRows();
		});
		return row;
	}

	private void addRow(FieldRowWidget row, Scope scope) {
		row.setInherited(this.isInherited(scope));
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
		return scope.locked() || this.isInherited(scope);
	}

	private boolean isInherited(Scope scope) {
		return scope.inheritedKey() != null && scope.inheritance() != null && scope.inheritance().isInherited(scope.inheritedKey());
	}

	@Nullable
	private FieldAction createFieldAction(Scope scope) {
		String key = scope.inheritedKey();
		KeyInheritance inheritance = scope.inheritance();
		if (key == null || inheritance == null || scope.locked()) {
			return null;
		}

		if (inheritance.isInherited(key)) {
			return FieldAction.override(() -> {
				inheritance.overrideKey(key);
				this.rebuild.run();
			});
		}

		if (inheritance.isOverridden(key)) {
			return FieldAction.reset(() -> {
				inheritance.resetKey(key);
				this.rebuild.run();
			});
		}

		return null;
	}

	private void addColorRow(FieldAccess access, @Nullable GroupRowWidget group, int indent, String path, Scope scope, Component label) {
		TextRowWidget row = new TextRowWidget(indent, group, label, access, this.onChange);
		if (!this.isDisabled(scope)) {
			row.addAction(FieldAction.pickColor(() -> openColorPicker(row, access)), true);
		}
		this.addValueRow(row, access, scope, path);
	}

	private static void openColorPicker(TextRowWidget row, FieldAccess access) {
		if (!(ScreenUtils.current() instanceof EditorScreen screen)) {
			return;
		}
		int color = 0xFFFFFFFF;
		if (access.get() instanceof String text && text.startsWith("#")) {
			try {
				String hex = text.substring(1);
				color = hex.length() == 8 ? (int) Long.parseLong(hex, 16) : 0xFF000000 | Integer.parseInt(hex, 16);
			} catch (NumberFormatException ignored) {
			}
		}
		int x = row.getX() + row.getWidth() - ColorPickerPopup.getWidth();
		ScreenUtils.set(new ColorPickerScreen(screen, new ColorPickerPopup(x, row.getY() + row.getHeight(), screen.width, screen.height, color, row::setText)));
	}

	private void setObjectClipboard(GroupRowWidget group, FieldAccess access, Scope scope) {
		Class<?> type = access.type();
		if (!FieldClipboard.isSupported(type)) {
			return;
		}
		group.setClipboard(new FieldClipboard.Handler() {
			@Override
			@Nullable
			public String copy() {
				JsonElement json = FieldClipboard.encode(type, access.get());
				return json == null ? null : FieldClipboard.write(type, false, json);
			}

			@Override
			public boolean paste(FieldClipboard.Payload payload) {
				if (ConfigFieldsBuilder.this.isDisabled(scope) || payload.list() || !payload.is(type)) {
					return false;
				}
				Object value = FieldClipboard.decode(type, payload.value());
				if (value == null) {
					return false;
				}
				access.set(value);
				ConfigFieldsBuilder.this.onChange.run();
				ConfigFieldsBuilder.this.rebuild.run();
				return true;
			}
		});
	}

	private FieldClipboard.Handler createListClipboard(Class<?> type, List<Object> elements, Runnable sync, String path, Scope scope) {
		return new FieldClipboard.Handler() {
			@Override
			@Nullable
			public String copy() {
				JsonArray array = new JsonArray();
				for (Object element : elements) {
					JsonElement json = FieldClipboard.encode(type, element);
					if (json == null) {
						return null;
					}
					array.add(json);
				}
				return FieldClipboard.write(type, true, array);
			}

			@Override
			public boolean paste(FieldClipboard.Payload payload) {
				if (ConfigFieldsBuilder.this.isDisabled(scope) || !payload.is(type)) {
					return false;
				}
				List<JsonElement> values = payload.list() && payload.value() instanceof JsonArray array ? array.asList() : List.of(payload.value());
				List<Object> pasted = new ArrayList<>();
				for (JsonElement json : values) {
					Object value = FieldClipboard.decode(type, json);
					if (value == null) {
						return false;
					}
					pasted.add(value);
				}
				elements.addAll(pasted);
				sync.run();
				ConfigFieldsBuilder.this.panel.toggleGroup(path, true);
				ConfigFieldsBuilder.this.rebuild.run();
				return true;
			}
		};
	}

	private FieldClipboard.Handler createElementClipboard(Class<?> type, List<Object> elements, int index, Runnable sync, Scope scope) {
		return new FieldClipboard.Handler() {
			@Override
			@Nullable
			public String copy() {
				JsonElement json = FieldClipboard.encode(type, elements.get(index));
				return json == null ? null : FieldClipboard.write(type, false, json);
			}

			@Override
			public boolean paste(FieldClipboard.Payload payload) {
				if (ConfigFieldsBuilder.this.isDisabled(scope) || payload.list() || !payload.is(type)) {
					return false;
				}
				Object value = FieldClipboard.decode(type, payload.value());
				if (value == null) {
					return false;
				}
				elements.set(index, value);
				sync.run();
				ConfigFieldsBuilder.this.rebuild.run();
				return true;
			}
		};
	}

	private static boolean isTexturePath(String path) {
		return path.contains("textures[") || path.contains("templates[");
	}

	private static int getMovedIndex(int index, int from, int to) {
		if (index == from) {
			return to;
		}
		if (from < to && index > from && index <= to) {
			return index - 1;
		}
		if (to < from && index >= to && index < from) {
			return index + 1;
		}
		return index;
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
		if (element instanceof FamilyParticle particle) {
			return particle.copy();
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
		if (type == FamilyParticle.class) {
			return FamilyParticle.create();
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

	private static Component getEnumLabel(Object constant) {
		String name = constant.toString().toLowerCase(Locale.ROOT);
		return Component.translatableWithFallback("%s.editor.enum.%s".formatted(InventoryParticles.MOD_ID, name), name);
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

	private record Scope(@Nullable String inheritedKey, boolean locked, @Nullable KeyInheritance inheritance) {

		private Scope withLocked(boolean locked) {
			return new Scope(this.inheritedKey, locked, this.inheritance);
		}

		private Scope withKey(@Nullable String inheritedKey) {
			return new Scope(inheritedKey, this.locked, this.inheritance);
		}

		private Scope withInheritance(KeyInheritance inheritance) {
			return new Scope(this.inheritedKey, this.locked, inheritance);
		}
	}
}
