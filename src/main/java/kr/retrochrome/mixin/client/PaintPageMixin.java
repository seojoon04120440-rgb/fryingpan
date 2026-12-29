package kr.retrochrome.mixin.client;

import com.chromeware.client.cyberware.ColorEditor;
import com.chromeware.client.cyberware.PonderUi;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import java.util.stream.Stream;
import kr.retrochrome.PaintParts;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.client.jaw.HologramEditor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 원작 꾸미기 화면의 장비 목록에 만티드 스트라이더와 전갈 꼬리를 더한다. */
@Mixin(targets = "com.chromeware.client.cyberware.CustomizePage", remap = false)
public abstract class PaintPageMixin {
   @ModifyExpressionValue(
      method = {"rows", "reset"},
      at = @At(value = "FIELD", target = "Lcom/chromeware/client/cyberware/CustomizePage;ROWS:Ljava/util/List;")
   )
   private List<String> retrochrome$rows(List<String> rows) {
      return Stream.concat(rows.stream(), PaintParts.IMPLANTS.stream()).toList();
   }

   @Inject(method = "implantItem", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$item(String implant, CallbackInfoReturnable<ItemStack> cir) {
      if (PaintParts.of(implant) != null) {
         cir.setReturnValue(RetroChrome.IMPLANTS.get(retrochrome$of(implant)).toStack());
      }
   }

   @Inject(method = "installedImplant", at = @At("HEAD"), cancellable = true)
   private void retrochrome$installed(String implant, CallbackInfoReturnable<Boolean> cir) {
      if (PaintParts.of(implant) != null) {
         cir.setReturnValue(Minecraft.getInstance().player != null && retrochrome$of(implant).installed(Minecraft.getInstance().player));
      }
   }

   @Shadow
   @Final
   private PonderUi ui;

   @Shadow
   private String implant() {
      throw new AssertionError();
   }

   @Shadow
   private String part() {
      throw new AssertionError();
   }

   @Shadow
   private int editorY() {
      throw new AssertionError();
   }

   private boolean retrochrome$drawing() {
      return HologramEditor.ours(this.implant(), this.part());
   }

   /** 홀로그램을 고르면 색 편집기 자리에 그림판이 나온다. */
   @Inject(method = "target", at = @At("HEAD"), cancellable = true)
   private void retrochrome$target(CallbackInfoReturnable<ColorEditor.Target> cir) {
      if (this.retrochrome$drawing()) {
         cir.setReturnValue(null);
      }
   }

   @WrapOperation(
      method = "draw",
      at = @At(
         value = "INVOKE",
         target = "Lcom/chromeware/client/cyberware/ColorEditor;draw(Lnet/minecraft/client/gui/GuiGraphics;DDIILcom/chromeware/client/cyberware/ColorEditor$Target;)V"
      )
   )
   private void retrochrome$draw(ColorEditor editor, GuiGraphics g, double mx, double my, int x, int y, ColorEditor.Target target, Operation<Void> original) {
      if (this.retrochrome$drawing()) {
         HologramEditor.draw(g, this.ui, mx, my, x, y);
      } else {
         original.call(editor, g, mx, my, x, y, target);
      }
   }

   @WrapOperation(
      method = "click",
      at = @At(value = "INVOKE", target = "Lcom/chromeware/client/cyberware/ColorEditor;click(DDIILcom/chromeware/client/cyberware/ColorEditor$Target;)Z")
   )
   private boolean retrochrome$click(ColorEditor editor, double mx, double my, int x, int y, ColorEditor.Target target, Operation<Boolean> original) {
      return this.retrochrome$drawing() ? HologramEditor.click(this.ui, mx, my, x, y) : original.call(editor, mx, my, x, y, target);
   }

   @Inject(method = "drag", at = @At("HEAD"), cancellable = true)
   private void retrochrome$drag(double x, double y, double mx, double my, CallbackInfoReturnable<Boolean> cir) {
      if (this.retrochrome$drawing() && HologramEditor.drag(mx, my, 250, this.editorY())) {
         cir.setReturnValue(true);
      }
   }

   @Inject(method = "release", at = @At("HEAD"), cancellable = true)
   private void retrochrome$release(double mx, double my, CallbackInfoReturnable<Boolean> cir) {
      if (HologramEditor.release()) {
         cir.setReturnValue(true);
      }
   }

   @Inject(method = "leave", at = @At("HEAD"))
   private void retrochrome$leave(CallbackInfo ci) {
      HologramEditor.release();
   }

   @Inject(method = "changed", at = @At("HEAD"), cancellable = true)
   private void retrochrome$changed(String implant, String part, CallbackInfoReturnable<Boolean> cir) {
      if (HologramEditor.ours(implant, part)) {
         cir.setReturnValue(HologramEditor.changed());
      }
   }

   /** 부품 초기화, 모델 초기화, 모두 초기화가 그림에도 통한다. */
   @Inject(method = "reset", at = @At("TAIL"))
   private void retrochrome$reset(int kind, CallbackInfo ci) {
      if ((kind == 0 ? this.retrochrome$drawing() : kind == 2 || PaintParts.JAW.equals(this.implant())) && HologramEditor.changed()) {
         HologramEditor.reset();
      }
   }

   private static Retro retrochrome$of(String implant) {
      return implant.equals(PaintParts.TAIL) ? Retro.SCORPION_TAIL : implant.equals(PaintParts.JAW) ? Retro.HOLO_MANDIBLES : implant.equals(PaintParts.SHOTGUN) ? Retro.ARM_SHOTGUN : implant.equals(PaintParts.NANO) ? Retro.NANO_CORE : Retro.MANTID_STRIDERS;
   }
}
