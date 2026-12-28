package kr.retrochrome.jaw;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** 물린 상대에게 걸리는 효과. 능력치 변화만 있다. */
final class JawEffect extends MobEffect {
   JawEffect(int color) {
      super(MobEffectCategory.HARMFUL, color);
   }
}
