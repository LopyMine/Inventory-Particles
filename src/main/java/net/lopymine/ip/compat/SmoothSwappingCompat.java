package net.lopymine.ip.compat;

//? if smooth-swapping {
/*import dev.shwg.smoothswapping.ItemStackAccessor;
import net.lopymine.mossylib.loader.MossyLoader;
*///?}
import net.minecraft.world.item.ItemStack;

public class SmoothSwappingCompat {

	//? if smooth-swapping {
	/*private static final String MOD_ID = "smoothswapping";
	private static final String VERSION_WITHOUT_ACCESSOR = "0.9.2";
	private static final boolean SUPPORTED = MossyLoader.isModLoaded(MOD_ID, false) && !MossyLoader.getModVersion(MOD_ID).startsWith(VERSION_WITHOUT_ACCESSOR);
	*///?}

	private SmoothSwappingCompat() {
		throw new IllegalStateException("Compat class");
	}

	public static boolean isMovingStack(ItemStack stack) {
		//? if smooth-swapping {
		/*return SUPPORTED && ((ItemStackAccessor) (Object) stack).smooth_Swapping$isSwapStack();
		*///?} else {
		return false;
		//?}
	}

}
