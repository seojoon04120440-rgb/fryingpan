package kr.fryingpan;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** 좌클릭 3단 콤보. 1타와 2타를 이어서 맞히면 3타에서 고무가 터진다. */
public final class GloveCombo {
	public static final Identifier BRACE_ID = FryingPanMod.id("glove_brace");

	private static final class State {
		PlayerEntity player;
		int step;              // 지금 낸 주먹 (0~2)
		boolean pending;       // 낸 주먹이 아직 맞지 않음
		boolean charged;       // 이번 타격의 공격 게이지가 충분했는지
		int chain;             // 이어서 맞힌 횟수
		int lastHit = -1000;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 이번 틱 동안만 넉백을 받지 않게 해 둔 대상 (연타 중에 밀려나지 않게) */
	private static final Set<LivingEntity> BRACED = new HashSet<>();

	private GloveCombo() {
	}

	static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (source.isOf(DamageTypes.PLAYER_ATTACK) && source.getAttacker() instanceof PlayerEntity attacker
					&& attacker.getMainHandStack().isOf(FryingPanMod.RUBBER_GLOVES)) {
				if (GloveRush.isHitting()) {
					entity.timeUntilRegen = 0;
					brace(entity);
				} else if (Strikes.weapon == null) {
					State state = STATES.get(attacker.getUuid());
					if (state != null && state.player == attacker && state.charged) {
						entity.timeUntilRegen = 0; // 빠른 연타가 무적 시간에 씹히지 않게
						if (state.step < 2) {
							brace(entity);
						}
					}
				}
			}
			return true;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (LivingEntity target : BRACED) {
				EntityAttributeInstance resistance = target.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
				if (resistance != null) {
					resistance.removeModifier(BRACE_ID);
				}
			}
			BRACED.clear();
			STATES.values().removeIf(state -> state.player.isRemoved() || !state.player.isAlive());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			STATES.clear();
			BRACED.clear();
		});
	}

	private static void brace(LivingEntity target) {
		EntityAttributeInstance resistance = target.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
		if (resistance != null && !resistance.hasModifier(BRACE_ID)) {
			resistance.addTemporaryModifier(
					new EntityAttributeModifier(BRACE_ID, 1.0, EntityAttributeModifier.Operation.ADD_VALUE));
			BRACED.add(target);
		}
	}

	private static State state(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player) {
			state = new State();
			state.player = player;
			STATES.put(player.getUuid(), state);
		}
		return state;
	}

	/** 클라이언트가 주먹을 냈다고 알려 왔다. 바로 뒤에 공격 패킷이 온다. */
	static void punch(PlayerEntity player, int step) {
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()
				|| !player.getMainHandStack().isOf(FryingPanMod.RUBBER_GLOVES) || GloveRush.isRushing(player)
				|| player.isUsingItem() || step < 0 || step > 2) {
			return;
		}
		State state = state(player);
		state.step = step;
		state.pending = true;
		GloveFx.send(player, GloveAnim.JAB + step, false); // 본인 화면은 이미 재생 중
		GloveFx.play(world, player, SoundEvents.ENTITY_PLAYER_ATTACK_NODAMAGE, 0.5F, step == 2 ? 0.8F : 1.5F);
	}

	/** 바닐라 공격이 시작되기 직전. 공격 게이지는 공격하면서 0 이 되므로 여기서 읽는다. */
	public static void beforeAttack(PlayerEntity player) {
		if (player.getWorld() instanceof ServerWorld
				&& player.getMainHandStack().isOf(FryingPanMod.RUBBER_GLOVES)) {
			state(player).charged = player.getAttackCooldownProgress(0.5F) >= GloveConfig.CHARGED;
		}
	}

	static void onHit(ServerWorld world, PlayerEntity player, ItemStack gloves, LivingEntity target) {
		State state = state(player);
		if (!state.pending || !state.charged) {
			return;
		}
		state.pending = false;
		int now = world.getServer().getTicks();
		if (now - state.lastHit > GloveConfig.COMBO_WINDOW) {
			state.chain = 0;
		}
		state.lastHit = now;
		if (state.step == 0) {
			state.chain = 1;
		} else if (state.step == state.chain) {
			state.chain++;
		} else {
			state.chain = 0;
		}

		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(GloveFx.PINK, at.x, at.y, at.z, 6, 0.2, 0.25, 0.2, 0.0);
		GloveFx.play(world, player, SoundEvents.ENTITY_SLIME_ATTACK, 0.6F, 1.5F - 0.2F * state.step);
		if (state.chain >= 3) {
			state.chain = 0;
			finisher(world, player, gloves, target);
		}
	}

	/** 3타: 방어구를 무시하는 파열 피해와 전방 광역 충격, 강한 넉백 */
	private static void finisher(ServerWorld world, PlayerEntity player, ItemStack gloves, LivingEntity primary) {
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		if (primary.isAlive()) {
			float extra = GloveConfig.COMBO_TRUE_DAMAGE + GloveConfig.BURST_COMBO_DAMAGE
					* KitchenEnchants.level(gloves, KitchenEnchants.COMBO_BURST);
			primary.timeUntilRegen = 0;
			primary.damage(world, GloveFx.burst(world, player), extra);
			push(world, player, gloves, primary, forward);
		}
		player.heal(GloveConfig.TASTY_HEAL * KitchenEnchants.level(gloves, KitchenEnchants.TASTY_HIT));
		int wave = KitchenEnchants.level(gloves, KitchenEnchants.SHOCKWAVE);
		double range = GloveConfig.COMBO_RANGE + GloveConfig.SHOCKWAVE_RANGE * wave;
		float areaDamage = GloveConfig.COMBO_AREA_DAMAGE + GloveConfig.SHOCKWAVE_DAMAGE * wave;
		Box area = player.getBoundingBox().expand(range + 1.0);
		for (LivingEntity target : Targets.find(world, player, area, true)) {
			if (target == primary || !GloveRush.inCone(player, target, range, GloveConfig.COMBO_ANGLE)
					|| (target instanceof PlayerEntity other && !player.shouldDamagePlayer(other))) {
				continue;
			}
			target.timeUntilRegen = 0;
			if (Strikes.hit(world, player, gloves, target, areaDamage)) {
				push(world, player, gloves, target, target.getPos().subtract(player.getPos()));
			}
		}
		HitFeel.shake(player, 1.4F);
		Vec3d at = primary.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(GloveFx.PINK, at.x, at.y, at.z, 30, 0.5, 0.5, 0.5, 0.0);
		Vec3d front = player.getPos().add(forward.multiply(1.4)).add(0.0, 1.0, 0.0);
		GloveFx.ring(world, front, 0.8, 16);
		GloveFx.ring(world, front, 1.6, 28);
		GloveFx.play(world, player, SoundEvents.ENTITY_SLIME_SQUISH, 1.4F, 0.7F);
		GloveFx.play(world, player, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 1.0F, 1.2F);
	}

	private static void push(ServerWorld world, PlayerEntity player, ItemStack gloves, LivingEntity target,
			Vec3d direction) {
		EntityAttributeInstance resistance = target.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
		if (resistance != null) {
			resistance.removeModifier(BRACE_ID); // 앞선 타격 때 붙여 둔 넉백 저항은 푼다.
		}
		Strikes.knockback(world, player, gloves, target, GloveConfig.COMBO_KNOCKBACK, direction.x, direction.z);
	}
}
