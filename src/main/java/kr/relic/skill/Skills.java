package kr.relic.skill;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.BladeConfig;
import kr.relic.blade.BladeData;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeStage;
import kr.relic.blade.EvolutionPath;
import kr.relic.blade.EvolutionSequence;
import kr.relic.cutscene.DrawCutscene;
import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicItems;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Lv.3·Lv.4 기술 관리: 대시 참격(웅크리고 우클릭), 궁극기(기본 X 키), 재사용 대기, 진행 중인 기술.
 * 재사용 대기는 저장하지 않는다 (다시 접속하면 풀림).
 */
public final class Skills {
	private static final Map<UUID, SkillSession> ACTIVE = new HashMap<>();
	private static final Map<UUID, Cooldowns> COOLDOWNS = new HashMap<>();

	private static final class Cooldowns {
		long dashReady;
		long ultReady;
		boolean ultAnnounced = true;
	}

	private Skills() {
	}

	public static void register() {
		ServerTasks.register();
		ServerTickEvents.END_SERVER_TICK.register(Skills::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayerEntity player)) {
				return true;
			}
			SkillSession session = ACTIVE.get(player.getUuid());
			if (session == null) {
				return true;
			}
			return !session.invulnerable() && session.allowDamage(player, source, amount);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SkillSession session = ACTIVE.remove(handler.player.getUuid());
			if (session != null) {
				session.end(handler.player, true);
			}
			COOLDOWNS.remove(handler.player.getUuid());
		});
		ServerPlayNetworking.registerGlobalReceiver(RelicNet.UltimatePayload.ID,
				(payload, context) -> tryUltimate(context.player()));
	}

	private static long now(ServerPlayerEntity player) {
		return player.getServer() == null ? player.age : player.getServer().getTicks();
	}

	private static Cooldowns cooldowns(ServerPlayerEntity player) {
		return COOLDOWNS.computeIfAbsent(player.getUuid(), id -> new Cooldowns());
	}

	public static boolean isActive(ServerPlayerEntity player) {
		return ACTIVE.containsKey(player.getUuid());
	}

	public static SkillSession active(ServerPlayerEntity player) {
		return ACTIVE.get(player.getUuid());
	}

	/** 남은 재사용 대기 (틱) */
	public static int dashCooldown(ServerPlayerEntity player) {
		return (int) Math.max(0, cooldowns(player).dashReady - now(player));
	}

	public static int ultCooldown(ServerPlayerEntity player) {
		return (int) Math.max(0, cooldowns(player).ultReady - now(player));
	}

	public static void resetCooldowns(ServerPlayerEntity player) {
		Cooldowns c = cooldowns(player);
		c.dashReady = 0;
		c.ultReady = 0;
		sync(player);
	}

	private static boolean busy(ServerPlayerEntity player) {
		return isActive(player) || DrawCutscene.isActive(player) || EvolutionSequence.isActive(player) || player.isSpectator()
				|| player.isDead();
	}

	/** 대시 참격 (Lv.3+). 시작했으면 true */
	public static boolean tryDash(ServerPlayerEntity player, ItemStack stack) {
		BladeData data = BladeProgress.get(stack);
		if (!data.stage().has(BladeStage.Ability.DASH_SLASH) || busy(player) || dashCooldown(player) > 0) {
			return false;
		}
		boolean tempo = data.stage() == BladeStage.ASCENDED && data.pathOrLeaning() == EvolutionPath.TEMPO;
		cooldowns(player).dashReady = now(player) + (tempo ? BladeConfig.DASH_COOLDOWN_TEMPO : BladeConfig.DASH_COOLDOWN);
		start(player, new DashSlash(player, player.getInventory().selectedSlot));
		sync(player);
		return true;
	}

	/** 궁극기 (Lv.4, 분기별). 시작했으면 true */
	public static boolean tryUltimate(ServerPlayerEntity player) {
		ItemStack stack = BladeCombat.heldBlade(player);
		if (stack.isEmpty()) {
			return false;
		}
		BladeData data = BladeProgress.get(stack);
		if (!data.stage().has(BladeStage.Ability.ULTIMATE) || busy(player)) {
			return false;
		}
		if (ultCooldown(player) > 0) {
			player.sendMessage(net.minecraft.text.Text.translatable("message.relicblade.ult_cooldown",
					(ultCooldown(player) + 19) / 20).formatted(net.minecraft.util.Formatting.GRAY), true);
			return false;
		}
		int slot = player.getInventory().selectedSlot;
		SkillSession session = switch (data.pathOrLeaning()) {
			case FURY -> new CrimsonRampage(player, slot);
			case TEMPO -> new StillDomain(player, slot);
			case ABSORB -> new VoidDevour(player, slot, data.charge());
		};
		Cooldowns c = cooldowns(player);
		c.ultReady = now(player) + BladeConfig.ULT_COOLDOWN;
		c.ultAnnounced = false;
		start(player, session);
		DialogueManager.say(player, data, DialogueTrigger.ULT);
		sync(player);
		return true;
	}

	/** 다른 곳(테스트·명령어)에서 기술을 바로 시작 */
	public static void start(ServerPlayerEntity player, SkillSession session) {
		SkillSession old = ACTIVE.put(player.getUuid(), session);
		if (old != null) {
			old.end(player, true);
		}
	}

	public static void sync(ServerPlayerEntity player) {
		RelicNet.send(player, new RelicNet.SkillStatePayload(dashCooldown(player), ultCooldown(player)));
	}

	private static void tick(MinecraftServer server) {
		if (!ACTIVE.isEmpty()) {
			Iterator<Map.Entry<UUID, SkillSession>> it = ACTIVE.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<UUID, SkillSession> entry = it.next();
				ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
				SkillSession session = entry.getValue();
				if (player == null) {
					it.remove();
					continue;
				}
				ItemStack blade = player.getInventory().getStack(session.slot);
				boolean swapped = player.getInventory().selectedSlot != session.slot || !blade.isOf(RelicItems.RELIC_BLADE);
				if (player.isDead() || (swapped && !session.survivesSwap())) {
					it.remove();
					session.end(player, true);
					continue;
				}
				session.tick++;
				boolean go;
				try {
					go = session.step(player, blade);
				} catch (RuntimeException e) {
					kr.relic.RelicMod.LOG.error("기술 진행 중 오류", e);
					go = false;
				}
				if (!go) {
					it.remove();
					session.end(player, false);
				}
			}
		}
		// 궁극기가 다시 준비되면 한마디
		for (Map.Entry<UUID, Cooldowns> entry : COOLDOWNS.entrySet()) {
			Cooldowns c = entry.getValue();
			if (!c.ultAnnounced && c.ultReady <= server.getTicks()) {
				c.ultAnnounced = true;
				ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
				if (player != null) {
					ItemStack stack = BladeCombat.heldBlade(player);
					if (!stack.isEmpty()) {
						DialogueManager.say(player, BladeProgress.get(stack), DialogueTrigger.ULT_READY);
					}
					sync(player);
				}
			}
		}
	}

	/** 기술 소유자의 현재 검 데이터 (세션이 쓰는 칸) */
	static BladeData data(ItemStack blade) {
		return BladeProgress.get(blade);
	}
}
