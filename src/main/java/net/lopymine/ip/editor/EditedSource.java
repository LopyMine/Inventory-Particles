package net.lopymine.ip.editor;

import org.jetbrains.annotations.Nullable;

public interface EditedSource extends KeyInheritance {

	PackEditSession getSession();

	@Nullable
	Object getOriginalValue(String path);
}
