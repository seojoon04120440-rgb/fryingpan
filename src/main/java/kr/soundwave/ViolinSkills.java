package kr.soundwave;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import kr.soundwave.party.Party;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 콘서트 바이올린: 중·장거리 정밀 딜러. 턱과 어깨 사이에 바이올린을 끼우고 활을 현 위에서 앞뒤로 긋는다.
 * 좌클릭 스피카토(앞으로 곧고 빠른 하얀 음파 구슬탄, 공명 스택), 우클릭 탭 피치카토(앞 근~중거리 하얀 고리 음파 폭발,
 * 넉백 + 파티원 즉시 회복), 우클릭 홀드 레가토 크레셴도(에너지를 모은다) → 떼면 앞으로 곧게 적을 꿰뚫는 하얀 선율 파동,
 * [H] 파가니니 카덴차 (ViolinSolo). 효과는 순백 구슬과 하얀 고리뿐이다.
 */
public final class ViolinSkills {
	public static final class State {
		public int note;
		int lastNote = -10000;
		int pizzReady;
		int releaseReady;
		public int charge;
		int soloReady;
		int stageReady;
		int soloStart = -1;
	}

	/** 날아가는 하얀 음파 구슬 (homing 이 있으면 그 적을 따라 휜다, chain 이 남았으면 터질 때 옆 적에게 옮겨 붙는다) */
	static final class Orb {
		final ServerWorld world;
		final PlayerEntity owner;
		Vec3d pos;
		Vec3d step;
		final int range;
		final double radius;
		final float damage;
		final int stacks;
		final boolean power;
		LivingEntity homing;
		int chain;
		float turn = 0.35F;
		final Set<LivingEntity> spent = new HashSet<>();
		int age;
		WaveFx.Fx fx;
		LivingEntity aim;

		Orb(ServerWorld world, PlayerEntity owner, Vec3d pos, Vec3d step, int range, double radius, float damage,
				int stacks, boolean power) {
			this.world = world;
			this.owner = owner;
			this.pos = pos;
			this.step = step;
			this.range = range;
			this.radius = radius;
			this.damage = damage;
			this.stacks = stacks;
			this.power = power;
		}
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Orb> ORBS = new ArrayList<>();
	/** 한 번에 날아다닐 수 있는 구슬 수 (솔로가 여럿 겹쳐도 서버가 버티게) */
	private static final int MAX_ORBS = 160;

	private ViolinSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ViolinSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.clear();
			ORBS.clear();
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
	}

	public static State state(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	public static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && player.getMainHandStack().isOf(SoundwaveMod.CONCERT_VIOLIN);
	}

	public static boolean performing(PlayerEntity player) {
		return holding(player) && DistortionGuitarItem.performance(player.getMainHandStack());
	}

	private static void tick(MinecraftServer server) {
		for (Orb orb : List.copyOf(ORBS)) {
			fly(orb);
		}
	}

	/** [J] 공연 모드 ↔ 전투 모드 */
	public static boolean toggleMode(ServerWorld world, PlayerEntity player) {
		if (!holding(player)) {
			return false;
		}
		if (ViolinSolo.playing(player)) {
			player.sendMessage(Text.translatable("message.soundwave.mode_locked").formatted(Formatting.GRAY), true);
			return false;
		}
		boolean on = !DistortionGuitarItem.performance(player.getMainHandStack());
		DistortionGuitarItem.setPerformance(player.getMainHandStack(), on);
		player.sendMessage(Text.translatable(on ? "message.soundwave.performance" : "message.soundwave.battle")
				.formatted(on ? Formatting.AQUA : Formatting.RED), true);
		play(world, player, ViolinSounds.SPICCATO[on ? 3 : 0], 1.0F, 1.0F);
		sync(player);
		return true;
	}

	/** 공연 모드: 발밑 하얀 고리와 음표만 */
	static void stage(ServerWorld world, PlayerEntity player, float size) {
		Vec3d at = player.getPos().add(0.0, 0.12, 0.0);
		WaveFx.ring(world, at, 0.6F, size * 1.4F, 9, new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 1.2, at.z, (int) (2 + size * 2), 0.6, 0.3, 0.6, 0.03);
		world.spawnParticles(ParticleTypes.NOTE, at.x, at.y + 2.3, at.z, 1, 0.4, 0.2, 0.4, world.random.nextDouble());
	}

	/** 활과 현이 닿는 곳 (가슴 앞 조금 왼쪽) */
	static Vec3d bowPoint(PlayerEntity player) {
		return Inspect.around(player, 0.2, 1.3, 0.45);
	}

