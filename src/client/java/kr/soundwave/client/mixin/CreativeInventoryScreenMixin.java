package kr.soundwave.client.mixin;

import kr.soundwave.client.TabBanners;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 사운드 웨이브 탭의 구역 배너: 배경을 그린 뒤, 아이템을 그리기 전에 배너를 깐다. */
@Mixin(CreativeInventoryScreen.class)
public abstract class CreativeInventoryScreenMixin extends HandledScreen<CreativeInventoryScreen.CreativeScreenHandler> {
	private CreativeInventoryScreenMixin(CreativeInventoryScreen.CreativeScreenHandler handler, PlayerInventory inventory,
			Text title) {
		super(handler, inventory, title);
	}

	@Inject(method = "drawBackground", at = @At("TAIL"))
	private void soundwave$sectionBanners(DrawContext context, float delta, int mouseX, int mouseY, CallbackInfo ci) {
		TabBanners.draw(context, this.handler, this.x, this.y, this.textRenderer);
	}
}
