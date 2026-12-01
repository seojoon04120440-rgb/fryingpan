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
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;

/** 유도 토스트 유탄, 2연발 과열 포격, 식빵 유성우 */
public final class ToastSkills {
	static final RegistryKey<DamageType> TOAST =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("toast"));
	private static final int HOT_TICKS = 10;

	private enum Kind {
		SHOT, HEAVY, METEOR
	}

	private static final class State {
		PlayerEntity player;
		int shotReadyAt;
		int burstReadyAt;
		int rainReadyAt;
	}

	/** 함께 쏜 토스트들: 표적이 겹치지 않게 하고, 같은 대상에게 몰리는 피해를 줄인다. */
	private static final class Volley {
		final List<UUID> claimed = new ArrayList<>();
		final Map<UUID, Integer> hits = new HashMap<>();
	}

	private static final class Toast {
		ServerWorld world;
		PlayerEntity owner;
		ItemStack stack;
		Kind kind;
		Volley volley;
		LivingEntity target;
		Vec3d pos;
		Vec3d velocity;
		float damage;
		double radius;
		int age;
		DisplayEntity.ItemDisplayEntity prop;
	}

	private static final class Rain {
		ServerWorld world;
		PlayerEntity owner;
		ItemStack stack;
		Vec3d center;
		Volley volley = new Volley();
		int age;
	}

	private static final class Residue {
		ServerWorld world;
		PlayerEntity owner;
		Vec3d center;
		int age;
	}

	/** 하늘로 쏘아 올리는 장식 */
	private static final class Rising {
		DisplayEntity.ItemDisplayEntity prop;
		Vec3d pos;
		Vec3d velocity;
		int age;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Toast> TOASTS = new ArrayList<>();
	private static final List<Rain> RAINS = new ArrayList<>();
	private static final List<Residue> RESIDUES = new ArrayList<>();
	private static final List<Rising> RISING = new ArrayList<>();
	/** 열선이 달아오른 아이템과 식는 시각 */
	private static final Map<ItemStack, Integer> HOT = new IdentityHashMap<>();

	private ToastSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ToastSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			TOASTS.forEach(toast -> GiantPins.remove(toast.prop));
			RISING.forEach(rising -> GiantPins.remove(rising.prop));
			HOT.keySet().forEach(stack -> ModelFlag.set(stack, false));
			TOASTS.clear();
			RISING.clear();
			RAINS.clear();
			RESIDUES.clear();
			STATES.clear();
			HOT.clear();
		});
	}

	static boolean isHot(ItemStack stack) {
		return HOT.containsKey(stack);
	}

	private static State state(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player) {
			state = new State();
			state.player = player;
			state.rainReadyAt = SkillCooldowns.readyAt(player, FryingPanMod.TOASTER_LAUNCHER);
			STATES.put(player.getUuid(), state);
		}
		return state;
	}

	private static boolean usable(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !Stuns.isStunned(player)
				&& player.getMainHandStack().isOf(FryingPanMod.TOASTER_LAUNCHER);
	}

	/** 좌클릭 간격 (클라이언트와 서버 공통) */
	public static int shotInterval(ItemStack stack) {
		return ToastConfig.SHOT_INTERVAL
				- ToastConfig.POP_INTERVAL * KitchenEnchants.level(stack, KitchenEnchants.QUICK_POP);
	}

	/** 좌클릭: 유도 토스트 한 장 */
	static void shoot(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.shotReadyAt) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		state.shotReadyAt = now + shotInterval(stack) - 2; // 통신 지연을 조금 봐준다.
		Vec3d direction = player.getRotationVector().add(0.0, 0.12, 0.0).normalize();
		Toast toast = launch(world, player, stack, Kind.SHOT, new Volley(), muzzle(player),
				direction.multiply(ToastConfig.SHOT_SPEED));
		toast.target = aimed(world, player);
		heat(world, stack);
		send(player, ToastAnim.SHOT);
		HitFeel.shake(player, 0.5F);
		play(world, player.getPos(), SoundEvents.BLOCK_PISTON_EXTEND, 0.5F, 1.9F);
		play(world, player.getPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.6F, 1.5F);
	}

	/** 우클릭을 누르기 시작. 재사용 대기 중이면 false */
	static boolean startCharge(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world)) {
			return true;
		}
		int now = world.getServer().getTicks();
		State state = state(player);
		if (now < state.burstReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.toast_wait", (state.burstReadyAt - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return false;
		}
		play(world, player.getPos(), SoundEvents.BLOCK_LEVER_CLICK, 0.9F, 0.7F);
		return true;
	}

	static void charged(ServerWorld world, PlayerEntity player) {
		play(world, player.getPos(), SoundEvents.BLOCK_FIRE_AMBIENT, 1.0F, 1.8F);
		HitFeel.shake(player, 0.3F);
	}

	/** 우클릭을 놓는 순간: 좌우로 갈라지는 과열 토스트 2발. 다 모으지 않으면 피해가 줄어든다. */
	static void burst(ServerWorld world, PlayerEntity player, ItemStack stack, int used) {
		State state = state(player);
		int now = world.getServer().getTicks();
		if (!usable(player) || now < state.burstReadyAt) {
			return;
		}
		state.burstReadyAt = now + ToastConfig.BURST_COOLDOWN;
		float power = 0.6F + 0.4F * Math.min(1.0F, used / (float) ToastConfig.CHARGE_TICKS);
		Volley volley = new Volley();
		for (int side : new int[] {-1, 1}) {
			Vec3d direction = Vec3d.fromPolar(Math.max(-90.0F, player.getPitch() - 8.0F),
					player.getYaw() + (float) ToastConfig.BURST_SPLIT * side);
			Toast toast = launch(world, player, stack, Kind.HEAVY, volley, muzzle(player),
					direction.multiply(ToastConfig.SHOT_SPEED));
			toast.damage *= power;
		}
		heat(world, stack);
		send(player, ToastAnim.BURST);
		HitFeel.shake(player, 1.0F);
		play(world, player.getPos(), SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 2.0F, 2.0F); // 팅!!
		play(world, player.getPos(), SoundEvents.ENTITY_BLAZE_SHOOT, 0.9F, 1.2F);
	}

	/** F: 식빵 12장을 쏘아 올려 조준한 곳에 떨어뜨린다. */
	static void tryRain(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.rainReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.rain_wait", (state.rainReadyAt - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		state.rainReadyAt = now + ToastConfig.RAIN_COOLDOWN
				- ToastConfig.POP_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.QUICK_POP);
		SkillCooldowns.start(player, FryingPanMod.TOASTER_LAUNCHER, state.rainReadyAt - now);
		Rain rain = new Rain();
		rain.world = world;
		rain.owner = player;
		rain.stack = stack;
		rain.center = ground(world, player);
		RAINS.add(rain);
		heat(world, stack);
		send(player, ToastAnim.RAIN);
		HitFeel.shake(player, 1.0F);
		play(world, player.getPos(), SoundEvents.BLOCK_ANVIL_LAND, 0.5F, 1.8F);
		play(world, player.getPos(), SoundEvents.ENTITY_BLAZE_SHOOT, 1.0F, 0.7F);
	}

	private static Vec3d muzzle(PlayerEntity player) {
		Vec3d right = Vec3d.fromPolar(0.0F, player.getYaw() + 90.0F);
		return player.getEyePos().add(player.getRotationVector().multiply(0.6)).add(right.multiply(0.25))
				.add(0.0, -0.2, 0.0);
	}

	/** 지금 조준하고 있는 생물 */
	private static LivingEntity aimed(ServerWorld world, PlayerEntity player) {
		Vec3d from = player.getEyePos();
		Vec3d to = from.add(player.getRotationVector().multiply(ToastConfig.AIM_RANGE));
		LivingEntity found = null;
		double best = Double.MAX_VALUE;
		for (LivingEntity target : Targets.find(world, player, new Box(from, to).expand(1.0), true)) {
			if (target instanceof PlayerEntity other && !player.shouldDamagePlayer(other)) {
				continue;
			}
			Vec3d at = target.getBoundingBox().expand(0.3).raycast(from, to).orElse(null);
			if (at != null && from.squaredDistanceTo(at) < best) {
				best = from.squaredDistanceTo(at);
				found = target;
			}
		}
		return found;
	}

	/** 스스로 쫓아가는 상대: 적대적인 몹, 나를 노리는 몹, 내가 방금 때린 상대 */
	private static boolean prey(PlayerEntity owner, LivingEntity target) {
		if (target instanceof PlayerEntity other) {
			return other == owner.getAttacking() && owner.shouldDamagePlayer(other);
		}
		return target instanceof Monster || target == owner.getAttacking()
				|| (target instanceof MobEntity mob && mob.getTarget() == owner);
	}

	private static List<LivingEntity> preyAround(ServerWorld world, PlayerEntity owner, Vec3d center, double radius) {
		return Targets.find(world, owner, new Box(center, center).expand(radius), false).stream()
				.filter(target -> prey(owner, target)
						&& target.getBoundingBox().getCenter().squaredDistanceTo(center) <= radius * radius)
				.sorted((a, b) -> Double.compare(a.getBoundingBox().getCenter().squaredDistanceTo(center),
						b.getBoundingBox().getCenter().squaredDistanceTo(center)))
				.toList();
	}

	private static ItemStack slice(boolean burning) {
		ItemStack stack = new ItemStack(FryingPanMod.TOASTER_LAUNCHER);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of(burning ? 2.0F : 1.0F), List.of(), List.of(), List.of()));
		return stack;
	}

	private static Toast launch(ServerWorld world, PlayerEntity owner, ItemStack stack, Kind kind, Volley volley,
			Vec3d from, Vec3d velocity) {
		Toast toast = new Toast();
		toast.world = world;
		toast.owner = owner;
		toast.stack = stack;
		toast.kind = kind;
		toast.volley = volley;
		toast.pos = from;
		toast.velocity = velocity;
		int hot = KitchenEnchants.level(stack, KitchenEnchants.HOT_COIL);
		double loaf = ToastConfig.LOAF_RADIUS * KitchenEnchants.level(stack, KitchenEnchants.BIG_LOAF);
		switch (kind) {
			case SHOT -> {
				toast.damage = ToastConfig.SHOT_DAMAGE + ToastConfig.HOT_DAMAGE * hot;
				toast.radius = ToastConfig.SHOT_RADIUS + loaf;
			}
			case HEAVY -> {
				toast.damage = ToastConfig.BURST_DAMAGE + ToastConfig.HOT_DAMAGE * hot;
				toast.radius = ToastConfig.BURST_RADIUS + loaf;
			}
			case METEOR -> {
				toast.damage = ToastConfig.RAIN_DAMAGE + ToastConfig.HOT_DAMAGE * 0.5F * hot;
				toast.radius = ToastConfig.RAIN_RADIUS + loaf;
			}
		}
		toast.prop = GiantPins.spawnProp(world, from, owner.getYaw(), slice(kind != Kind.SHOT), 1.0F);
		TOASTS.add(toast);
		return toast;
	}

	/** 한 틱만큼 날린다. false 면 터졌다. */
	private static boolean fly(Toast toast) {
		ServerWorld world = toast.world;
		PlayerEntity owner = toast.owner;
		if (owner.isRemoved() || owner.getWorld() != world || toast.prop.isRemoved()) {
			return false;
		}
		toast.age++;
		int guide = KitchenEnchants.level(toast.stack, KitchenEnchants.GUIDANCE);
		double seek = ToastConfig.HOMING_RADIUS + ToastConfig.GUIDE_RADIUS * guide;
		LivingEntity target = toast.target;
		if (target != null && (!target.isAlive() || target.isRemoved() || target.getWorld() != world)) {
			target = null;
		}
		if (target == null && (toast.age >= 2 || toast.kind == Kind.METEOR)) {
			List<LivingEntity> near = preyAround(world, owner, toast.pos, seek);
			target = near.stream().filter(found -> !toast.volley.claimed.contains(found.getUuid())).findFirst()
					.orElse(near.isEmpty() ? null : near.get(0));
			if (target != null) {
				toast.volley.claimed.add(target.getUuid());
			}
		}
		toast.target = target;
		if (target != null && toast.age >= 2) {
			double turn = (toast.kind == Kind.SHOT ? ToastConfig.SHOT_TURN : ToastConfig.BURST_TURN)
					+ ToastConfig.GUIDE_TURN * guide + Math.max(0, toast.age - 20) * 0.03;
			double speed = Math.max(ToastConfig.SHOT_SPEED, toast.velocity.length() * 0.98);
			Vec3d wanted = target.getBoundingBox().getCenter().subtract(toast.pos).normalize().multiply(speed);
			toast.velocity = toast.velocity.lerp(wanted, Math.min(1.0, turn)).normalize().multiply(speed);
		} else if (toast.kind != Kind.METEOR) {
			toast.velocity = toast.velocity.add(0.0, -ToastConfig.GRAVITY, 0.0);
		}
		Vec3d from = toast.pos;
		Vec3d to = from.add(toast.velocity);
		BlockHitResult block = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, owner));
		if (block.getType() != HitResult.Type.MISS) {
			to = block.getPos();
		}
		Vec3d point = null;
		for (LivingEntity found : Targets.find(world, owner, new Box(from, to).expand(1.0), false)) {
			if (found instanceof PlayerEntity other && !owner.shouldDamagePlayer(other)) {
				continue;
			}
			Box box = found.getBoundingBox().expand(0.35);
			Vec3d at = box.contains(from) ? from : box.raycast(from, to).orElse(null);
			if (at != null && (point == null || from.squaredDistanceTo(at) < from.squaredDistanceTo(point))) {
				point = at;
			}
		}
		if (point == null && (block.getType() != HitResult.Type.MISS || toast.age >= ToastConfig.LIFE)) {
			// 벽이나 바닥에서 살짝 앞으로 나와 터진다.
			point = to.subtract(toast.velocity.normalize().multiply(0.2));
		}
		if (point != null) {
			explode(toast, point);
			return false;
		}
		toast.pos = to;
		world.spawnParticles(ParticleTypes.FLAME, to.x, to.y, to.z, toast.kind == Kind.SHOT ? 1 : 2,
				0.05, 0.05, 0.05, 0.0);
		if (toast.target != null && toast.age % 2 == 0) {
			world.spawnParticles(ParticleTypes.CRIT, from.x, from.y, from.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		toast.prop.setPosition(to.x, to.y, to.z);
		Vec3d dir = toast.velocity.normalize();
		GiantPins.pose(toast.prop, new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, (float) dir.x, (float) dir.y,
				(float) dir.z).rotateY(toast.age * 0.7F), toast.kind == Kind.SHOT ? 0.6F : 0.8F);
		return true;
	}

	private static void explode(Toast toast, Vec3d at) {
		ServerWorld world = toast.world;
		PlayerEntity owner = toast.owner;
		boolean heavy = toast.kind == Kind.HEAVY;
		double push = (heavy ? ToastConfig.BURST_KNOCKBACK : ToastConfig.SHOT_KNOCKBACK)
				+ 0.4 * KitchenEnchants.level(toast.stack, Enchantments.KNOCKBACK);
		DamageSource source = new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(TOAST), owner);
		for (LivingEntity target : Targets.find(world, owner, new Box(at, at).expand(toast.radius + 1.5), false)) {
			Box box = target.getBoundingBox();
			Vec3d closest = new Vec3d(Math.max(box.minX, Math.min(at.x, box.maxX)),
					Math.max(box.minY, Math.min(at.y, box.maxY)), Math.max(box.minZ, Math.min(at.z, box.maxZ)));
			if (closest.distanceTo(at) > toast.radius
					|| (target instanceof PlayerEntity other && !owner.shouldDamagePlayer(other))) {
				continue;
			}
			float damage = toast.damage;
			if (toast.kind == Kind.METEOR) {
				int hits = toast.volley.hits.merge(target.getUuid(), 1, Integer::sum);
				if (hits > ToastConfig.RAIN_FULL_HITS) {
					damage *= ToastConfig.RAIN_EXTRA;
				}
			}
			target.timeUntilRegen = 0;
			if (!target.damage(world, source, damage)) {
				continue;
			}
			owner.onAttacking(target);
			if (target.isAlive()) {
				target.setOnFireFor(ToastConfig.BURN_SECONDS);
				double dx = at.x - target.getX();
				double dz = at.z - target.getZ();
				if (dx * dx + dz * dz < 0.04) {
					dx = -toast.velocity.x;
					dz = -toast.velocity.z;
				}
				target.takeKnockback(push, dx, dz);
				target.addVelocity(0.0, heavy ? 0.35 : 0.15, 0.0);
				target.velocityModified = true;
			}
		}
		ParticleEffect crumbs = new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.BREAD));
		world.spawnParticles(heavy ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION,
				at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, heavy ? 30 : 14,
				toast.radius * 0.3, 0.3, toast.radius * 0.3, 0.05);
		world.spawnParticles(crumbs, at.x, at.y, at.z, heavy ? 20 : 10, 0.3, 0.3, 0.3, 0.15);
		play(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), heavy ? 1.1F : 0.6F, heavy ? 1.0F : 1.5F);
		if (heavy) {
			Residue residue = new Residue();
			residue.world = world;
			residue.owner = owner;
			residue.center = at;
			RESIDUES.add(residue);
		}
	}

	/** 바닥에 남는 짧은 불꽃. false 면 꺼졌다. */
	private static boolean smoulder(Residue residue) {
		ServerWorld world = residue.world;
		PlayerEntity owner = residue.owner;
		if (owner.isRemoved() || owner.getWorld() != world || ++residue.age > ToastConfig.RESIDUE_TICKS) {
			return false;
		}
		Vec3d center = residue.center;
		double radius = ToastConfig.RESIDUE_RADIUS;
		if (residue.age % 4 == 0) {
			world.spawnParticles(ParticleTypes.FLAME, center.x, center.y + 0.1, center.z, 8,
					radius * 0.45, 0.05, radius * 0.45, 0.0);
		}
		if (residue.age % 10 != 0) {
			return true;
		}
		DamageSource source = new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(TOAST), owner);
		for (LivingEntity target : Targets.find(world, owner, new Box(center, center).expand(radius + 1.0), false)) {
			double dx = target.getX() - center.x;
			double dz = target.getZ() - center.z;
			if (dx * dx + dz * dz > radius * radius || Math.abs(target.getY() - center.y) > 2.0
					|| (target instanceof PlayerEntity other && !owner.shouldDamagePlayer(other))) {
				continue;
			}
			target.setOnFireFor(2.0F);
			target.damage(world, source, ToastConfig.RESIDUE_DAMAGE);
		}
		return true;
	}

	/** 유성우 진행. false 면 끝났다. */
	private static boolean pour(Rain rain) {
		ServerWorld world = rain.world;
		PlayerEntity owner = rain.owner;
		if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != world) {
			return false;
		}
		int age = rain.age++;
		if (age < ToastConfig.RAIN_COUNT) {
			Rising rising = new Rising();
			rising.pos = muzzle(owner);
			rising.velocity = new Vec3d((world.random.nextDouble() - 0.5) * 0.4, 1.4,
					(world.random.nextDouble() - 0.5) * 0.4);
			rising.prop = GiantPins.spawnProp(world, rising.pos, owner.getYaw(), slice(true), 1.0F);
			RISING.add(rising);
			play(world, owner.getPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.5F, 1.2F + age * 0.05F);
		}
		int drop = age - ToastConfig.RAIN_DELAY;
		if (drop >= 0 && drop % ToastConfig.RAIN_GAP == 0 && drop / ToastConfig.RAIN_GAP < ToastConfig.RAIN_COUNT) {
			int index = drop / ToastConfig.RAIN_GAP;
			List<LivingEntity> prey = preyAround(world, owner, rain.center, ToastConfig.RAIN_AREA);
			LivingEntity target = prey.isEmpty() ? null : prey.get(index % prey.size());
			double angle = world.random.nextDouble() * Math.PI * 2.0;
			double reach = Math.sqrt(world.random.nextDouble()) * ToastConfig.RAIN_AREA;
			Vec3d spot = target != null ? target.getBoundingBox().getCenter()
					: rain.center.add(Math.cos(angle) * reach, 0.0, Math.sin(angle) * reach);
			// 천장이 있으면 그 아래에서 떨어진다.
			Vec3d low = spot.add(0.0, 0.5, 0.0);
			Vec3d high = spot.add(Math.cos(angle) * 2.0, ToastConfig.RAIN_HEIGHT, Math.sin(angle) * 2.0);
			BlockHitResult roof = world.raycast(new RaycastContext(low, high, RaycastContext.ShapeType.COLLIDER,
					RaycastContext.FluidHandling.NONE, owner));
			Vec3d from = roof.getType() == HitResult.Type.MISS ? high : roof.getPos().lerp(low, 0.15);
			Toast toast = launch(world, owner, rain.stack, Kind.METEOR, rain.volley, from,
					spot.subtract(from).normalize().multiply(1.1));
			toast.target = target;
		}
		return age < ToastConfig.RAIN_DELAY + ToastConfig.RAIN_GAP * ToastConfig.RAIN_COUNT;
	}

	/** 조준한 곳의 바닥 */
	private static Vec3d ground(ServerWorld world, PlayerEntity player) {
		LivingEntity aimed = aimed(world, player);
		if (aimed != null) {
			return aimed.getPos();
		}
		Vec3d eye = player.getEyePos();
		BlockHitResult aim = world.raycast(new RaycastContext(eye,
				eye.add(player.getRotationVector().multiply(ToastConfig.RAIN_AIM)),
				RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
		Vec3d point = aim.getType() != HitResult.Type.MISS
				? aim.getPos().subtract(player.getRotationVector().multiply(0.1))
				: player.getPos().add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(10.0)).add(0.0, 1.0, 0.0);
		for (int i = 0; i < 12; i++) {
			BlockPos below = BlockPos.ofFloored(point.x, point.y - i, point.z);
			if (!world.getBlockState(below).getCollisionShape(world, below).isEmpty()) {
				return new Vec3d(point.x, below.getY() + 1.0, point.z);
			}
		}
		return new Vec3d(point.x, player.getY(), point.z);
	}

	/** 열선이 잠깐 붉게 달아오른 모습 */
	private static void heat(ServerWorld world, ItemStack stack) {
		HOT.put(stack, world.getServer().getTicks() + HOT_TICKS);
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
		RAINS.removeIf(rain -> !pour(rain));
		for (Toast toast : List.copyOf(TOASTS)) {
			if (!fly(toast)) {
				GiantPins.remove(toast.prop);
				TOASTS.remove(toast);
			}
		}
		RESIDUES.removeIf(residue -> !smoulder(residue));
		RISING.removeIf(rising -> {
			if (++rising.age > 9 || rising.prop.isRemoved()) {
				GiantPins.remove(rising.prop);
				return true;
			}
			rising.pos = rising.pos.add(rising.velocity);
			rising.prop.setPosition(rising.pos.x, rising.pos.y, rising.pos.z);
			GiantPins.pose(rising.prop, new Quaternionf().rotationY(rising.age * 0.9F), 0.6F);
			((ServerWorld) rising.prop.getWorld()).spawnParticles(ParticleTypes.FLAME, rising.pos.x, rising.pos.y,
					rising.pos.z, 1, 0.02, 0.02, 0.02, 0.0);
			return false;
		});
	}

	private static void send(PlayerEntity player, int anim) {
		ToastAnimPayload payload = new ToastAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, ToastAnimPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, ToastAnimPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
	}

	private static void play(ServerWorld world, Vec3d at, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, at.x, at.y, at.z, sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
