package kr.chainsaw;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * 체인소맨 변신. 시동줄 키로 켜고 끈다.
 * 변신 중에는 피 게이지가 줄고, 적을 베면 피를 마셔 체력과 게이지가 찬다.
 */
public final class Form {
	/** 변신하려면 필요한 피 */
	public static final int MIN_BLOOD = 15;
	/** 변신 중 피가 1 줄어드는 간격 (틱) */
	public static final int DRAIN_EVERY = 20;
	/** 변신하지 않았을 때 피가 1 차는 간격 (틱) */
	public static final int REGEN_EVERY = 30;
	/** 벤 피해 중 체력으로 돌아오는 비율 */
	public static final float LIFESTEAL = 0.25F;
	/** 벤 피해 1당 차는 피 */
	public static final float BLOOD_PER_DAMAGE = 1.5F;
	/** 죽을 피해를 버티는 데 드는 피 */
	public static final int LAST_STAND_COST = 50;
	public static final float LAST_STAND_HEALTH = 8.0F;
	public static final int SPIN_COOLDOWN = 100;
	public static final float SPIN_DAMAGE = 12.0F;
	public static final double SPIN_RADIUS = 3.5;
	/** 변신을 껐다 켜는 최소 간격 */
	public static final int TOGGLE_COOLDOWN = 20;

	/** 동작 번호 (FormAnimPayload) */
	public static final int TRANSFORM = 0;
	public static final int ROAR = 1;
	public static final int SPIN = 2;
	public static final String[] ANIMS = {"transform", "roar", "spin"};

	private static final Identifier DAMAGE_ID = ChainsawMod.id("form_damage");
	private static final Identifier SPEED_ID = ChainsawMod.id("form_attack_speed");
	private static final Identifier MOVE_ID = ChainsawMod.id("form_move");
	private static final Identifier ARMOR_ID = ChainsawMod.id("form_armor");
	private static final Identifier STEADY_ID = ChainsawMod.id("form_knockback");
	private static final Identifier REACH_ID = ChainsawMod.id("form_reach");

	private record Boost(RegistryEntry<EntityAttribute> attribute, Identifier id, double value,
			EntityAttributeModifier.Operation operation) {
	}

	private static final List<Boost> BOOSTS = List.of(
			new Boost(EntityAttributes.ATTACK_DAMAGE, DAMAGE_ID, 9.0, EntityAttributeModifier.Operation.ADD_VALUE),
			new Boost(EntityAttributes.ATTACK_SPEED, SPEED_ID, 1.2, EntityAttributeModifier.Operation.ADD_VALUE),
			new Boost(EntityAttributes.MOVEMENT_SPEED, MOVE_ID, 0.2, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
			new Boost(EntityAttributes.ARMOR, ARMOR_ID, 8.0, EntityAttributeModifier.Operation.ADD_VALUE),
			new Boost(EntityAttributes.KNOCKBACK_RESISTANCE, STEADY_ID, 0.5, EntityAttributeModifier.Operation.ADD_VALUE),
			new Boost(EntityAttributes.ENTITY_INTERACTION_RANGE, REACH_ID, 0.75, EntityAttributeModifier.Operation.ADD_VALUE));

	/** 변신 중인 플레이어 */
	static final Map<UUID, PlayerEntity> ACTIVE = new HashMap<>();
	/** 회전 베기를 다시 쓸 수 있는 틱, 마지막으로 껐다 켠 틱 */
	private static final Map<UUID, Integer> SPIN_READY = new HashMap<>();
	private static final Map<UUID, Integer> TOGGLED = new HashMap<>();
	private static int clock;

	private Form() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Form::tick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (source.getAttacker() instanceof PlayerEntity player && source.getSource() == player
					&& entity != player && taken > 0.0F && isActive(player)) {
				drink(player, entity, taken);
			}
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof PlayerEntity player && isActive(player)) {
				return !lastStand(player);
			}
			return true;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (isActive(handler.player)) {
				deactivate(handler.player, false);
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			for (UUID uuid : ACTIVE.keySet()) {
				sender.sendPacket(new CsmNet.FormSyncPayload(uuid, 1));
			}
			sendState(handler.player);
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (ACTIVE.containsKey(oldPlayer.getUuid())) {
				ACTIVE.remove(oldPlayer.getUuid());
				broadcast(newPlayer.getServer(), newPlayer.getUuid(), false);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(CsmNet.TransformPayload.ID,
				(payload, context) -> toggle(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(CsmNet.SpinPayload.ID,
				(payload, context) -> spin(context.player()));
	}

	public static boolean isActive(PlayerEntity player) {
		return ACTIVE.containsKey(player.getUuid());
	}

	/** 시동줄 키: 변신하거나 푼다. 결과를 알려 준다. */
	public static boolean toggle(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || Betrayal.inCutscene(player) || !player.isAlive()) {
			return false;
		}
		Contract contract = Contract.of(player);
		if (contract.stage() != Contract.AWAKENED) {
			player.sendMessage(Text.translatable("message.chainsawman.no_contract").formatted(Formatting.GRAY), true);
			return false;
		}
		int last = TOGGLED.getOrDefault(player.getUuid(), -1000);
		if (clock - last < TOGGLE_COOLDOWN) {
			return false;
		}
		if (isActive(player)) {
			deactivate(player, false);
			return true;
		}
		if (contract.blood() < MIN_BLOOD) {
			player.sendMessage(Text.translatable("message.chainsawman.need_blood", MIN_BLOOD).formatted(Formatting.RED), true);
			return false;
		}
		activate(player, world, true);
		return true;
	}

	/** 변신: 능력치를 올리고 모두에게 모습을 바꾸라고 알린다. */
	public static void activate(PlayerEntity player, ServerWorld world, boolean pullCord) {
		if (isActive(player)) {
			return;
		}
		ACTIVE.put(player.getUuid(), player);
		TOGGLED.put(player.getUuid(), clock);
		for (Boost boost : BOOSTS) {
			EntityAttributeInstance instance = player.getAttributeInstance(boost.attribute());
			if (instance != null && !instance.hasModifier(boost.id())) {
				instance.addTemporaryModifier(new EntityAttributeModifier(boost.id(), boost.value(), boost.operation()));
			}
		}
		if (pullCord) {
			world.playSound(null, player.getX(), player.getY(), player.getZ(), CsmSounds.CORD_PULL, SoundCategory.PLAYERS, 1.2F, 1.0F);
			play(player, TRANSFORM);
		}
		world.playSound(null, player.getX(), player.getY(), player.getZ(), CsmSounds.CHAINSAW_REV, SoundCategory.PLAYERS, 1.5F, 1.0F);
		world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState()),
				player.getX(), player.getY() + 1.5, player.getZ(), 30, 0.3, 0.4, 0.3, 0.2);
		broadcast(world.getServer(), player.getUuid(), true);
		sendState(player);
	}

