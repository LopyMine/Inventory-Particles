package net.lopymine.ip.editor.field;

import com.mojang.blaze3d.platform.InputConstants;
//? if >=1.21.11 {
import com.mojang.blaze3d.platform.cursor.CursorTypes;
//?}
import java.util.*;
import java.util.function.IntUnaryOperator;
import lombok.Getter;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.utils.*;
import net.lopymine.ip.yacl.screen.ClippedPanelWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import org.jetbrains.annotations.Nullable;

public class FieldsPanelWidget extends ClippedPanelWidget {

	private static final int DEAD_ZONE = 8;
	private static final double SCROLL_SPEED = 0.08D;
	private static final double SCROLL_PROGRESSION = 1.35D;
	private static final double MAX_SCROLL_SPEED = 150.0D;

	private final Set<String> collapsedGroups = new HashSet<>();
	private final Set<String> expandedGroups = new HashSet<>();
	private final List<FieldRowWidget> rows = new ArrayList<>();

	private final Map<FieldRowWidget, RowLayout> layouts = new IdentityHashMap<>();
	private final Map<FieldRowWidget, RowSpring> springs = new IdentityHashMap<>();
	private final Map<FieldRowWidget, Integer> appliedOffsets = new IdentityHashMap<>();
	private final Map<String, Integer> pendingSettle = new HashMap<>();

	@Getter
	private int contentHeight;
	private int contentWidth;

	private boolean autoScrolling;
	private int anchorY;
	private double scrollResidual;

	@Nullable
	private GroupRowWidget pressedGroup;
	private double pressY;
	private double grabOffset;
	private boolean dragging;
	private boolean wasExpanded;
	private double dragMouseY;
	private int dropIndex = -1;
	private double edgeScrollResidual;

	public FieldsPanelWidget(int x, int y, int width, int height) {
		super(x, y, width, height);
	}

	public boolean isCollapsed(String key) {
		return this.collapsedGroups.contains(key);
	}

	public boolean isExpanded(String key) {
		return this.expandedGroups.contains(key);
	}

	public void copyStateFrom(FieldsPanelWidget other) {
		this.collapsedGroups.addAll(other.collapsedGroups);
		this.expandedGroups.addAll(other.expandedGroups);
	}

	public void remapGroups(String listPath, IntUnaryOperator remap) {
		remapKeys(this.collapsedGroups, listPath, remap);
		remapKeys(this.expandedGroups, listPath, remap);

		Map<String, Integer> settle = new HashMap<>();
		this.pendingSettle.forEach((key, y) -> {
			String mapped = remapKey(key, listPath, remap);
			if (mapped != null) {
				settle.put(mapped, y);
			}
		});
		this.pendingSettle.clear();
		this.pendingSettle.putAll(settle);
	}

	private static void remapKeys(Set<String> keys, String listPath, IntUnaryOperator remap) {
		Set<String> result = new HashSet<>();
		for (String key : keys) {
			String mapped = remapKey(key, listPath, remap);
			if (mapped != null) {
				result.add(mapped);
			}
		}
		keys.clear();
		keys.addAll(result);
	}

	@Nullable
	private static String remapKey(String key, String listPath, IntUnaryOperator remap) {
		String prefix = listPath + "[";
		int end = key.indexOf(']', prefix.length());
		if (!key.startsWith(prefix) || end == -1) {
			return key;
		}
		int index;
		try {
			index = Integer.parseInt(key.substring(prefix.length(), end));
		} catch (NumberFormatException e) {
			return key;
		}
		int mapped = remap.applyAsInt(index);
		return mapped < 0 ? null : prefix + mapped + key.substring(end);
	}

	public void toggleGroup(String key, boolean expanded) {
		if (expanded) {
			this.collapsedGroups.remove(key);
			this.expandedGroups.add(key);
		} else {
			this.collapsedGroups.add(key);
			this.expandedGroups.remove(key);
		}
	}

	public void setRows(List<FieldRowWidget> rows) {
		this.setFocused((GuiEventListener) null);
		this.resetDrag();
		this.rows.clear();
		this.rows.addAll(rows);
		this.widgets.clear();
		this.widgets.addAll(rows);
		this.layouts.clear();
		this.springs.clear();
		this.appliedOffsets.clear();
		this.layoutRows();
	}

