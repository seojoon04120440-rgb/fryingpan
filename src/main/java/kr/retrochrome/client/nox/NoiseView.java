package kr.retrochrome.client.nox;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Random;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.nox.Blackwall;
import kr.retrochrome.nox.Blackwall.Noise;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** 감염된 상대의 몸이 붉은 조각으로 어긋나 보인다. 많이 쌓일수록 심하고, 먹히는 순간 터져 나간다. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class NoiseView {
   private static final int[] LIGHT = {0xFFB3120E, 0xFF5A0808, 0xFFE8281E, 0xFFFF7A60, 0xFFFF3A26};
   private static final int[] DARK = {0xFF16090A, 0xFF0C0506, 0xFF240B0C, 0xFF3A0E0E, 0xFFFF3A26};
   private static final float BURST = 12.0F;

   private NoiseView() {
   }

   @SubscribeEvent
   public static void after(RenderLivingEvent.Post<?, ?> event) {
      LivingEntity host = event.getEntity();
      Noise noise = Blackwall.noise(host);
      float since = host.level().getGameTime() - noise.burst() + event.getPartialTick();
      boolean burst = since >= 0.0F && since < BURST;
      if (noise.amount() <= 0 && !burst || host.isInvisible()) {
         return;
      }
      double far = Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(host);
      if (far > 80.0 * 80.0) {
         return;
      }
      PoseStack stack = event.getPoseStack();
      // 붓 두 개를 번갈아 쓸 수 없어서, 같은 난수로 빛나는 조각과 검은 조각을 차례로 그린다.
      for (boolean glow : new boolean[]{false, true}) {
         ChromePen pen = new ChromePen(
            stack.last(), event.getMultiBufferSource().getBuffer(glow ? RenderType.eyes(ChromePen.TEXTURE) : RenderType.entityCutoutNoCull(ChromePen.TEXTURE)),
            glow ? LightTexture.FULL_BRIGHT : event.getPackedLight(), OverlayTexture.NO_OVERLAY, glow ? LIGHT : DARK
         );
         draw(pen, glow, host, noise, burst ? since : -1.0F, far > 32.0 * 32.0 ? 0.4F : 1.0F);
      }
   }

   private static void draw(ChromePen pen, boolean glow, LivingEntity host, Noise noise, float since, float detail) {
      float wide = host.getBbWidth() * 8.0F;
      float tall = host.getBbHeight() * 16.0F;
      if (noise.amount() > 0) {
         float level = noise.amount() / (float)Blackwall.FULL;
         // 두 틱마다 자리를 바꿔 지직거리게 한다.
         Random random = new Random((host.level().getGameTime() / 2L) * 31L + host.getId() * 7919L);
         slabs(pen, glow, random, wide, tall, (int)((6.0F + 36.0F * level) * detail), 0.9F + 2.6F * level * level, level);
      }
      if (since >= 0.0F) {
         shatter(pen, glow, host.getId(), wide, tall, since);
      }
   }

   private static void slabs(ChromePen pen, boolean glow, Random random, float wide, float tall, int count, float slip, float level) {
      for (int i = 0; i < count; i++) {
         float y = random.nextFloat() * tall;
         float turn = random.nextInt(4) * Mth.HALF_PI;
         float along = (random.nextFloat() * 2.0F - 1.0F) * wide + (random.nextFloat() - 0.5F) * slip * 2.0F;
         float length = 0.6F + random.nextFloat() * wide * (0.4F + 0.6F * level);
         float height = 0.35F + random.nextFloat() * (0.5F + 0.6F * level);
         float out = wide + 0.15F + random.nextFloat() * slip * 0.6F;
         int part = random.nextInt(5);
         if (random.nextFloat() < 0.7F != glow) {
            continue;
         }
         pen.frame.rotationY(turn);
         pen.box(part, along - length, along + length, y, y + height, out, out + 0.35F);
      }
   }

   private static void shatter(ChromePen pen, boolean glow, int seed, float wide, float tall, float time) {
      Random random = new Random(seed);
      float t = time / BURST;
      float far = 1.0F - (1.0F - t) * (1.0F - t);
      for (int i = 0; i < 90; i++) {
         float turn = random.nextFloat() * Mth.TWO_PI;
         float y = random.nextFloat() * tall;
         float reach = wide * 0.7F + far * (6.0F + random.nextFloat() * 22.0F);
         float half = (0.35F + random.nextFloat() * 0.8F) * (1.0F - t);
         float rise = (random.nextFloat() - 0.3F) * 14.0F * far - 10.0F * t * t;
         int part = random.nextInt(5);
         float spin = random.nextFloat() - 0.5F;
         if (i % 3 != 0 != glow) {
            continue;
         }
         pen.frame.translation(Mth.sin(turn) * reach, y + rise, Mth.cos(turn) * reach).rotateY(turn).rotateX(time * 0.4F * spin);
         pen.box(part, -half * 1.6F, half * 1.6F, -half * 0.6F, half * 0.6F, -half, half);
      }
   }
}
