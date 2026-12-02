package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** 도어 스윙 & 냉기 강타(좌클릭), 냉기 브레스 & 얼음 파편(우클릭) */
public final class FridgeSkills {
	static final RegistryKey<DamageType> COLD =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("fridge_cold"));
	private static final int SHARD_LIFE = 10;

	private static final class State {
		PlayerEntity player;
		int swingReadyAt;
		int hitAt = -1;
		int ajarUntil;
		ItemStack swingStack;
		int breathReadyAt;
		int breathAge = -1;
		ItemStack breathStack;
	}

	/** 날아가는 얼음 파편 (보이기만 한다) */
	private static final class Shard {
		ServerWorld world;
		DisplayEntity.ItemDisplayEntity prop;
		Vec3d pos;
		Vec3d velocity;
		Quaternionf turn;
		float size;
		int age;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Shard> SHARDS = new ArrayList<>();

	private FridgeSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(FridgeSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			SHARDS.forEach(shard -> GiantPins.remove(shard.prop));
			SHARDS.clear();
			STATES.values().forEach(state -> {
				if (state.swingStack != null) {
					FridgeItem.setLook(state.swingStack, FridgeItem.CLOSED);
				}
				if (state.breathStack != null) {
					FridgeItem.setLook(state.breathStack, FridgeItem.CLOSED);
				}
			});
			STATES.clear();
		});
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

	static boolean usable(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !Stuns.isStunned(player)
				&& player.getMainHandStack().isOf(FryingPanMod.REFRIGERATOR);
	}

	public static boolean isBreathing(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && state.breathAge >= 0;
	}

	/** 이 아이템이 지금 보여야 하는 모양 */
	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getMainHandStack() != stack || player.getServer() == null) {
			return FridgeItem.CLOSED;
		}
		if (ColdSnap.isOpen(player)) {
			return FridgeItem.WIDE;
		}
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player) {
			return FridgeItem.CLOSED;
		}
		if (state.breathAge >= 0 && state.breathStack == stack) {
			return FridgeItem.HALF;
		}
		return player.getServer().getTicks() < state.ajarUntil && state.swingStack == stack
				? FridgeItem.AJAR : FridgeItem.CLOSED;
	}

	/** 손에 든 냉장고의 모양을 지금 상태에 맞춘다. */
	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.REFRIGERATOR)) {
			FridgeItem.setLook(held, lookOf(player, held));
		}
	}

	/** 냉기 피해 (방어구를 뚫고 밀치지 않는다) */
	static boolean frost(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, COLD,
				amount + FridgeConfig.CORE_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.COLD_CORE));
		Strikes.weapon = null;
		return damaged;
	}

	private static double door(ItemStack stack) {
		return FridgeConfig.DOOR_RANGE * KitchenEnchants.level(stack, KitchenEnchants.WIDE_DOOR);
	}

	// ------------------------------------------------------------ 좌클릭: 도어 스윙 & 냉기 강타

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| ColdSnap.isActive(player) || isBreathing(player) || player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + FridgeConfig.INTERVAL - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + FridgeConfig.HIT_DELAY;
		state.ajarUntil = now + FridgeConfig.INTERVAL - 3;
		state.swingStack = player.getMainHandStack();
		refresh(player);
		send(player, FridgeAnim.SWING);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, 0.55F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_IRON_DOOR_OPEN, 0.8F, 0.8F);
	}

	private static void smash(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		int deep = KitchenEnchants.level(stack, KitchenEnchants.DEEP_FREEZE);
		List<LivingEntity> struck = new ArrayList<>();
		for (LivingEntity target : ShearSkills.front(world, player, FridgeConfig.RANGE, FridgeConfig.ANGLE)) {
			float bonus = FridgeChill.bonus(deep, target);
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, FridgeConfig.DAMAGE)) {
				continue;
			}
			struck.add(target);
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.25, 0.3, 0.25, 0.3);
			world.spawnParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 14, 0.3, 0.4, 0.3, 0.08);
			if (target.isAlive() && bonus > 0.0F && frost(world, player, stack, target, bonus)) {
				world.spawnParticles(FridgeChill.ICE, at.x, at.y, at.z, 16, 0.25, 0.3, 0.25, 0.2);
				ShearSkills.play(world, at, SoundEvents.BLOCK_GLASS_BREAK, 0.8F, 1.1F);
			}
			if (target.isAlive()) {
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, FridgeConfig.KNOCKBACK, away.x, away.z);
				FridgeChill.add(world, target, 1, deep);
			}
		}
		double reach = FridgeConfig.WAVE_RANGE + door(stack);
		for (LivingEntity target : ShearSkills.front(world, player, reach, FridgeConfig.WAVE_ANGLE)) {
			if (!struck.contains(target) && frost(world, player, stack, target, FridgeConfig.WAVE_DAMAGE)) {
				FridgeChill.add(world, target, 1, deep);
			}
		}
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d side = new Vec3d(-forward.z, 0.0, forward.x);
		for (double d = 1.5; d <= reach; d += 0.75) {
			for (int i = -2; i <= 2; i++) {
				Vec3d at = player.getPos().add(0.0, 0.9, 0.0).add(forward.multiply(d)).add(side.multiply(i * d * 0.2));
				world.spawnParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 1, 0.1, 0.3, 0.1, 0.02);
			}
		}
		Vec3d front = player.getEyePos().add(0.0, -0.5, 0.0).add(player.getRotationVector().multiply(1.8));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, front.x, front.y, front.z, 1, 0.1, 0.1, 0.1, 0.0);
		ShearSkills.play(world, front, SoundEvents.BLOCK_IRON_DOOR_CLOSE, 1.2F, 0.6F);
		ShearSkills.play(world, front, SoundEvents.ENTITY_BREEZE_WIND_BURST, 0.5F, 0.7F);
		if (!struck.isEmpty()) {
			ShearSkills.play(world, front, SoundEvents.BLOCK_ANVIL_PLACE, 0.5F, 0.7F);
			ShearSkills.play(world, front, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.7F);
			HitFeel.shake(player, 1.0F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 냉기 브레스 & 얼음 파편

	static boolean breath(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| ColdSnap.isActive(player) || isBreathing(player)) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.breathReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.fridge_breath_wait",
					(state.breathReadyAt - now + 19) / 20).formatted(Formatting.GRAY), true);
			return false;
		}
		ItemStack stack = player.getMainHandStack();
		state.breathReadyAt = now + FridgeConfig.BREATH_COOLDOWN
				- FridgeConfig.SAVER_BREATH * KitchenEnchants.level(stack, KitchenEnchants.ENERGY_SAVER);
		state.breathAge = 0;
		state.breathStack = stack;
		state.hitAt = -1;
		FridgeItem.setLook(stack, FridgeItem.HALF);
		send(player, FridgeAnim.BREATH);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_IRON_DOOR_OPEN, 1.2F, 0.9F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_BREEZE_SHOOT, 1.2F, 0.6F);
		return true;
	}

	private static void exhale(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.breathStack;
		int age = ++state.breathAge;
		double reach = FridgeConfig.BREATH_RANGE + door(stack);
		Vec3d look = player.getRotationVector();
		Vec3d mouth = player.getEyePos().add(0.0, -0.45, 0.0).add(look.multiply(1.0));
		for (int i = 0; i < 12; i++) { // 속도를 준 입자 (count 0)
			Vec3d dir = spread(world, look, 0.28);
			double speed = reach * (0.05 + world.random.nextDouble() * 0.05);
			world.spawnParticles(i % 3 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, mouth.x, mouth.y,
					mouth.z, 0, dir.x, dir.y, dir.z, i % 3 == 0 ? speed * 0.5 : speed);
		}
		for (int i = 0; i < 2; i++) {
			shard(world, mouth, spread(world, look, 0.22).multiply(reach / SHARD_LIFE));
		}
		if ((age - 1) % FridgeConfig.BREATH_PULSE == 0) {
			int deep = KitchenEnchants.level(stack, KitchenEnchants.DEEP_FREEZE);
			for (LivingEntity target : ShearSkills.front(world, player, reach, FridgeConfig.BREATH_ANGLE)) {
				if (!frost(world, player, stack, target, FridgeConfig.BREATH_DAMAGE)) {
					continue;
				}
				if (target.isAlive()) {
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,
							FridgeConfig.BREATH_SLOW_TICKS, 1), player);
					FridgeChill.add(world, target, 1, deep);
				}
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(FridgeChill.ICE, at.x, at.y, at.z, 8, 0.25, 0.3, 0.25, 0.1);
			}
			ShearSkills.play(world, mouth, SoundEvents.ENTITY_PLAYER_HURT_FREEZE, 0.7F, 0.6F);
			ShearSkills.play(world, mouth, SoundEvents.BLOCK_POWDER_SNOW_BREAK, 1.2F, 0.7F + age * 0.02F);
		}
	}

	private static Vec3d spread(ServerWorld world, Vec3d look, double amount) {
		return look.add((world.random.nextDouble() - 0.5) * amount * 2.0,
				(world.random.nextDouble() - 0.5) * amount, (world.random.nextDouble() - 0.5) * amount * 2.0)
				.normalize();
	}

	private static void shard(ServerWorld world, Vec3d at, Vec3d velocity) {
		Shard shard = new Shard();
		shard.world = world;
		shard.pos = at;
		shard.velocity = velocity;
		shard.size = 0.12F + world.random.nextFloat() * 0.14F;
		shard.turn = new Quaternionf().rotationXYZ(world.random.nextFloat() * 6.28F,
				world.random.nextFloat() * 6.28F, 0.0F);
		shard.prop = GiantPins.spawnProp(world, at, 0.0F, new ItemStack(Items.BLUE_ICE), shard.size);
		GiantPins.pose(shard.prop, shard.turn, shard.size);
		SHARDS.add(shard);
	}

	/** 파편은 벽에 닿으면 부서진다. 블록은 바꾸지 않는다. */
	private static void fly() {
		for (Shard shard : List.copyOf(SHARDS)) {
			Vec3d next = shard.pos.add(shard.velocity);
			if (++shard.age >= SHARD_LIFE || shard.prop.isRemoved()
					|| GiantPins.isSolid(shard.world, next.x, next.y, next.z)) {
				shard.world.spawnParticles(FridgeChill.ICE, shard.pos.x, shard.pos.y, shard.pos.z, 3, 0.1, 0.1, 0.1,
						0.05);
				GiantPins.remove(shard.prop);
				SHARDS.remove(shard);
				continue;
			}
			shard.pos = next;
			shard.prop.setPosition(next);
			shard.turn.rotateXYZ(0.5F, 0.35F, 0.0F);
			GiantPins.pose(shard.prop, shard.turn, shard.size);
		}
	}

	/** 예약된 타격과 브레스를 바로 멈춘다. */
	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
			state.ajarUntil = 0;
			state.breathAge = -1;
		}
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		fly();
		int now = server.getTicks();
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				continue;
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					smash(world, state);
				}
			}
			if (state.breathAge >= 0) {
				if (usable(player) && player.getMainHandStack() == state.breathStack) {
					exhale(world, state);
				}
				if (!usable(player) || player.getMainHandStack() != state.breathStack
						|| state.breathAge >= FridgeConfig.BREATH_TICKS) {
					state.breathAge = -1;
					FridgeItem.setLook(state.breathStack, lookOf(player, state.breathStack));
					ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_IRON_DOOR_CLOSE, 0.8F, 0.9F);
				}
			}
			if (state.ajarUntil > 0 && (now >= state.ajarUntil || player.getMainHandStack() != state.swingStack)) {
				state.ajarUntil = 0;
				FridgeItem.setLook(state.swingStack, lookOf(player, state.swingStack));
			}
			if (player.getMainHandStack().isOf(FryingPanMod.REFRIGERATOR) && now % 10 == 0) { // 문틈으로 냉기가 샌다.
				Vec3d at = player.getPos().add(0.0, 0.9, 0.0)
						.add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(0.8));
				world.spawnParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 1, 0.25, 0.15, 0.25, 0.005);
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new FridgeAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, payload.getId())) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, payload.getId())) {
			ServerPlayNetworking.send(self, payload);
		}
	}
}
