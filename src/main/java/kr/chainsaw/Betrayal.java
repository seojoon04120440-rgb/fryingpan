package kr.chainsaw;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/**
 * 배신 이벤트 (원작 1화): 포치타와 며칠 지낸 밤, 야쿠자가 불러내고 좀비로 변해 덮친다.
 * 쓰러지면 죽지 않고 쓰레기통 안에서 포치타와 계약하는 컷신이 나온 뒤 체인소맨으로 깨어난다.
 */
public final class Betrayal {
	/** 포치타와 함께 지내야 하는 날 수 */
	public static int daysNeeded = 3;
	/** 야쿠자가 좀비로 변하는 때 */
	public static final int TURN_AT = 100;
	/** 좀비가 더 몰려오는 간격 */
	public static final int WAVE_EVERY = 200;
	/** 버티고 있어도 이때가 되면 좀비 떼에 깔린다 (2분) */
	public static final int FORCE_DOWN_AT = 20 * 120;
	/** 각성한 뒤 좀비 악마를 이 시간 안에 못 잡으면 좀비들이 흩어진다 (2분) */
	public static final int AFTER_LIMIT = 20 * 120;
	public static final int HORDE_CAP = 26;
	public static final int FIRST_HORDE = 10;
	public static final int WAVE_SIZE = 6;
	/** 각성하며 터지는 순간 주변 좀비에게 주는 피해 */
	public static final float BURST_DAMAGE = 30.0F;
	public static final double BURST_RADIUS = 7.0;
	public static final String HORDE_TAG = "chainsawman_horde";

	static final Map<UUID, Run> RUNS = new HashMap<>();

	/** 진행 중인 이벤트 하나 (플레이어마다) */
	public static final class Run {
		public final PlayerEntity player;
		public final ServerWorld world;
		public int age;
		public final List<Entity> yakuza = new ArrayList<>();
		public final List<ZombieEntity> horde = new ArrayList<>();
		@Nullable
		public ZombieDevilEntity devil;
		@Nullable
		public PochitaEntity pochita;
		/** 각성 컷신 진행 틱 (-1: 아직) */
		public int awakening = -1;
		/** 각성한 뒤 지난 틱 (-1: 아직) */
		public int after = -1;
		@Nullable
		public BlockPos can;
		@Nullable
		public Vec3d hold;
		Direction facing = Direction.NORTH;

		Run(PlayerEntity player, ServerWorld world) {
			this.player = player;
			this.world = world;
		}
	}

	private static int clock;

