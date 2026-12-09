package kr.chainsaw;

import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

/**
 * /chainsaw 명령어 (치트/관리자): 친구들과 시험할 때 단계를 건너뛰는 용도.
 * status · event · awaken · reset · days &lt;n&gt;
 */
public final class CsmCommands {
	private CsmCommands() {
	}

	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
				CommandManager.literal("chainsaw").requires(source -> source.hasPermissionLevel(2))
						.then(CommandManager.literal("status").executes(context -> status(context.getSource())))
						.then(CommandManager.literal("event").executes(context -> event(context.getSource())))
						.then(CommandManager.literal("awaken").executes(context -> awaken(context.getSource())))
						.then(CommandManager.literal("reset").executes(context -> reset(context.getSource())))
						.then(CommandManager.literal("days")
								.then(CommandManager.argument("days", IntegerArgumentType.integer(0, 100))
										.executes(context -> days(context.getSource(),
												IntegerArgumentType.getInteger(context, "days")))))));
	}

	private static int status(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayerEntity player = source.getPlayerOrThrow();
		Contract contract = Contract.of(player);
		source.sendFeedback(() -> Text.translatable("command.chainsawman.status", contract.stage(),
				contract.days(player.getServerWorld()), Betrayal.daysNeeded, contract.blood()), false);
		return contract.stage();
	}

	/** 지금 바로 배신 이벤트. 포치타가 없으면 곁에 길든 포치타를 하나 데려온다. */
	private static int event(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayerEntity player = source.getPlayerOrThrow();
		ServerWorld world = player.getServerWorld();
		PochitaEntity pochita = Betrayal.findPochita(player);
		if (pochita == null) {
			pochita = CsmContent.POCHITA.create(world, SpawnReason.COMMAND);
			if (pochita != null) {
				pochita.refreshPositionAndAngles(player.getX() + 1.0, player.getY(), player.getZ(), 0.0F, 0.0F);
				world.spawnEntity(pochita);
			}
		}
		if (pochita != null && !pochita.isTamed()) {
			pochita.tameBy(player);
		}
		Contract contract = Contract.of(player);
		if (contract.stage() == Contract.NONE) {
			Contract.set(player, new Contract(Contract.BOUND, Contract.now(world), contract.blood()));
		}
		Betrayal.start(player, world, pochita);
		source.sendFeedback(() -> Text.translatable("command.chainsawman.event"), false);
		return 1;
	}

	/** 이벤트를 건너뛰고 바로 쓰레기통 컷신 */
	private static int awaken(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayerEntity player = source.getPlayerOrThrow();
		Betrayal.Run run = Betrayal.start(player, player.getServerWorld(), Betrayal.findPochita(player));
		Betrayal.down(run);
		return 1;
	}

	private static int reset(ServerCommandSource source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayerEntity player = source.getPlayerOrThrow();
		Form.deactivate(player, false);
		Betrayal.Run run = Betrayal.run(player);
		if (run != null) {
			Betrayal.abort(run);
		}
		Contract.set(player, Contract.EMPTY);
		Form.sendState(player);
		source.sendFeedback(() -> Text.translatable("command.chainsawman.reset"), false);
		return 1;
	}

	/** 포치타와 지낸 날 수를 바꾼다 (이벤트 조건 시험용) */
	private static int days(ServerCommandSource source, int days) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayerEntity player = source.getPlayerOrThrow();
		Contract contract = Contract.of(player);
		long tamedAt = Contract.now(player.getServerWorld()) - days * 24000L;
		Contract.set(player, new Contract(Math.max(contract.stage(), Contract.BOUND), tamedAt, contract.blood()));
		source.sendFeedback(() -> Text.translatable("command.chainsawman.days", days), false);
		return days;
	}
}
