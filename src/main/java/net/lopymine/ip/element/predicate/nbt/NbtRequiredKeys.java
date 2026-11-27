package net.lopymine.ip.element.predicate.nbt;

import java.util.*;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

public class NbtRequiredKeys {

	@Nullable
	public static Set<String> of(Collection<NbtNode> nodes, NbtNodeMatch match) {
		return combine(nodes, match, NbtRequiredKeys::ofRootNode);
	}

	@Nullable
	private static Set<String> ofRootNode(NbtNode node) {
		if (NbtSpawnPredicate.isSatisfiedWhenMissing(node)) {
			return null;
		}
		List<NbtNode> next = node.getNext().orElse(List.of());
		if (NbtNode.GROUP_NAME.equals(node.getName())) {
			return combine(next, node.getNextMatchType(), NbtRequiredKeys::ofRootNode);
		}
		if (!getComponentsNodeName().equals(node.getName())) {
			return null;
		}
		return combine(next, node.getNextMatchType(), NbtRequiredKeys::ofComponentNode);
	}

	@Nullable
	private static Set<String> ofComponentNode(NbtNode node) {
		if (NbtSpawnPredicate.isSatisfiedWhenMissing(node)) {
			return null;
		}
		if (NbtNode.GROUP_NAME.equals(node.getName())) {
			return combine(node.getNext().orElse(List.of()), node.getNextMatchType(), NbtRequiredKeys::ofComponentNode);
		}
		return Set.of(node.getName());
	}

	@Nullable
	private static Set<String> combine(Collection<NbtNode> nodes, NbtNodeMatch match, Function<NbtNode, Set<String>> function) {
		if (nodes.isEmpty()) {
			return null;
		}
		return switch (match) {
			case ALL -> {
				Set<String> narrowest = null;
				for (NbtNode node : nodes) {
					Set<String> keys = function.apply(node);
					if (keys != null && (narrowest == null || keys.size() < narrowest.size())) {
						narrowest = keys;
					}
				}
				yield narrowest;
			}
			case ANY -> {
				Set<String> union = new HashSet<>();
				for (NbtNode node : nodes) {
					Set<String> keys = function.apply(node);
					if (keys == null) {
						yield null;
					}
					union.addAll(keys);
				}
				yield union;
			}
			case NONE -> null;
		};
	}

	private static String getComponentsNodeName() {
		//? if >=1.20.5 {
		return "components";
		//?} else {
		/*return "tag";
		*///?}
	}
}
