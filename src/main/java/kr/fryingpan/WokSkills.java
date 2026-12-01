package kr.fryingpan;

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
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;

/** 화구 헤드 후려치기와 업소용 화염 방사 */
public final class WokSkills {
	static final RegistryKey<DamageType> FLAME =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("wok_flame"));

	private static final class State {
		PlayerEntity player;
		int smashReadyAt;
		/** 후려치기가 닿는 때. 휘두르는 중이 아니면 0 */
		int hitAt;
		ItemStack smashing;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 잠깐 불이 켜진 모습인 아이템과 꺼질 때 */
	private static final Map<ItemStack, Integer> LIT = new HashMap<>();

	private WokSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WokSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			LIT.keySet().forEach(stack -> ModelFlag.set(stack, false));
			LIT.clear();
			STATES.clear();
		});
	}

	static boolean usable(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !Stuns.isStunned(player)
				&& player.getMainHandStack().isOf(FryingPanMod.WOK_BURNER);
	}

	/** 좌클릭 간격 (클라이언트와 서버 공통) */
	public static int smashInterval(ItemStack stack) {
		return WokConfig.SMASH_INTERVAL
				- WokConfig.VALVE_INTERVAL * KitchenEnchants.level(stack, KitchenEnchants.PRESSURE_VALVE);
	}

	static boolean isLit(ItemStack stack) {
		return LIT.containsKey(stack);
	}

	static void light(ServerWorld world, ItemStack stack, int ticks) {
		LIT.put(stack, world.getServer().getTicks() + ticks);
		ModelFlag.set(stack, true);
	}

	// ------------------------------------------------------------ 좌클릭

	static void smash(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| player.isUsingItem()) {
			return;
		}
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player) {
			state = new State();
			state.player = player;
			STATES.put(player.getUuid(), state);
		}
		int now = world.getServer().getTicks();
		if (now < state.smashReadyAt) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		state.smashReadyAt = now + smashInterval(stack) - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + WokConfig.SMASH_DELAY;
		state.smashing = stack;
		light(world, stack, 10);
		send(player, WokAnim.SMASH);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_FLINTANDSTEEL_USE, 1.0F, 0.7F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, 0.7F);
	}

	private static void impact(ServerWorld world, PlayerEntity player, ItemStack stack) {
		Vec3d front = player.getEyePos().add(player.getRotationVector().multiply(2.2)).add(0.0, -0.3, 0.0);
		world.spawnParticles(ParticleTypes.FLAME, front.x, front.y, front.z, 28, 0.6, 0.4, 0.6, 0.12);
		world.spawnParticles(ParticleTypes.LAVA, front.x, front.y, front.z, 5, 0.4, 0.2, 0.4, 0.0);
		ShearSkills.play(world, front, SoundEvents.ENTITY_BLAZE_SHOOT, 0.9F, 0.7F);
		int hei = KitchenEnchants.level(stack, KitchenEnchants.WOK_HEI);
		boolean hit = false;
		for (LivingEntity target : ShearSkills.front(world, player, WokConfig.SMASH_RANGE, WokConfig.SMASH_ANGLE)) {
			int marks = WokHeat.marks(target);
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, WokConfig.SMASH_DAMAGE)) {
				continue;
			}
			hit = true;
			if (!target.isAlive()) {
				continue;
			}
			Vec3d away = target.getPos().subtract(player.getPos());
			Strikes.knockback(world, player, stack, target, WokConfig.SMASH_KNOCKBACK, away.x, away.z);
			target.setOnFireFor(WokConfig.SMASH_BURN_SECONDS);
			boolean burned = burn(world, player, stack, target, FLAME, WokConfig.SMASH_FLAME
					+ WokConfig.WOK_HEI_SMASH * hei + WokConfig.SMASH_MARK_BONUS * marks);
			if (marks > 0) { // 쌓인 열기가 터진다.
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.LAVA, at.x, at.y, at.z, marks * 3, 0.2, 0.3, 0.2, 0.0);
				ShearSkills.play(world, at, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.9F, 0.8F);
			}
			if (burned) {
				WokHeat.add(world, player, stack, target, 1);
			}
		}
		if (hit) {
			ShearSkills.play(world, front, SoundEvents.BLOCK_ANVIL_LAND, 0.4F, 0.8F);
			HitFeel.shake(player, 1.1F);
		}
	}

	/** 무기 이름이 사망 메시지에 나오게 하며 피해를 준다. */
	static boolean burn(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target,
			RegistryKey<DamageType> type, float amount) {
		Strikes.weapon = stack;
		boolean damaged = MicrowaveSkills.damage(world, owner, target, type, amount);
		Strikes.weapon = null;
		return damaged;
	}

	// ------------------------------------------------------------ 우클릭

	/** 우클릭을 누르는 동안 매 틱. 그만 써야 하면 false */
	static boolean spray(ServerWorld world, PlayerEntity player, ItemStack stack, int elapsed) {
		if (!usable(player) || TongsSkills.isHeld(player)) {
			return false;
		}
		if (player.isSubmergedInWater()) {
			if (elapsed % 10 == 0) {
				ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.6F, 1.0F);
			}
			return true;
		}
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVector();
		Vec3d muzzle = MicrowaveSkills.muzzle(player);
		if (elapsed < WokConfig.IGNITE_TICKS) { // 점화: 노즐에 불티
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, muzzle.x, muzzle.y, muzzle.z, 6, 0.2, 0.2, 0.2, 0.15);
			world.spawnParticles(ParticleTypes.SMALL_FLAME, muzzle.x, muzzle.y, muzzle.z, 6, 0.22, 0.22, 0.22, 0.01);
			if (elapsed <= 1) {
				ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_FLINTANDSTEEL_USE, 1.2F, 0.8F);
			}
			return true;
		}
		double range = WokConfig.SPRAY_RANGE
				+ WokConfig.BLUE_FLAME_RANGE * KitchenEnchants.level(stack, KitchenEnchants.BLUE_FLAME);
		BlockHitResult wall = world.raycast(new RaycastContext(eye, eye.add(look.multiply(range)),
				RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, player));
		double reach = wall.getType() == HitResult.Type.MISS ? range : wall.getPos().distanceTo(eye);
		if (elapsed % 2 == 0) {
			stream(world, player.getRandom(), muzzle, eye.add(look.multiply(reach)), reach);
			if (wall.getType() != HitResult.Type.MISS) { // 닿은 곳에 불티 (블록은 태우지 않는다)
				Vec3d at = wall.getPos().add(look.multiply(-0.2));
				world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 6, 0.4, 0.15, 0.4, 0.03);
				world.spawnParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 1, 0.2, 0.05, 0.2, 0.0);
			}
		}
		if (elapsed % 4 == 0) {
			ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_FIRE_AMBIENT, 1.8F, 0.8F);
		}
		if (elapsed % 8 == 0) {
			ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_BLAZE_SHOOT, 0.4F, 0.7F);
			HitFeel.shake(player, 0.15F);
		}
		if ((elapsed - WokConfig.IGNITE_TICKS) % WokConfig.SPRAY_INTERVAL != 0) {
			return true;
		}
		float damage = WokConfig.SPRAY_DAMAGE
				+ WokConfig.WOK_HEI_SPRAY * KitchenEnchants.level(stack, KitchenEnchants.WOK_HEI);
		for (LivingEntity target : Targets.find(world, player, new Box(eye, eye).expand(range + 2.0), true)) {
			Vec3d to = target.getBoundingBox().getCenter().subtract(eye);
			double along = to.dotProduct(look);
			double width = WokConfig.SPRAY_WIDTH + Math.max(0.0, along) * WokConfig.SPRAY_SPREAD
					+ target.getWidth() / 2.0;
			if (along < 0.0 || along > range + target.getWidth() / 2.0
					|| to.subtract(look.multiply(along)).length() > width || !ShearSkills.mayHit(player, target)) {
				continue;
			}
			if (burn(world, player, stack, target, FLAME, damage) && target.isAlive()) {
				target.setOnFireFor(WokConfig.SPRAY_BURN_SECONDS);
				WokHeat.add(world, player, stack, target, 1);
			}
		}
		return true;
	}

	/** 푸른 속불꽃과 주황 불기둥 */
	private static void stream(ServerWorld world, Random random, Vec3d muzzle, Vec3d end, double reach) {
		Vec3d direction = end.subtract(muzzle).normalize();
		double speed = reach * 0.075;
		for (int i = 0; i < 9; i++) {
			// 개수 0 으로 보내면 뒤의 세 값이 날아가는 방향이 된다.
			world.spawnParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 0,
					direction.x + random.nextGaussian() * 0.13, direction.y + random.nextGaussian() * 0.13,
					direction.z + random.nextGaussian() * 0.13, speed * (0.7 + random.nextDouble() * 0.55));
		}
		for (int i = 0; i < 4; i++) {
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, muzzle.x, muzzle.y, muzzle.z, 0,
					direction.x + random.nextGaussian() * 0.035, direction.y + random.nextGaussian() * 0.035,
					direction.z + random.nextGaussian() * 0.035, speed * (0.45 + random.nextDouble() * 0.2));
		}
		Vec3d far = muzzle.add(direction.multiply(reach * 0.65));
		world.spawnParticles(ParticleTypes.LARGE_SMOKE, far.x, far.y, far.z, 1, 0.3, 0.3, 0.3, 0.02);
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive()) {
				STATES.remove(player.getUuid(), state);
				continue;
			}
			if (state.hitAt != 0 && now >= state.hitAt) {
				state.hitAt = 0;
				if (usable(player) && player.getMainHandStack() == state.smashing
						&& player.getWorld() instanceof ServerWorld world) {
					impact(world, player, state.smashing);
				}
			}
		}
		LIT.entrySet().removeIf(entry -> {
			if (now < entry.getValue()) {
				return false;
			}
			ModelFlag.set(entry.getKey(), false);
			return true;
		});
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new WokAnimPayload(player.getId(), anim);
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
