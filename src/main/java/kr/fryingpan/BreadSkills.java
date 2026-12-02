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
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** 크러스트 파쇄(외피 파쇄 스택), 롱 스윕 슬라이스, 소우-투스 커팅, 톱니 열상 */
public final class BreadSkills {
	private static final Identifier CRUST_ID = FryingPanMod.id("crust_break");

	private static final class State {
		PlayerEntity player;
		int swingReadyAt;
		int hitAt = -1;
		boolean flip;
		int sawReadyAt;
		int crits;
		ItemStack swingStack;
		int sentCrits = -1;
	}

	private static final class Mark {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int crust;
		int crustEnd;
		int bleed;
		int bleedEnd;
		int nextAt;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Mark> MARKS = new HashMap<>();

	private BreadSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(BreadSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			clearZones();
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
				&& player.getMainHandStack().isOf(FryingPanMod.BREAD_KNIFE);
	}

	public static int crits(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.crits : 0;
	}

	static void setCrits(PlayerEntity player, int crits) {
		State state = state(player);
		state.crits = crits;
		sync(state);
	}

	static void sync(State state) {
		if (state.crits != state.sentCrits) {
			state.sentCrits = state.crits;
			toSelf(state.player, new BreadStatePayload(state.crits));
		}
	}

	// ------------------------------------------------------------ 크러스트 파쇄와 열상

	static void mark(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int crust, int bleed) {
		int now = world.getServer().getTicks();
		Mark mark = MARKS.get(target.getUuid());
		if (mark == null || mark.target != target) {
			mark = new Mark();
			mark.target = target;
			mark.nextAt = now + BreadConfig.BLEED_EVERY;
			MARKS.put(target.getUuid(), mark);
		}
		mark.owner = owner;
		mark.stack = stack;
		if (crust > 0) {
			mark.crust = Math.min(BreadConfig.MAX_CRUST, mark.crust + crust);
			mark.crustEnd = now + BreadConfig.CRUST_TICKS;
			weaken(target, mark.crust);
		}
		if (bleed > 0) {
			mark.bleed = Math.min(BreadConfig.MAX_BLEED, mark.bleed + bleed);
			mark.bleedEnd = now + BreadConfig.BLEED_TICKS;
		}
	}

	private static void weaken(LivingEntity target, int stacks) {
		EntityAttributeInstance armor = target.getAttributeInstance(EntityAttributes.ARMOR);
		if (armor == null) {
			return;
		}
		armor.removeModifier(CRUST_ID);
		armor.addTemporaryModifier(new EntityAttributeModifier(CRUST_ID, -BreadConfig.CRUST_ARMOR * stacks,
				EntityAttributeModifier.Operation.ADD_VALUE));
	}

	private static void unweaken(LivingEntity target) {
		EntityAttributeInstance armor = target.getAttributeInstance(EntityAttributes.ARMOR);
		if (armor != null) {
			armor.removeModifier(CRUST_ID);
		}
	}

	public static int crust(LivingEntity target) {
		Mark mark = MARKS.get(target.getUuid());
		return mark != null && mark.target == target ? mark.crust : 0;
	}

	public static int bleeds(LivingEntity target) {
		Mark mark = MARKS.get(target.getUuid());
		return mark != null && mark.target == target ? mark.bleed : 0;
	}

	/** 크러스트를 모두 거두고 스택 수를 돌려준다. (열상은 그대로) */
	static int takeCrust(LivingEntity target) {
		Mark mark = MARKS.get(target.getUuid());
		if (mark == null || mark.target != target) {
			return 0;
		}
		int stacks = mark.crust;
		mark.crust = 0;
		unweaken(target);
		return stacks;
	}

	public static String zones() {
		return MARKS.size() + " marks";
	}

	static void clearZones() {
		MARKS.values().forEach(mark -> unweaken(mark.target));
		MARKS.clear();
	}

	static boolean cut(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, CarverSkills.CARVING, amount);
		Strikes.weapon = null;
		return damaged;
	}

	/** 한 번 베기. 크러스트가 쌓여 있으면 그만큼 관통 절단이 더해지고, 크러스트와 열상이 쌓인다. 막히면 false */
	static boolean strike(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float damage,
			int crust, int bleed) {
		target.timeUntilRegen = 0;
		int before = crust(target);
		if (!Strikes.hit(world, player, stack, target, damage)) {
			return false;
		}
		if (target.isAlive()) {
			if (before > 0) {
				cut(world, player, stack, target, before * (BreadConfig.CRUST_PIERCE
						+ BreadConfig.CRUST_BREAKER * KitchenEnchants.level(stack, KitchenEnchants.CRUST_BREAKER)));
			}
			if (target.isAlive()) {
				mark(world, player, stack, target, crust, bleed);
			}
		}
		return true;
	}

