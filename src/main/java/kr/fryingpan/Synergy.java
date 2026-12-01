package kr.fryingpan;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * 무기끼리의 연계. 어떤 무기는 적에게 표식을 남기고, 다른 무기가 그 표식을 터뜨린다.
 * 맞은 순간에는 기록만 하고, 연계 피해는 틱이 끝날 때 준다. (피해 처리 도중에 다시 피해를 주지 않게)
 */
public final class Synergy {
	public enum Mark {
		OIL(ParticleTypes.DRIPPING_HONEY, 160),
		FLOUR(ParticleTypes.WHITE_ASH, 160),
		WET(ParticleTypes.FALLING_WATER, 160),
		AIR(ParticleTypes.CLOUD, 70),
		CHEESE(ParticleTypes.WAX_ON, 160);

		private final ParticleEffect particle;
		private final int ticks;

		Mark(ParticleEffect particle, int ticks) {
			this.particle = particle;
			this.ticks = ticks;
		}
	}

	/** 같은 대상에게 연계가 다시 터지기까지의 시간 */
	private static final int REPEAT_DELAY = 30;
	private static final float SET_BONUS = 1.5F;
	private static final float MASTER_BONUS = 2.0F;
	private static final RegistryKey<DamageType> DAMAGE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("synergy"));
	private static final RegistryKey<DamageType> BLEEDING =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("bleeding"));

	private static final class State {
		LivingEntity target;
		final Map<Mark, Integer> marks = new EnumMap<>(Mark.class);
		int readyAt;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Runnable> PENDING = new ArrayList<>();

	private Synergy() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (!blocked) {
				onDamage(entity, source);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!PENDING.isEmpty()) {
				List<Runnable> run = new ArrayList<>(PENDING);
				PENDING.clear();
				run.forEach(Runnable::run);
			}
			int now = server.getTicks();
			STATES.values().removeIf(state -> {
				state.marks.values().removeIf(until -> now >= until);
				if (state.target.isRemoved() || !state.target.isAlive()
						|| (state.marks.isEmpty() && now >= state.readyAt)) {
					return true;
				}
				// 표식은 반 초에 한 번만 보여 준다.
				if (now % 10 == 0 && state.target.getWorld() instanceof ServerWorld world) {
					for (Mark mark : state.marks.keySet()) {
						world.spawnParticles(mark.particle, state.target.getX(), state.target.getBodyY(0.8),
								state.target.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
					}
				}
				return false;
			});
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			STATES.clear();
			PENDING.clear();
		});
	}

	public static boolean marked(LivingEntity target, Mark mark) {
		State state = STATES.get(target.getUuid());
		return state != null && state.target == target && state.marks.containsKey(mark);
	}

	private static State state(LivingEntity target) {
		State state = STATES.get(target.getUuid());
		if (state == null || state.target != target) {
			state = new State();
			state.target = target;
			STATES.put(target.getUuid(), state);
		}
		return state;
	}

	private static void mark(ServerWorld world, LivingEntity target, Mark mark) {
		state(target).marks.put(mark, world.getServer().getTicks() + mark.ticks);
	}

	private static void onDamage(LivingEntity target, DamageSource source) {
		if (!(source.getAttacker() instanceof PlayerEntity player) || target == player
				|| !(target.getWorld() instanceof ServerWorld world)
				|| source.isOf(DAMAGE) || source.isOf(BLEEDING) || source.isOf(DamageTypes.THORNS)) {
			return;
		}
		ItemStack stack = Strikes.weapon != null ? Strikes.weapon : player.getMainHandStack();
		hit(world, player, target, weaponOf(source, stack.getItem()));
	}

	/** 장판처럼 나중에 들어오는 피해는 지금 손에 든 것과 상관없이 원래 무기로 친다. */
	private static Item weaponOf(DamageSource source, Item held) {
		String type = source.getTypeRegistryEntry().getKey().map(key -> key.getValue().toString()).orElse("");
		return switch (type) {
			case "fryingpan:sauce", "fryingpan:sauce_burst" -> FryingPanMod.SAUCE_BOTTLES;
			case "fryingpan:emp" -> FryingPanMod.INDUCTION;
			case "fryingpan:rubber_burst" -> FryingPanMod.RUBBER_GLOVES;
			case "fryingpan:tenderize", "fryingpan:mince" -> FryingPanMod.MEAT_TENDERIZER;
			case "fryingpan:toast" -> FryingPanMod.TOASTER_LAUNCHER;
			case "fryingpan:snip", "fryingpan:guillotine" -> FryingPanMod.KITCHEN_SHEARS;
			case "fryingpan:microwave", "fryingpan:microwave_pierce", "fryingpan:overheat" -> FryingPanMod.MICROWAVE_CANNON;
			case "fryingpan:grate", "fryingpan:cheese_blizzard" -> FryingPanMod.CHEESE_GRATER;
			default -> held;
		};
	}

	/** weapon 으로 target 을 맞혔을 때의 연계와 표식 */
	private static void hit(ServerWorld world, PlayerEntity player, LivingEntity target, Item weapon) {
		State state = STATES.get(target.getUuid());
		boolean ready = state == null || state.target != target || world.getServer().getTicks() >= state.readyAt;

		if (weapon == FryingPanMod.TOASTER_LAUNCHER && ready && sandwichReady(target)) {
			react(world, target, () -> sandwich(world, player, target));
		} else if (weapon == FryingPanMod.CULINARY_TORCH && ready) {
			if (consume(target, Mark.OIL)) {
				react(world, target, () -> greaseFire(world, player, target));
			} else if (consume(target, Mark.FLOUR)) {
				react(world, target, () -> dustBlast(world, player, target));
			} else if (consume(target, Mark.CHEESE)) {
				react(world, target, () -> gratin(world, player, target));
			}
		} else if (weapon == FryingPanMod.INDUCTION && ready
				&& (consume(target, Mark.WET) || target.isTouchingWaterOrRain())) {
			react(world, target, () -> shortCircuit(world, player, target));
		} else if (weapon == FryingPanMod.SAUCE_BOTTLES && ready && target.isOnFire()) {
			react(world, target, () -> steam(world, player, target));
		} else if ((weapon == FryingPanMod.ROLLING_PIN || weapon == FryingPanMod.RUBBER_GLOVES) && ready
				&& !target.isOnGround() && consume(target, Mark.AIR)) {
			react(world, target, () -> airCombo(world, player, target));
		} else if (weapon == FryingPanMod.CHINESE_CLEAVER && ready && Tenderize.stacks(target) > 0) {
			react(world, target, () -> scored(world, player, target));
		} else if (weapon == FryingPanMod.KITCHEN_SHEARS && ready && CleaverBleed.stacks(target) > 0) {
			react(world, target, () -> reopen(world, player, target));
		} else if (weapon == FryingPanMod.MICROWAVE_CANNON && ready && consume(target, Mark.WET)) {
			react(world, target, () -> boilOver(world, player, target));
		} else if (weapon == FryingPanMod.HAND_MIXER && ready && state != null && state.target == target
				&& state.marks.keySet().stream().anyMatch(mark -> mark != Mark.AIR)) {
			react(world, target, () -> whisk(world, player, target));
		}

		if (weapon == FryingPanMod.FRYING_PAN) {
			mark(world, target, Mark.OIL);
		} else if (weapon == FryingPanMod.ROLLING_PIN) {
			mark(world, target, Mark.FLOUR);
		} else if (weapon == FryingPanMod.SAUCE_BOTTLES) {
			mark(world, target, Mark.WET);
		} else if (weapon == FryingPanMod.KITCHEN_TONGS || weapon == FryingPanMod.MEAT_TENDERIZER) {
			mark(world, target, Mark.AIR);
		} else if (weapon == FryingPanMod.CHEESE_GRATER) {
			mark(world, target, Mark.CHEESE);
		}
	}

	private static boolean consume(LivingEntity target, Mark mark) {
		State state = STATES.get(target.getUuid());
		return state != null && state.target == target && state.marks.remove(mark) != null;
	}

	private static void react(ServerWorld world, LivingEntity target, Runnable reaction) {
		state(target).readyAt = world.getServer().getTicks() + REPEAT_DELAY;
		PENDING.add(reaction);
	}

	private static float bonus(PlayerEntity player) {
		if (!KitchenMaterials.fullSet(player)) {
			return 1.0F;
		}
		return player.getEquippedStack(net.minecraft.entity.EquipmentSlot.HEAD)
				.isOf(KitchenMaterials.MASTER_CHEF_HAT) ? MASTER_BONUS : SET_BONUS;
	}

	private static void damage(ServerWorld world, PlayerEntity player, LivingEntity target, float amount) {
		if (target.isAlive()) {
			target.timeUntilRegen = 0;
			target.damage(world, world.getDamageSources().create(DAMAGE, player), amount * bonus(player));
		}
	}

	private static List<LivingEntity> around(ServerWorld world, PlayerEntity player, LivingEntity center, double radius) {
		// PvP 가 꺼져 있으면 다른 플레이어에게 불, 둔화, 넉백도 주지 않는다.
		return Targets.find(world, player, center.getBoundingBox().expand(radius), false).stream()
				.filter(target -> !(target instanceof PlayerEntity other) || player.shouldDamagePlayer(other))
				.toList();
	}

	private static void announce(PlayerEntity player, String key, Formatting color) {
		player.sendMessage(Text.translatable("synergy.fryingpan." + key).formatted(color, Formatting.BOLD), true);
	}

	private static void effect(ServerWorld world, LivingEntity at, ParticleEffect particle, int count, double spread,
			SoundEvent sound, float pitch) {
		world.spawnParticles(particle, at.getX(), at.getBodyY(0.5), at.getZ(), count, spread, 0.5, spread, 0.05);
		world.playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundCategory.PLAYERS, 1.0F, pitch);
	}

	/** 소스나 기름이 묻었거나 느려진 적. 묻은 표식은 써 버린다. */
	private static boolean sandwichReady(LivingEntity target) {
		boolean wet = consume(target, Mark.WET);
		boolean oil = consume(target, Mark.OIL);
		return wet || oil || target.hasStatusEffect(StatusEffects.SLOWNESS);
	}

	private static void sandwich(ServerWorld world, PlayerEntity player, LivingEntity center) {
		announce(player, "sandwich", Formatting.GOLD);
		effect(world, center, ParticleTypes.EXPLOSION, 4, 0.8, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 1.6F);
		effect(world, center, ParticleTypes.FLAME, 40, 1.0, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.4F);
		for (LivingEntity target : around(world, player, center, 2.5)) {
			target.setOnFireFor(4);
			damage(world, player, target, target == center ? 10.0F : 6.0F);
		}
	}

	private static void greaseFire(ServerWorld world, PlayerEntity player, LivingEntity center) {
		announce(player, "oil_fire", Formatting.GOLD);
		effect(world, center, ParticleTypes.FLAME, 60, 1.4, SoundEvents.ITEM_FIRECHARGE_USE, 0.6F);
		for (LivingEntity target : around(world, player, center, 3.0)) {
			target.setOnFireFor(6);
			damage(world, player, target, 10.0F);
		}
	}

	private static void dustBlast(ServerWorld world, PlayerEntity player, LivingEntity center) {
		announce(player, "dust", Formatting.YELLOW);
		effect(world, center, ParticleTypes.EXPLOSION, 5, 1.2, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.3F);
		for (LivingEntity target : around(world, player, center, 3.5)) {
			damage(world, player, target, 8.0F);
			target.takeKnockback(1.0, center.getX() - target.getX() + 0.01, center.getZ() - target.getZ());
			target.velocityModified = true;
		}
	}

	private static void shortCircuit(ServerWorld world, PlayerEntity player, LivingEntity center) {
		announce(player, "short", Formatting.AQUA);
		effect(world, center, ParticleTypes.ELECTRIC_SPARK, 40, 0.6, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 1.8F);
		damage(world, player, center, 8.0F);
		int chained = 0;
		for (LivingEntity target : around(world, player, center, 5.0)) {
			if (target == center || chained++ >= 3) {
				continue;
			}
			effect(world, target, ParticleTypes.ELECTRIC_SPARK, 20, 0.4, SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, 2.0F);
			damage(world, player, target, 5.0F);
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 2));
		}
	}

	private static void steam(ServerWorld world, PlayerEntity player, LivingEntity center) {
		announce(player, "steam", Formatting.WHITE);
		effect(world, center, ParticleTypes.CLOUD, 50, 1.4, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.8F);
		center.extinguish();
		for (LivingEntity target : around(world, player, center, 3.0)) {
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 60, 0));
			damage(world, player, target, 5.0F);
		}
	}

	private static void airCombo(ServerWorld world, PlayerEntity player, LivingEntity target) {
		announce(player, "air", Formatting.LIGHT_PURPLE);
		effect(world, target, ParticleTypes.CRIT, 30, 0.5, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.7F);
		damage(world, player, target, 7.0F);
		target.setVelocity(target.getVelocity().x, -0.9, target.getVelocity().z);
		target.velocityModified = true;
	}

	private static void scored(ServerWorld world, PlayerEntity player, LivingEntity target) {
		announce(player, "cut", Formatting.RED);
		effect(world, target, ParticleTypes.SWEEP_ATTACK, 3, 0.4, SoundEvents.ITEM_AXE_STRIP, 1.4F);
		damage(world, player, target, 6.0F);
		player.heal(1.0F);
	}

	/** 중식도가 남긴 상처를 가위로 벌린다. 출혈이 많이 쌓였을수록 크게. */
	private static void reopen(ServerWorld world, PlayerEntity player, LivingEntity target) {
		announce(player, "reopen", Formatting.DARK_RED);
		effect(world, target, ParticleTypes.CRIT, 25, 0.4, SoundEvents.ENTITY_SHEEP_SHEAR, 0.5F);
		damage(world, player, target, 3.0F + CleaverBleed.stacks(target));
		player.heal(1.0F);
	}

	/** 치즈 가루를 뒤집어쓴 적을 토치로 지지면 그라탱이 된다. 녹은 치즈가 들러붙는다. */
	private static void gratin(ServerWorld world, PlayerEntity player, LivingEntity center) {
		announce(player, "gratin", Formatting.GOLD);
		effect(world, center, ParticleTypes.FLAME, 40, 1.0, SoundEvents.ITEM_FIRECHARGE_USE, 1.2F);
		effect(world, center, ParticleTypes.WAX_ON, 40, 1.0, SoundEvents.BLOCK_HONEY_BLOCK_BREAK, 0.7F);
		for (LivingEntity target : around(world, player, center, 2.5)) {
			target.setOnFireFor(3);
			damage(world, player, target, 8.0F);
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
		}
	}

	/** 소스에 젖은 적을 데우면 끓어 넘친다. 과열이 2중첩 쌓인다. */
	private static void boilOver(ServerWorld world, PlayerEntity player, LivingEntity center) {
		announce(player, "boil", Formatting.GOLD);
		effect(world, center, ParticleTypes.CLOUD, 40, 1.0, SoundEvents.BLOCK_BREWING_STAND_BREW, 0.6F);
		effect(world, center, ParticleTypes.BUBBLE_POP, 40, 0.8, SoundEvents.BLOCK_FIRE_EXTINGUISH, 1.2F);
		for (LivingEntity target : around(world, player, center, 2.5)) {
			damage(world, player, target, 6.0F);
		}
		Overheat.add(world, player, player.getMainHandStack(), center, 2);
	}

	private static void whisk(ServerWorld world, PlayerEntity player, LivingEntity center) {
		State from = STATES.get(center.getUuid());
		if (from == null) {
			return;
		}
		List<Mark> marks = from.marks.keySet().stream().filter(mark -> mark != Mark.AIR).toList();
		List<LivingEntity> others = around(world, player, center, 3.0);
		if (marks.isEmpty() || others.size() < 2) {
			return;
		}
		announce(player, "whisk", Formatting.GREEN);
		effect(world, center, ParticleTypes.SWEEP_ATTACK, 6, 1.5, SoundEvents.BLOCK_BREWING_STAND_BREW, 1.6F);
		for (LivingEntity target : others) {
			marks.forEach(mark -> mark(world, target, mark));
		}
	}
}
