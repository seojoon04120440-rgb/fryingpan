package kr.fryingpan;

import java.util.List;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.server.MinecraftServer;

/** 접속하면 모드의 조합법을 조합법 책에 모두 열어 준다. (친구들이 따로 찾아보지 않아도 되게) */
public final class RecipeUnlock {
	private RecipeUnlock() {
	}

	static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				handler.getPlayer().unlockRecipes(recipes(server)));
	}

	public static List<RecipeEntry<?>> recipes(MinecraftServer server) {
		return server.getRecipeManager().values().stream()
				.filter(entry -> entry.id().getValue().getNamespace().equals(FryingPanMod.MOD_ID))
				.<RecipeEntry<?>>map(entry -> entry)
				.toList();
	}
}
