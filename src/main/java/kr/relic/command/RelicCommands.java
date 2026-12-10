package kr.relic.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.BladeData;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeStage;
import kr.relic.blade.CombatLog;
import kr.relic.blade.EvolutionPath;
import kr.relic.skill.Skills;
import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.registry.RelicAttachments;
import kr.relic.registry.RelicItems;
import kr.relic.spawn.FirstSpawn;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * 시험용 명령어 (권한 2, 치트가 켜진 월드)
 * <pre>
 * /relicblade spawn            내 앞에 꽂힌 검 다시 만들기
 * /relicblade give [단계] [분기]  검 받기 (Lv.4 분기: fury, tempo, absorb)
 * /relicblade cooldown         대시·궁극기 재사용 대기 초기화
 * /relicblade xp &lt;양&gt;          손에 든 검에 XP 더하기 (진화 시험)
 * /relicblade stage &lt;단계&gt;      손에 든 검의 단계 바꾸기
 * /relicblade log              손에 든 검의 전투 로그 보기
 * /relicblade say &lt;상황&gt;       대사 시험 (쿨타임 무시하지 않음)
 * /relicblade reset            첫 접속 이벤트 다시 받게 (다시 접속하면 검이 생김)
 * </pre>
 */
public final class RelicCommands {
	private RelicCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				CommandManager.literal("relicblade").requires(source -> source.hasPermissionLevel(2))
						.then(CommandManager.literal("spawn").executes(ctx -> {
							ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
							FirstSpawn.spawnFor(player);
							return ok(ctx, "command.relicblade.spawned");
						}))
						.then(CommandManager.literal("give")
								.executes(ctx -> give(ctx, 1, EvolutionPath.FURY))
								.then(CommandManager.argument("level", IntegerArgumentType.integer(1, BladeStage.values().length))
										.executes(ctx -> give(ctx, IntegerArgumentType.getInteger(ctx, "level"), EvolutionPath.FURY))
										.then(CommandManager.argument("path", StringArgumentType.word())
												.suggests((ctx, builder) -> {
													for (EvolutionPath path : EvolutionPath.values()) {
														builder.suggest(path.key);
													}
													return builder.buildFuture();
												})
												.executes(ctx -> give(ctx, IntegerArgumentType.getInteger(ctx, "level"),
														EvolutionPath.byKey(StringArgumentType.getString(ctx, "path")))))))
						.then(CommandManager.literal("cooldown").executes(ctx -> {
							Skills.resetCooldowns(ctx.getSource().getPlayerOrThrow());
							kr.relic.blade.Companion.resetSave(ctx.getSource().getPlayerOrThrow());
							return ok(ctx, "command.relicblade.cooldown");
						}))
						.then(CommandManager.literal("bond")
								.then(CommandManager.argument("amount", IntegerArgumentType.integer(0, kr.relic.blade.Bond.MAX)).executes(ctx -> {
									ItemStack stack = held(ctx);
									BladeData data = BladeProgress.get(stack).withBond(IntegerArgumentType.getInteger(ctx, "amount"));
									BladeProgress.set(stack, data);
									ctx.getSource().sendFeedback(() -> Text.translatable("command.relicblade.bond", data.bond(),
											Text.translatable("bond.relicblade." + data.bondTier())), false);
									return 1;
								})))
						.then(CommandManager.literal("xp")
								.then(CommandManager.argument("amount", IntegerArgumentType.integer(1, 100000)).executes(ctx -> {
									ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
									ItemStack stack = held(ctx);
									BladeData data = BladeCombat.award(player, stack, IntegerArgumentType.getInteger(ctx, "amount"),
											log -> log);
									ctx.getSource().sendFeedback(() -> Text.translatable("command.relicblade.xp", data.xp(),
											data.stage().xpToNext), false);
									return 1;
								})))
						.then(CommandManager.literal("stage")
								.then(CommandManager.argument("level", IntegerArgumentType.integer(1, BladeStage.values().length))
										.executes(ctx -> {
											ItemStack stack = held(ctx);
											int level = IntegerArgumentType.getInteger(ctx, "level");
											BladeProgress.set(stack, BladeProgress.get(stack).withLevel(level).withXp(0)
													.withReadyAnnounced(false));
											return ok(ctx, "command.relicblade.stage");
										})))
						.then(CommandManager.literal("log").executes(ctx -> {
							BladeData data = BladeProgress.get(held(ctx));
							CombatLog log = data.log();
							StringBuilder sb = new StringBuilder("Lv." + data.level() + " xp " + data.xp() + "/" + data.stage().xpToNext);
							for (CombatLog.Stat stat : CombatLog.Stat.values()) {
								sb.append("\n ").append(stat.name().toLowerCase()).append(' ').append(log.get(stat));
							}
							ctx.getSource().sendFeedback(() -> Text.literal(sb.toString()), false);
							return 1;
						}))
						.then(CommandManager.literal("say")
								.then(CommandManager.argument("trigger", StringArgumentType.word())
										.suggests((ctx, builder) -> {
											for (DialogueTrigger trigger : DialogueTrigger.values()) {
												builder.suggest(trigger.key);
											}
											return builder.buildFuture();
										})
										.executes(ctx -> {
											DialogueTrigger trigger = DialogueTrigger.byKey(StringArgumentType.getString(ctx, "trigger"));
											if (trigger == null) {
												return 0;
											}
											ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
											BladeData data = BladeProgress.get(held(ctx));
											if (trigger.script) {
												DialogueManager.script(player, data, trigger, 0);
											} else {
												DialogueManager.say(player, data, trigger);
											}
											return 1;
										})))
						.then(CommandManager.literal("reset").executes(ctx -> {
							RelicAttachments.setStory(ctx.getSource().getPlayerOrThrow(), RelicAttachments.Story.NEW);
							return ok(ctx, "command.relicblade.reset");
						}))));
	}

	private static int give(CommandContext<ServerCommandSource> ctx, int level, EvolutionPath path) throws CommandSyntaxException {
		ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
		player.getInventory().offerOrDrop(RelicItems.stackAt(BladeStage.byLevel(level), path));
		return 1;
	}

	private static ItemStack held(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
		ItemStack stack = BladeCombat.heldBlade(ctx.getSource().getPlayerOrThrow());
		if (stack.isEmpty()) {
			throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
					Text.translatable("command.relicblade.not_holding")).create();
		}
		return stack;
	}

	private static int ok(CommandContext<ServerCommandSource> ctx, String key) {
		ctx.getSource().sendFeedback(() -> Text.translatable(key), false);
		return 1;
	}
}