	private Betrayal() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Betrayal::tick);
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof PlayerEntity player) {
				Run run = RUNS.get(player.getUuid());
				if (run != null && run.awakening < 0 && run.after < 0) {
					player.setHealth(1.0F);
					down(run);
					return false;
				}
			}
			return true;
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof PlayerEntity player && inCutscene(player)));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Run run = RUNS.get(handler.player.getUuid());
			if (run != null) {
				abort(run);
			}
		});
	}

	@Nullable
	public static Run run(PlayerEntity player) {
		return RUNS.get(player.getUuid());
	}

	public static boolean inCutscene(PlayerEntity player) {
		Run run = RUNS.get(player.getUuid());
		return run != null && run.awakening >= 0;
	}

	private static void tick(MinecraftServer server) {
		clock++;
		if (clock % 100 == 0) {
			for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
				if (!RUNS.containsKey(player.getUuid()) && ready(player)) {
					start(player, player.getServerWorld(), findPochita(player));
				}
			}
		}
		for (Run run : new ArrayList<>(RUNS.values())) {
			step(run);
		}
	}

	/** 이벤트를 시작할 수 있는지: 계약 1단계, 날 수, 오버월드의 밤, 곁에 내 포치타 */
	static boolean ready(ServerPlayerEntity player) {
		if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
			return false;
		}
		ServerWorld world = player.getServerWorld();
		Contract contract = Contract.of(player);
		if (contract.stage() != Contract.BOUND || contract.days(world) < daysNeeded
				|| world.getRegistryKey() != World.OVERWORLD) {
			return false;
		}
		long time = world.getTimeOfDay() % 24000L;
		return time >= 13000L && time <= 22500L && findPochita(player) != null;
	}

	@Nullable
	public static PochitaEntity findPochita(PlayerEntity player) {
		List<PochitaEntity> found = player.getWorld().getEntitiesByClass(PochitaEntity.class,
				player.getBoundingBox().expand(32.0), pochita -> pochita.isAlive() && pochita.isOwner(player));
		return found.isEmpty() ? null : found.get(0);
	}

	/** 이벤트 시작: 야쿠자 셋이 일거리가 있다며 나타난다. */
	public static Run start(PlayerEntity player, ServerWorld world, @Nullable PochitaEntity pochita) {
		Run old = RUNS.get(player.getUuid());
		if (old != null) {
			abort(old);
		}
		Run run = new Run(player, world);
		run.pochita = pochita;
		if (pochita != null) {
			pochita.setInvulnerable(true); // 계약하기 전에 포치타가 죽지 않게
			pochita.setSitting(false);
		}
		RUNS.put(player.getUuid(), run);

		Vec3d look = player.getRotationVector().multiply(1.0, 0.0, 1.0);
		if (look.lengthSquared() < 1.0E-4) {
			look = new Vec3d(0.0, 0.0, 1.0);
		}
		look = look.normalize();
		Vec3d side = new Vec3d(-look.z, 0.0, look.x);
		for (int i = -1; i <= 1; i++) {
			YakuzaEntity yakuza = CsmContent.YAKUZA.create(world, SpawnReason.EVENT);
			if (yakuza == null) {
				continue;
			}
			Vec3d at = ground(world, player.getPos().add(look.multiply(7.0 + Math.abs(i))).add(side.multiply(i * 2.0)),
					player.getY());
			float yaw = (float) (MathHelper.atan2(-look.x, look.z) * MathHelper.DEGREES_PER_RADIAN) + 180.0F;
			yakuza.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0.0F);
			yakuza.setHeadYaw(yaw);
			yakuza.setBodyYaw(yaw);
			world.spawnEntity(yakuza);
			run.yakuza.add(yakuza);
		}
		say(player, "message.chainsawman.yakuza_call", Formatting.GRAY);
		world.playSound(null, player.getBlockPos(), SoundEvents.AMBIENT_CAVE.value(), SoundCategory.HOSTILE, 1.0F, 0.7F);
		return run;
	}

	private static void step(Run run) {
		PlayerEntity player = run.player;
		if (player.isRemoved() || (player.isDead() && run.awakening < 0) || player.getWorld() != run.world) {
			abort(run);
			return;
		}
		run.age++;
		if (run.awakening >= 0) {
			stepAwakening(run);
			return;
		}
		run.horde.removeIf(zombie -> !zombie.isAlive());
		if (run.after >= 0) {
			run.after++;
			if (run.devil == null || !run.devil.isAlive() || run.after >= AFTER_LIMIT) {
				finish(run, run.devil != null && !run.devil.isAlive());
			}
			return;
		}
		if (run.age == TURN_AT) {
			turn(run);
		} else if (run.age > TURN_AT && (run.age - TURN_AT) % WAVE_EVERY == 0) {
			wave(run, WAVE_SIZE);
		}
		if (run.age % 20 == 0) {
			for (ZombieEntity zombie : run.horde) {
				if (zombie.getTarget() == null) {
					zombie.setTarget(player);
				}
			}
		}
		if (run.age >= FORCE_DOWN_AT) {
			say(player, "message.chainsawman.overwhelmed", Formatting.DARK_RED);
			player.setHealth(1.0F);
			down(run);
		}
	}

	/** 야쿠자가 좀비로 변하고, 좀비 악마와 첫 좀비 떼가 나타난다. */
	static void turn(Run run) {
		ServerWorld world = run.world;
		for (Entity yakuza : run.yakuza) {
			if (yakuza.isAlive()) {
				ZombieEntity zombie = horde(run, yakuza.getPos());
				if (zombie != null) {
					zombie.refreshPositionAndAngles(yakuza.getX(), yakuza.getY(), yakuza.getZ(), yakuza.getYaw(), 0.0F);
				}
				world.spawnParticles(ParticleTypes.LARGE_SMOKE, yakuza.getX(), yakuza.getY() + 1.0, yakuza.getZ(),
						20, 0.3, 0.6, 0.3, 0.02);
				yakuza.discard();
			}
		}
		run.yakuza.clear();
		ZombieDevilEntity devil = CsmContent.ZOMBIE_DEVIL.create(world, SpawnReason.EVENT);
		if (devil != null) {
			Vec3d at = ring(run, 12.0, world.random.nextFloat() * MathHelper.TAU);
			devil.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
			devil.addCommandTag(HORDE_TAG);
			devil.setTarget(run.player);
			world.spawnEntity(devil);
			run.devil = devil;
		}
		wave(run, FIRST_HORDE);
		say(run.player, "message.chainsawman.devil_contract", Formatting.DARK_GREEN);
		world.playSound(null, run.player.getBlockPos(), SoundEvents.ENTITY_ZOMBIE_VILLAGER_CURE, SoundCategory.HOSTILE,
				1.5F, 0.5F);
	}

	/** 둘레에서 좀비가 몰려온다. */
	static void wave(Run run, int count) {
		for (int i = 0; i < count && run.horde.size() < HORDE_CAP; i++) {
			float angle = (i + run.world.random.nextFloat()) / count * MathHelper.TAU;
			horde(run, ring(run, 11.0 + run.world.random.nextInt(5), angle));
		}
	}

	@Nullable
	private static ZombieEntity horde(Run run, Vec3d at) {
		ZombieEntity zombie = EntityType.ZOMBIE.create(run.world, SpawnReason.EVENT);
		if (zombie == null) {
			return null;
		}
		zombie.refreshPositionAndAngles(at.x, at.y, at.z, run.world.random.nextFloat() * 360.0F, 0.0F);
		zombie.setBaby(false);
		zombie.addCommandTag(HORDE_TAG);
		zombie.setPersistent();
		zombie.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, -1, 0, false, false));
		zombie.setTarget(run.player);
		run.world.spawnEntity(zombie);
		run.horde.add(zombie);
		return zombie;
	}

	private static Vec3d ring(Run run, double radius, float angle) {
		Vec3d center = run.player.getPos();
		Vec3d at = center.add(MathHelper.cos(angle) * radius, 0.0, MathHelper.sin(angle) * radius);
		return ground(run.world, at, center.y);
	}

	/** 그 자리의 땅 높이. 높이 차가 너무 크면 원래 높이를 쓴다. */
	private static Vec3d ground(ServerWorld world, Vec3d at, double fallback) {
		int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MathHelper.floor(at.x), MathHelper.floor(at.z));
		double y = Math.abs(top - fallback) <= 6.0 ? top : fallback;
		return new Vec3d(at.x, y, at.z);
	}

	/** 쓰러짐: 쓰레기통을 놓고 각성 컷신을 시작한다. */
	public static void down(Run run) {
		PlayerEntity player = run.player;
		ServerWorld world = run.world;
		BlockPos pos = findCanSpot(world, player.getBlockPos());
		run.facing = Direction.fromRotation(player.getYaw()).getOpposite();
		if (world.getBlockState(pos).isReplaceable()) {
			world.setBlockState(pos, CsmContent.TRASH_CAN.getDefaultState().with(TrashCanBlock.OCCUPIED, true)
					.with(TrashCanBlock.FACING, run.facing));
		}
		run.can = pos;
		run.hold = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5);
		run.awakening = 0;
		player.setHealth(1.0F);
		player.extinguish();
		player.clearStatusEffects();
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, AwakeningScript.LENGTH + 20, 0, false, false));
		hold(run);
		if (run.pochita != null && run.pochita.isAlive()) {
			// 포치타가 쓰레기통으로 뛰어들어 심장이 된다.
			world.spawnParticles(ParticleTypes.HEART, run.pochita.getX(), run.pochita.getY() + 0.5, run.pochita.getZ(),
					8, 0.3, 0.3, 0.3, 0.0);
			world.spawnParticles(ParticleTypes.POOF, run.pochita.getX(), run.pochita.getY() + 0.3, run.pochita.getZ(),
					12, 0.3, 0.3, 0.3, 0.02);
			run.pochita.discard();
		}
		if (player instanceof ServerPlayerEntity serverPlayer) {
			ServerPlayNetworking.send(serverPlayer, new CsmNet.CutscenePayload(pos, run.facing.getId()));
		}
		say(player, "message.chainsawman.thrown_away", Formatting.DARK_RED);
	}

	static BlockPos findCanSpot(ServerWorld world, BlockPos around) {
		for (int r = 0; r <= 2; r++) {
			for (BlockPos pos : BlockPos.iterate(around.add(-r, -1, -r), around.add(r, 1, r))) {
				BlockState state = world.getBlockState(pos);
				if (state.isReplaceable() && world.getBlockState(pos.up()).isReplaceable()
						&& world.getBlockState(pos.down()).isSideSolidFullSquare(world, pos.down(), Direction.UP)) {
					return pos.toImmutable();
				}
			}
		}
		return around;
	}

	private static void hold(Run run) {
		Vec3d spot = run.hold;
		PlayerEntity player = run.player;
		if (spot == null || player.getPos().squaredDistanceTo(spot) < 0.01) {
			player.setVelocity(Vec3d.ZERO);
			return;
		}
		player.setVelocity(Vec3d.ZERO);
		if (player instanceof ServerPlayerEntity serverPlayer) {
			serverPlayer.networkHandler.requestTeleport(
					new net.minecraft.entity.player.PlayerPosition(spot, Vec3d.ZERO, 0.0F, 0.0F), PositionFlag.ROT);
		} else {
			player.requestTeleport(spot.x, spot.y, spot.z);
		}
	}

	private static void stepAwakening(Run run) {
		int t = run.awakening++;
		ServerWorld world = run.world;
		PlayerEntity player = run.player;
		hold(run);
		player.setHealth(Math.max(1.0F, player.getHealth()));
		// 좀비들은 쓰레기통 둘레를 서성이며 기다린다.
		for (MobEntity mob : hordeAround(run, 40.0)) {
			mob.setTarget(null);
			mob.getNavigation().stop();
			mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 10, 9, false, false));
		}
		BlockPos can = run.can;
		if (can == null) {
			return;
		}
		Vec3d c = Vec3d.ofBottomCenter(can);
		if (t == AwakeningScript.BARK) {
			world.playSound(null, can, CsmSounds.POCHITA_BARK, SoundCategory.PLAYERS, 1.0F, 0.85F);
		}
		if (AwakeningScript.isBeat(t)) {
			float progress = (t - AwakeningScript.FIRST_BEAT) / (float) (AwakeningScript.REV - AwakeningScript.FIRST_BEAT);
			world.playSound(null, can, CsmSounds.HEARTBEAT, SoundCategory.PLAYERS, 1.2F + progress, 0.9F + progress * 0.2F);
			animateCan(world, can, "beat");
			world.spawnParticles(ParticleTypes.SMOKE, c.x, c.y + 1.0, c.z, 2, 0.2, 0.05, 0.2, 0.01);
		}
		if (t == AwakeningScript.CORD) {
			world.playSound(null, can, CsmSounds.CORD_PULL, SoundCategory.PLAYERS, 1.4F, 1.0F);
		}
		if (t == AwakeningScript.REV) {
			world.playSound(null, can, CsmSounds.CHAINSAW_REV, SoundCategory.PLAYERS, 2.0F, 1.0F);
		}
		if (t > AwakeningScript.REV && t < AwakeningScript.BURST && t % 3 == 0) {
			world.spawnParticles(ParticleTypes.CRIT, c.x, c.y + 0.9, c.z, 4, 0.3, 0.1, 0.3, 0.2);
			animateCan(world, can, "beat");
		}
		if (t == AwakeningScript.BURST) {
			burst(run, c);
		}
		if (t >= AwakeningScript.LENGTH) {
			awaken(run);
		}
	}

	private static void animateCan(ServerWorld world, BlockPos can, String anim) {
		if (world.getBlockEntity(can) instanceof TrashCanBlockEntity entity) {
			entity.triggerAnim("shake", anim);
		}
	}

	/** 뚜껑이 터져 날아가고, 둘레의 좀비가 베여 나간다. */
	private static void burst(Run run, Vec3d c) {
		ServerWorld world = run.world;
		BlockPos can = run.can;
		animateCan(world, can, "burst");
		BlockState state = world.getBlockState(can);
		if (state.isOf(CsmContent.TRASH_CAN)) {
			world.setBlockState(can, state.with(TrashCanBlock.OCCUPIED, false).with(TrashCanBlock.OPEN, true));
		}
		world.playSound(null, can, CsmSounds.LID_BURST, SoundCategory.PLAYERS, 2.0F, 1.0F);
		world.playSound(null, can, CsmSounds.CHAINSAW_HIT, SoundCategory.PLAYERS, 2.0F, 0.8F);
		world.spawnParticles(ParticleTypes.EXPLOSION, c.x, c.y + 1.0, c.z, 3, 0.4, 0.4, 0.4, 0.0);
		world.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,
				net.minecraft.block.Blocks.REDSTONE_BLOCK.getDefaultState()), c.x, c.y + 1.0, c.z, 80, 1.5, 0.8, 1.5, 0.3);
		for (MobEntity mob : hordeAround(run, BURST_RADIUS)) {
			mob.damage(world, world.getDamageSources().playerAttack(run.player), BURST_DAMAGE);
			Vec3d away = mob.getPos().subtract(c).multiply(1.0, 0.0, 1.0);
			if (away.lengthSquared() > 1.0E-4) {
				away = away.normalize();
				mob.addVelocity(away.x * 1.2, 0.45, away.z * 1.2);
				mob.velocityModified = true;
			}
		}
	}

	/** 컷신이 끝나고 체인소맨으로 깨어난다. */
	private static void awaken(Run run) {
		PlayerEntity player = run.player;
		ServerWorld world = run.world;
		run.awakening = -1;
		run.after = 0;
		Contract contract = Contract.of(player);
		Contract.set(player, new Contract(Contract.AWAKENED, contract.tamedAt(), Contract.MAX_BLOOD));
		player.removeStatusEffect(StatusEffects.INVISIBILITY);
		player.setHealth(player.getMaxHealth());
		player.getHungerManager().setFoodLevel(20);
		if (run.can != null) {
			Vec3d out = Vec3d.ofBottomCenter(run.can.offset(run.facing));
			if (world.getBlockState(run.can.offset(run.facing)).isReplaceable()) {
				player.requestTeleport(out.x, out.y, out.z);
			} else {
				player.requestTeleport(run.can.getX() + 0.5, run.can.getY() + 1.0, run.can.getZ() + 0.5);
			}
		}
		Form.activate(player, world, false);
		Form.play(player, Form.ROAR);
		if (player instanceof ServerPlayerEntity serverPlayer) {
			serverPlayer.networkHandler.sendPacket(new TitleS2CPacket(
					Text.translatable("title.chainsawman.awakened").formatted(Formatting.RED, Formatting.BOLD)));
			serverPlayer.networkHandler.sendPacket(new SubtitleS2CPacket(
					Text.translatable("title.chainsawman.awakened.sub").formatted(Formatting.GRAY)));
		}
		say(player, "message.chainsawman.awakened", Formatting.GOLD);
		for (MobEntity mob : hordeAround(run, 48.0)) {
			mob.setTarget(player);
		}
	}

	private static List<MobEntity> hordeAround(Run run, double radius) {
		Vec3d c = run.hold != null ? run.hold : run.player.getPos();
		return run.world.getEntitiesByClass(MobEntity.class, new Box(c, c).expand(radius),
				mob -> mob.isAlive() && mob.getCommandTags().contains(HORDE_TAG));
	}

	/** 이벤트가 끝남: 남은 좀비는 흩어진다. */
	static void finish(Run run, boolean devilSlain) {
		RUNS.remove(run.player.getUuid());
		clearHorde(run);
		if (devilSlain) {
			say(run.player, "message.chainsawman.devil_slain", Formatting.GOLD);
		} else {
			say(run.player, "message.chainsawman.horde_scattered", Formatting.GRAY);
		}
	}

	/** 중간에 끝남(접속 끊김 등): 처음 상태로 돌린다. 계약 단계는 그대로다. */
	public static void abort(Run run) {
		RUNS.remove(run.player.getUuid());
		for (Entity yakuza : run.yakuza) {
			yakuza.discard();
		}
		clearHorde(run);
		if (run.pochita != null && run.pochita.isAlive()) {
			run.pochita.setInvulnerable(false);
		}
		if (run.awakening >= 0 && run.can != null) {
			BlockState state = run.world.getBlockState(run.can);
			if (state.isOf(CsmContent.TRASH_CAN)) {
				run.world.setBlockState(run.can, state.with(TrashCanBlock.OCCUPIED, false));
			}
			run.player.removeStatusEffect(StatusEffects.INVISIBILITY);
		}
	}

	private static void clearHorde(Run run) {
		for (ZombieEntity zombie : run.horde) {
			if (zombie.isAlive()) {
				run.world.spawnParticles(ParticleTypes.POOF, zombie.getX(), zombie.getY() + 1.0, zombie.getZ(), 6, 0.3, 0.5, 0.3, 0.02);
				zombie.discard();
			}
		}
		run.horde.clear();
		if (run.devil != null && run.devil.isAlive()) {
			run.devil.discard();
		}
	}

	static void say(PlayerEntity player, String key, Formatting color) {
		player.sendMessage(Text.translatable(key).formatted(color), false);
	}

}
