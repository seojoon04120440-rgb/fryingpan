package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;

/** 식재료 몬스터 습격: 5웨이브를 막으면 보상 */
public final class Raids {
	public static final int WAVES = 5;
	private static final double AREA = 48.0;
	private static final double LEASH = 40.0;
	private static final double SPACING = 80.0;
	private static final int FIRST_BREAK = 100;
	private static final int BREAK = 140;
	private static final int WAVE_LIMIT = 20 * 240;
	private static final int ABANDON = 20 * 30;
	private static final int MAX_PLAYERS = 8;

	/** 한 명일 때의 웨이브 구성: 토마토, 고추, 양파, 브로콜리, 대왕 호박 */
	private static final int[][] ROSTER = {
			{5, 0, 0, 0, 0},
			{4, 4, 0, 0, 0},
			{0, 4, 4, 0, 0},
			{4, 0, 3, 2, 0},
			{3, 3, 0, 0, 1}};

	private static final class Raid {
		ServerWorld world;
		BlockPos center;
		double near;
		double far;
		int wave;
		int total;
		int pause = FIRST_BREAK;
		int age;
		int waveAge;
		int alone;
		final List<FoodMonsterEntity> mobs = new ArrayList<>();
		final Set<UUID> helpers = new HashSet<>();
		final ServerBossBar bar = new ServerBossBar(Text.translatable("raid.fryingpan.ready"), BossBar.Color.YELLOW,
				BossBar.Style.NOTCHED_10);
	}

	private static final List<Raid> RAIDS = new ArrayList<>();

