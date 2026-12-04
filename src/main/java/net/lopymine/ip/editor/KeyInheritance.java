package net.lopymine.ip.editor;

public interface KeyInheritance {

	default boolean isInherited(String key) {
		return false;
	}

	default boolean isOverridden(String key) {
		return false;
	}

	default void overrideKey(String key) {
	}

	default void resetKey(String key) {
	}
}
