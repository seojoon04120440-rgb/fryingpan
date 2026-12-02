package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;

/** 마이크로파 펄스 샷과 누르고 있는 동안 나가는 관통 빔 */
public final class MicrowaveSkills {
	static final RegistryKey<DamageType> MICROWAVE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("microwave"));
	static final RegistryKey<DamageType> PIERCE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("microwave_pierce"));
	/** 월드에 띄우는 모양 (아이템 모델의 custom_model_data 번호) */
	static final int PROP_ORB = 1;
	static final int PROP_BEAM = 2;
	static final int PROP_RING = 3;
	static final int PROP_FOIL = 4;
	static final ParticleEffect RED = new DustParticleEffect(0xFF3A0A, 0.8F);
	static final ParticleEffect ORANGE = new DustParticleEffect(0xFFA01E, 0.7F);
	private static final int HOT_TICKS = 8;

	private static final class State {
		PlayerEntity player;
		int pulseReadyAt;
		int beamDamageAt;
		int humAt;
	}

	/** 앞으로 날아가며 커지는 파동 고리. 펄스 샷은 맞히는 판정이 있고, 장식용 고리는 없다. */
	private static final class Ring {
		ServerWorld world;
		PlayerEntity owner;
		ItemStack stack;
		boolean harmful;
		Vec3d pos;
		Vec3d velocity;
		double left;
		float size;
		float grow;
		float maxSize;
		DisplayEntity.ItemDisplayEntity prop;
	}

	private static final class Beam {
		PlayerEntity owner;
		ServerWorld world;
		int seen;
		int age;
		DisplayEntity.ItemDisplayEntity prop;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Ring> RINGS = new ArrayList<>();
	private static final Map<UUID, Beam> BEAMS = new HashMap<>();
	/** 코어가 달아오른 아이템과 식는 시각 */
	private static final Map<ItemStack, Integer> HOT = new IdentityHashMap<>();

	private MicrowaveSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(MicrowaveSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			RINGS.forEach(ring -> GiantPins.remove(ring.prop));
			BEAMS.values().forEach(beam -> GiantPins.remove(beam.prop));
			HOT.keySet().forEach(stack -> ModelFlag.set(stack, false));
			RINGS.clear();
			BEAMS.clear();
			STATES.clear();
			HOT.clear();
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
				&& player.getMainHandStack().isOf(FryingPanMod.MICROWAVE_CANNON);
	}

	static boolean mayHit(PlayerEntity player, LivingEntity target) {
		return !(target instanceof PlayerEntity other) || player.shouldDamagePlayer(other);
	}

	static boolean damage(ServerWorld world, PlayerEntity owner, LivingEntity target, RegistryKey<DamageType> type,
			float amount) {
		DamageSource source = new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(type), owner);
		target.timeUntilRegen = 0;
		if (!target.damage(world, source, amount)) {
			return false;
		}
		owner.onAttacking(target);
		return true;
	}

	/** 좌클릭 간격 (클라이언트와 서버 공통) */
	public static int pulseInterval(ItemStack stack) {
		return MicrowaveConfig.PULSE_INTERVAL
				- MicrowaveConfig.DEFROST_INTERVAL * KitchenEnchants.level(stack, KitchenEnchants.QUICK_DEFROST);
	}

	private static double waveguide(ItemStack stack) {
		return MicrowaveConfig.WAVEGUIDE_RANGE * KitchenEnchants.level(stack, KitchenEnchants.WAVEGUIDE);
	}

	/** 캐논의 포구 (오른손 앞) */
	static Vec3d muzzle(PlayerEntity player) {
		Vec3d right = Vec3d.fromPolar(0.0F, player.getYaw() + 90.0F);
		return player.getEyePos().add(player.getRotationVector().multiply(1.0)).add(right.multiply(0.32))
				.add(0.0, -0.32, 0.0);
	}

	static ItemStack prop(int kind) {
		ItemStack stack = new ItemStack(FryingPanMod.MICROWAVE_CANNON);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of((float) kind), List.of(), List.of(), List.of()));
		return stack;
	}

	/** 모델의 +z 를 direction 으로 */
	static Quaternionf facing(Vec3d direction) {
		Vec3d dir = direction.normalize();
		return new Quaternionf().rotationTo(0.0F, 0.0F, 1.0F, (float) dir.x, (float) dir.y, (float) dir.z);
	}

	// ------------------------------------------------------------ 좌클릭: 펄스 샷

	static void pulse(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| player.isUsingItem() || MicrowaveFinale.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.pulseReadyAt) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		state.pulseReadyAt = now + pulseInterval(stack) - 2; // 통신 지연을 조금 봐준다.
		Vec3d direction = player.getRotationVector();
		ring(world, player, stack, true, player.getEyePos(), direction.multiply(MicrowaveConfig.PULSE_SPEED),
				MicrowaveConfig.PULSE_RANGE + waveguide(stack), 0.45F, 0.28F, 1.5F);
		heat(world, stack, HOT_TICKS);
		send(player, MicrowaveAnim.PULSE);
		HitFeel.shake(player, 0.4F);
		play(world, player.getPos(), SoundEvents.BLOCK_NOTE_BLOCK_BASS, 0.9F, 0.5F); // 웅
		play(world, player.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.35F, 0.6F);
	}

	static void ring(ServerWorld world, PlayerEntity owner, ItemStack stack, boolean harmful, Vec3d from,
			Vec3d velocity, double range, float size, float grow, float maxSize) {
		Ring ring = new Ring();
		ring.world = world;
		ring.owner = owner;
		ring.stack = stack;
		ring.harmful = harmful;
		ring.pos = from;
		ring.velocity = velocity;
		ring.left = range;
		ring.size = size;
		ring.grow = grow;
		ring.maxSize = maxSize;
		// 쏜 사람의 눈앞을 가리지 않게 조금 앞에서부터 보여 준다.
		Vec3d shown = from.add(velocity.normalize().multiply(1.2)).add(0.0, -0.15, 0.0);
		// 디스플레이는 엔티티 방향만큼 한 번 더 돌아가므로 yaw 는 0 으로 두고 pose 로만 돌린다.
		ring.prop = GiantPins.spawnProp(world, shown, 0.0F, prop(PROP_RING), size);
		GiantPins.pose(ring.prop, facing(velocity), size);
		RINGS.add(ring);
	}

	/** 한 틱만큼 날린다. false 면 사라진다. */
	private static boolean fly(Ring ring) {
		ServerWorld world = ring.world;
		PlayerEntity owner = ring.owner;
		if (owner.isRemoved() || owner.getWorld() != world || ring.prop.isRemoved() || ring.left <= 0.01) {
			return false;
		}
		double step = Math.min(ring.velocity.length(), ring.left);
		Vec3d from = ring.pos;
		Vec3d to = from.add(ring.velocity.normalize().multiply(step));
		BlockHitResult block = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, owner));
		if (block.getType() != HitResult.Type.MISS) {
			to = block.getPos();
		}
		if (ring.harmful) {
			LivingEntity hit = null;
			Vec3d point = to;
			for (LivingEntity target : Targets.find(world, owner, new Box(from, to).expand(1.0), false)) {
				Box box = target.getBoundingBox().expand(0.4);
				Vec3d at = box.contains(from) ? from : box.raycast(from, to).orElse(null);
				if (at != null && mayHit(owner, target)
						&& (hit == null || from.squaredDistanceTo(at) < from.squaredDistanceTo(point))) {
					hit = target;
					point = at;
				}
			}
			if (hit != null) {
				strike(ring, hit);
				return false;
			}
		}
		ring.pos = to;
		ring.left -= step;
		ring.size = Math.min(ring.maxSize, ring.size + ring.grow);
		if (block.getType() != HitResult.Type.MISS) {
			if (ring.harmful) {
				world.spawnParticles(ParticleTypes.SMOKE, to.x, to.y, to.z, 8, 0.15, 0.15, 0.15, 0.02);
				play(world, to, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.35F, 1.8F);
			}
			return false;
		}
		ring.prop.setPosition(to.x, to.y - 0.15, to.z);
		GiantPins.pose(ring.prop, facing(ring.velocity), ring.size);
		return ring.left > 0.01;
	}

	private static void strike(Ring ring, LivingEntity target) {
		ServerWorld world = ring.world;
		PlayerEntity owner = ring.owner;
		int power = KitchenEnchants.level(ring.stack, KitchenEnchants.MAGNETRON);
		boolean heat = damage(world, owner, target, MICROWAVE,
				MicrowaveConfig.PULSE_DAMAGE + MicrowaveConfig.MAGNETRON_PULSE * power);
		boolean through = target.isAlive() && damage(world, owner, target, PIERCE, MicrowaveConfig.PULSE_PIERCE);
		if (!heat && !through) {
			return;
		}
		int knock = KitchenEnchants.level(ring.stack, Enchantments.KNOCKBACK);
		if (knock > 0 && target.isAlive()) {
			target.takeKnockback(0.4 * knock, -ring.velocity.x, -ring.velocity.z);
			target.velocityModified = true;
		}
		Overheat.add(world, owner, ring.stack, target, 1);
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(ORANGE, at.x, at.y, at.z, 14, 0.3, 0.4, 0.3, 0.0);
		world.spawnParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 6, 0.25, 0.3, 0.25, 0.01);
		play(world, at, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.4F, 1.6F);
	}

	// ------------------------------------------------------------ 우클릭: 관통 빔

	static boolean canBeam(PlayerEntity player) {
		return usable(player) && !MicrowaveFinale.isActive(player);
	}

	/** 우클릭을 누르는 동안 매 틱. false 면 더 쏠 수 없다. */
	static boolean beam(ServerWorld world, PlayerEntity player, ItemStack stack) {
		if (!canBeam(player) || TongsSkills.isHeld(player)) {
			stopBeam(player);
			return false;
		}
		int now = world.getServer().getTicks();
		Beam beam = BEAMS.get(player.getUuid());
		if (beam == null || beam.owner != player || beam.world != world || beam.prop.isRemoved()) {
			if (beam != null) {
				GiantPins.remove(beam.prop);
			}
			beam = new Beam();
			beam.owner = player;
			beam.world = world;
			beam.prop = GiantPins.spawnProp(world, muzzle(player), 0.0F, prop(PROP_BEAM), 0.1F);
			BEAMS.put(player.getUuid(), beam);
			play(world, player.getPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, 0.8F, 1.7F);
		}
		beam.seen = now;
		int age = beam.age++;

		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVector();
		double range = MicrowaveConfig.BEAM_RANGE + waveguide(stack);
		Vec3d end = eye.add(look.multiply(range));
		BlockHitResult block = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, player));
		if (block.getType() != HitResult.Type.MISS) {
			end = block.getPos();
		}
		Vec3d muzzle = muzzle(player);
		Vec3d path = end.subtract(muzzle);
		Vec3d middle = muzzle.add(path.multiply(0.5));
		beam.prop.setPosition(middle.x, middle.y, middle.z);
		float width = age % 2 == 0 ? 0.75F : 0.95F; // 이글거림
		GiantPins.stretch(beam.prop, facing(path).rotateZ(age * 0.5F), width, (float) path.length());
		if (age % 2 == 0) {
			for (double d = 1.0; d < path.length(); d += 1.1) {
				Vec3d at = muzzle.add(path.multiply(d / path.length()));
				world.spawnParticles(age % 4 == 0 ? RED : ORANGE, at.x, at.y, at.z, 1, 0.08, 0.08, 0.08, 0.0);
			}
			world.spawnParticles(ParticleTypes.FLAME, end.x, end.y, end.z, 3, 0.1, 0.1, 0.1, 0.02);
		}
		if (age % 5 == 0) {
			ring(world, player, stack, false, eye, look.multiply(1.3), Math.min(9.0, end.distanceTo(eye)),
					0.35F, 0.16F, 1.2F);
		}
		if (age % 4 == 0) {
			play(world, player.getPos(), SoundEvents.BLOCK_BEACON_AMBIENT, 0.9F, 1.9F);
			HitFeel.shake(player, 0.2F);
		}
		if (now >= state(player).beamDamageAt) {
			state(player).beamDamageAt = now + MicrowaveConfig.BEAM_INTERVAL;
			float damage = MicrowaveConfig.BEAM_DAMAGE + MicrowaveConfig.MAGNETRON_BEAM
					* KitchenEnchants.level(stack, KitchenEnchants.MAGNETRON);
			// 길 위의 모든 적을 꿰뚫는다.
			for (LivingEntity target : Targets.find(world, player, new Box(eye, end).expand(1.0), false)) {
				Box box = target.getBoundingBox().expand(MicrowaveConfig.BEAM_WIDTH);
				if ((!box.contains(eye) && box.raycast(eye, end).isEmpty()) || !mayHit(player, target)) {
					continue;
				}
				if (damage(world, player, target, MICROWAVE, damage)) {
					Overheat.add(world, player, stack, target, 1);
					Vec3d at = target.getBoundingBox().getCenter();
					world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 4, 0.2, 0.3, 0.2, 0.02);
				}
			}
		}
		return true;
	}

	static void stopBeam(PlayerEntity player) {
		Beam beam = BEAMS.remove(player.getUuid());
		if (beam != null) {
			GiantPins.remove(beam.prop);
		}
	}

	// ------------------------------------------------------------ 공통

	/** 들고 있으면 회전판이 윙윙 돈다. */
	static void hum(ServerWorld world, PlayerEntity player) {
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now >= state.humAt) {
			state.humAt = now + 50;
			play(world, player.getPos(), SoundEvents.BLOCK_BEACON_AMBIENT, 0.25F, 0.55F);
		}
	}

	static boolean isHot(ItemStack stack) {
		return HOT.containsKey(stack);
	}

	/** 마그네트론 코어가 잠깐 붉게 달아오른 모습 */
	static void heat(ServerWorld world, ItemStack stack, int ticks) {
		HOT.put(stack, world.getServer().getTicks() + ticks);
		ModelFlag.set(stack, true);
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		HOT.entrySet().removeIf(entry -> {
			if (now < entry.getValue()) {
				return false;
			}
			ModelFlag.set(entry.getKey(), false);
			return true;
		});
		STATES.values().removeIf(state -> state.player.isRemoved() || !state.player.isAlive());
		for (Ring ring : List.copyOf(RINGS)) {
			if (!fly(ring)) {
				GiantPins.remove(ring.prop);
				RINGS.remove(ring);
			}
		}
		// 버튼을 놓았거나, 바꿔 들었거나, 죽었거나, 나간 사람의 빔은 지운다.
		BEAMS.values().removeIf(beam -> {
			if (now - beam.seen <= 1 && !beam.owner.isRemoved() && beam.owner.isAlive() && usable(beam.owner)) {
				return false;
			}
			GiantPins.remove(beam.prop);
			return true;
		});
	}

	static void send(PlayerEntity player, int anim) {
		MicrowaveAnimPayload payload = new MicrowaveAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, MicrowaveAnimPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, MicrowaveAnimPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
	}

	static void play(ServerWorld world, Vec3d at, RegistryEntry<SoundEvent> sound, float volume, float pitch) {
		play(world, at, sound.value(), volume, pitch);
	}

	static void play(ServerWorld world, Vec3d at, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, at.x, at.y, at.z, sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
