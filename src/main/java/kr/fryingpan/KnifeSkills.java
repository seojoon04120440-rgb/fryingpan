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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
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
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;

/** 칼집(보충)과 투척 연쇄, 식칼 투척·후려치기, 부채꼴 5연발, 날아가는 식칼 */
public final class KnifeSkills {
	static final RegistryKey<DamageType> PIERCE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("knife_pierce"));
	private static final int[] SHAPES = {KnifeBlockItem.CHEF_KNIFE, KnifeBlockItem.PARING_KNIFE,
			KnifeBlockItem.BREAD_KNIFE};

	private static final class State {
		PlayerEntity player;
		int knives = KnifeConfig.SLOTS;
		int slots = KnifeConfig.SLOTS;
		int restock = KnifeConfig.RESTOCK_TICKS;
		int restockAt;
		int chain;
		int chainUntil;
		int throwReadyAt;
		int fanReadyAt;
		int thrown;
		int sentKnives = -1;
		int sentSlots = -1;
		int sentChain = -1;
	}

	/** 날아가는 식칼 한 자루 */
	private static final class Knife {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		DisplayEntity.ItemDisplayEntity prop;
		Vec3d pos;
		Vec3d velocity;
		double left;
		float damage;
		float pierce;
		double knockback;
		/** 부채꼴 한 번에 대상마다 맞은 칼 수. 단발이면 null */
		Map<UUID, Integer> volley;
		int stuck;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Knife> KNIVES = new ArrayList<>();

	private KnifeSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(KnifeSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			KNIVES.forEach(knife -> GiantPins.remove(knife.prop));
			KNIVES.clear();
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
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.KNIFE_BLOCK)) { // 칼집 크기와 보충 속도는 손에 든 블록의 인챈트를 따른다.
			int slots = KnifeConfig.SLOTS
					+ KnifeConfig.EXTRA_SLOTS * KitchenEnchants.level(held, KitchenEnchants.WIDE_SHEATH);
			if (state.knives == state.slots) {
				state.knives = slots; // 가득 찬 칼집은 넓어져도 가득 차 있다.
			}
			state.slots = slots;
			state.knives = Math.min(state.knives, slots);
			state.restock = KnifeConfig.RESTOCK_TICKS
					- KnifeConfig.SWIFT_RESTOCK * KitchenEnchants.level(held, KitchenEnchants.SWIFT_RESTOCK);
		}
		return state;
	}

	static boolean usable(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !Stuns.isStunned(player)
				&& player.getMainHandStack().isOf(FryingPanMod.KNIFE_BLOCK);
	}

	public static int knives(PlayerEntity player) {
		return state(player).knives;
	}

	public static int chain(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.chain : 0;
	}

	/** 좌클릭 간격 (클라이언트와 서버 공통) */
	public static int throwInterval(int chain) {
		return KnifeConfig.THROW_INTERVAL - Math.min(chain, KnifeConfig.CHAIN_MAX) / 2;
	}

	/** 손에 든 블록의 모양과 화면 표시를 맞춘다. */
	static void refresh(PlayerEntity player) {
		sync(state(player));
	}

	private static void sync(State state) {
		ItemStack held = state.player.getMainHandStack();
		if (held.isOf(FryingPanMod.KNIFE_BLOCK)) {
			KnifeBlockItem.show(held, state.knives, state.slots);
		}
		if (state.knives != state.sentKnives || state.slots != state.sentSlots || state.chain != state.sentChain) {
			state.sentKnives = state.knives;
			state.sentSlots = state.slots;
			state.sentChain = state.chain;
			toSelf(state.player, new KnifeStatePayload(state.knives, state.slots, state.chain));
		}
	}

	private static void take(State state, int amount) {
		if (state.knives == state.slots) {
			state.restockAt = state.player.getServer().getTicks() + state.restock;
		}
		state.knives -= amount;
		sync(state);
	}

	private static void empty(PlayerEntity player) {
		player.sendMessage(Text.translatable("message.fryingpan.knife_empty").formatted(Formatting.GRAY), true);
	}

	// ------------------------------------------------------------ 좌클릭

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.throwReadyAt) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		List<LivingEntity> close = ShearSkills.front(world, player, KnifeConfig.BASH_RANGE, KnifeConfig.BASH_ANGLE);
		if (!close.isEmpty()) {
			state.throwReadyAt = now + KnifeConfig.THROW_INTERVAL - 2;
			bash(world, state, stack, close);
			return;
		}
		if (state.knives <= 0) {
			empty(player);
			return;
		}
		state.throwReadyAt = now + throwInterval(state.chain) - 1; // 통신 지연을 조금 봐준다.
		take(state, 1);
		launch(world, player, stack, player.getRotationVector(), KnifeConfig.THROW_SPEED, KnifeConfig.THROW_RANGE,
				KnifeConfig.THROW_DAMAGE, KnifeConfig.THROW_PIERCE, 0.0, null, state.thrown++);
		send(player, KnifeAnim.THROW);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_THROW, 0.7F, 1.7F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_WOOD_BREAK, 0.4F, 1.8F);
	}

	/** 붙어 있는 적은 블록으로 후려치고 칼을 보충한다. */
	private static void bash(ServerWorld world, State state, ItemStack stack, List<LivingEntity> targets) {
		PlayerEntity player = state.player;
		boolean hit = false;
		for (LivingEntity target : targets) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, KnifeConfig.BASH_DAMAGE)) {
				continue;
			}
			hit = true;
			if (target.isAlive()) {
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, KnifeConfig.BASH_KNOCKBACK, away.x, away.z);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.2, 0.3, 0.2, 0.4);
		}
		if (hit) {
			state.knives = Math.min(state.slots, state.knives + KnifeConfig.BASH_RESTOCK);
			sync(state);
			ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_WOOD_HIT, 1.4F, 0.7F);
			ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.8F, 1.0F);
			HitFeel.shake(player, 0.8F);
		}
		send(player, KnifeAnim.BASH);
	}

	// ------------------------------------------------------------ 우클릭

	static boolean fan(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.fanReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.knife_fan_wait", (state.fanReadyAt - now + 19) / 20)
					.formatted(Formatting.GRAY), true);
			return false;
		}
		if (state.knives <= 0) {
			empty(player);
			return false;
		}
		ItemStack stack = player.getMainHandStack();
		int count = Math.min(state.knives, KnifeConfig.FAN_KNIVES); // 모자라면 있는 만큼
		state.fanReadyAt = now + KnifeConfig.FAN_COOLDOWN
				- KnifeConfig.SWIFT_FAN * KitchenEnchants.level(stack, KitchenEnchants.SWIFT_RESTOCK);
		state.throwReadyAt = now + 6;
		take(state, count);
		Map<UUID, Integer> volley = new HashMap<>();
		Vec3d look = player.getRotationVector();
		for (int i = 0; i < count; i++) {
			double angle = Math.toRadians((i - (count - 1) / 2.0) * KnifeConfig.FAN_SPREAD);
			double cos = Math.cos(angle);
			double sin = Math.sin(angle);
			Vec3d direction = new Vec3d(look.x * cos - look.z * sin, look.y, look.x * sin + look.z * cos);
			launch(world, player, stack, direction, KnifeConfig.FAN_SPEED, KnifeConfig.FAN_RANGE,
					KnifeConfig.FAN_DAMAGE, KnifeConfig.FAN_PIERCE, KnifeConfig.FAN_KNOCKBACK, volley, i);
		}
		send(player, KnifeAnim.FAN);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_THROW, 1.0F, 1.2F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 1.5F);
		return true;
	}

	// ------------------------------------------------------------ 날아가는 식칼

	private static void launch(ServerWorld world, PlayerEntity player, ItemStack stack, Vec3d direction, double speed,
			double range, float damage, float pierce, double knockback, Map<UUID, Integer> volley, int shape) {
		Knife knife = new Knife();
		knife.owner = player;
		knife.world = world;
		knife.stack = stack;
		knife.pos = player.getEyePos().add(0.0, -0.2, 0.0);
		Vec3d dir = direction.normalize();
		knife.velocity = dir.multiply(speed);
		knife.left = range;
		knife.damage = damage;
		knife.pierce = pierce;
		knife.knockback = knockback;
		knife.volley = volley;
		knife.prop = GiantPins.spawnProp(world, knife.pos.add(dir.multiply(0.8)), 0.0F,
				KnifeBlockItem.knife(SHAPES[shape % SHAPES.length]), 0.8F);
		GiantPins.pose(knife.prop, point(dir), 0.8F);
		KNIVES.add(knife);
	}

	/** 칼끝(모델의 -z, 화면에서는 +z)이 direction 을 향하는 회전 */
	static Quaternionf point(Vec3d direction) {
		Vec3d d = direction.normalize();
		return new Quaternionf().rotationTo(0.0F, 0.0F, 1.0F, (float) d.x, (float) d.y, (float) d.z);
	}

	/** 아직 날아야 하면 true */
	private static boolean fly(Knife knife) {
		if (knife.stuck > 0) {
			return --knife.stuck > 0;
		}
		ServerWorld world = knife.world;
		PlayerEntity owner = knife.owner;
		double step = Math.min(knife.velocity.length(), knife.left);
		Vec3d dir = knife.velocity.normalize();
		Vec3d from = knife.pos;
		Vec3d to = from.add(dir.multiply(step));
		BlockHitResult block = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, owner));
		Vec3d limit = block.getType() == HitResult.Type.MISS ? to : block.getPos();
		LivingEntity hit = null;
		double best = Double.MAX_VALUE;
		for (LivingEntity target : Targets.find(world, owner, new Box(from, limit).expand(1.0), false)) {
			Box box = target.getBoundingBox().expand(0.3);
			Vec3d at = box.contains(from) ? from : box.raycast(from, limit).orElse(null);
			if (at != null && ShearSkills.mayHit(owner, target) && at.squaredDistanceTo(from) < best
					&& (knife.volley == null
							|| knife.volley.getOrDefault(target.getUuid(), 0) < KnifeConfig.FAN_PER_TARGET)) {
				best = at.squaredDistanceTo(from);
				hit = target;
			}
		}
		if (hit != null) {
			stab(knife, hit);
			return false;
		}
		if (block.getType() != HitResult.Type.MISS) { // 벽에 꽂힌다.
			knife.stuck = KnifeConfig.STUCK_TICKS;
			Vec3d at = block.getPos().add(dir.multiply(-0.3));
			knife.prop.setPosition(at.x, at.y, at.z);
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4, 0.05, 0.05, 0.05, 0.3);
			ShearSkills.play(world, at, SoundEvents.ITEM_TRIDENT_HIT_GROUND, 0.5F, 1.7F);
			return true;
		}
		knife.pos = to;
		knife.left -= step;
		knife.prop.setPosition(to.x, to.y, to.z);
		world.spawnParticles(ParticleTypes.CRIT, from.x, from.y, from.z, 1, 0.0, 0.0, 0.0, 0.0);
		return knife.left > 0.001;
	}

	private static void stab(Knife knife, LivingEntity target) {
		ServerWorld world = knife.world;
		PlayerEntity owner = knife.owner;
		if (knife.volley != null) {
			knife.volley.merge(target.getUuid(), 1, Integer::sum);
		}
		Vec3d at = target.getBoundingBox().getCenter();
		target.timeUntilRegen = 0;
		if (!Strikes.hit(world, owner, knife.stack, target, knife.damage)) { // 방패에 튕김
			ShearSkills.play(world, at, SoundEvents.ITEM_SHIELD_BLOCK, 0.8F, 1.4F);
			return;
		}
		State state = state(owner);
		if (target.isAlive()) {
			Strikes.weapon = knife.stack;
			ShearSkills.pierce(world, owner, target, PIERCE, knife.pierce + KnifeConfig.CHAIN_PIERCE * state.chain
					+ KnifeConfig.HONED_PIERCE * KitchenEnchants.level(knife.stack, KitchenEnchants.HONED_EDGE));
			Strikes.weapon = null;
		}
		if (target.isAlive()) {
			CleaverBleed.add(world, owner, new CleaverBleed.ItemStackLevel(0), target, 1);
			if (knife.knockback > 0.0) {
				Strikes.knockback(world, owner, knife.stack, target, knife.knockback, knife.velocity.x, knife.velocity.z);
			}
		}
		state.chain = Math.min(KnifeConfig.CHAIN_MAX, state.chain + 1);
		state.chainUntil = world.getServer().getTicks() + KnifeConfig.CHAIN_TICKS;
		sync(state);
		world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 6, 0.2, 0.25, 0.2, 0.0);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4, 0.15, 0.2, 0.15, 0.4);
		ShearSkills.play(world, at, SoundEvents.ITEM_TRIDENT_HIT, 0.8F, 1.5F);
		HitFeel.shake(owner, 0.35F);
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		KNIVES.removeIf(knife -> {
			if (knife.owner.isRemoved() || knife.owner.getWorld() != knife.world || !fly(knife)) {
				GiantPins.remove(knife.prop);
				return true;
			}
			return false;
		});
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive()) {
				STATES.remove(player.getUuid(), state);
				continue;
			}
			boolean changed = false;
			if (state.knives < state.slots && now >= state.restockAt) {
				state.knives++;
				state.restockAt = now + state.restock;
				changed = true;
			}
			if (state.chain > 0 && now >= state.chainUntil) {
				state.chain = 0;
				changed = true;
			}
			if (changed) {
				sync(state);
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new KnifeAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, payload.getId())) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		toSelf(player, payload);
	}

	private static void toSelf(PlayerEntity player, CustomPayload payload) {
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, payload.getId())) {
			ServerPlayNetworking.send(self, payload);
		}
	}
}