	public void layoutRows() {
		int base = this.getWidth() - 8;

		int height = 2;
		Map<GroupRowWidget, Integer> columns = new IdentityHashMap<>();

		for (FieldRowWidget row : this.rows) {
			boolean visible = row.isRowVisible();
			WidgetUtils.setVisible(row, visible);
			row.active = visible;
			if (!visible) {
				continue;
			}

			height += FieldRowWidget.ROW_HEIGHT + FieldRowWidget.ROW_OFFSET;
			if (row.getValueWidth() > 0) {
				columns.merge(row.getGroup(), row.getLabelColumnWidth(), Math::max);
			}
		}

		Map<GroupRowWidget, Integer> widths = new IdentityHashMap<>();
		for (FieldRowWidget row : this.rows) {
			if (WidgetUtils.isVisible(row)) {
				widths.merge(row.getGroup(), row.getPreferredWidth(this.getValueColumn(columns, row)), Math::max);
			}
		}

		int width = base;
		for (int groupWidth : widths.values()) {
			width = Math.max(width, groupWidth);
		}

		this.contentHeight = height;
		this.contentWidth = width + 4;
		this.updateClip();

		int x = this.getX() + 2 + this.getClipX();
		int y = this.getY() + 2 + this.getClipY();

		this.layouts.clear();
		int offset = 2;
		for (FieldRowWidget row : this.rows) {
			if (!WidgetUtils.isVisible(row)) {
				continue;
			}
			this.layouts.put(row, new RowLayout(x, y + offset - 2, Math.max(base, widths.get(row.getGroup())), this.getValueColumn(columns, row)));
			offset += FieldRowWidget.ROW_HEIGHT + FieldRowWidget.ROW_OFFSET;
		}

		this.applyPendingSettle();
		this.applyOffsets(true);
	}

	private int getValueColumn(Map<GroupRowWidget, Integer> columns, FieldRowWidget row) {
		return Math.max((this.getWidth() - 8) / 2, columns.getOrDefault(row.getGroup(), 0));
	}

	@Override
	protected void onClipChanged() {
		this.layoutRows();
	}

	public void setAutoScrolling(boolean autoScrolling) {
		this.autoScrolling = autoScrolling;
		this.scrollResidual = 0.0D;
	}

	@Override
	public void setFocused(boolean focused) {
		super.setFocused(focused);
		if (!focused) {
			this.setAutoScrolling(false);
		}
	}

	@Override
	protected boolean rootMouseClicked(double mouseX, double mouseY, int button) {
		this.resetDrag();
		if (super.rootMouseClicked(mouseX, mouseY, button)) {
			return true;
		}
		if (this.autoScrolling) {
			this.setAutoScrolling(false);
			return true;
		}
		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			this.pressedGroup = this.findDraggableGroup(mouseX, mouseY);
			this.pressY = mouseY;
			return this.pressedGroup != null;
		}
		if (button != InputConstants.MOUSE_BUTTON_MIDDLE) {
			return false;
		}

