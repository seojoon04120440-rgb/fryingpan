package kr.chainsaw;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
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
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * 체인소맨 변신과 스킬. 시동줄 키로 켜고 끈다.
 * 변신 중에는 피 게이지가 줄고, 적을 베면 피를 마셔 체력과 게이지가 찬다.
 *
 * 스킬 (변신 중, 빈손):
 * - 우클릭 짧게: 돌진 베기 / 우클릭 꾹: 갈아버리기
 * - Z: 회전 베기 / X: 사슬 (적은 끌어오고, 벽이면 날아간다) / C: 폭주
 */
public final class Form {
	/** 변신하려면 필요한 피 */
	public static final int MIN_BLOOD = 15;
	/** 변신 중 피가 1 줄어드는 간격 (틱) */
	public static final int DRAIN_EVERY = 20;
	/** 변신하지 않았을 때 피가 1 차는 간격 (틱) */
	public static final int REGEN_EVERY = 30;
	/** 벤 피해 중 체력으로 돌아오는 비율 (폭주 중에는 두 배) */
	public static final float LIFESTEAL = 0.25F;
	/** 벤 피해 1당 차는 피 */
	public static final float BLOOD_PER_DAMAGE = 1.0F;
	/** 좌클릭 톱질 간격 (틱): 무적 시간 없이 이 간격으로 드르륵 들어간다. 꾹 누르면 계속 */
	public static final int HIT_INTERVAL = 4;
	public static final int RAMPAGE_HIT_INTERVAL = 3;
	/** 죽을 피해를 버티는 데 드는 피 */
	public static final int LAST_STAND_COST = 50;
	public static final float LAST_STAND_HEALTH = 8.0F;
	/** 변신을 껐다 켜는 최소 간격 */
	public static final int TOGGLE_COOLDOWN = 20;

	/** Z 회전 베기 */
	public static final int SPIN_COOLDOWN = 100;
	public static final float SPIN_DAMAGE = 12.0F;
	public static final double SPIN_RADIUS = 3.5;
	/** 짧은 우클릭: 돌진 베기 */
	public static final int DASH_COOLDOWN = 50;
	public static final float DASH_DAMAGE = 10.0F;
	public static final double DASH_DISTANCE = 6.0;
	/** 우클릭 꾹: 갈아버리기 */
	public static final int GRIND_EVERY = 4;
	public static final float GRIND_DAMAGE = 3.0F;
	public static final double GRIND_RANGE = 3.2;
	public static final int GRIND_MAX = 100;
	public static final int GRIND_REST = 20;
	/** X 사슬 */
	public static final int CHAIN_COOLDOWN = 120;
	public static final float CHAIN_DAMAGE = 6.0F;
	public static final double CHAIN_RANGE = 18.0;
	/** C 폭주 */
	public static final int RAMPAGE_COOLDOWN = 600;
	public static final int RAMPAGE_TICKS = 160;
	public static final int RAMPAGE_COST = 30;

	/** 클라이언트가 보내는 스킬 번호 (SkillPayload) */
	public static final int SKILL_SPIN = 0;
	public static final int SKILL_DASH = 1;
	public static final int SKILL_GRIND_START = 2;
	public static final int SKILL_GRIND_STOP = 3;
	public static final int SKILL_CHAIN = 4;
	public static final int SKILL_RAMPAGE = 5;

	/** 동작 번호 (FormAnimPayload). 6·7 은 갈기 켜짐/꺼짐 표시 */
	public static final int TRANSFORM = 0;
	public static final int ROAR = 1;
	public static final int SPIN = 2;
	public static final int DASH = 3;
	public static final int CHAIN = 4;
	public static final int RAMPAGE = 5;
	public static final int GRIND_ON = 6;
	public static final int GRIND_OFF = 7;
	public static final String[] ANIMS = {"transform", "roar", "spin", "dash", "chain_throw", "rampage"};