	private Raids() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Raids::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			RAIDS.forEach(Raids::cleanUp);
			RAIDS.clear();
		});
	}

	/** 습격을 시작한다. 시작할 수 없으면 이유를 알리고 false */
	static boolean start(ServerPlayerEntity player, BlockPos center) {
		ServerWorld world = player.getServerWorld();
		if (world.getDifficulty() == Difficulty.PEACEFUL) {
			player.sendMessage(Text.translatable("raid.fryingpan.peaceful").formatted(Formatting.RED), true);
			return false;
		}
		if (RAIDS.stream().anyMatch(raid -> raid.world == world
				&& raid.center.isWithinDistance(center, SPACING))) {
			player.sendMessage(Text.translatable("raid.fryingpan.busy").formatted(Formatting.RED), true);
			return false;
		}
		begin(world, center, 8.0, 13.0).helpers.add(player.getUuid());
		return true;
	}

	static Raid begin(ServerWorld world, BlockPos center, double near, double far) {
		Raid raid = new Raid();
		raid.world = world;
		raid.center = center;
		raid.near = near;
		raid.far = far;
		RAIDS.add(raid);
		play(raid, SoundEvents.BLOCK_BELL_USE, 1.0F);
		play(raid, SoundEvents.EVENT_RAID_HORN.value(), 1.0F);
		return raid;
	}

	static boolean owns(FoodMonsterEntity mob) {
		return RAIDS.stream().anyMatch(raid -> raid.mobs.contains(mob));
	}

	/** 대왕 호박이 부르는 지원군 */
	static void reinforce(FoodMonsterEntity caller, FoodMonsters.Kind kind, int count) {
		for (Raid raid : RAIDS) {
			if (raid.mobs.contains(caller)) {
				for (int i = 0; i < count; i++) {
					spawn(raid, kind, 1);
				}
				raid.total += count;
				return;
			}
		}
	}

	// 자동 테스트용
	static List<FoodMonsterEntity> mobs(ServerWorld world, BlockPos center) {
		return find(world, center) == null ? List.of() : List.copyOf(find(world, center).mobs);
	}

	static int wave(ServerWorld world, BlockPos center) {
		Raid raid = find(world, center);
		return raid == null ? -1 : raid.wave;
	}

	static void hurry(ServerWorld world, BlockPos center) {
		Raid raid = find(world, center);
		if (raid != null && raid.pause > 1) {
			raid.pause = 1;
		}
	}

	private static Raid find(ServerWorld world, BlockPos center) {
		return RAIDS.stream().filter(raid -> raid.world == world && raid.center.equals(center)).findFirst().orElse(null);
	}

	private static void tick(MinecraftServer server) {
		for (Iterator<Raid> iterator = RAIDS.iterator(); iterator.hasNext(); ) {
			Raid raid = iterator.next();
			if (!advance(raid)) {
				cleanUp(raid);
				iterator.remove();
			}
		}
	}

	/** 한 틱 진행. false 면 끝났다. */
	private static boolean advance(Raid raid) {
		ServerWorld world = raid.world;
		Vec3d center = Vec3d.ofBottomCenter(raid.center);
		raid.age++;
		List<ServerPlayerEntity> near = world.getPlayers(player -> player.isAlive() && !player.isSpectator()
				&& player.squaredDistanceTo(center) <= AREA * AREA);
		near.forEach(player -> raid.helpers.add(player.getUuid()));
		for (ServerPlayerEntity shown : List.copyOf(raid.bar.getPlayers())) {
			if (!near.contains(shown)) {
				raid.bar.removePlayer(shown);
			}
		}
		near.forEach(raid.bar::addPlayer);
		if (world.getDifficulty() == Difficulty.PEACEFUL) {
			return fail(raid, "raid.fryingpan.peaceful");
		}
		if (near.isEmpty()) {
			// 모두 쓰러졌거나 멀리 떠나면 30초 뒤에 실패한다.
			return ++raid.alone < ABANDON || fail(raid, "raid.fryingpan.lost");
		}
		raid.alone = 0;
		if (raid.pause > 0) {
			raid.bar.setName(Text.translatable("raid.fryingpan.next", raid.wave + 1, WAVES, (raid.pause + 19) / 20));
			raid.bar.setPercent(1.0F);
			if (--raid.pause == 0) {
				launch(raid, Math.min(MAX_PLAYERS, near.size()));
			}
			return true;
		}
		raid.mobs.removeIf(mob -> !mob.isAlive() || mob.isRemoved());
		if (raid.mobs.isEmpty()) {
			if (raid.wave >= WAVES) {
				return win(raid);
			}
			raid.pause = BREAK;
			announce(raid, Text.translatable("raid.fryingpan.cleared", raid.wave).formatted(Formatting.GREEN));
			return true;
		}
		if (++raid.waveAge > WAVE_LIMIT) {
			return fail(raid, "raid.fryingpan.timeout");
		}
		raid.bar.setName(Text.translatable("raid.fryingpan.wave", raid.wave, WAVES, raid.mobs.size()));
		raid.bar.setPercent(Math.min(1.0F, raid.mobs.size() / (float) Math.max(1, raid.total)));
		if (raid.age % 20 == 0) {
			for (FoodMonsterEntity mob : raid.mobs) {
				if (mob.squaredDistanceTo(center) > LEASH * LEASH || mob.getY() < center.y - 24.0) {
					Vec3d back = spot(raid, mob.kind());
					mob.refreshPositionAndAngles(back.x, back.y, back.z, mob.getYaw(), 0.0F);
				}
				if (mob.getTarget() == null) {
					near.stream().filter(player -> !player.isCreative())
							.min((a, b) -> Double.compare(a.squaredDistanceTo(mob), b.squaredDistanceTo(mob)))
							.ifPresent(mob::setTarget);
				}
			}
		}
		return true;
	}

	private static void launch(Raid raid, int players) {
		int[] roster = ROSTER[raid.wave];
		raid.wave++;
		raid.waveAge = 0;
		for (FoodMonsters.Kind kind : FoodMonsters.Kind.values()) {
			int base = roster[kind.ordinal()];
			// 대왕 호박은 한 마리만, 대신 인원이 많으면 더 튼튼하다.
			int count = kind == FoodMonsters.Kind.PUMPKIN ? base : Math.round(base * (1.0F + 0.6F * (players - 1)));
			for (int i = 0; i < count; i++) {
				spawn(raid, kind, players);
			}
		}
		raid.total = raid.mobs.size();
		announce(raid, Text.translatable("raid.fryingpan.start", raid.wave, WAVES).formatted(Formatting.GOLD));
		play(raid, SoundEvents.EVENT_RAID_HORN.value(), 1.2F);
	}

	private static void spawn(Raid raid, FoodMonsters.Kind kind, int players) {
		FoodMonsterEntity mob = FoodMonsters.type(kind).create(raid.world, SpawnReason.EVENT);
		if (mob == null) {
			return;
		}
		Vec3d at = spot(raid, kind);
		mob.refreshPositionAndAngles(at.x, at.y, at.z, raid.world.random.nextFloat() * 360.0F, 0.0F);
		if (kind == FoodMonsters.Kind.PUMPKIN && players > 1) {
			var health = mob.getAttributeInstance(EntityAttributes.MAX_HEALTH);
			health.setBaseValue(health.getBaseValue() * (1.0 + 0.7 * (players - 1)));
			mob.setHealth(mob.getMaxHealth());
		}
		mob.joinRaid();
		raid.mobs.add(mob);
		raid.world.spawnEntity(mob);
		raid.world.spawnParticles(ParticleTypes.POOF, at.x, at.y + 0.5, at.z, 12, 0.4, 0.4, 0.4, 0.02);
	}

	/** 중심 둘레에서 몬스터가 설 수 있는 자리. 못 찾으면 중심 */
	private static Vec3d spot(Raid raid, FoodMonsters.Kind kind) {
		ServerWorld world = raid.world;
		for (int attempt = 0; attempt < 16; attempt++) {
			double angle = world.random.nextDouble() * Math.PI * 2.0;
			double reach = raid.near + world.random.nextDouble() * (raid.far - raid.near);
			double x = raid.center.getX() + 0.5 + Math.cos(angle) * reach;
			double z = raid.center.getZ() + 0.5 + Math.sin(angle) * reach;
			for (int dy = 6; dy >= -8; dy--) {
				BlockPos pos = BlockPos.ofFloored(x, raid.center.getY() + dy, z);
				BlockPos below = pos.down();
				if (!world.getBlockState(below).getCollisionShape(world, below).isEmpty()
						&& world.getFluidState(pos).isEmpty()
						&& world.isSpaceEmpty(FoodMonsters.type(kind).getSpawnBox(x, pos.getY(), z))) {
					return new Vec3d(x, pos.getY(), z);
				}
			}
		}
		return Vec3d.ofBottomCenter(raid.center);
	}

	private static boolean win(Raid raid) {
		for (UUID uuid : raid.helpers) {
			ServerPlayerEntity player = raid.world.getServer().getPlayerManager().getPlayer(uuid);
			ServerPlayerEntity helper = player != null ? player
					: raid.world.getPlayers().stream().filter(found -> found.getUuid().equals(uuid)).findFirst().orElse(null);
			if (helper == null || helper.getWorld() != raid.world
					|| helper.squaredDistanceTo(Vec3d.ofBottomCenter(raid.center)) > 96.0 * 96.0) {
				continue;
			}
			for (ItemStack reward : List.of(new ItemStack(KitchenRewards.COIN, 14),
					new ItemStack(KitchenMaterials.KITCHEN_CORE), new ItemStack(KitchenMaterials.CHROME_INGOT, 5),
					new ItemStack(KitchenMaterials.EMBER_CRYSTAL, 3), new ItemStack(Items.EMERALD, 6),
					new ItemStack(KitchenFoods.SPICY_TOMATO_STEW, 2))) {
				helper.getInventory().offerOrDrop(reward);
			}
			helper.addExperience(150);
			helper.sendMessage(Text.translatable("raid.fryingpan.reward").formatted(Formatting.GOLD), false);
		}
		announce(raid, Text.translatable("raid.fryingpan.victory").formatted(Formatting.GOLD, Formatting.BOLD));
		play(raid, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F);
		return false;
	}

	private static boolean fail(Raid raid, String reason) {
		for (UUID uuid : raid.helpers) {
			ServerPlayerEntity player = raid.world.getServer().getPlayerManager().getPlayer(uuid);
			if (player != null) {
				player.sendMessage(Text.translatable(reason).formatted(Formatting.RED), false);
			}
		}
		return false;
	}

	private static void cleanUp(Raid raid) {
		raid.mobs.stream().filter(mob -> mob.isAlive()).toList().forEach(FoodMonsterEntity::discard);
		raid.mobs.clear();
		raid.bar.clearPlayers();
	}

	private static void announce(Raid raid, Text text) {
		raid.bar.getPlayers().forEach(player -> player.sendMessage(text, true));
	}

	private static void play(Raid raid, SoundEvent sound, float pitch) {
		raid.world.playSound(null, raid.center.getX(), raid.center.getY(), raid.center.getZ(), sound,
				SoundCategory.HOSTILE, 3.0F, pitch);
	}
}