	/** 변신 해제. exhausted 면 피가 다 떨어져 풀린 것이라 잠시 지친다. */
	public static void deactivate(PlayerEntity player, boolean exhausted) {
		if (ACTIVE.remove(player.getUuid()) == null) {
			return;
		}
		TOGGLED.put(player.getUuid(), clock);
		for (Boost boost : BOOSTS) {
			EntityAttributeInstance instance = player.getAttributeInstance(boost.attribute());
			if (instance != null) {
				instance.removeModifier(boost.id());
			}
		}
		if (exhausted) {
			player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 200, 0));
			player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 0));
			player.sendMessage(Text.translatable("message.chainsawman.out_of_blood").formatted(Formatting.DARK_RED), true);
		}
		if (player.getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 1.2, player.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
			broadcast(world.getServer(), player.getUuid(), false);
		}
		sendState(player);
	}

	private static void tick(MinecraftServer server) {
		clock++;
		for (PlayerEntity player : new ArrayList<>(ACTIVE.values())) {
			if (player.isRemoved() || !player.isAlive()) {
				deactivate(player, false);
				continue;
			}
			if (clock % DRAIN_EVERY == 0) {
				Contract contract = Contract.of(player);
				Contract drained = contract.withBlood(contract.blood() - 1);
				Contract.set(player, drained);
				if (drained.blood() <= 0) {
					deactivate(player, true);
					continue;
				}
			}
			if (clock % 40 == 0) {
				player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(), CsmSounds.CHAINSAW_IDLE,
						SoundCategory.PLAYERS, 0.35F, 1.0F);
			}
		}
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			Contract contract = Contract.of(player);
			if (contract.stage() != Contract.AWAKENED) {
				continue;
			}
			if (!isActive(player) && clock % REGEN_EVERY == 0 && contract.blood() < Contract.MAX_BLOOD) {
				Contract.set(player, contract.withBlood(contract.blood() + 1));
			}
			if (clock % 10 == 0) {
				sendState(player);
			}
		}
	}

	/** 피를 마신다: 체력 회복 + 피 게이지 */
	static void drink(PlayerEntity player, LivingEntity target, float damage) {
		player.heal(damage * LIFESTEAL);
		Contract contract = Contract.of(player);
		Contract.set(player, contract.withBlood(contract.blood() + Math.round(damage * BLOOD_PER_DAMAGE)));
		if (player.getWorld() instanceof ServerWorld world) {
			world.playSound(null, target.getX(), target.getY(), target.getZ(), CsmSounds.CHAINSAW_HIT, SoundCategory.PLAYERS,
					1.0F, 0.9F + world.random.nextFloat() * 0.2F);
			world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState()),
					target.getX(), target.getBodyY(0.6), target.getZ(), 14, 0.25, 0.3, 0.25, 0.15);
		}
	}

	/** 죽을 피해를 피를 써서 버틴다. */
	static boolean lastStand(PlayerEntity player) {
		Contract contract = Contract.of(player);
		if (contract.blood() < LAST_STAND_COST) {
			return false;
		}
		Contract.set(player, contract.withBlood(contract.blood() - LAST_STAND_COST));
		player.setHealth(LAST_STAND_HEALTH);
		player.sendMessage(Text.translatable("message.chainsawman.last_stand").formatted(Formatting.RED), true);
		if (player.getWorld() instanceof ServerWorld world) {
			world.playSound(null, player.getX(), player.getY(), player.getZ(), CsmSounds.CHAINSAW_REV, SoundCategory.PLAYERS, 1.5F, 1.3F);
			world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState()),
					player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.4, 0.6, 0.4, 0.2);
		}
		sendState(player);
		return true;
	}

	/** 빈손 우클릭: 양팔 톱날로 한 바퀴 돌며 벤다. 맞힌 수를 돌려준다. */
	public static int spin(PlayerEntity player) {
		if (!isActive(player) || !(player.getWorld() instanceof ServerWorld world)) {
			return 0;
		}
		int ready = SPIN_READY.getOrDefault(player.getUuid(), 0);
		if (clock < ready) {
			return 0;
		}
		SPIN_READY.put(player.getUuid(), clock + SPIN_COOLDOWN);
		play(player, SPIN);
		world.playSound(null, player.getX(), player.getY(), player.getZ(), CsmSounds.CHAINSAW_REV, SoundCategory.PLAYERS, 1.3F, 1.25F);
		Vec3d c = player.getPos();
		boolean pvp = world.getServer().isPvpEnabled();
		int hits = 0;
		for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(SPIN_RADIUS, 1.0, SPIN_RADIUS),
				e -> e != player && e.isAlive() && e.squaredDistanceTo(player) <= SPIN_RADIUS * SPIN_RADIUS)) {
			if (target instanceof PlayerEntity && !pvp) {
				continue;
			}
			if (target instanceof TameableEntity tame && tame.isTamed() && tame.isOwner(player)) {
				continue;
			}
			if (!(target instanceof Monster) && target.isTeammate(player)) {
				continue;
			}
			target.timeUntilRegen = 0;
			if (target.damage(world, world.getDamageSources().playerAttack(player), SPIN_DAMAGE)) {
				hits++;
				Vec3d away = target.getPos().subtract(c).multiply(1.0, 0.0, 1.0);
				if (away.lengthSquared() > 1.0E-4) {
					away = away.normalize();
					target.addVelocity(away.x * 0.8, 0.25, away.z * 0.8);
					target.velocityModified = true;
				}
			}
		}
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y + 1.0, c.z, 6, 1.6, 0.2, 1.6, 0.0);
		sendState(player);
		return hits;
	}

	public static int spinCooldown(PlayerEntity player) {
		return Math.max(0, SPIN_READY.getOrDefault(player.getUuid(), 0) - clock);
	}

	/** 변신한 모습의 동작을 본인과 주변 사람에게 보낸다. */
	public static void play(PlayerEntity player, int anim) {
		if (!(player instanceof ServerPlayerEntity serverPlayer)) {
			return;
		}
		CsmNet.FormAnimPayload payload = new CsmNet.FormAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(serverPlayer)) {
			if (other != serverPlayer) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		ServerPlayNetworking.send(serverPlayer, payload);
	}

	private static void broadcast(MinecraftServer server, UUID uuid, boolean on) {
		if (server == null) {
			return;
		}
		CsmNet.FormSyncPayload payload = new CsmNet.FormSyncPayload(uuid, on ? 1 : 0);
		for (ServerPlayerEntity other : server.getPlayerManager().getPlayerList()) {
			ServerPlayNetworking.send(other, payload);
		}
	}

	static void sendState(PlayerEntity player) {
		if (player instanceof ServerPlayerEntity serverPlayer && ServerPlayNetworking.canSend(serverPlayer, CsmNet.FormStatePayload.ID)) {
			Contract contract = Contract.of(player);
			ServerPlayNetworking.send(serverPlayer, new CsmNet.FormStatePayload(contract.stage(), contract.blood(),
					isActive(player) ? 1 : 0, spinCooldown(player)));
		}
	}
}
