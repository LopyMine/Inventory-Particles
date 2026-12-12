package net.lopymine.ip.utils;

//? if <1.21.11 {
/*import net.lopymine.mossylib.extension.DrawContextExtension;
*///?}
//? if >=26.4 {
import net.minecraft.client.Minecraft;
//?}
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

public class WidgetUtils {

	//? if <1.21.11 {
	/*private static final float ABOVE_DEPTH = 300.0F;
	*///?}

	public static void render(AbstractWidget widget, GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		//? if >=26.4 {
		widget.extractRenderState(context);
		//?} elif >=26.1 {
		/*widget.extractRenderState(context, mouseX, mouseY, deltaTicks);
		*///?} else {
		/*widget.render(context, mouseX, mouseY, deltaTicks);
		*///?}
	}

	public static boolean isVisible(AbstractWidget widget) {
		//? if >=26.4 {
		return widget.isVisible();
		//?} else {
		/*return widget.visible;
		*///?}
	}

	public static void setVisible(AbstractWidget widget, boolean visible) {
		//? if >=26.4 {
		widget.setVisible(visible);
		//?} else {
		/*widget.visible = visible;
		*///?}
	}

	//? if >=26.4 {
	public static float getDeltaTicks() {
		return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}
	//?}

	public static void pushAbove(GuiGraphicsExtractor context) {
		//? if <1.21.11 {
		/*DrawContextExtension.push(context);
		DrawContextExtension.translate(context, 0.0F, 0.0F, ABOVE_DEPTH);
		*///?}
	}

	public static void popAbove(GuiGraphicsExtractor context) {
		//? if <1.21.11 {
		/*DrawContextExtension.pop(context);
		*///?}
	}
}
