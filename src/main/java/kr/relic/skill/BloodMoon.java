package kr.relic.skill;

import java.util.ArrayList;
import java.util.List;

import kr.relic.blade.BladeConfig;
import kr.relic.blade.Motion;
import kr.relic.fx.Fx;
import kr.relic.fx.Phantoms;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

/**
 * Lv.5 적혈 두 번째 궁극기 [혈월 낙인] (웅크리고 X): 머리 위로 붉은 달이 떠오르고 16블록 안의 적에게 낙인이 찍힌다.
 * 1.5초 뒤 낙인 찍힌 모두를 거대한 붉은 초승달이 벤다 (14 피해, 체력 30% 이하는 처형). 주인은 힘 II 8초.
 */
public class BloodMoon extends SkillSession {
	private static final int RED = 0xFF1E2E;
	private static final int BRAND = 10;
	private static final int CUT = 30;
	private final List<LivingEntity> branded = new ArrayList<>();
	private final Vec3d moonAt;

	public BloodMoon(ServerPlayerEntity player, int slot) {
		super(slot);
		ServerWorld world = player.getServerWorld();
		moonAt = player.getPos().add(0, 9, 0);
		Phantoms.Ghost moon = Phantoms.spawn(world, Phantoms.Kind.MOON, 0xFFFFFF, moonAt, new org.joml.Quaternionf(), 7.0F, CUT + 10, true);
		moon.fade = 12;
		Fx.glow(world, moonAt, RED, 14.0F, CUT + 10).fade = 12;
		world.playSound(null, player.getX(), player.getY() + 1, player.getZ(), RelicSounds.ULT_FURY, SoundCategory.PLAYERS, 1.5F, 0.6F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.ULT2_FURY.ordinal(), false));
		Fx.screen(player, RelicNet.ScreenFxPayload.VIGNETTE, 0xC0A00010, CUT + 6);
	}

	@Override
	protected boolean step(ServerPlayerEntity player, ItemStack blade) {
		ServerWorld world = player.getServerWorld();
		if (tick == BRAND) {
			for (LivingEntity e : Targets.enemiesAround(player, player.getPos(), BladeConfig.MOON_RANGE)) {
				branded.add(e);
				e.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, CUT - BRAND + 10, 0, false, false));
				Phantoms.Ghost mark = Fx.circle(world, Phantoms.Kind.RUNE, e.getPos().add(0, e.getHeight() + 0.6, 0), RED, 1.4F, CUT - BRAND, 2.0F);
				mark.step = g -> {
					g.pos = e.getPos().add(0, e.getHeight() + 0.6, 0);
					g.rot = new org.joml.Quaternionf().rotationX((float) (-Math.PI / 2)).rotateZ(4.0F * (float) Math.PI * g.progress());
				};
			}
			RelicNet.send(player, new RelicNet.ShakePayload(0.3F, 8));
		}
		if (tick == CUT) {
			for (LivingEntity e : branded) {
				if (!e.isAlive()) {
					continue;
				}
				boolean execute = !Targets.isBoss(e) && e.getHealth() / e.getMaxHealth() <= BladeConfig.MOON_EXECUTE;
				e.timeUntilRegen = 0;
				e.damage(world, world.getDamageSources().playerAttack(player), execute ? 1000.0F : BladeConfig.MOON_DAMAGE);
				Vec3d c = e.getBoundingBox().getCenter();
				Fx.slash(world, c, c.subtract(moonAt), RED, 4.5F, world.getRandom().nextInt(90) - 45, 9, 0);
				Fx.streak(world, moonAt, c, RED, 0.8F, 6);
			}
			player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 160, 1));
			world.playSound(null, player.getX(), player.getY() + 1, player.getZ(), RelicSounds.EVOLVE_BURST, SoundCategory.PLAYERS, 1.3F, 0.8F);
			RelicNet.send(player, new RelicNet.ShakePayload(0.9F, 14));
			Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0xB0FF1030, 10);
		}
		return tick < CUT + 4;
	}

	public int branded() {
		return branded.size();
	}
}
