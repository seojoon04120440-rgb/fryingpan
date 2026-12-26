package rctest;
import mezz.jei.api.*; import mezz.jei.api.constants.*; import mezz.jei.api.recipe.*; import mezz.jei.api.runtime.*; import net.minecraft.resources.ResourceLocation; import net.minecraft.world.item.*;
@JeiPlugin public class Jei implements IModPlugin {
  static IJeiRuntime rt; public ResourceLocation getPluginUid(){return ResourceLocation.parse("rctest:jei");} public void onRuntimeAvailable(IJeiRuntime r){rt=r;}
  static void show(ItemStack s){ rt.getRecipesGui().show(rt.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT,VanillaTypes.ITEM_STACK,s)); }
}
