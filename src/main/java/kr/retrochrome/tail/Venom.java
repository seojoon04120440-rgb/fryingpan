package kr.retrochrome.tail;

import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** 전갈 독. 보통 독과 달리 언데드에게도 통하고, 숨을 끊을 수도 있다. */
final class Venom extends MobEffect {
   Venom() {
      super(MobEffectCategory.HARMFUL, 0x8FD833);
      this.addAttributeModifier(Attributes.MOVEMENT_SPEED, RetroChrome.id("scorpion_venom"), -0.35, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
   }

   @Override
   public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
      return duration % 10 == 0;
   }

   @Override
   public boolean applyEffectTick(LivingEntity entity, int amplifier) {
      // 독 피해 때문에 바로 다음 공격이 막히지 않게 무적 시간을 되돌린다.
      int immune = entity.invulnerableTime;
      entity.invulnerableTime = 0;
      entity.hurt(entity.damageSources().magic(), RetroConfig.get(RetroConfig.VENOM_DAMAGE).floatValue() * 0.5F);
      entity.invulnerableTime = immune;
      return true;
   }
}