	/** 클라이언트 쪽에서 '이 플레이어가 변신했는지' 알려 주는 곳 (클라이언트가 채운다) */
	public static Predicate<PlayerEntity> clientTransformed = player -> false;

	private record Boost(RegistryEntry<EntityAttribute> attribute, Identifier id, double value,
			EntityAttributeModifier.Operation operation) {
		void apply(PlayerEntity player) {
			EntityAttributeInstance instance = player.getAttributeInstance(attribute);
			if (instance != null && !instance.hasModifier(id)) {
				instance.addTemporaryModifier(new EntityAttributeModifier(id, value, operation));
			}
		}

		void remove(PlayerEntity player) {
			EntityAttributeInstance instance = player.getAttributeInstance(attribute);
			if (instance != null) {
				instance.removeModifier(id);
			}
		}
	}

	private static final List<Boost> BOOSTS = List.of(
			// 한 번에 5 (맨손 1 + 4), 대신 0.2초마다 무적 시간 없이 들어간다
			new Boost(EntityAttributes.ATTACK_DAMAGE, ChainsawMod.id("form_damage"), 4.0, EntityAttributeModifier.Operation.ADD_VALUE),
			// 공격 게이지(공속 바)가 늘 가득 차 있도록 아주 빠르게: 실제 간격은 HIT_INTERVAL 이 정한다
			new Boost(EntityAttributes.ATTACK_SPEED, ChainsawMod.id("form_attack_speed"), 100.0, EntityAttributeModifier.Operation.ADD_VALUE),
			new Boost(EntityAttributes.MOVEMENT_SPEED, ChainsawMod.id("form_move"), 0.2, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
			new Boost(EntityAttributes.ARMOR, ChainsawMod.id("form_armor"), 8.0, EntityAttributeModifier.Operation.ADD_VALUE),
			new Boost(EntityAttributes.KNOCKBACK_RESISTANCE, ChainsawMod.id("form_knockback"), 0.5, EntityAttributeModifier.Operation.ADD_VALUE),
			new Boost(EntityAttributes.ENTITY_INTERACTION_RANGE, ChainsawMod.id("form_reach"), 0.75, EntityAttributeModifier.Operation.ADD_VALUE));
	private static final List<Boost> RAMPAGE_BOOSTS = List.of(
			new Boost(EntityAttributes.ATTACK_DAMAGE, ChainsawMod.id("rampage_damage"), 2.0, EntityAttributeModifier.Operation.ADD_VALUE),
			new Boost(EntityAttributes.MOVEMENT_SPEED, ChainsawMod.id("rampage_move"), 0.1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	private static final Boost GRIND_SLOW = new Boost(EntityAttributes.MOVEMENT_SPEED, ChainsawMod.id("grind_slow"), -0.45,
			EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

	/** 플레이어마다의 재사용 시각 등 (서버 시계 기준) */
	static final class State {
		int toggled = -1000;
		int spinReady;
		int dashReady;
		int chainReady;
		int rampageReady;
		int rampageUntil = -1;
		int grindUntil = -1;
		int grindReady;
		int grappleUntil = -1;
		int lastHit = -1000;
		int lastHitSound = -1000;
	}

	/** 변신 중인 플레이어 */
	static final Map<UUID, PlayerEntity> ACTIVE = new HashMap<>();
	private static final Map<UUID, State> STATES = new HashMap<>();
	private static int clock;

	private Form() {
	}

	static State state(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), uuid -> new State());
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Form::tick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (source.getAttacker() instanceof PlayerEntity player && source.getSource() == player
					&& entity != player && isActive(player)) {
				// 무적 시간 없이 다음 톱질이 바로 들어가게, 밀려나지 않고 붙잡힌 채로 갈리게
				entity.timeUntilRegen = 0;
				if (!(entity instanceof ZombieDevilEntity) && entity.getVelocity().y < 0.6) {
					entity.setVelocity(entity.getVelocity().multiply(0.25, 1.0, 0.25));
					entity.velocityModified = true;
				}
				if (taken > 0.0F) {
					drink(player, entity, taken);
				}
			}
		});
		// 좌클릭 톱질 간격: 더 빨리 누른 것은 무시 (서버가 정한다)
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
				world.isClient || !isActive(player) || tryMeleeHit(player) ? ActionResult.PASS : ActionResult.FAIL);
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof PlayerEntity player && isActive(player)) {
				return !lastStand(player);
			}
			return true;
		});
		// 사슬로 날아가는 동안에는 떨어져도 다치지 않는다.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof PlayerEntity player && source.isIn(DamageTypeTags.IS_FALL)
						&& state(player).grappleUntil > clock));
		// 변신 중 빈손으로 생물을 우클릭하면 상호작용 대신 스킬만 나간다.
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			boolean transformed = world.isClient ? clientTransformed.test(player) : isActive(player);
			return transformed && player.getMainHandStack().isEmpty() && entity instanceof LivingEntity
					? ActionResult.FAIL : ActionResult.PASS;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (isActive(handler.player)) {
				deactivate(handler.player, false);
			}
			STATES.remove(handler.player.getUuid());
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
		ServerPlayNetworking.registerGlobalReceiver(CsmNet.SkillPayload.ID,
				(payload, context) -> skill(context.player(), payload.skill()));
	}

	public static boolean isActive(PlayerEntity player) {
		return ACTIVE.containsKey(player.getUuid());
	}

	/** 클라이언트가 보낸 스킬 번호를 실행한다. */
	public static boolean skill(PlayerEntity player, int skill) {
		return switch (skill) {
			case SKILL_SPIN -> spin(player) >= 0;
			case SKILL_DASH -> dash(player) >= 0;
			case SKILL_GRIND_START -> startGrind(player);
			case SKILL_GRIND_STOP -> stopGrind(player);
			case SKILL_CHAIN -> chain(player);
			case SKILL_RAMPAGE -> rampage(player);
			default -> false;
		};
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
		State state = state(player);
		if (clock - state.toggled < TOGGLE_COOLDOWN) {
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
		state(player).toggled = clock;
		for (Boost boost : BOOSTS) {
			boost.apply(player);
		}
		if (pullCord) {
			sound(player, CsmSounds.CORD_PULL, 0.7F, 1.0F);
			play(player, TRANSFORM);
		}
		sound(player, CsmSounds.CHAINSAW_REV, 0.8F, 1.0F);
		// 톱날이 몸을 뚫고 튀어나오며 피가 터진다 (머리와 양팔)
		float yaw = player.getBodyYaw() * MathHelper.RADIANS_PER_DEGREE;
		double sideX = MathHelper.cos(yaw) * 0.45;
		double sideZ = MathHelper.sin(yaw) * 0.45;
		world.spawnParticles(blood(), player.getX(), player.getY() + 1.75, player.getZ(), 30, 0.2, 0.25, 0.2, 0.35);
		world.spawnParticles(blood(), player.getX() + sideX, player.getY() + 0.9, player.getZ() + sideZ, 18, 0.1, 0.3, 0.1, 0.3);
		world.spawnParticles(blood(), player.getX() - sideX, player.getY() + 0.9, player.getZ() - sideZ, 18, 0.1, 0.3, 0.1, 0.3);
		world.spawnParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.2, player.getZ(), 20, 0.5, 0.6, 0.5, 0.4);
		broadcast(world.getServer(), player.getUuid(), true);
		sendState(player);
	}

	/** 변신 해제. exhausted 면 피가 다 떨어져 풀린 것이라 잠시 지친다. */
	public static void deactivate(PlayerEntity player, boolean exhausted) {
		if (ACTIVE.remove(player.getUuid()) == null) {
			return;
		}
		stopGrind(player);
		endRampage(player);
		state(player).toggled = clock;
		for (Boost boost : BOOSTS) {
			boost.remove(player);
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
			State state = state(player);
			if (state.rampageUntil >= 0 && clock >= state.rampageUntil) {
				endRampage(player);
			}
			if (state.grindUntil >= 0) {
				if (clock >= state.grindUntil) {
					stopGrind(player);
				} else if (clock % GRIND_EVERY == 0) {
					grindTick(player);
				}
			}
			if (clock % DRAIN_EVERY == 0) {
				Contract contract = Contract.of(player);
				Contract drained = contract.withBlood(contract.blood() - 1);
				Contract.set(player, drained);
				if (drained.blood() <= 0) {
					deactivate(player, true);
				}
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

	/** 변신 중 좌클릭 한 번: 간격이 지났으면 기록하고 true */
	public static boolean tryMeleeHit(PlayerEntity player) {
		State state = state(player);
		int interval = state.rampageUntil > clock ? RAMPAGE_HIT_INTERVAL : HIT_INTERVAL;
		if (clock - state.lastHit < interval - 1) {
			return false;
		}
		state.lastHit = clock;
		return true;
	}

	/** 피를 마신다: 체력 회복 + 피 게이지 */
	static void drink(PlayerEntity player, LivingEntity target, float damage) {
		boolean rampage = state(player).rampageUntil > clock;
		player.heal(damage * LIFESTEAL * (rampage ? 2.0F : 1.0F));
		Contract contract = Contract.of(player);
		Contract.set(player, contract.withBlood(contract.blood() + Math.round(damage * BLOOD_PER_DAMAGE)));
		if (player.getWorld() instanceof ServerWorld world) {
			State state = state(player);
			if (clock - state.lastHitSound >= 6) { // 드르륵 연타 때 소리가 겹쳐 시끄럽지 않게
				state.lastHitSound = clock;
				world.playSound(null, target.getX(), target.getY(), target.getZ(), CsmSounds.CHAINSAW_HIT, SoundCategory.PLAYERS,
						0.4F, 0.95F + world.random.nextFloat() * 0.1F);
			}
			world.spawnParticles(blood(), target.getX(), target.getBodyY(0.6), target.getZ(), 6, 0.25, 0.3, 0.25, 0.15);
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
			sound(player, CsmSounds.CHAINSAW_REV, 0.8F, 1.3F);
			world.spawnParticles(blood(), player.getX(), player.getY() + 1.0, player.getZ(), 30, 0.4, 0.6, 0.4, 0.2);
		}
		sendState(player);
		return true;
	}

	// ------------------------------------------------------------------ 스킬

	/** Z: 양팔 톱으로 한 바퀴 돌며 벤다. 맞힌 수 (못 쓰면 -1). */
	public static int spin(PlayerEntity player) {
		State state = state(player);
		if (!isActive(player) || !(player.getWorld() instanceof ServerWorld world) || clock < state.spinReady) {
			return -1;
		}
		state.spinReady = clock + SPIN_COOLDOWN;
		play(player, SPIN);
		sound(player, CsmSounds.CHAINSAW_REV, 0.7F, 1.25F);
		Vec3d c = player.getPos();
		int hits = 0;
		for (LivingEntity target : targets(player, player.getBoundingBox().expand(SPIN_RADIUS, 1.0, SPIN_RADIUS))) {
			if (target.squaredDistanceTo(player) > SPIN_RADIUS * SPIN_RADIUS) {
				continue;
			}
			if (hit(player, world, target, SPIN_DAMAGE)) {
				hits++;
				push(target, target.getPos().subtract(c), 0.8, 0.25);
			}
		}
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y + 1.0, c.z, 6, 1.6, 0.2, 1.6, 0.0);
		sendState(player);
		return hits;
	}

	/** 짧은 우클릭: 보는 방향으로 돌진하며 지나간 자리의 적을 벤다. 맞힌 수 (못 쓰면 -1). */
	public static int dash(PlayerEntity player) {
		State state = state(player);
		if (!isActive(player) || !(player.getWorld() instanceof ServerWorld world) || clock < state.dashReady
				|| state.grindUntil >= 0) {
			return -1;
		}
		state.dashReady = clock + DASH_COOLDOWN;
		Vec3d dir = flatLook(player);
		Vec3d start = player.getPos().add(0.0, 0.9, 0.0);
		BlockHitResult wall = world.raycast(new RaycastContext(start, start.add(dir.multiply(DASH_DISTANCE)),
				RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
		double distance = wall.getType() == HitResult.Type.MISS ? DASH_DISTANCE
				: Math.max(0.0, wall.getPos().distanceTo(start) - 0.6);
		Vec3d end = start.add(dir.multiply(distance));
		player.setVelocity(dir.multiply(0.35 + distance * 0.27).add(0.0, 0.12, 0.0));
		player.velocityModified = true;
		play(player, DASH);
		sound(player, CsmSounds.CHAINSAW_REV, 0.6F, 1.45F);
		int hits = 0;
		Box path = new Box(start, end).expand(1.1, 1.0, 1.1);
		for (LivingEntity target : targets(player, path)) {
			if (distanceToSegment(target.getBoundingBox().getCenter(), start, end) > 1.6) {
				continue;
			}
			if (hit(player, world, target, DASH_DAMAGE)) {
				hits++;
				Vec3d side = target.getPos().subtract(player.getPos());
				push(target, side.subtract(dir.multiply(side.dotProduct(dir))), 0.5, 0.2);
			}
		}
		for (double d = 0.0; d <= distance; d += 0.8) {
			Vec3d p = start.add(dir.multiply(d));
			world.spawnParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 2, 0.2, 0.3, 0.2, 0.05);
		}
		sendState(player);
		return hits;
	}

	/** 우클릭 꾹: 갈기 시작 */
	public static boolean startGrind(PlayerEntity player) {
		State state = state(player);
		if (!isActive(player) || state.grindUntil >= 0 || clock < state.grindReady) {
			return false;
		}
		state.grindUntil = clock + GRIND_MAX;
		GRIND_SLOW.apply(player);
		play(player, GRIND_ON);
		sound(player, CsmSounds.CHAINSAW_REV, 0.6F, 1.2F);
		sendState(player);
		return true;
	}

	/** 우클릭을 떼면(또는 오래 갈면) 멈춘다. */
	public static boolean stopGrind(PlayerEntity player) {
		State state = state(player);
		if (state.grindUntil < 0) {
			return false;
		}
		state.grindUntil = -1;
		state.grindReady = clock + GRIND_REST;
		GRIND_SLOW.remove(player);
		play(player, GRIND_OFF);
		sendState(player);
		return true;
	}

	public static boolean isGrinding(PlayerEntity player) {
		return state(player).grindUntil >= 0;
	}

	/** 갈기 한 번: 앞쪽 부채꼴의 적을 짧게 여러 번 갈며 붙잡아 둔다. 맞힌 수. */
	static int grindTick(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world)) {
			return 0;
		}
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVector();
		Vec3d hold = eye.add(look.multiply(1.6));
		int hits = 0;
		for (LivingEntity target : targets(player, player.getBoundingBox().expand(GRIND_RANGE))) {
			Vec3d to = target.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length();
			if (dist > GRIND_RANGE + target.getWidth() * 0.5 || dist < 1.0E-3 || to.normalize().dotProduct(look) < 0.55) {
				continue;
			}
			if (hit(player, world, target, GRIND_DAMAGE)) {
				hits++;
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 12, 2, false, false));
				Vec3d pull = hold.subtract(target.getBoundingBox().getCenter());
				target.setVelocity(target.getVelocity().multiply(0.3).add(pull.multiply(0.25)));
				target.velocityModified = true;
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 4, 0.2, 0.2, 0.2, 0.25);
			}
		}
		if (clock % (GRIND_EVERY * 2) == 0) {
			sound(player, CsmSounds.CHAINSAW_HIT, hits > 0 ? 0.35F : 0.2F, 1.1F);
		}
		return hits;
	}

	/** X: 사슬을 던진다. 생물에 걸리면 끌어오고, 벽·땅에 걸리면 그쪽으로 날아간다. */
	public static boolean chain(PlayerEntity player) {
		State state = state(player);
		if (!isActive(player) || !(player.getWorld() instanceof ServerWorld world) || clock < state.chainReady) {
			return false;
		}
		Vec3d eye = player.getEyePos();
		Vec3d end = eye.add(player.getRotationVector().multiply(CHAIN_RANGE));
		BlockHitResult block = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, player));
		Vec3d reach = block.getType() == HitResult.Type.MISS ? end : block.getPos();
		EntityHitResult entityHit = ProjectileUtil.raycast(player, eye, reach,
				player.getBoundingBox().stretch(reach.subtract(eye)).expand(1.0),
				e -> e instanceof LivingEntity && e.isAlive() && e != player && !e.isSpectator(),
				eye.squaredDistanceTo(reach));
		if (entityHit == null && block.getType() == HitResult.Type.MISS) {
			return false;
		}
		state.chainReady = clock + CHAIN_COOLDOWN;
		play(player, CHAIN);
		sound(player, CsmSounds.CORD_PULL, 0.8F, 0.7F);
		Vec3d tip = entityHit != null ? entityHit.getEntity().getBoundingBox().getCenter() : block.getPos();
		DustParticleEffect links = new DustParticleEffect(0x4A4A50, 0.9F);
		double length = eye.distanceTo(tip);
		for (double d = 0.6; d < length; d += 0.45) {
			Vec3d p = eye.add(tip.subtract(eye).multiply(d / length)).add(0.0, -0.3, 0.0);
			world.spawnParticles(links, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		if (entityHit != null && entityHit.getEntity() instanceof LivingEntity target) {
			hit(player, world, target, CHAIN_DAMAGE);
			Vec3d toMe = player.getPos().subtract(target.getPos());
			double strength = Math.min(2.0, toMe.length() * 0.22) * (1.0 - target.getAttributeValue(EntityAttributes.KNOCKBACK_RESISTANCE) * 0.7);
			if (toMe.lengthSquared() > 1.0E-4) {
				target.setVelocity(toMe.normalize().multiply(strength).add(0.0, 0.35, 0.0));
				target.velocityModified = true;
			}
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1));
		} else {
			Vec3d toWall = block.getPos().subtract(player.getPos());
			player.setVelocity(toWall.normalize().multiply(Math.min(2.2, toWall.length() * 0.18)).add(0.0, 0.4, 0.0));
			player.velocityModified = true;
			state.grappleUntil = clock + 60;
		}
		sendState(player);
		return true;
	}

	/** C: 폭주. 피를 써서 잠시 더 빠르고 세게, 흡혈 두 배. */
	public static boolean rampage(PlayerEntity player) {
		State state = state(player);
		if (!isActive(player) || !(player.getWorld() instanceof ServerWorld world) || clock < state.rampageReady) {
			return false;
		}
		Contract contract = Contract.of(player);
		if (contract.blood() < RAMPAGE_COST + 5) {
			player.sendMessage(Text.translatable("message.chainsawman.need_blood", RAMPAGE_COST + 5).formatted(Formatting.RED), true);
			return false;
		}
		Contract.set(player, contract.withBlood(contract.blood() - RAMPAGE_COST));
		state.rampageReady = clock + RAMPAGE_COOLDOWN;
		state.rampageUntil = clock + RAMPAGE_TICKS;
		for (Boost boost : RAMPAGE_BOOSTS) {
			boost.apply(player);
		}
		play(player, RAMPAGE);
		sound(player, CsmSounds.CHAINSAW_REV, 1.0F, 0.85F);
		world.spawnParticles(blood(), player.getX(), player.getY() + 1.2, player.getZ(), 40, 0.5, 0.8, 0.5, 0.3);
		sendState(player);
		return true;
	}

	public static boolean isRampaging(PlayerEntity player) {
		return state(player).rampageUntil > clock;
	}

	static void endRampage(PlayerEntity player) {
		State state = state(player);
		if (state.rampageUntil < 0) {
			return;
		}
		state.rampageUntil = -1;
		for (Boost boost : RAMPAGE_BOOSTS) {
			boost.remove(player);
		}
		sendState(player);
	}

	// ------------------------------------------------------------------ 도우미

	/** 맞힐 수 있는 대상: 나·내 펫·(PvP 꺼짐이면) 플레이어·같은 팀은 뺀다. */
	private static List<LivingEntity> targets(PlayerEntity player, Box box) {
		boolean pvp = player.getServer() != null && player.getServer().isPvpEnabled();
		return player.getWorld().getEntitiesByClass(LivingEntity.class, box, e -> {
			if (e == player || !e.isAlive() || e.isSpectator()) {
				return false;
			}
			if (e instanceof PlayerEntity && !pvp) {
				return false;
			}
			if (e instanceof TameableEntity tame && tame.isTamed() && player.getUuid().equals(tame.getOwnerUuid())) {
				return false;
			}
			return e instanceof Monster || !e.isTeammate(player);
		});
	}

	private static boolean hit(PlayerEntity player, ServerWorld world, LivingEntity target, float damage) {
		target.timeUntilRegen = 0;
		return target.damage(world, world.getDamageSources().playerAttack(player), damage);
	}

	private static void push(LivingEntity target, Vec3d away, double strength, double up) {
		Vec3d flat = away.multiply(1.0, 0.0, 1.0);
		if (flat.lengthSquared() < 1.0E-4) {
			return;
		}
		flat = flat.normalize();
		target.addVelocity(flat.x * strength, up, flat.z * strength);
		target.velocityModified = true;
	}

	private static Vec3d flatLook(PlayerEntity player) {
		float yaw = player.getYaw() * MathHelper.RADIANS_PER_DEGREE;
		return new Vec3d(-MathHelper.sin(yaw), 0.0, MathHelper.cos(yaw));
	}

	private static double distanceToSegment(Vec3d p, Vec3d a, Vec3d b) {
		Vec3d ab = b.subtract(a);
		double len = ab.lengthSquared();
		double t = len < 1.0E-6 ? 0.0 : MathHelper.clamp(p.subtract(a).dotProduct(ab) / len, 0.0, 1.0);
		return p.distanceTo(a.add(ab.multiply(t)));
	}

	private static BlockStateParticleEffect blood() {
		return new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState());
	}

	private static void sound(PlayerEntity player, net.minecraft.sound.SoundEvent sound, float volume, float pitch) {
		player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
	}

	public static int spinCooldown(PlayerEntity player) {
		return Math.max(0, state(player).spinReady - clock);
	}

	/** 남은 재사용 시간들: 회전, 돌진, 사슬, 폭주, 폭주 남은 시간 (틱) */
	static List<Integer> cooldowns(PlayerEntity player) {
		State s = state(player);
		return List.of(Math.max(0, s.spinReady - clock), Math.max(0, s.dashReady - clock), Math.max(0, s.chainReady - clock),
				Math.max(0, s.rampageReady - clock), Math.max(0, s.rampageUntil - clock));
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

	private static void broadcast(@Nullable MinecraftServer server, UUID uuid, boolean on) {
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
			int flags = (isActive(player) ? 1 : 0) | (isGrinding(player) ? 2 : 0) | (isRampaging(player) ? 4 : 0);
			ServerPlayNetworking.send(serverPlayer, new CsmNet.FormStatePayload(contract.stage(), contract.blood(), flags,
					cooldowns(player)));
		}
	}
}
