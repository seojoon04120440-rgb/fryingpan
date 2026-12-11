package kr.telekinesis.client.trail;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import kr.telekinesis.entity.TelekineticToolEntity;
import kr.telekinesis.network.TkNetworking;
import kr.telekinesis.registry.ModParticles;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 염력으로 움직이는 엔티티(원격 도구, 붙잡힌/던져진 대상)의 최근 좌표를 틱마다 기록한다.
 * {@link kr.telekinesis.client.render.RibbonTrailRenderer} 가 이 기록으로 빛 잔상을 그린다.
 */
public final class TrailManager {
	public static final class Point {
		public final Vec3d pos;
		public final int born;

		Point(Vec3d pos, int born) {
			this.pos = pos;
			this.born = born;
		}
	}

	public static final class Trail {
		public final int entityId;
		public final ArrayDeque<Point> points = new ArrayDeque<>();
		public float width;
		public int life;
		/** 이 엔티티가 아직 염력의 영향 아래 있는지 (아니면 남은 잔상만 사라짐). */
		public boolean live;
		/** 손목 ↔ 대상 연결선의 시전자 id (-1 없음). */
		public int ownerId = -1;

		Trail(int entityId) {
			this.entityId = entityId;
		}
	}

	/** 서버가 알려 준 붙잡힘/투척 상태. */
	private static final class Link {
		int ownerId;
		byte state;
		int thrownTicks;
	}

	private static final Int2ObjectMap<Trail> TRAILS = new Int2ObjectOpenHashMap<>();
	private static final Int2ObjectMap<Link> LINKS = new Int2ObjectOpenHashMap<>();
	private static int clock;

	private TrailManager() {
	}

	public static int clock() {
		return clock;
	}

	public static Iterable<Trail> trails() {
		return TRAILS.values();
	}

	public static void onLink(int targetId, int ownerId, byte state) {
		if (state == TkNetworking.LINK_NONE) {
			LINKS.remove(targetId);
			return;
		}
		Link l = LINKS.computeIfAbsent(targetId, k -> new Link());
		l.ownerId = ownerId;
		l.state = state;
		l.thrownTicks = state == TkNetworking.LINK_THROWN ? 40 : 0;
	}

	public static boolean isHeld(int entityId) {
		Link l = LINKS.get(entityId);
		return l != null && l.state == TkNetworking.LINK_HELD;
	}

	/** 이 플레이어가 지금 염력으로 무언가를 다루는 중인지 (도구 비행 또는 포획). */
	public static boolean isUsing(int playerId) {
		for (Trail t : TRAILS.values()) {
			if (t.live && t.ownerId == playerId) return true;
		}
		return false;
	}

	public static void clear() {
		TRAILS.clear();
		LINKS.clear();
	}

	public static void tick(MinecraftClient client) {
		ClientWorld world = client.world;
		if (world == null) {
			clear();
			return;
		}
		clock++;
		for (Trail t : TRAILS.values()) t.live = false;

		// 원격 도구
		for (Entity e : world.getEntities()) {
			if (e instanceof TelekineticToolEntity tool && !tool.getStack().isEmpty()) {
				Trail t = TRAILS.computeIfAbsent(e.getId(), Trail::new);
				t.live = true;
				t.width = 0.16f;
				t.life = 12;
				t.ownerId = tool.getOwnerId();
				if ((clock + e.getId()) % 3 == 0) spawnSpark(world, e, 0.25);
			}
		}

		// 붙잡힘 / 투척
		Iterator<Int2ObjectMap.Entry<Link>> it = LINKS.int2ObjectEntrySet().iterator();
		while (it.hasNext()) {
			Int2ObjectMap.Entry<Link> entry = it.next();
			Link l = entry.getValue();
			Entity e = world.getEntityById(entry.getIntKey());
			if (e == null || e.isRemoved()) {
				it.remove();
				continue;
			}
			if (l.state == TkNetworking.LINK_THROWN && --l.thrownTicks <= 0) {
				it.remove();
				continue;
			}
			Trail t = TRAILS.computeIfAbsent(e.getId(), Trail::new);
			t.live = true;
			t.width = MathHelper.clamp(e.getWidth() * 0.42f, 0.16f, 0.7f);
			t.life = l.state == TkNetworking.LINK_THROWN ? 18 : 11;
			t.ownerId = l.state == TkNetworking.LINK_HELD ? l.ownerId : -1;
			int every = l.state == TkNetworking.LINK_HELD ? 2 : 1;
			if ((clock + e.getId()) % every == 0) spawnSpark(world, e, e.getHeight() * 0.5);
		}

		// 좌표 기록 & 오래된 점 제거
		List<Integer> dead = new ArrayList<>();
		for (Trail t : TRAILS.values()) {
			Entity e = world.getEntityById(t.entityId);
			if (t.live && e != null) {
				Vec3d c = e.getPos().add(0, e.getHeight() * 0.5, 0);
				Point last = t.points.peekLast();
				if (last == null || last.pos.squaredDistanceTo(c) > 0.0004) {
					t.points.addLast(new Point(c, clock));
				}
			}
			while (!t.points.isEmpty() && clock - t.points.peekFirst().born > t.life) {
				t.points.removeFirst();
			}
			if (!t.live && t.points.isEmpty()) dead.add(t.entityId);
			if (t.points.size() > 64) t.points.removeFirst();
		}
		for (int id : dead) TRAILS.remove(id);
	}

	private static void spawnSpark(ClientWorld world, Entity e, double yOff) {
		Random r = world.getRandom();
		double s = Math.max(0.15, e.getWidth() * 0.5);
		world.addParticle(ModParticles.PSY_SPARK,
				e.getX() + (r.nextDouble() - 0.5) * s * 2,
				e.getY() + yOff + (r.nextDouble() - 0.5) * s * 2,
				e.getZ() + (r.nextDouble() - 0.5) * s * 2,
				(r.nextDouble() - 0.5) * 0.03, r.nextDouble() * 0.03, (r.nextDouble() - 0.5) * 0.03);
	}
}
