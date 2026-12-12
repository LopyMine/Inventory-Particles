package net.lopymine.ip.editor.screen;

import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorSpriteSources.*;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.screen.SpriteGridWidget.SpriteChoice;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.ip.utils.WidgetUtils;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class SpriteSelectionScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	@Nullable
	private final Workspace workspace;
	@Nullable
	private final SpriteChoice initial;
	@Nullable
	private final Set<SpriteChoice> selectedSprites;
	private final Consumer<List<SpriteChoice>> onConfirm;

	private List<Source> sources;

	private EditBox searchWidget;
	private Button sourceButton;
	private DropdownWidget sourceWidget;
	private SpriteGridWidget gridWidget;
	private Button confirmButton;
	@Nullable
	private Button reloadButton;

	private int source;
	private boolean reloading;

	public SpriteSelectionScreen(@Nullable Screen parent, List<Source> sources, @Nullable SpriteChoice initial, boolean multiple, Consumer<List<SpriteChoice>> onConfirm) {
		this(parent, InventoryParticles.text("editor.sprites.title"), sources, null, initial, multiple, onConfirm);
	}

	public SpriteSelectionScreen(@Nullable Screen parent, Component title, List<Source> sources, @Nullable Workspace workspace, @Nullable SpriteChoice initial, boolean multiple, Consumer<List<SpriteChoice>> onConfirm) {
		super(title);
		this.parent = parent;
		this.sources = sources;
		this.workspace = workspace;
		this.initial = initial;
		this.selectedSprites = multiple ? new LinkedHashSet<>() : null;
		this.onConfirm = onConfirm;
		this.source = this.findSource(initial);
	}

	private int findSource(@Nullable SpriteChoice choice) {
		if (choice == null) {
			return 0;
		}
		for (int i = 0; i < this.sources.size(); i++) {
			if (this.sources.get(i).atlasId().equals(choice.atlas())) {
				return i;
			}
		}
		return 0;
	}

	@Override
	protected void init() {
		int top = EditorStyle.CONTENT_TOP;
		int gridTop = panelTop(top);
		int footerTop = this.getFooterTop(1);
		int gridBottom = footerTop - EditorStyle.SCREEN_OFFSET;

		int gridWidth = SelectionGridWidget.widthFor(SelectionGridWidget.fitColumns(this.width - EditorStyle.SCREEN_OFFSET * 2));
		int gridHeight = SelectionGridWidget.heightFor(SelectionGridWidget.fitRows(gridBottom - gridTop));
		int gridX = (this.width - gridWidth) / 2;

		int buttonWidth = Math.min(EditorStyle.FOOTER_BUTTON_WIDTH, gridWidth / 3);
		int searchWidth = gridWidth - buttonWidth - EditorStyle.BUTTON_GAP;
		int sourceX = gridX + searchWidth + EditorStyle.BUTTON_GAP;

		this.sourceButton = this.addRenderableWidget(Button.builder(this.getSourceText(), (button) -> this.sourceWidget.toggle())
				.bounds(sourceX, top, buttonWidth, EditorStyle.BUTTON_HEIGHT)
				.build());
		this.searchWidget = this.addSearchWidget(gridX, top, searchWidth, this.searchWidget, (value) -> this.updateSprites());

		this.gridWidget = new SpriteGridWidget(
				gridX,
				gridTop + (gridBottom - gridTop - gridHeight) / 2,
				gridWidth,
				gridHeight,
				this::getSprite,
				this::getTexture,
				(choice) -> this.updateConfirmButton()
		);
		if (this.selectedSprites != null) {
			this.gridWidget.setMultiSelection(this.selectedSprites);
		}
		this.addRenderableWidget(this.gridWidget);

		List<Button.Builder> buttons = new ArrayList<>();
		buttons.add(Button.builder(InventoryParticles.text("editor.continue"), (button) -> this.confirm()));
		Workspace current = this.workspace;
		if (current != null) {
			buttons.add(Button.builder(InventoryParticles.text("editor.sprites.open_folder"), (button) -> current.openFolder().run()).tooltip(Tooltip.create(current.description())));
			buttons.add(Button.builder(InventoryParticles.text("editor.sprites.reload"), (button) -> this.reloadSources()).tooltip(Tooltip.create(InventoryParticles.text("editor.sprites.reload.tooltip"))));
		}
		buttons.add(Button.builder(CommonComponents.GUI_BACK, (button) -> this.onClose()));
		int footerButtonWidth = Math.min(EditorStyle.FOOTER_BUTTON_WIDTH, (gridWidth - EditorStyle.BUTTON_GAP * (buttons.size() - 1)) / buttons.size());
		List<Button> footer = this.addCenteredButtonRow(footerTop, footerButtonWidth, buttons.toArray(Button.Builder[]::new));
		this.reloadButton = current == null ? null : footer.get(2);
		if (this.reloadButton != null) {
			this.reloadButton.active = !this.reloading;
		}
		this.confirmButton = footer.get(0);

		int dropdownY = top + EditorStyle.BUTTON_HEIGHT;
		this.sourceWidget = new DropdownWidget(sourceX, dropdownY, buttonWidth, 0, this::selectSource);
		this.sourceWidget.setOptions(this.sources.stream().map(Source::label).toList(), this.source, this.height - dropdownY - EditorStyle.SCREEN_OFFSET);
		this.gridWidget.setOverlay(this.sourceWidget);

		this.updateSprites();
		if (this.selectedSprites == null && this.initial != null) {
			this.gridWidget.setSelectedEntry(this.initial);
		}
		this.updateConfirmButton();

		this.addReturnToGameButton();
	}

	@Nullable
	private TextureAtlasSprite getSprite(SpriteChoice choice) {
		for (Source source : this.sources) {
			if (source.atlasId().equals(choice.atlas())) {
				return source.sprites().get(choice.sprite());
			}
		}
		return null;
	}

	private Identifier getTexture(SpriteChoice choice) {
		for (Source source : this.sources) {
			if (source.atlasId().equals(choice.atlas())) {
				return source.textures().apply(choice.sprite());
			}
		}
		return choice.sprite();
	}

	private void reloadSources() {
		if (this.workspace == null || this.reloading) {
			return;
		}
		this.reloading = true;
		if (this.reloadButton != null) {
			this.reloadButton.active = false;
		}
		this.workspace.reload().get().whenComplete((sources, throwable) -> {
			this.reloading = false;
			if (this.reloadButton != null) {
				this.reloadButton.active = true;
			}
			if (sources == null) {
				return;
			}
			this.sources = sources;
			this.source = Math.min(this.source, Math.max(0, sources.size() - 1));
			this.sourceWidget.setOptions(this.sources.stream().map(Source::label).toList(), this.source, this.height - this.sourceWidget.getY());
			this.sourceButton.setMessage(this.getSourceText());
			this.updateSprites();
		});
	}

	private void selectSource(int source) {
		if (source >= this.sources.size()) {
			this.sourceWidget.setSelected(this.source);
			return;
		}
		this.source = source;
		this.sourceButton.setMessage(this.getSourceText());
		this.updateSprites();
	}

	private Component getSourceText() {
		Component label = this.sources.isEmpty() ? Component.empty() : this.sources.get(Math.min(this.source, this.sources.size() - 1)).label();
		return InventoryParticles.text("editor.sprites.source", label);
	}

	private void updateSprites() {
		if (this.sources.isEmpty()) {
			this.gridWidget.setEntries(List.of());
			return;
		}

		Source current = this.sources.get(Math.min(this.source, this.sources.size() - 1));
		String query = this.searchWidget.getValue().trim().toLowerCase(Locale.ROOT);

		List<SpriteChoice> sprites = new ArrayList<>();
		for (Identifier id : current.sprites().keySet()) {
			if (query.isEmpty() || id.toString().contains(query)) {
				sprites.add(new SpriteChoice(id, current.atlasId()));
			}
		}
		sprites.sort(SpriteChoice::compare);
		this.gridWidget.setEntries(sprites);
	}

	private void updateConfirmButton() {
		if (this.selectedSprites != null) {
			this.confirmButton.active = !this.selectedSprites.isEmpty();
			this.confirmButton.setMessage(InventoryParticles.text("editor.items.apply", this.selectedSprites.size()));
			return;
		}
		this.confirmButton.active = this.gridWidget.getSelectedEntry() != null;
	}

	private void confirm() {
		if (this.selectedSprites != null) {
			List<SpriteChoice> sprites = new ArrayList<>(this.selectedSprites);
			sprites.sort(SpriteChoice::compare);
			this.onConfirm.accept(sprites);
			return;
		}
		SpriteChoice choice = this.gridWidget.getSelectedEntry();
		if (choice != null) {
			this.onConfirm.accept(List.of(choice));
		}
	}

	//? if >=1.21.11 {
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		double mouseX = event.x();
		double mouseY = event.y();
	//?} else {
	/*@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
	*///?}
		if (WidgetUtils.isVisible(this.sourceWidget)) {
			//? if >=1.21.11 {
			if (this.sourceWidget.mouseClicked(event, doubled)) {
			//?} else {
			/*if (this.sourceWidget.mouseClicked(mouseX, mouseY, button)) {
			*///?}
				return true;
			}
			if (!this.sourceButton.isMouseOver(mouseX, mouseY)) {
				WidgetUtils.setVisible(this.sourceWidget, false);
				return true;
			}
		}
		//? if >=1.21.11 {
		return super.mouseClicked(event, doubled);
		//?} else {
		/*return super.mouseClicked(mouseX, mouseY, button);
		*///?}
	}

	//? if >=1.21.1 {
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (WidgetUtils.isVisible(this.sourceWidget) && this.sourceWidget.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount)) {
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}
	//?} else {
	/*@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double verticalAmount) {
		if (WidgetUtils.isVisible(this.sourceWidget) && this.sourceWidget.mouseScrolled(mouseX, mouseY, verticalAmount)) {
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, verticalAmount);
	}
	*///?}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		BackgroundRenderer.drawTransparencyBackground(context, this.gridWidget.getX(), this.gridWidget.getY(), this.gridWidget.getWidth(), this.gridWidget.getHeight(), true);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		boolean blocked = WidgetUtils.isVisible(this.sourceWidget) && this.sourceWidget.isMouseOver(mouseX, mouseY);

		this.renderScreen(context, blocked ? -1 : mouseX, blocked ? -1 : mouseY, deltaTicks);
		this.renderTitle(context);

		WidgetUtils.pushAbove(context);
		WidgetUtils.render(this.sourceWidget, context, mouseX, mouseY, deltaTicks);
		WidgetUtils.popAbove(context);
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}
}