		this.anchorY = (int) mouseY;
		this.setAutoScrolling(true);
		return true;
	}

	@Override
	protected boolean rootMouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (this.dragging) {
			return true;
		}
		for (FieldRowWidget row : this.rows) {
			if (WidgetUtils.isVisible(row) && !this.isOutOfView(row) && row.isScrollWidgetHovered(mouseX, mouseY)) {
				return false;
			}
		}
		return super.rootMouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	@Override
	protected boolean rootMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (this.pressedGroup == null && super.rootMouseDragged(mouseX, mouseY, button, deltaX, deltaY)) {
			return true;
		}
		if (this.pressedGroup == null || button != InputConstants.MOUSE_BUTTON_LEFT) {
			return false;
		}
		int dragThreshold = 4;
		if (!this.dragging && Math.abs(mouseY - this.pressY) > dragThreshold) {
			this.wasExpanded = this.pressedGroup.isExpanded();
			if (this.wasExpanded) {
				this.setGroupExpanded(this.pressedGroup, false);
			}
			RowLayout layout = this.layouts.get(this.pressedGroup);
			if (layout == null) {
				return true;
			}
			this.dragging = true;
			this.grabOffset = this.pressY - layout.y();
			this.edgeScrollResidual = 0.0D;
		}
		this.dragMouseY = mouseY;
		return true;
	}

	@Override
	protected boolean rootMouseReleased(double mouseX, double mouseY, int button) {
		if (this.pressedGroup != null && button == InputConstants.MOUSE_BUTTON_LEFT) {
			GroupRowWidget group = this.pressedGroup;
			if (this.dragging) {
				this.finishDrag(group);
			} else {
				this.resetDrag();
				this.setFocused(group);
				group.toggleExpanded();
			}
			return true;
		}
		this.resetDrag();
		if (this.autoScrolling && button == InputConstants.MOUSE_BUTTON_MIDDLE && Math.abs(mouseY - this.anchorY) > DEAD_ZONE) {
			this.setAutoScrolling(false);
			return true;
		}
		return super.rootMouseReleased(mouseX, mouseY, button);
	}

	//? if >=26.4 {
	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context) {
		int mouseX = context.mouseX();
		int mouseY = context.mouseY();
		float deltaTicks = WidgetUtils.getDeltaTicks();
	//?} else {
	/*@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
	*///?}
		this.tickAutoScroll(mouseY);
		this.tickAnimations(mouseY);

		List<FieldRowWidget> lifted = this.dragging && this.pressedGroup != null ? this.getBlock(this.pressedGroup) : List.of();
		lifted.forEach((row) -> WidgetUtils.setVisible(row, false));
		//? if >=26.4 {
		super.extractWidgetRenderState(context);
		//?} else {
		/*super.extractWidgetRenderState(context, mouseX, mouseY, deltaTicks);
		*///?}
		lifted.forEach((row) -> WidgetUtils.setVisible(row, true));
		this.extractLiftedBlock(context, lifted, mouseX, mouseY, deltaTicks);

		//? if >=1.21.11 {
		if (this.autoScrolling || this.dragging) {
			context.requestCursor(CursorTypes.RESIZE_NS);
		}
		//?}
	}

	private void tickAutoScroll(int mouseY) {
		if (!this.autoScrolling) {
			return;
		}

		int distance = mouseY - this.anchorY;
		int magnitude = Math.abs(distance) - DEAD_ZONE;
		if (magnitude <= 0) {
			return;
		}

		float frameTicks = TickUtils.getRealtimeDeltaTicks();
		double speed = Math.min(Math.pow(magnitude, SCROLL_PROGRESSION) * SCROLL_SPEED, MAX_SCROLL_SPEED);
		this.scrollResidual += Math.signum(distance) * speed * frameTicks;

		int pixels = (int) this.scrollResidual;
		if (pixels == 0) {
			return;
		}

		this.scrollResidual -= pixels;
		this.moveClip(0, -pixels);
	}

	private void tickAnimations(int mouseY) {
		double seconds = TickUtils.getRealtimeDeltaTicks() / 20.0D;
		if (this.dragging && this.pressedGroup != null) {
			this.dragMouseY = mouseY;
			this.tickEdgeScroll(mouseY, seconds);
			this.updateDragTargets(this.pressedGroup);
		}
		for (RowSpring spring : this.springs.values()) {
			spring.tick(seconds);
		}
		this.applyOffsets(false);
		this.springs.values().removeIf((spring) -> spring.isResting() && spring.getOffset() == 0);
	}

	private void tickEdgeScroll(int mouseY, double seconds) {
		int edge = 18;
		double maxSpeed = 260.0D;
		int top = this.getY() + 2;
		int bottom = this.getY() + this.getHeight() - 2;

		double speed = 0.0D;
		if (mouseY < top + edge) {
			speed = Math.min(1.0D, (top + edge - mouseY) / (double) edge) * maxSpeed;
		} else if (mouseY > bottom - edge) {
			speed = -Math.min(1.0D, (mouseY - (bottom - edge)) / (double) edge) * maxSpeed;
		}
		if (speed == 0.0D) {
			this.edgeScrollResidual = 0.0D;
			return;
		}

		this.edgeScrollResidual += speed * seconds;
		int pixels = (int) this.edgeScrollResidual;
		if (pixels != 0) {
			this.edgeScrollResidual -= pixels;
			this.moveClip(0, pixels);
		}
	}

	private void updateDragTargets(GroupRowWidget pressed) {
		GroupRowWidget.Reorder reorder = pressed.getReorder();
		RowLayout pressedLayout = this.layouts.get(pressed);
		if (reorder == null || pressedLayout == null) {
			return;
		}

		List<GroupRowWidget> siblings = this.getSiblings(pressed);
		List<FieldRowWidget> block = this.getBlock(pressed);
		int step = FieldRowWidget.ROW_HEIGHT + FieldRowWidget.ROW_OFFSET;
		int blockHeight = block.size() * step;

		int listTop = Integer.MAX_VALUE;
		int listBottom = Integer.MIN_VALUE;
		for (GroupRowWidget sibling : siblings) {
			for (FieldRowWidget row : this.getBlock(sibling)) {
				RowLayout layout = this.layouts.get(row);
				if (layout != null) {
					listTop = Math.min(listTop, layout.y());
					listBottom = Math.max(listBottom, layout.y() + step);
				}
			}
		}

		double dragTop = this.dragMouseY - this.grabOffset;
		if (listTop <= listBottom - blockHeight) {
			dragTop = Math.max(listTop, Math.min(listBottom - blockHeight, dragTop));
		}

		int dragOffset = (int) Math.round(dragTop - pressedLayout.y());
		for (FieldRowWidget row : block) {
			this.getSpring(row).snap(dragOffset);
		}

		int from = reorder.index();
		double dragBottom = dragTop + blockHeight;
		int drop = from;
		for (GroupRowWidget sibling : siblings) {
			RowLayout layout = this.layouts.get(sibling);
			if (sibling == pressed || layout == null) {
				continue;
			}
			int index = Objects.requireNonNull(sibling.getReorder()).index();
			double middle = layout.y() + this.getBlock(sibling).size() * step / 2.0D;
			if (index < from && dragTop < middle) {
				drop = Math.min(drop, index);
			} else if (index > from && dragBottom > middle) {
				drop = Math.max(drop, index + 1);
			}
		}
		this.dropIndex = drop;

		for (GroupRowWidget sibling : siblings) {
			if (sibling == pressed) {
				continue;
			}
			int index = Objects.requireNonNull(sibling.getReorder()).index();
			int shift = 0;
			if (from < this.dropIndex && index > from && index < this.dropIndex) {
				shift = -blockHeight;
			} else if (this.dropIndex < from && index >= this.dropIndex && index < from) {
				shift = blockHeight;
			}
			for (FieldRowWidget row : this.getBlock(sibling)) {
				this.getSpring(row).setTarget(shift);
			}
		}
	}

	private void finishDrag(GroupRowWidget pressed) {
		GroupRowWidget.Reorder reorder = pressed.getReorder();
		int to = this.dropIndex;
		List<GroupRowWidget> siblings = this.getSiblings(pressed);
		boolean expand = this.wasExpanded;
		this.resetDrag();

		if (reorder == null || to == -1 || to == reorder.index() || to == reorder.index() + 1) {
			for (RowSpring spring : this.springs.values()) {
				spring.setTarget(0.0D);
			}
			if (expand) {
				this.setGroupExpanded(pressed, true);
			}
			return;
		}

		if (expand) {
			this.toggleGroup(pressed.getKey(), true);
		}
		this.pendingSettle.clear();
		for (GroupRowWidget sibling : siblings) {
			this.pendingSettle.put(sibling.getKey(), sibling.getY() - this.getY() - this.getClipY());
		}
		reorder.move().accept(reorder.index(), to);
	}

	private void setGroupExpanded(GroupRowWidget group, boolean expanded) {
		group.setExpanded(expanded);
		this.toggleGroup(group.getKey(), expanded);

		Map<FieldRowWidget, Integer> before = new IdentityHashMap<>();
		for (FieldRowWidget row : this.layouts.keySet()) {
			before.put(row, row.getY());
		}
		this.layoutRows();
		for (Map.Entry<FieldRowWidget, RowLayout> entry : this.layouts.entrySet()) {
			Integer previous = before.get(entry.getKey());
			if (previous != null && previous != entry.getValue().y()) {
				this.getSpring(entry.getKey()).jump(previous - entry.getValue().y());
			}
		}
		this.applyOffsets(true);
	}

	private void applyPendingSettle() {
		if (this.pendingSettle.isEmpty()) {
			return;
		}
		for (FieldRowWidget row : this.rows) {
			GroupRowWidget owner = this.findSettleOwner(row);
			RowLayout ownerLayout = owner == null ? null : this.layouts.get(owner);
			if (ownerLayout == null || !this.layouts.containsKey(row)) {
				continue;
			}
			int newY = ownerLayout.y() - this.getY() - this.getClipY();
			this.getSpring(row).jump(this.pendingSettle.get(owner.getKey()) - newY);
		}
		this.pendingSettle.clear();
	}

	@Nullable
	private GroupRowWidget findSettleOwner(FieldRowWidget row) {
		GroupRowWidget group = row instanceof GroupRowWidget self ? self : row.getGroup();
		while (group != null) {
			if (this.pendingSettle.containsKey(group.getKey())) {
				return group;
			}
			group = group.getGroup();
		}
		return null;
	}

	private void applyOffsets(boolean force) {
		for (FieldRowWidget row : this.rows) {
			RowLayout layout = this.layouts.get(row);
			if (layout == null) {
				continue;
			}
			RowSpring spring = this.springs.get(row);
			int offset = spring == null ? 0 : spring.getOffset();
			Integer applied = this.appliedOffsets.get(row);
			if (!force && applied != null && applied == offset) {
				continue;
			}
			row.layoutRow(layout.x(), layout.y() + offset, layout.width(), layout.valueColumn());
			this.appliedOffsets.put(row, offset);
		}
	}

	private RowSpring getSpring(FieldRowWidget row) {
		return this.springs.computeIfAbsent(row, (key) -> new RowSpring());
	}

	private void extractLiftedBlock(GuiGraphicsExtractor context, List<FieldRowWidget> block, int mouseX, int mouseY, float deltaTicks) {
		if (block.isEmpty()) {
			return;
		}

		int left = this.getX() + 2;
		int right = this.getX() + this.getWidth() - 2;
		int top = block.get(0).getY() - 1;
		int bottom = block.get(block.size() - 1).getY() + FieldRowWidget.ROW_HEIGHT + 1;
		int shadowOffset = 2;
		int shadowColor = 0x60000000;
		int bodyColor = 0xF0141414;

		context.enableScissor(left, this.getY() + 2, right, this.getY() + this.getHeight() - 2);
		WidgetUtils.pushAbove(context);
		context.fill(left, top + shadowOffset, right, bottom + shadowOffset, shadowColor);
		context.fill(left, top, right, bottom, bodyColor);
		context.fill(left, top, right, top + 1, EditorStyle.ACCENT_COLOR);
		context.fill(left, bottom - 1, right, bottom, EditorStyle.ACCENT_COLOR);
		context.fill(left, top, left + 1, bottom, EditorStyle.ACCENT_COLOR);
		context.fill(right - 1, top, right, bottom, EditorStyle.ACCENT_COLOR);
		for (FieldRowWidget row : block) {
			WidgetUtils.render(row, context, mouseX, mouseY, deltaTicks);
		}
		WidgetUtils.popAbove(context);
		context.disableScissor();
	}

	private void resetDrag() {
		this.pressedGroup = null;
		this.dragging = false;
		this.dropIndex = -1;
	}

	@Nullable
	private GroupRowWidget findDraggableGroup(double mouseX, double mouseY) {
		for (FieldRowWidget row : this.rows) {
			if (row instanceof GroupRowWidget group && group.getReorder() != null && WidgetUtils.isVisible(group) && group.isMouseOver(mouseX, mouseY) && !group.isInteractiveAt(mouseX, mouseY)) {
				return group;
			}
		}
		return null;
	}

	private List<GroupRowWidget> getSiblings(GroupRowWidget group) {
		List<GroupRowWidget> siblings = new ArrayList<>();
		Object owner = group.getReorder() == null ? null : group.getReorder().owner();
		for (FieldRowWidget row : this.rows) {
			if (row instanceof GroupRowWidget sibling && sibling.getReorder() != null && sibling.getReorder().owner() == owner && WidgetUtils.isVisible(sibling)) {
				siblings.add(sibling);
			}
		}
		return siblings;
	}

	private List<FieldRowWidget> getBlock(GroupRowWidget group) {
		List<FieldRowWidget> block = new ArrayList<>();
		for (FieldRowWidget row : this.rows) {
			if (this.layouts.containsKey(row) && (row == group || isInside(row, group))) {
				block.add(row);
			}
		}
		return block;
	}

	private static boolean isInside(FieldRowWidget row, GroupRowWidget group) {
		GroupRowWidget parent = row.getGroup();
		while (parent != null) {
			if (parent == group) {
				return true;
			}
			parent = parent.getGroup();
		}
		return false;
	}

	@Nullable
	public GroupRowWidget findHoveredGroup(double mouseX, double mouseY) {
		if (!this.isMouseOver(mouseX, mouseY)) {
			return null;
		}
		for (FieldRowWidget row : this.rows) {
			if (row instanceof GroupRowWidget group && WidgetUtils.isVisible(group) && !this.isOutOfView(group) && group.isMouseOver(mouseX, mouseY)) {
				return group;
			}
		}
		return null;
	}

	@Nullable
	public FieldRowWidget findRow(String key) {
		for (FieldRowWidget row : this.rows) {
			if (row instanceof GroupRowWidget group && group.getKey().equals(key)) {
				return group;
			}
		}
		return null;
	}

	public void scrollToRow(String key) {
		FieldRowWidget row = this.findRow(key);
		if (row == null) {
			return;
		}

		this.expandParents(row);
		this.layoutRows();
		this.scrollTo(row);
	}

	private void expandParents(FieldRowWidget row) {
		GroupRowWidget group = row.getGroup();
		while (group != null) {
			this.toggleGroup(group.getKey(), true);
			group.setExpanded(true);
			group = group.getGroup();
		}
	}

	@Override
	public int getMaxHeight() {
		return this.contentHeight;
	}

	@Override
	public int getMaxWidth() {
		return this.contentWidth;
	}

	private record RowLayout(int x, int y, int width, int valueColumn) {

	}
}
