package kr.telekinesis.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import kr.telekinesis.power.BraceletHelper;
import kr.telekinesis.power.CoreTier;
import kr.telekinesis.power.MasteryData;
import kr.telekinesis.power.TelekinesisBalance;
import kr.telekinesis.power.TelekinesisManager;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Collection;
import java.util.List;

/**
 * 테스트용 명령어.
 * <pre>
 * /telekinesis info [player]
 * /telekinesis xp add &lt;amount&gt; [players]     (OP)
 * /telekinesis level &lt;1-4&gt; [players]         (OP)
 * /telekinesis reset [players]                 (OP)
 * </pre>
 * 별칭 /tk
 */
public final class TelekinesisCommand {
	private TelekinesisCommand() {
	}

	public static void register(CommandDispatcher<ServerCommandSource> d) {
		LiteralCommandNode<ServerCommandSource> root = d.register(CommandManager.literal("telekinesis")
				.then(CommandManager.literal("info")
						.executes(c -> info(c, List.of(c.getSource().getPlayerOrThrow())))
						.then(CommandManager.argument("player", EntityArgumentType.players())
								.requires(s -> s.hasPermissionLevel(2))
								.executes(c -> info(c, EntityArgumentType.getPlayers(c, "player")))))
				.then(CommandManager.literal("xp").requires(s -> s.hasPermissionLevel(2))
						.then(CommandManager.literal("add")
								.then(CommandManager.argument("amount", IntegerArgumentType.integer(-100000, 100000))
										.executes(c -> addXp(c, List.of(c.getSource().getPlayerOrThrow())))
										.then(CommandManager.argument("players", EntityArgumentType.players())
												.executes(c -> addXp(c, EntityArgumentType.getPlayers(c, "players")))))))
				.then(CommandManager.literal("level").requires(s -> s.hasPermissionLevel(2))
						.then(CommandManager.argument("level", IntegerArgumentType.integer(1, TelekinesisBalance.MAX_LEVEL))
								.executes(c -> setLevel(c, List.of(c.getSource().getPlayerOrThrow())))
								.then(CommandManager.argument("players", EntityArgumentType.players())
										.executes(c -> setLevel(c, EntityArgumentType.getPlayers(c, "players"))))))
				.then(CommandManager.literal("reset").requires(s -> s.hasPermissionLevel(2))
						.executes(c -> reset(c, List.of(c.getSource().getPlayerOrThrow())))
						.then(CommandManager.argument("players", EntityArgumentType.players())
								.executes(c -> reset(c, EntityArgumentType.getPlayers(c, "players"))))));
		d.register(CommandManager.literal("tk").redirect(root));
	}

	private static int info(CommandContext<ServerCommandSource> c, Collection<ServerPlayerEntity> players) {
		for (ServerPlayerEntity p : players) {
			MasteryData m = MasteryData.of(p);
			CoreTier core = BraceletHelper.equippedCore(p);
			Text coreText = core == null ? Text.translatable("command.telekinesis.no_core") : core.displayName();
			int next = m.level() >= TelekinesisBalance.MAX_LEVEL ? -1 : TelekinesisBalance.LEVEL_XP[m.level()];
			c.getSource().sendFeedback(() -> Text.translatable("command.telekinesis.info",
					p.getDisplayName(), m.level(), m.xp(), next < 0 ? "MAX" : String.valueOf(next), coreText), false);
		}
		return players.size();
	}

	private static int addXp(CommandContext<ServerCommandSource> c, Collection<ServerPlayerEntity> players) {
		int amount = IntegerArgumentType.getInteger(c, "amount");
		for (ServerPlayerEntity p : players) {
			TelekinesisManager.grantXp(p, amount);
			TelekinesisManager.forceSync(p);
		}
		c.getSource().sendFeedback(() -> Text.translatable("command.telekinesis.xp_added", amount, players.size()), true);
		return players.size();
	}

	private static int setLevel(CommandContext<ServerCommandSource> c, Collection<ServerPlayerEntity> players) {
		int level = IntegerArgumentType.getInteger(c, "level");
		for (ServerPlayerEntity p : players) {
			MasteryData.of(p).setXp(TelekinesisBalance.LEVEL_XP[level - 1]);
			TelekinesisManager.forceSync(p);
		}
		c.getSource().sendFeedback(() -> Text.translatable("command.telekinesis.level_set", level, players.size()), true);
		return players.size();
	}

	private static int reset(CommandContext<ServerCommandSource> c, Collection<ServerPlayerEntity> players) throws CommandSyntaxException {
		for (ServerPlayerEntity p : players) {
			MasteryData.of(p).reset();
			TelekinesisManager.forceSync(p);
		}
		c.getSource().sendFeedback(() -> Text.translatable("command.telekinesis.reset", players.size()), true);
		return players.size();
	}
}