	// ------------------------------------------------------------------ 좌클릭

	/** 좌클릭: 스피카토 D5→F#5→A5→D6. 앞으로 곧고 빠르게 날아가는 하얀 구슬탄, 4번째 음은 강화탄 (크게 터지고 공명 2겹). */
	public static boolean spiccato(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || player.isUsingItem() || now - s.lastNote < ViolinConfig.SPICCATO_INTERVAL) {
			return false;
		}
		if (now - s.lastNote > ViolinConfig.SPICCATO_KEEP) {
			s.note = 0;
		}
		Inspect.cancel(player);
		s.lastNote = now;
		int i = s.note;
		s.note = (i + 1) % ViolinSounds.SPICCATO.length;
		boolean accent = i == ViolinSounds.SPICCATO.length - 1;
		play(world, player, ViolinSounds.SPICCATO[i], accent ? 1.9F : 1.5F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.VIOLIN_SPICCATO + i);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			Vec3d at = bowPoint(player);
			world.spawnParticles(ParticleTypes.NOTE, at.x, at.y + 0.4, at.z, 1, 0.1, 0.1, 0.1, i / 4.0);
			if (accent) {
				stage(world, player, 2.0F);
			}
			sync(player);
			return true;
		}
		shoot(world, player, player.getRotationVec(1.0F), ViolinConfig.SPICCATO_SPEED, ViolinConfig.SPICCATO_RANGE,
				accent ? ViolinConfig.ACCENT_RADIUS : ViolinConfig.SPICCATO_RADIUS,
				accent ? ViolinConfig.ACCENT_DAMAGE : ViolinConfig.SPICCATO_DAMAGE, accent ? 2 : 1, accent);
		sync(player);
		return true;
	}

	// ------------------------------------------------------------------ 우클릭

	/** 우클릭 탭: 피치카토. 앞 근~중거리에 하얀 고리 음파가 터져 적을 밀어내고, 들은 파티원은 바로 크게 회복된다. */
	public static boolean pizzicato(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || now < s.pizzReady) {
			return false;
		}
		s.pizzReady = now + ViolinConfig.PIZZ_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, ViolinSounds.PIZZICATO, 2.0F, 1.0F);
		Instruments.heal(world, player, ViolinConfig.HEAL_PIZZ, true);
		GuitarSkills.anim(player, GuitarAnim.VIOLIN_PIZZ);
		Vec3d at = GuitarSkills.aimPoint(world, player, ViolinConfig.PIZZ_AHEAD);
		Vec3d look = player.getRotationVec(1.0F);
		float size = (float) ViolinConfig.PIZZ_RADIUS * 2.0F;
		WaveFx.ring(world, at, 0.5F, size * 1.2F, 9, facing(look));
		WaveFx.ring(world, at, 0.4F, size * 0.8F, 7, facing(look));
		WaveFx.ring(world, at.add(0.0, -0.6, 0.0), 0.5F, size * 1.1F, 10, new Quaternionf());
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			world.spawnParticles(ParticleTypes.NOTE, at.x, at.y + 0.5, at.z, 3, 0.6, 0.3, 0.6, world.random.nextDouble());
			sync(player);
			return true;
		}
		WaveFx.burst(world, at, ViolinConfig.PIZZ_RADIUS * 0.5, 3, false);
		Vec3d from = player.getPos();
		for (LivingEntity target : GuitarSkills.targets(world, player, at, ViolinConfig.PIZZ_RADIUS,
				GuitarSkills.aimed(world, player, ViolinConfig.PIZZ_AHEAD + ViolinConfig.PIZZ_RADIUS))) {
			if (strike(world, player, target, ViolinConfig.PIZZ_DAMAGE, 1)) {
				GuitarSkills.push(target, from, ViolinConfig.PIZZ_KNOCKBACK);
				target.addVelocity(0.0, 0.3, 0.0);
				target.velocityModified = true;
			}
		}
		sync(player);
		return true;
	}

	/** 우클릭을 누르고 있는 동안: 레가토 크레셴도. 활을 길게 그으며 에너지를 모은다 (가슴 앞에 하얀 고리가 감긴다). */
	public static void legato(ServerWorld world, PlayerEntity player, int heldTicks) {
		if (!holding(player) || heldTicks < ViolinConfig.TAP_TICKS) {
			return;
		}
		int t = heldTicks - ViolinConfig.TAP_TICKS;
		State s = state(player);
		if (t == 0) {
			s.charge = 0;
			Inspect.cancel(player);
		}
		if (t % 60 == 0) {
			Instruments.hum(world, player, ViolinSounds.LEGATO_CHARGE, 1.4F, 1.0F, healOf(ViolinSounds.LEGATO_CHARGE));
		}
		if (t % ViolinConfig.CHARGE_INTERVAL != 0) {
			return;
		}
		if (s.charge < ViolinConfig.CHARGE_MAX) {
			s.charge++;
			sync(player);
		}
		Vec3d c = bowPoint(player);
		float k = s.charge / (float) ViolinConfig.CHARGE_MAX;
		WaveFx.ring(world, c, 1.6F + 1.4F * k, 0.3F, 6, facing(player.getRotationVec(1.0F)));
		world.spawnParticles(WaveFx.PALE, c.x, c.y, c.z, 2 + s.charge, 0.35, 0.3, 0.35, 0.0);
		if (s.charge == ViolinConfig.CHARGE_MAX && t % 12 == 0) {
			world.spawnParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0.04);
		}
	}

	/** 우클릭을 떼는 순간: 모은 에너지를 앞으로 곧게 적을 꿰뚫는 촘촘한 하얀 선율 파동으로 쏜다. */
	public static int release(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || now < s.releaseReady) {
			return 0;
		}
		s.releaseReady = now + ViolinConfig.RELEASE_COOLDOWN;
		Inspect.cancel(player);
		int charge = s.charge;
		s.charge = 0;
		play(world, player, ViolinSounds.LEGATO_RELEASE, 2.2F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.VIOLIN_RELEASE);
		double length = ViolinConfig.BEAM_LENGTH + charge * ViolinConfig.BEAM_LENGTH_PER;
		float damage = ViolinConfig.BEAM_DAMAGE + charge * ViolinConfig.BEAM_DAMAGE_PER;
		int hits = beam(world, player, player.getEyePos().add(0.0, -0.3, 0.0), player.getRotationVec(1.0F), length,
				ViolinConfig.BEAM_WIDTH, damage, charge >= ViolinConfig.CHARGE_MAX / 2 ? 2 : 1,
				DistortionGuitarItem.performance(player.getMainHandStack()), 0.0F);
		sync(player);
		return hits;
	}

	/**
	 * from 에서 dir 로 length 블록, 폭 width 의 선을 따라 하얀 고리를 촘촘히 늘어놓고 (가까운 고리부터 차례로 퍼진다)
	 * 그 선에 걸친 적을 모두 꿰뚫어 때린다. show 면 피해 없이 연출만. push 가 있으면 맞은 적을 선 방향으로 밀어낸다.
	 * (알토 색소폰의 오버블로우 웨이브도 이 선을 쓴다.)
	 */
	static int beam(ServerWorld world, PlayerEntity player, Vec3d from, Vec3d dir, double length, double width,
			float damage, int stacks, boolean show, float push) {
		Vec3d d = dir.normalize();
		Vec3d end = from.add(d.multiply(length));
		BlockHitResult wall = world.raycast(new RaycastContext(from, end, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, player));
		if (wall.getType() == HitResult.Type.BLOCK) {
			end = wall.getPos();
		}
		double reach = end.distanceTo(from);
		Quaternionf face = facing(d);
		int n = 0;
		for (double x = 1.0; x <= reach; x += 1.1, n++) {
			Vec3d at = from.add(d.multiply(x));
			float wave = 1.0F + 0.35F * (float) Math.sin(n * 1.3);
			WaveFx.ring(world, at, 0.3F, (float) width * 1.8F * wave, 5 + Math.min(10, n / 2), face);
			world.spawnParticles(WaveFx.PALE, at.x, at.y, at.z, 2, 0.15, 0.15, 0.15, 0.0);
		}
		world.spawnParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 10, 0.3, 0.3, 0.3, 0.06);
		if (show) {
			return 0;
		}
		WaveFx.burst(world, end, width, 3, false);
		Vec3d stop = end;
		Box box = new Box(from, stop).expand(width + 1.0);
		LivingEntity aim = GuitarSkills.aimed(world, player, reach);
		int hits = 0;
		for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, box,
				e -> GuitarSkills.isFoe(player, e) || (e == aim && e.isAlive()))) {
			if (target.getBoundingBox().expand(width * 0.5).raycast(from, stop).isPresent()
					&& strike(world, player, target, damage, stacks)) {
				hits++;
				if (push > 0.0F) {
					target.takeKnockback(push, -d.x, -d.z);
					target.addVelocity(0.0, 0.15, 0.0);
					target.velocityModified = true;
				}
				Vec3d c = target.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 4, 0.2, 0.3, 0.2, 0.05);
			}
		}
		return hits;
	}

	/** 고리(가로로 누운 모양)를 dir 을 바라보게 세운다 */
	static Quaternionf facing(Vec3d dir) {
		Vector3f d = new Vector3f((float) dir.x, (float) dir.y, (float) dir.z);
		if (d.lengthSquared() < 1.0E-6F) {
			return new Quaternionf();
		}
		return new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), d.normalize());
	}

	// ------------------------------------------------------------------ 구슬탄

	/** 시선 방향 dir 으로 곧게 날아가는 구슬 하나 */
	static Orb shoot(ServerWorld world, PlayerEntity player, Vec3d dir, double speed, int range, double radius,
			float damage, int stacks, boolean power) {
		Vec3d d = dir.normalize();
		Vec3d start = player.getEyePos().add(d.multiply(0.9)).add(0.0, -0.3, 0.0);
		Orb orb = launch(world, player, start, d.multiply(speed), range, radius, damage, stacks, power);
		if (orb != null) {
			orb.aim = GuitarSkills.aimed(world, player, speed * range);
			world.spawnParticles(ParticleTypes.END_ROD, start.x, start.y, start.z, power ? 6 : 3, 0.06, 0.06, 0.06, 0.05);
		}
		return orb;
	}

	static Orb launch(ServerWorld world, PlayerEntity player, Vec3d start, Vec3d step, int range, double radius,
			float damage, int stacks, boolean power) {
		if (ORBS.size() >= MAX_ORBS) {
			return null;
		}
		Orb orb = new Orb(world, player, start, step, range, radius, damage, stacks, power);
		orb.fx = WaveFx.bolt(world, start, range + 2);
		ORBS.add(orb);
		return orb;
	}

	private static void fly(Orb orb) {
		orb.age++;
		if (orb.homing != null) {
			if (!orb.homing.isAlive() || orb.homing.getWorld() != orb.world) {
				orb.homing = null;
			} else {
				double speed = orb.step.length();
				Vec3d want = orb.homing.getBoundingBox().getCenter().subtract(orb.pos).normalize();
				Vec3d now = orb.step.normalize();
				orb.step = now.add(want.subtract(now).multiply(orb.turn)).normalize().multiply(speed);
			}
		}
		Vec3d from = orb.pos;
		Vec3d to = from.add(orb.step);
		BlockHitResult wall = orb.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, orb.owner));
		if (wall.getType() == HitResult.Type.BLOCK) {
			to = wall.getPos();
		}
		LivingEntity struck = firstAlong(orb, from, to);
		if (struck != null) {
			explode(orb, struck.getBoundingBox().getCenter(), struck);
			return;
		}
		orb.pos = to;
		if (orb.fx != null) {
			orb.fx.pos = to;
		}
		orb.world.spawnParticles(WaveFx.PALE, to.x, to.y, to.z, orb.power ? 2 : 1, 0.04, 0.04, 0.04, 0.0);
		if (wall.getType() == HitResult.Type.BLOCK || orb.age >= orb.range || !orb.owner.isAlive()) {
			explode(orb, to, null);
		}
	}

	private static void explode(Orb orb, Vec3d at, LivingEntity direct) {
		ORBS.remove(orb);
		if (orb.fx != null) {
			orb.fx.kill();
		}
		WaveFx.burst(orb.world, at, orb.radius * (orb.power ? 0.8 : 0.6), orb.power ? 4 : 3, orb.power);
		List<LivingEntity> hit = GuitarSkills.targets(orb.world, orb.owner, at, orb.radius, direct != null ? direct : orb.aim);
		for (LivingEntity target : hit) {
			strike(orb.world, orb.owner, target, orb.damage * (target == direct || orb.power ? 1.0F : 0.6F), orb.stacks);
		}
		if (orb.chain > 0 && orb.owner.isAlive()) { // 연쇄: 아직 안 맞은 가장 가까운 적에게 작은 구슬이 옮겨 붙는다
			orb.spent.addAll(hit);
			LivingEntity next = GuitarSkills.targets(orb.world, orb.owner, at, ViolinConfig.SOLO_CHAIN_RANGE).stream()
					.filter(e -> !orb.spent.contains(e))
					.min(Comparator.comparingDouble(e -> e.squaredDistanceTo(at))).orElse(null);
			if (next != null) {
				Vec3d dir = next.getBoundingBox().getCenter().subtract(at).normalize();
				Orb hop = launch(orb.world, orb.owner, at, dir.multiply(1.2), 8, 1.4, ViolinConfig.SOLO_CHAIN_DAMAGE, 1, false);
				if (hop != null) {
					hop.homing = next;
					hop.turn = 0.6F;
					hop.chain = orb.chain - 1;
					hop.spent.addAll(orb.spent);
				}
			}
		}
	}

	private static LivingEntity firstAlong(Orb orb, Vec3d from, Vec3d to) {
		Box box = new Box(from, to).expand(0.6);
		return orb.world.getEntitiesByClass(LivingEntity.class, box,
						e -> !orb.spent.contains(e) && (GuitarSkills.isFoe(orb.owner, e) || (e == orb.aim && e.isAlive())))
				.stream()
				.filter(e -> e.getBoundingBox().expand(0.3).raycast(from, to).isPresent())
				.min(Comparator.comparingDouble(e -> e.squaredDistanceTo(from))).orElse(null);
	}

	// ------------------------------------------------------------------ 공통

	/** 바이올린으로 때린다: 맞으면 공명 스택 (일렉기타·베이스가 터뜨린다) */
	static boolean strike(ServerWorld world, PlayerEntity owner, LivingEntity target, float amount, int stacks) {
		if (!GuitarSkills.hit(world, owner, target, GuitarSkills.SONIC, amount)) {
			return false;
		}
		if (stacks > 0) {
			Resonance.add(target, stacks);
		}
		return true;
	}

	static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		Instruments.play(world, player, sound, volume, pitch, healOf(sound));
	}

	static float healOf(SoundEvent sound) {
		if (sound == ViolinSounds.LEGATO_CHARGE) {
			return ViolinConfig.HEAL_CHARGE;
		}
		if (sound == ViolinSounds.LEGATO_RELEASE || sound == ViolinSounds.TUNE) {
			return ViolinConfig.HEAL_BIG;
		}
		if (sound == ViolinSounds.SOLO || sound == ViolinSounds.PIZZICATO) {
			return 0.0F; // 피치카토는 따로 크게, 솔로는 마디마다
		}
		return ViolinConfig.HEAL_NOTE;
	}

	/** 화면 표시 갱신 (flags 64 = 바이올린) */
	static void sync(PlayerEntity player) {
		if (!(player instanceof ServerPlayerEntity self) || !ServerPlayNetworking.canSend(self, GuitarStatePayload.ID)) {
			return;
		}
		State s = state(player);
		int now = GuitarSkills.now(self.getServerWorld());
		boolean flowing = now - s.lastNote <= ViolinConfig.SPICCATO_KEEP;
		int playing = s.soloStart < 0 ? 0 : Math.max(0, ViolinConfig.SOLO_TICKS - (now - s.soloStart));
		ServerPlayNetworking.send(self, new GuitarStatePayload(flowing ? s.note : 0, s.charge,
				(performing(player) ? 2 : 0) | 64, Math.max(0, s.pizzReady - now),
				Math.max(0, soloReady(player, performing(player)) - now), playing));
	}

	static void startSolo(PlayerEntity player, int now, boolean performance) {
		State s = state(player);
		s.soloStart = now;
		s.stageReady = now + ViolinConfig.SOLO_TICKS;
		s.soloReady = performance ? Math.max(s.soloReady, now + ViolinConfig.SOLO_TICKS) : now + ViolinConfig.SOLO_COOLDOWN;
	}

	static void endSolo(PlayerEntity player) {
		state(player).soloStart = -1;
	}

	static int soloReady(PlayerEntity player, boolean performance) {
		State s = state(player);
		return performance ? s.stageReady : s.soloReady;
	}

	/** 들은 파티원 목록 (솔로 버프용) */
	static List<PlayerEntity> listeners(PlayerEntity player) {
		List<PlayerEntity> list = new ArrayList<>(Party.nearbyAllies(player, Instruments.HEAR_RANGE));
		list.add(player);
		return list;
	}

	/** 남아 있는 구슬 수 (점검용) */
	public static int orbs() {
		return ORBS.size();
	}

	public static void clear() {
		ORBS.forEach(orb -> {
			if (orb.fx != null) {
				orb.fx.kill();
			}
		});
		ORBS.clear();
	}
}
