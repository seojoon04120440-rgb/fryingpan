package kr.relic.blade;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.fx.Fx;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicItems;
import kr.relic.registry.RelicSounds;
import kr.relic.skill.Targets;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * 검과의 관계: 검이 먼저 말을 거는 상황 대사, 이름 알아채기, 들고 다닌 시간의 유대, 뒤를 노리는 적 경고(인정 단계),
 * 죽을 피해 대신 막기(유대 단계).
 *
 * <p>상황 대사는 검이 핫바(0~8칸)나 손에 있을 때 5초마다 한 가지만 확인한다: 네더, 엔드, 보스 근처, 다른 무기를 들었을 때,
 * 불탐, 배고픔, 동굴, 뇌우, 비, 밤 (앞쪽이 우선). 각 상황의 쿨타임은 DialogueTrigger 에 있다.
 */
public final class Companion {
	private static final int CHECK = 100;
	private static final Map<UUID, State> STATES = new HashMap<>();

	private static final class State {
		int heldChecks;
		long saveReady;
		long lastWarn = -1000;
	}

	private Companion() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Companion::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayerEntity player && !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
				return !trySave(player);
			}
			return true;
		});
	}

	private static State state(ServerPlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	private static long now(ServerPlayerEntity player) {
		return player.getServer() == null ? player.age : player.getServer().getTicks();
	}

	/** 핫바(또는 손)에 있는 검 (없으면 EMPTY). 손에 든 것이 먼저 */
	public static ItemStack nearbyBlade(ServerPlayerEntity player) {
		ItemStack main = BladeCombat.heldBlade(player);
		if (!main.isEmpty()) {
			return main;
		}
		for (int i = 0; i < 9; i++) {
			ItemStack stack = player.getInventory().getStack(i);
			if (stack.isOf(RelicItems.RELIC_BLADE)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	/** 유대 4단계: 죽을 피해를 대신 막는다 (10분에 한 번). 막았으면 true */
	public static boolean trySave(ServerPlayerEntity player) {
		ItemStack blade = nearbyBlade(player);
		if (blade.isEmpty()) {
			return false;
		}
		BladeData data = BladeProgress.get(blade);
		State state = state(player);
		if (data.bondTier() < Bond.SAVE_TIER || now(player) < state.saveReady) {
			return false;
		}
		state.saveReady = now(player) + Bond.SAVE_COOLDOWN;
		player.setHealth(Math.max(4.0F, player.getMaxHealth() * 0.2F));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 60, 3));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 200, 1));
		ServerWorld world = player.getServerWorld();
		int color = kr.relic.skill.DashSlash.colorOf(data, 0xFF4040);
		Fx.glow(world, player.getPos().add(0, 1.0, 0), 0xFFE6A0, 4.0F, 14);
		Fx.shockwave(world, player.getPos(), color, 1.0F, 8.0F, 12);
		Fx.blade(world, player.getPos().add(0, 1.4, 0), new Vec3d(0, 1, 0), color, 3.0F, 16);
		Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0xD0FFE6A0, 14);
		world.playSound(null, player.getX(), player.getY() + 1, player.getZ(), RelicSounds.PARRY_CLANG, SoundCategory.PLAYERS, 1.2F, 0.7F);
		DialogueManager.say(player, data, DialogueTrigger.SAVED);
		return true;
	}

	public static void resetSave(ServerPlayerEntity player) {
		state(player).saveReady = 0;
	}

	private static void tick(MinecraftServer server) {
		long now = server.getTicks();
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			if (player.isSpectator() || player.isDead()) {
				continue;
			}
			// 인정 단계부터: 뒤에서 노리는 적 경고 (0.5초마다)
			if (now % 10 == 0) {
				warnBehind(player, now);
			}
			if ((now + player.getId()) % CHECK != 0) {
				continue;
			}
			ItemStack blade = nearbyBlade(player);
			if (blade.isEmpty()) {
				continue;
			}
			BladeData data = BladeProgress.get(blade);
			State state = state(player);
			if (noticeName(player, blade)) {
				continue;
			}
			// 손에 들고 다닌 시간 (1분마다 유대)
			if (blade == player.getMainHandStack() && ++state.heldChecks >= 60 * 20 / CHECK) {
				state.heldChecks = 0;
				data = BladeCombat.bond(player, blade, Bond.HELD_MINUTE);
			}
			if (!DialogueManager.busy(player)) {
				DialogueTrigger ambient = ambient(player, blade);
				if (ambient != null) {
					DialogueManager.say(player, data, ambient);
				}
			}
		}
	}

	/** 모루로 붙인 이름을 알아챈다. 처음 이름을 받으면 유대가 오른다. 바뀌었으면 true */
	public static boolean noticeName(ServerPlayerEntity player, ItemStack blade) {
		BladeData data = BladeProgress.get(blade);
		Text custom = blade.get(DataComponentTypes.CUSTOM_NAME);
		String name = custom == null ? "" : custom.getString().trim();
		if (name.length() > 24) {
			name = name.substring(0, 24);
		}
		if (name.equals(data.name())) {
			return false;
		}
		boolean first = data.name().isEmpty() && !name.isEmpty();
		BladeProgress.set(blade, data.withName(name));
		if (!name.isEmpty()) {
			data = first ? BladeCombat.bond(player, blade, Bond.NAMED) : BladeProgress.get(blade);
			DialogueManager.say(player, data, DialogueTrigger.NAMED);
		}
		return true;
	}

	/** 지금 상황에 맞는 상황 대사 (없으면 null) */
	public static DialogueTrigger ambient(ServerPlayerEntity player, ItemStack blade) {
		ServerWorld world = player.getServerWorld();
		BlockPos pos = player.getBlockPos();
		if (world.getRegistryKey() == World.NETHER) {
			return DialogueTrigger.NETHER;
		}
		if (world.getRegistryKey() == World.END) {
			return DialogueTrigger.END;
		}
		if (!world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(48), Targets::isBoss).isEmpty()) {
			return DialogueTrigger.BOSS;
		}
		ItemStack main = player.getMainHandStack();
		if (main != blade && !main.isOf(RelicItems.RELIC_BLADE) && (main.isIn(ItemTags.SWORDS) || main.isIn(ItemTags.AXES))) {
			return DialogueTrigger.OTHER_WEAPON;
		}
		if (player.isOnFire()) {
			return DialogueTrigger.BURNING;
		}
		if (player.getHungerManager().getFoodLevel() <= 6) {
			return DialogueTrigger.HUNGRY;
		}
		boolean sky = world.isSkyVisible(pos);
		if (!sky && pos.getY() < 50 && world.getLightLevel(pos) < 8) {
			return DialogueTrigger.CAVE;
		}
		if (sky && world.isThundering()) {
			return DialogueTrigger.THUNDER;
		}
		if (sky && world.hasRain(pos)) {
			return DialogueTrigger.RAIN;
		}
		if (sky && world.isNight() && world.getRegistryKey() == World.OVERWORLD) {
			return DialogueTrigger.NIGHT;
		}
		return null;
	}

	/** 뒤(시야 밖)에서 나를 노리고 다가오는 적이 있으면 알려 준다 */
	private static void warnBehind(ServerPlayerEntity player, long now) {
		State state = state(player);
		if (now - state.lastWarn < 200) {
			return;
		}
		ItemStack blade = BladeCombat.heldBlade(player);
		if (blade.isEmpty() || BladeProgress.get(blade).bondTier() < Bond.WARN_TIER) {
			return;
		}
		Vec3d look = player.getRotationVector();
		Vec3d flatLook = new Vec3d(look.x, 0, look.z).normalize();
		for (Entity e : player.getServerWorld().getEntitiesByClass(MobEntity.class, player.getBoundingBox().expand(5),
				m -> m.getTarget() == player && m.isAlive())) {
			Vec3d to = e.getPos().subtract(player.getPos());
			Vec3d flat = new Vec3d(to.x, 0, to.z);
			if (flat.lengthSquared() > 0.01 && flat.normalize().dotProduct(flatLook) < -0.35) {
				state.lastWarn = now;
				DialogueManager.say(player, BladeProgress.get(blade), DialogueTrigger.WARN_BEHIND);
				Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0x30FF3030, 4);
				return;
			}
		}
	}
}
