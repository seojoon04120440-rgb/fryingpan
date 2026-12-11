package kr.gravityvector.gravity;

import kr.gravityvector.mixin.ServerPlayNetworkHandlerAccessor;
import kr.gravityvector.network.GvNetworking;
import kr.gravityvector.power.BraceletHelper;
import kr.gravityvector.power.GvFx;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.LinkedHashSet;
import java.util.Set;

/** 서버 쪽 중력 방향 관리와 동기화. */
public final class GravityServer {
	private GravityServer() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(GravityServer::tick);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> broadcast(newPlayer));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) ->
				setGravity(player, Direction.DOWN, false));
		// 새로 보이게 된 플레이어의 중력을 관전자에게 알려 준다 (모델 회전용)
		EntityTrackingEvents.START_TRACKING.register((tracked, watcher) -> {
			if (tracked instanceof ServerPlayerEntity sp && Gravity.isShifted(sp)) {
				GvNetworking.sendGravity(watcher, sp.getId(), Gravity.of(sp));
			}
		});
	}

	private static void tick(MinecraftServer server) {
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			if (!Gravity.isShifted(p)) continue;
			// 팔찌를 빼거나 관전자가 되면 원래 중력으로
			if (!BraceletHelper.hasBracelet(p) || p.isSpectator()) {
				setGravity(p, Direction.DOWN, true);
				continue;
			}
			// 벽·천장에 서 있는 것을 "공중 부양" 으로 보고 추방하지 않게
			((ServerPlayNetworkHandlerAccessor) p.networkHandler).gravityvector$setFloatingTicks(0);
			p.fallDistance = 0;
		}
	}

	/** 중력 방향을 바꾸고 본인 + 주변 플레이어에게 알린다. 속도는 건드리지 않는다(관성 유지). */
	public static void setGravity(ServerPlayerEntity p, Direction dir, boolean fx) {
		Direction old = Gravity.of(p);
		if (old == dir) return;
		((GravityHolder) p).gravityvector$setGravity(dir);
		p.fallDistance = 0;
		broadcast(p);
		if (fx) {
			Vec3d feet = p.getPos().add(GravityMath.feetOffset(p, GravityMath.down(old)));
			GvFx.gravityShift(p.getServerWorld(), feet, GravityMath.down(dir));
			GvFx.sound(p.getServerWorld(), feet, SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.6f);
			GvFx.sound(p.getServerWorld(), feet, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 0.6f);
			p.sendMessage(Text.translatable("message.gravityvector.gravity",
					Text.translatable("direction.gravityvector." + dir.getName())).formatted(Formatting.AQUA), true);
		}
	}

	public static void broadcast(ServerPlayerEntity p) {
		Set<ServerPlayerEntity> to = new LinkedHashSet<>(PlayerLookup.tracking(p));
		to.add(p);
		Direction d = Gravity.of(p);
		for (ServerPlayerEntity w : to) GvNetworking.sendGravity(w, p.getId(), d);
	}
}
