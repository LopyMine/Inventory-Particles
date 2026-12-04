package net.lopymine.ip.editor.family;

import java.util.*;
import net.lopymine.ip.editor.family.FamilyCoverage.Status;

public enum CoverageFilter {

	ALL,
	WINNER,
	OVERRIDDEN,
	EXCLUDED,
	BLOCKED;

	public boolean test(Status status) {
		return switch (this) {
			case ALL -> true;
			case WINNER -> status == Status.WINNER;
			case OVERRIDDEN -> status == Status.OVERRIDDEN;
			case EXCLUDED -> status == Status.EXCLUDED;
			case BLOCKED -> status == Status.OWN_CONFIG || status == Status.DISABLED || status == Status.VANILLA;
		};
	}

	public CoverageFilter next(int direction) {
		CoverageFilter[] values = values();
		return values[Math.floorMod(this.ordinal() + direction, values.length)];
	}

	public String getKey() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