	// ------------------------------------------------------------ 좌클릭: 롱 스윕 슬라이스

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| BreadSlice.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + BreadConfig.INTERVAL - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + BreadConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.flip = !state.flip;
		send(player, state.flip ? BreadAnim.SWEEP_B : BreadAnim.SWEEP_A);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.9F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_CHAIN_STEP, 0.7F, 0.7F); // 톱니가 스치는 소리
	}

	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
		}
	}

	private static void sweep(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		boolean crit = state.crits > 0;
		boolean hit = false;
		for (LivingEntity target : ShearSkills.front(world, player, BreadConfig.RANGE, BreadConfig.ANGLE)) {
			float damage = BreadConfig.DAMAGE + BreadConfig.FINE_SERRATION * KitchenEnchants.level(stack, KitchenEnchants.FINE_SERRATION);
			if (crit) {
				damage *= BreadConfig.CRIT_MULT;
			}
			if (!strike(world, player, stack, target, damage, 1, 1)) {
				continue; // 방패에 막혔다.
			}
			hit = true;
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, crit ? 8 : 3, 0.25, 0.3, 0.25, 0.3);
		}
		boolean gold = crit;
		BreadPhantoms.slash(world, player, gold, BreadConfig.RANGE - 1.6, state.flip ? -2.0 : 2.0, state.flip ? 0.3 : -0.3, 3.0F, 7);
		if (hit) {
			if (crit) {
				state.crits--;
				sync(state);
			}
			Vec3d tip = player.getEyePos().add(player.getRotationVector().multiply(BreadConfig.RANGE - 1.0));
			ShearSkills.play(world, tip, SoundEvents.BLOCK_CHAIN_HIT, 0.9F, 1.3F);
			ShearSkills.play(world, tip, crit ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
					0.8F, 1.0F);
			HitFeel.shake(player, 0.45F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 소우-투스 커팅

	static boolean saw(ServerWorld world, PlayerEntity player) {
		if (!usable(player) || BreadSlice.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		ItemStack stack = player.getMainHandStack();
		int now = world.getServer().getTicks();
		if (now < state.sawReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.bread_saw_wait", (state.sawReadyAt - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return false;
		}
		state.sawReadyAt = now + BreadConfig.SAW_COOLDOWN
				- BreadConfig.SAW_MASTER_CUT * KitchenEnchants.level(stack, KitchenEnchants.SAW_MASTER);
		cancel(player);
		send(player, BreadAnim.SAW);
		Vec3d look = player.getRotationVector();
		Vec3d dir = new Vec3d(look.x, 0.0, look.z).normalize();
		Vec3d v = player.getVelocity(); // 칼날을 눕혀 앞으로 미끄러지듯 파고든다.
		player.setVelocity(dir.x * BreadConfig.SAW_PUSH, Math.max(v.y, 0.0), dir.z * BreadConfig.SAW_PUSH);
		player.velocityModified = true;
		BreadPhantoms.saw(world, player);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 0.7F, 1.8F);
		for (int i = 0; i < BreadConfig.SAW_HITS; i++) {
			int index = i;
			LegendFx.later(world, 1 + i * BreadConfig.SAW_EVERY, () -> sawHit(world, player, stack, index));
		}
		return true;
	}

	private static void sawHit(ServerWorld world, PlayerEntity player, ItemStack stack, int index) {
		if (!usable(player) || player.getMainHandStack() != stack) {
			return;
		}
		boolean last = index == BreadConfig.SAW_HITS - 1;
		boolean any = false;
		for (LivingEntity target : ShearSkills.front(world, player, BreadConfig.SAW_RANGE, BreadConfig.SAW_ANGLE)) {
			float damage = BreadConfig.SAW_DAMAGE + BreadConfig.SAW_MASTER * KitchenEnchants.level(stack, KitchenEnchants.SAW_MASTER);
			if (!strike(world, player, stack, target, damage, 1, last ? 1 : 0)) {
				continue;
			}
			any = true;
			if (target.isAlive()) {
				Vec3d v = target.getVelocity(); // 톱질하는 동안 제자리에 붙들린다.
				target.setVelocity(v.x * 0.3, Math.max(v.y, 0.0), v.z * 0.3);
				target.velocityModified = true;
				if (last) {
					Stuns.stunOnLanding(world, target, 1, BreadConfig.SAW_STUN);
				}
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 2, 0.2, 0.3, 0.2, 0.2);
		}
		if (any) {
			Vec3d at = player.getEyePos().add(player.getRotationVector().multiply(2.2));
			ShearSkills.play(world, at, SoundEvents.BLOCK_CHAIN_HIT, 0.6F, 1.5F + index * 0.1F);
			if (state(player).crits < 1) {
				setCrits(player, 1); // 다음 좌클릭은 확정 치명타
			}
			if (last) {
				HitFeel.shake(player, 0.5F);
			}
		}
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new BreadStatePayload(0));
				continue;
			}
			if (state.crits > 0 && !player.getMainHandStack().isOf(FryingPanMod.BREAD_KNIFE)) {
				state.crits = 0;
				sync(state);
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					sweep(world, state);
				}
			}
		}
		for (Mark mark : List.copyOf(MARKS.values())) {
			LivingEntity target = mark.target;
			if (target.isRemoved() || !target.isAlive() || !(target.getWorld() instanceof ServerWorld world)) {
				unweaken(target);
				MARKS.remove(target.getUuid(), mark);
				continue;
			}
			if (mark.crust > 0 && now >= mark.crustEnd) {
				mark.crust = 0;
				unweaken(target);
			}
			if (mark.bleed > 0 && now >= mark.bleedEnd) {
				mark.bleed = 0;
			}
			if (mark.crust == 0 && mark.bleed == 0) {
				MARKS.remove(target.getUuid(), mark);
				continue;
			}
			if (mark.bleed > 0 && now >= mark.nextAt) {
				mark.nextAt = now + BreadConfig.BLEED_EVERY;
				cut(world, mark.owner, mark.stack, target, mark.bleed * BreadConfig.BLEED_DAMAGE);
				world.spawnParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getBodyY(0.6), target.getZ(), 1, 0.2, 0.2, 0.2, 0.0);
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new BreadAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, payload.getId())) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		toSelf(player, payload);
	}

	static void toSelf(PlayerEntity player, CustomPayload payload) {
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, payload.getId())) {
			ServerPlayNetworking.send(self, payload);
		}
	}
}
