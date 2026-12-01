package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

/** 압정이 대상에게 거는 부위별 저주. 결속 대상과 전이 대상이 함께 쓴다. */
public final class HexCurse {
	static final ParticleEffect PURPLE = new DustParticleEffect(0x7B2FBE, 1.0F);
	static final ParticleEffect VOID = new DustParticleEffect(0x1B0A24, 1.6F);
	static final ParticleEffect BLOOD = new DustParticleEffect(0x9B0F1E, 1.0F);

	private static final Identifier SPEED = FryingPanMod.id("hex_legs_speed");
	private static final Identifier JUMP = FryingPanMod.id("hex_legs_jump");
	private static final Identifier POWER = FryingPanMod.id("hex_throat_damage");
	private static final Identifier TEMPO = FryingPanMod.id("hex_throat_speed");
	private static final Identifier SIGHT = FryingPanMod.id("hex_eye_range");

	private static final class Hex {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		final int[] until = new int[4]; // 눈, 심장, 다리, 목
		int rootUntil;
		int bleedUntil;
		int nextBeat;
		int nextBleed;
		int swings;
	}

	private static final Map<UUID, Hex> HEXES = new HashMap<>();

	private HexCurse() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HexCurse::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			HEXES.values().forEach(hex -> strip(hex.target));
			HEXES.clear();
		});
		// 눈이 먼 적의 공격은 한 번 걸러 한 번 빗나간다.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(source.getAttacker() instanceof LivingEntity attacker) || attacker == entity
					|| !isBlinded(attacker)) {
				return true;
			}
			if (HEXES.get(attacker.getUuid()).swings++ % 2 != 0) {
				return true;
			}
			if (entity.getWorld() instanceof ServerWorld world) {
				world.spawnParticles(ParticleTypes.SMOKE, attacker.getX(), attacker.getEyeY(), attacker.getZ(), 12,
						0.25, 0.2, 0.25, 0.02);
				ShearSkills.play(world, attacker.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_NODAMAGE, 1.0F, 0.6F);
			}
			return false;
		});
	}

	private static Hex find(LivingEntity target) {
		Hex hex = HEXES.get(target.getUuid());
		return hex != null && hex.target == target ? hex : null;
	}

	/** 남은 틱. 걸려 있지 않으면 0 */
	public static int remaining(LivingEntity target, int slot) {
		Hex hex = find(target);
		return hex == null || target.getServer() == null ? 0
				: Math.max(0, hex.until[slot] - target.getServer().getTicks());
	}

	public static boolean isBlinded(LivingEntity target) {
		return remaining(target, HexSkills.EYE) > 0;
	}

	public static boolean isChoked(LivingEntity target) {
		return remaining(target, HexSkills.THROAT) > 0;
	}

	/** 심장에 압정이 꽂힌 대상이 받는 피해 배율 */
	public static float amplify(LivingEntity target) {
		return remaining(target, HexSkills.HEART) > 0 ? 1.0F + HexDollConfig.HEART_AMPLIFY : 1.0F;
	}

	private static Hex hex(PlayerEntity owner, ItemStack stack, LivingEntity target) {
		Hex hex = find(target);
		if (hex == null) {
			hex = new Hex();
			hex.target = target;
			HEXES.put(target.getUuid(), hex);
		}
		hex.owner = owner;
		hex.stack = stack;
		return hex;
	}

	/** 부위(slot)의 저주를 건다. scale 은 전이 대상이면 줄어든 지속 시간, extra 는 인챈트로 늘어난 시간 */
	static void apply(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int slot,
			float scale, int extra) {
		if (!target.isAlive()) {
			return;
		}
		Hex hex = hex(owner, stack, target);
		int now = world.getServer().getTicks();
		boolean boss = MeatHookSkills.boss(target);
		int base = switch (slot) {
			case HexSkills.EYE -> HexDollConfig.BLIND_TICKS;
			case HexSkills.HEART -> HexDollConfig.HEART_TICKS;
			case HexSkills.LEGS -> HexDollConfig.ROOT_TICKS + HexDollConfig.SLOW_TICKS;
			default -> HexDollConfig.THROAT_TICKS;
		};
		int ticks = Math.round((base + extra) * scale);
		hex.until[slot] = Math.max(hex.until[slot], now + ticks);
		switch (slot) {
			case HexSkills.EYE -> {
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, ticks, 0), owner);
				if (target instanceof MobEntity mob) {
					mob.setTarget(null);
				}
				if (!boss) {
					Stuns.stun(world, target, Math.round(HexDollConfig.BLIND_STAGGER * scale));
				}
			}
			case HexSkills.HEART -> hex.nextBeat = now + HexDollConfig.HEART_INTERVAL;
			case HexSkills.LEGS -> hex.rootUntil = boss ? 0 : now + Math.round(HexDollConfig.ROOT_TICKS * scale);
			default -> {
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, ticks, 0), owner);
				Stuns.calm(target);
			}
		}
		refresh(hex, now);
	}

	static void bleed(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int ticks) {
		if (!target.isAlive()) {
			return;
		}
		Hex hex = hex(owner, stack, target);
		int now = world.getServer().getTicks();
		if (hex.bleedUntil <= now) {
			hex.nextBleed = now + HexDollConfig.BLEED_INTERVAL;
		}
		hex.bleedUntil = Math.max(hex.bleedUntil, now + ticks);
	}

	/** 압정을 뽑는다: 부위별 저주를 모두 지운다. (출혈은 남는다) */
	static void clearPins(LivingEntity target) {
		Hex hex = find(target);
		if (hex == null || target.getServer() == null) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			hex.until[i] = 0;
		}
		hex.rootUntil = 0;
		target.removeStatusEffect(StatusEffects.BLINDNESS);
		refresh(hex, target.getServer().getTicks());
	}

	/** 결속 전환: 남은 부위 저주를 새 대상에게 옮긴다. */
	static void move(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity from, LivingEntity to) {
		int[] left = new int[4];
		for (int i = 0; i < 4; i++) {
			left[i] = remaining(from, i);
		}
		clearPins(from);
		for (int i = 0; i < 4; i++) {
			if (left[i] <= 0) {
				continue;
			}
			Hex hex = hex(owner, stack, to);
			int now = world.getServer().getTicks();
			hex.until[i] = Math.max(hex.until[i], now + left[i]);
			if (i == HexSkills.EYE) {
				to.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, left[i], 0), owner);
			} else if (i == HexSkills.HEART) {
				hex.nextBeat = now + HexDollConfig.HEART_INTERVAL;
			} else if (i == HexSkills.THROAT) {
				to.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, left[i], 0), owner);
			}
			refresh(hex, now);
		}
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (Hex hex : List.copyOf(HEXES.values())) {
			LivingEntity target = hex.target;
			// 저주를 건 사람이 나가거나 다시 태어나면 저주도 풀린다.
			if (target.isRemoved() || !target.isAlive() || hex.owner.isRemoved()
					|| !(target.getWorld() instanceof ServerWorld world)) {
				strip(target);
				HEXES.remove(target.getUuid(), hex);
				continue;
			}
			refresh(hex, now);
			if (hex.until[HexSkills.HEART] > 0 && now >= hex.nextBeat && hex.nextBeat <= hex.until[HexSkills.HEART]) {
				hex.nextBeat = now + HexDollConfig.HEART_INTERVAL;
				HexSkills.curse(world, hex.owner, hex.stack, target, HexDollConfig.HEART_DAMAGE);
				world.spawnParticles(BLOOD, target.getX(), target.getBodyY(0.65), target.getZ(), 8, 0.2, 0.2, 0.2, 0.0);
				ShearSkills.play(world, target.getPos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.3F, 1.4F);
			}
			if (hex.bleedUntil > 0 && now >= hex.nextBleed && hex.nextBleed <= hex.bleedUntil) {
				hex.nextBleed = now + HexDollConfig.BLEED_INTERVAL;
				HexSkills.curse(world, hex.owner, hex.stack, target, HexDollConfig.BLEED_DAMAGE);
				world.spawnParticles(BLOOD, target.getX(), target.getBodyY(0.4), target.getZ(), 6, 0.25, 0.3, 0.25, 0.0);
			}
			if (now % 4 == 0) {
				particles(world, hex, now);
			}
			if (now >= hex.bleedUntil && now >= hex.until[0] && now >= hex.until[1] && now >= hex.until[2]
					&& now >= hex.until[3]) {
				strip(target);
				HEXES.remove(target.getUuid(), hex);
			}
		}
	}

	/** 부위마다 다른 자리에서 저주가 새어 나온다. */
	private static void particles(ServerWorld world, Hex hex, int now) {
		LivingEntity t = hex.target;
		if (now < hex.until[HexSkills.EYE]) {
			world.spawnParticles(ParticleTypes.SQUID_INK, t.getX(), t.getEyeY(), t.getZ(), 3, 0.2, 0.08, 0.2, 0.01);
		}
		if (now < hex.until[HexSkills.LEGS]) {
			double radius = t.getWidth() * 0.7 + 0.15;
			for (int i = 0; i < 5; i++) {
				double angle = i * Math.PI * 2.0 / 5.0 + now * 0.12;
				world.spawnParticles(PURPLE, t.getX() + Math.cos(angle) * radius,
						t.getY() + (now < hex.rootUntil ? 0.35 : 0.15), t.getZ() + Math.sin(angle) * radius, 1, 0.0,
						0.0, 0.0, 0.0);
			}
		}
		if (now < hex.until[HexSkills.THROAT]) {
			world.spawnParticles(ParticleTypes.WITCH, t.getX(), t.getBodyY(0.78), t.getZ(), 2, 0.2, 0.05, 0.2, 0.0);
		}
	}

	/** 지금 상태에 맞는 능력치 보정을 건다. */
	private static void refresh(Hex hex, int now) {
		LivingEntity target = hex.target;
		boolean legs = now < hex.until[HexSkills.LEGS];
		boolean root = legs && now < hex.rootUntil;
		modifier(target, EntityAttributes.MOVEMENT_SPEED, SPEED,
				!legs ? 0.0 : root ? HexDollConfig.ROOT_SPEED : HexDollConfig.SLOW_SPEED);
		modifier(target, EntityAttributes.JUMP_STRENGTH, JUMP, root ? -1.0 : 0.0);
		boolean throat = now < hex.until[HexSkills.THROAT];
		modifier(target, EntityAttributes.ATTACK_DAMAGE, POWER, throat ? HexDollConfig.THROAT_DAMAGE : 0.0);
		modifier(target, EntityAttributes.ATTACK_SPEED, TEMPO, throat ? HexDollConfig.THROAT_ATTACK_SPEED : 0.0);
		modifier(target, EntityAttributes.FOLLOW_RANGE, SIGHT,
				now < hex.until[HexSkills.EYE] ? HexDollConfig.BLIND_SIGHT : 0.0);
	}

	private static void strip(LivingEntity target) {
		modifier(target, EntityAttributes.MOVEMENT_SPEED, SPEED, 0.0);
		modifier(target, EntityAttributes.JUMP_STRENGTH, JUMP, 0.0);
		modifier(target, EntityAttributes.ATTACK_DAMAGE, POWER, 0.0);
		modifier(target, EntityAttributes.ATTACK_SPEED, TEMPO, 0.0);
		modifier(target, EntityAttributes.FOLLOW_RANGE, SIGHT, 0.0);
	}

	private static void modifier(LivingEntity target, RegistryEntry<EntityAttribute> attribute, Identifier id,
			double value) {
		EntityAttributeInstance instance = target.getAttributeInstance(attribute);
		if (instance == null) {
			return;
		}
		EntityAttributeModifier old = instance.getModifier(id);
		if (old != null && old.value() == value) {
			return;
		}
		if (old != null) {
			instance.removeModifier(id);
		}
		if (value != 0.0) {
			instance.addTemporaryModifier(new EntityAttributeModifier(id, value,
					EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}
}
