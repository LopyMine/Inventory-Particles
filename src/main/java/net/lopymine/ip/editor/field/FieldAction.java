package net.lopymine.ip.editor.field;

public record FieldAction(String icon, String tooltipKey, Runnable action) {

	public static FieldAction override(Runnable action) {
		return new FieldAction("✎", "editor.field.action.override", action);
	}

	public static FieldAction reset(Runnable action) {
		return new FieldAction("⤓", "editor.field.action.reset", action);
	}

	public static FieldAction resetDefault(Runnable action) {
		return new FieldAction("↺", "editor.field.action.reset_default", action);
	}

	public static FieldAction resetOriginal(Runnable action) {
		return new FieldAction("⎌", "editor.field.action.reset_original", action);
	}

	public static FieldAction add(Runnable action) {
		return new FieldAction("+", "editor.field.action.add", action);
	}

	public static FieldAction addFallback(Runnable action) {
		return new FieldAction("+", "editor.field.action.add_fallback", action);
	}

	public static FieldAction duplicate(Runnable action) {
		return new FieldAction("⧉", "editor.field.action.duplicate", action);
	}

	public static FieldAction pickTextures(Runnable action) {
		return new FieldAction("⊞", "editor.field.action.pick_textures", action);
	}

	public static FieldAction pickTexture(Runnable action) {
		return new FieldAction("⌕", "editor.field.action.pick_texture", action);
	}

	public static FieldAction pickItem(Runnable action) {
		return new FieldAction("⌕", "editor.field.action.pick_item", action);
	}

	public static FieldAction pickTag(Runnable action) {
		return new FieldAction("⌕", "editor.field.action.pick_tag", action);
	}

	public static FieldAction pickSpawnArea(Runnable action) {
		return new FieldAction("⌕", "editor.field.action.pick_spawn_area", action);
	}

	public static FieldAction pickParticle(Runnable action) {
		return new FieldAction("⌕", "editor.field.action.pick_particle", action);
	}

	public static FieldAction pickNamespace(Runnable action) {
		return new FieldAction("⌕", "editor.field.action.pick_namespace", action);
	}

	public static FieldAction pickKeyword(Runnable action) {
		return new FieldAction("⌕", "editor.field.action.pick_keyword", action);
	}

	public static FieldAction togglePartial(Runnable action) {
		return new FieldAction("≈", "editor.field.action.toggle_partial", action);
	}

	public static FieldAction pickSamples(Runnable action) {
		return new FieldAction("◉", "editor.field.action.pick_samples", action);
	}

	public static FieldAction editNbt(Runnable action) {
		return new FieldAction("⌗", "editor.field.action.edit_nbt", action);
	}

	public static FieldAction pickColor(Runnable action) {
		return new FieldAction("◐", "editor.field.action.pick_color", action);
	}

	public static FieldAction delete(Runnable action) {
		return new FieldAction("✕", "editor.field.action.delete", action);
	}
}
