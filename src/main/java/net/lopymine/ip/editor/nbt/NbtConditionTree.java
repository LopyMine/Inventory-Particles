package net.lopymine.ip.editor.nbt;

import java.util.*;
import lombok.*;
import net.lopymine.ip.element.predicate.nbt.*;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class NbtConditionTree {

	public static Group parse(NbtNodeMatch match, Collection<NbtNode> nodes) {
		Group root = new Group(List.of(), match, new ArrayList<>());
		for (NbtNode node : nodes) {
			root.getEntries().add(parse(node, List.of(), 0));
		}
		return root;
	}

	private static Entry parse(NbtNode node, List<Segment> prefix, int anchorSize) {
		boolean group = isGroupNode(node, prefix);
		List<Segment> path = group ? prefix : append(prefix, segmentOf(node, prefix));
		List<String> values = node.getCheckValue().orElse(List.of());
		List<NbtNode> next = node.getNext().orElse(List.of());

		if (next.isEmpty()) {
			if (group) {
				return new Raw(prefix, node);
			}
			return new Condition(path, values.isEmpty() ? Check.EXISTS : Check.EQUALS, new ArrayList<>(values));
		}
		if (!values.isEmpty()) {
			return new Raw(prefix, node);
		}

		if (next.size() == 1) {
			Entry child = parse(next.get(0), path, anchorSize);
			if (node.getNextMatchType() != NbtNodeMatch.NONE) {
				return child;
			}
			if (child instanceof Condition condition && !condition.getCheck().isNegated() && (!group || prefix.size() == anchorSize)
					&& getNegationHost(condition.getPath(), anchorSize) == (group ? -1 : path.size() - 1)) {
				condition.setCheck(condition.getCheck().negate());
				return condition;
			}
		}

		Group result = new Group(path, node.getNextMatchType(), new ArrayList<>());
		for (NbtNode child : next) {
			result.getEntries().add(parse(child, path, path.size()));
		}
		return result;
	}

	private static boolean isGroupNode(NbtNode node, List<Segment> prefix) {
		return NbtNode.GROUP_NAME.equals(node.getName()) && !isList(prefix);
	}

	private static Segment segmentOf(NbtNode node, List<Segment> prefix) {
		return new Segment(isList(prefix) ? NbtNode.ELEMENT_NAME : node.getName(), node.getType());
	}

	private static boolean isList(List<Segment> path) {
		return !path.isEmpty() && path.get(path.size() - 1).type() == NbtNodeType.LIST;
	}

	public static List<NbtNode> serialize(Group root) {
		List<NbtNode> nodes = new ArrayList<>();
		for (Entry entry : root.getEntries()) {
			nodes.add(serialize(entry, root.getAnchor()));
		}
		return nodes;
	}

	private static NbtNode serialize(Entry entry, List<Segment> anchor) {
		if (entry instanceof Raw raw) {
			return wrap(raw.getPrefix(), anchor.size(), raw.getPrefix().size(), raw.getNode());
		}

		if (entry instanceof Group group) {
			List<NbtNode> children = new ArrayList<>();
			for (Entry child : group.getEntries()) {
				children.add(serialize(child, group.getAnchor()));
			}
			List<Segment> groupAnchor = group.getAnchor();
			if (groupAnchor.size() == anchor.size()) {
				return createGroupNode(anchor, group.getMode(), children);
			}
			NbtNode host = createNode(groupAnchor.get(groupAnchor.size() - 1), null, group.getMode(), children);
			return wrap(groupAnchor, anchor.size(), groupAnchor.size() - 1, host);
		}

		Condition condition = (Condition) entry;
		List<Segment> path = condition.getPath();
		boolean hasValues = condition.getCheck().hasValues() && !condition.getValues().isEmpty();
		NbtNode leaf = createNode(path.get(path.size() - 1), hasValues ? new ArrayList<>(condition.getValues()) : null, NbtNodeMatch.ANY, null);
		if (!condition.getCheck().isNegated()) {
			return wrap(path, anchor.size(), path.size() - 1, leaf);
		}

		int host = getNegationHost(path, anchor.size());
		if (host == -1) {
			return createGroupNode(anchor, NbtNodeMatch.NONE, List.of(wrap(path, anchor.size(), path.size() - 1, leaf)));
		}
		NbtNode hostNode = createNode(path.get(host), null, NbtNodeMatch.NONE, List.of(wrap(path, host + 1, path.size() - 1, leaf)));
		return wrap(path, anchor.size(), host, hostNode);
	}

	private static int getNegationHost(List<Segment> path, int anchorSize) {
		int leaf = path.size() - 1;
		for (int i = leaf - 1; i >= anchorSize; i--) {
			if (path.get(i).type() == NbtNodeType.LIST) {
				return i;
			}
		}
		return leaf - 1 >= anchorSize ? leaf - 1 : -1;
	}

	private static NbtNode wrap(List<Segment> path, int from, int to, NbtNode inner) {
		NbtNode result = inner;
		for (int i = to - 1; i >= from; i--) {
			result = createNode(path.get(i), null, NbtNodeMatch.ANY, List.of(result));
		}
		return result;
	}

	private static NbtNode createGroupNode(List<Segment> anchor, NbtNodeMatch match, List<NbtNode> children) {
		NbtNodeType type = anchor.isEmpty() ? NbtNodeType.OBJECT : anchor.get(anchor.size() - 1).type();
		return new NbtNode(NbtNode.GROUP_NAME, type, Optional.empty(), match, Optional.of(new ArrayList<>(children)));
	}

	private static NbtNode createNode(Segment segment, @Nullable List<String> values, NbtNodeMatch match, @Nullable List<NbtNode> children) {
		return new NbtNode(
				segment.name(),
				segment.type(),
				Optional.ofNullable(values),
				match,
				children == null ? Optional.empty() : Optional.of(new ArrayList<>(children))
		);
	}

	public static boolean test(Entry entry, List<Segment> parentAnchor, ItemStack stack) {
		NbtNode node = wrap(parentAnchor, 0, parentAnchor.size(), serialize(entry, parentAnchor));
		return new NbtSpawnPredicate("Editor", new HashSet<>(List.of(node)), NbtNodeMatch.ALL).evaluate(stack).matched();
	}

	public static NbtSpawnPredicate.Evaluation evaluate(Group root, ItemStack stack) {
		return new NbtSpawnPredicate("Editor", new HashSet<>(serialize(root)), root.getMode()).evaluate(stack);
	}

	@Nullable
	public static Group findParent(Group group, Entry entry) {
		for (Entry child : group.getEntries()) {
			if (child == entry) {
				return group;
			}
			if (child instanceof Group childGroup) {
				Group parent = findParent(childGroup, entry);
				if (parent != null) {
					return parent;
				}
			}
		}
		return null;
	}

	public static void remove(Group root, Entry entry) {
		Group parent = findParent(root, entry);
		if (parent != null) {
			parent.getEntries().remove(entry);
			prune(root);
		}
	}

	public static void prune(Group group) {
		group.getEntries().removeIf((entry) -> {
			if (entry instanceof Group child) {
				prune(child);
				return child.getEntries().isEmpty();
			}
			return false;
		});
	}

	@Nullable
	public static Group group(Group root, List<Entry> selected, NbtNodeMatch mode) {
		if (selected.isEmpty()) {
			return null;
		}
		Group parent = findParent(root, selected.get(0));
		if (parent == null) {
			return null;
		}
		for (Entry entry : selected) {
			if (findParent(root, entry) != parent) {
				return null;
			}
		}

		List<Entry> ordered = new ArrayList<>();
		for (Entry entry : parent.getEntries()) {
			if (containsIdentity(selected, entry)) {
				ordered.add(entry);
			}
		}

		int index = parent.getEntries().indexOf(ordered.get(0));
		Group group = new Group(getCommonAnchor(parent, ordered, mode), mode, new ArrayList<>(ordered));
		parent.getEntries().removeIf((entry) -> containsIdentity(ordered, entry));
		parent.getEntries().add(Math.min(index, parent.getEntries().size()), group);
		return group;
	}

	public static boolean canGroup(Group root, List<Entry> selected) {
		if (selected.isEmpty()) {
			return false;
		}
		Group parent = findParent(root, selected.get(0));
		if (parent == null) {
			return false;
		}
		for (Entry entry : selected) {
			if (findParent(root, entry) != parent) {
				return false;
			}
		}
		return true;
	}

	public static void ungroup(Group root, Group group) {
		Group parent = findParent(root, group);
		if (parent == null) {
			return;
		}
		int index = parent.getEntries().indexOf(group);
		parent.getEntries().remove(index);
		parent.getEntries().addAll(index, group.getEntries());
	}

	private static boolean containsIdentity(List<Entry> entries, Entry entry) {
		for (Entry current : entries) {
			if (current == entry) {
				return true;
			}
		}
		return false;
	}

	private static List<Segment> getCommonAnchor(Group parent, List<Entry> entries, NbtNodeMatch mode) {
		List<Segment> common = null;
		for (Entry entry : entries) {
			List<Segment> position = getPosition(entry);
			if (common == null) {
				common = position;
				continue;
			}
			int size = 0;
			while (size < common.size() && size < position.size() && common.get(size).equals(position.get(size))) {
				size++;
			}
			common = common.subList(0, size);
		}

		List<Segment> anchor = common == null ? parent.getAnchor() : common;
		if (anchor.size() < parent.getAnchor().size()) {
			return parent.getAnchor();
		}
		if (mode == NbtNodeMatch.NONE) {
			for (int i = parent.getAnchor().size(); i < anchor.size(); i++) {
				if (anchor.get(i).name().equals(NbtNode.ELEMENT_NAME)) {
					return List.copyOf(anchor.subList(0, i));
				}
			}
		}
		return List.copyOf(anchor);
	}

	private static List<Segment> getPosition(Entry entry) {
		if (entry instanceof Condition condition) {
			return condition.getPath().subList(0, condition.getPath().size() - 1);
		}
		if (entry instanceof Group group) {
			return group.getAnchor();
		}
		return ((Raw) entry).getPrefix();
	}

	public static Group getTargetGroup(Group root, @Nullable Group selected, List<Segment> path) {
		Group current = selected;
		while (current != null) {
			if (current != root && startsWith(path, current.getAnchor()) && path.size() > current.getAnchor().size()) {
				return current;
			}
			current = findParent(root, current);
		}
		return root;
	}

	public static void addCondition(Group target, List<Segment> path, Check check, @Nullable String value) {
		for (Entry entry : target.getEntries()) {
			if (!(entry instanceof Condition condition) || !condition.getPath().equals(path) || condition.getCheck() != check) {
				continue;
			}
			if (value != null && !condition.getValues().contains(value)) {
				condition.getValues().add(value);
			}
			return;
		}
		List<String> values = new ArrayList<>();
		if (value != null) {
			values.add(value);
		}
		target.getEntries().add(new Condition(List.copyOf(path), check, values));
	}

	public static void collectConditions(Group group, List<Condition> conditions) {
		for (Entry entry : group.getEntries()) {
			if (entry instanceof Condition condition) {
				conditions.add(condition);
			} else if (entry instanceof Group child) {
				collectConditions(child, conditions);
			}
		}
	}

	public static boolean startsWith(List<Segment> path, List<Segment> prefix) {
		return path.size() >= prefix.size() && path.subList(0, prefix.size()).equals(prefix);
	}

	private static List<Segment> append(List<Segment> path, Segment segment) {
		List<Segment> result = new ArrayList<>(path);
		result.add(segment);
		return List.copyOf(result);
	}

	public static String formatPath(List<Segment> path) {
		StringBuilder builder = new StringBuilder();
		for (Segment segment : path) {
			if (segment.name().equals(NbtNode.ELEMENT_NAME)) {
				builder.append("[]");
				continue;
			}
			if (!builder.isEmpty()) {
				builder.append(" › ");
			}
			builder.append(segment.name());
		}
		return builder.toString();
	}

	public sealed interface Entry permits Condition, Group, Raw {

	}

	public enum Check {

		EXISTS,
		NOT_EXISTS,
		EQUALS,
		NOT_EQUALS;

		public boolean isNegated() {
			return this == NOT_EXISTS || this == NOT_EQUALS;
		}

		public boolean hasValues() {
			return this == EQUALS || this == NOT_EQUALS;
		}

		public Check negate() {
			return switch (this) {
				case EXISTS -> NOT_EXISTS;
				case NOT_EXISTS -> EXISTS;
				case EQUALS -> NOT_EQUALS;
				case NOT_EQUALS -> EQUALS;
			};
		}
	}

	public record Segment(String name, NbtNodeType type) {

	}

	@Getter
	@Setter
	@AllArgsConstructor
	public static final class Condition implements Entry {

		private List<Segment> path;
		private Check check;
		private List<String> values;

	}

	@Getter
	@Setter
	@AllArgsConstructor
	public static final class Group implements Entry {

		private List<Segment> anchor;
		private NbtNodeMatch mode;
		private List<Entry> entries;

	}

	@Getter
	@AllArgsConstructor
	public static final class Raw implements Entry {

		private final List<Segment> prefix;
		private final NbtNode node;

	}
}
