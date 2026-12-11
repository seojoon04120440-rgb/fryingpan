package kr.gravityvector.power;

import kr.gravityvector.gravity.Gravity;
import kr.gravityvector.gravity.GravityServer;
import kr.gravityvector.mixin.ServerPlayNetworkHandlerAccessor;
import kr.gravityvector.registry.ModDamageTypes;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ExplosiveProjectileEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 키 입력 → 중력 전환 / 벡터 반사 / 중력 특이점. 모두 서버 권한으로 처리한다.
 */
public final class AbilityManager {
	public static final byte ACTION_GRAVITY = 0;
	public static final byte ACTION_REFLECT = 1;
	public static final byte ACTION_SINGULARITY = 2;

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();

	static final class Session {
		int gravityCd, reflectCd, singularityCd;
		/** 남은 반사 틱 (0 = 꺼짐). */
		int reflectTicks;
		final Set<Integer> reflected = new HashSet<>();
		boolean charging;
		@Nullable Vec3d center;
		int charge;
	}

	private AbilityManager() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(AbilityManager::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SESSIONS.remove(handler.player.getUuid()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SESSIONS.clear());
	}

	private static Session session(ServerPlayerEntity p) {
		return SESSIONS.computeIfAbsent(p.getUuid(), k -> new Session());
	}

	// ================================================================ 입력

	public static void onAction(ServerPlayerEntity p, byte action, boolean pressed, boolean sneaking) {
		Session s = session(p);
		// 특이점 방출은 팔찌를 뺐어도 처리 (붙잡힌 몹이 공중에 남지 않게)
		if (action == ACTION_SINGULARITY && !pressed) {
			if (s.charging) burst(p, s);
			return;
		}
		if (!pressed || !p.isAlive() || p.isSpectator()) return;
		if (!BraceletHelper.hasBracelet(p)) {
			p.sendMessage(Text.translatable("message.gravityvector.no_bracelet").formatted(Formatting.GRAY), true);
			return;
		}
		switch (action) {
			case ACTION_GRAVITY -> gravityKey(p, s, sneaking);
			case ACTION_REFLECT -> startReflect(p, s);
			case ACTION_SINGULARITY -> startSingularity(p, s);
			default -> {
			}
		}
	}

	// ================================================================ 1. 중력 전환

	/**
	 * 바라보는 블록 면 쪽으로 중력을 돌린다 (그 면에 서게 됨). 허공을 보거나 웅크리고 누르면 원래(아래)로.
	 */
	private static void gravityKey(ServerPlayerEntity p, Session s, boolean sneaking) {
		if (s.gravityCd > 0) return;
		Direction target = Direction.DOWN;
		if (!sneaking) {
			BlockHitResult hit = raycast(p, GvBalance.GRAVITY_AIM_RANGE);
			if (hit.getType() == HitResult.Type.BLOCK) target = hit.getSide().getOpposite();
		}
		if (target == Gravity.of(p)) {
			if (target != Direction.DOWN) {
				GravityServer.setGravity(p, Direction.DOWN, true);
				s.gravityCd = GvBalance.GRAVITY_COOLDOWN;
			}
			return;
		}
		GravityServer.setGravity(p, target, true);
		s.gravityCd = GvBalance.GRAVITY_COOLDOWN;
	}

	private static BlockHitResult raycast(PlayerEntity p, double range) {
		Vec3d eye = p.getEyePos();
		Vec3d end = eye.add(p.getRotationVec(1f).multiply(range));
		return p.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, p));
	}

	// ================================================================ 2-a. 벡터 반사

	private static void startReflect(ServerPlayerEntity p, Session s) {
		if (s.reflectCd > 0 || s.reflectTicks > 0) return;
		s.reflectTicks = GvBalance.REFLECT_WINDOW;
		s.reflected.clear();
		s.reflectCd = GvBalance.REFLECT_COOLDOWN;
		ServerWorld w = p.getServerWorld();
		GvFx.reflectWave(w, p.getEyePos(), p.getRotationVec(1f), false);
		GvFx.sound(w, p.getEyePos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f, 1.6f);
		GvFx.sound(w, p.getEyePos(), SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.5f, 2.0f);
	}

	/**
	 * 반사 창이 열려 있는 동안 매 틱: 앞쪽 투사체를 시선 방향으로 꺾고, 다가오는 몬스터를 밀어낸다.
	 * 발동 후 {@link GvBalance#REFLECT_PERFECT} 틱 안에 잡으면 정타 (더 빠르고 강하게).
	 */
	private static void reflectTick(ServerPlayerEntity p, Session s) {
		ServerWorld w = p.getServerWorld();
		int elapsed = GvBalance.REFLECT_WINDOW - s.reflectTicks;
		boolean perfect = elapsed < GvBalance.REFLECT_PERFECT;
		Vec3d eye = p.getEyePos();
		Vec3d look = p.getRotationVec(1f);

		Box area = p.getBoundingBox().expand(GvBalance.REFLECT_RANGE);
		for (ProjectileEntity proj : w.getEntitiesByClass(ProjectileEntity.class, area, Entity::isAlive)) {
			if (s.reflected.contains(proj.getId()) || proj.getOwner() == p) continue;
			if (proj.getVelocity().lengthSquared() < 0.0025) continue; // 땅에 박힌 화살 등
			Vec3d to = proj.getPos().subtract(eye);
			double dist = to.length();
			if (dist > GvBalance.REFLECT_RANGE) continue;
			double dot = dist < 1.0e-3 ? 1 : to.multiply(1 / dist).dotProduct(look);
			if (dist > 1.8 && dot < 0.25) continue; // 앞쪽 원뿔 (아주 가까우면 방향 무관)
			reflectProjectile(w, p, proj, look, dist, dot, perfect);
			s.reflected.add(proj.getId());
		}

		for (MobEntity mob : w.getEntitiesByClass(MobEntity.class, p.getBoundingBox().expand(GvBalance.REFLECT_MOB_RANGE),
				m -> m.isAlive() && m instanceof Monster)) {
			if (s.reflected.contains(mob.getId())) continue;
			Vec3d to = mob.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length();
			if (dist > GvBalance.REFLECT_MOB_RANGE) continue;
			double dot = dist < 1.0e-3 ? 1 : to.multiply(1 / dist).dotProduct(look);
			if (dist > 2.0 && dot < 0.2) continue;
			pushMob(w, p, mob, to, perfect);
			s.reflected.add(mob.getId());
		}
	}

	private static void reflectProjectile(ServerWorld w, ServerPlayerEntity p, ProjectileEntity proj, Vec3d look,
										  double dist, double dot, boolean perfect) {
		double base = Math.max(proj.getVelocity().length(), 1.2);
		double speed = Math.min(GvBalance.REFLECT_MAX_SPEED,
				base * (perfect ? GvBalance.REFLECT_PERFECT_SPEED_MUL : GvBalance.REFLECT_SPEED_MUL));
		// 옆·뒤에 있던 것은 시선 앞으로 옮겨서 나를 맞히지 않게
		if (dot < 0.5) {
			Vec3d front = p.getEyePos().add(look.multiply(Math.max(1.3, Math.min(dist, 2.0))));
			proj.setPosition(front.x, front.y, front.z);
		}
		proj.setOwner(p);
		proj.setVelocity(look.x, look.y, look.z, (float) speed, 0f); // 속도 + 회전(화살 머리 방향)
		proj.velocityModified = true;

		if (proj instanceof PersistentProjectileEntity arrow) {
			arrow.setDamage(arrow.getDamage() * (perfect ? GvBalance.REFLECT_PERFECT_DAMAGE_MUL : GvBalance.REFLECT_DAMAGE_MUL));
			if (perfect) arrow.setCritical(true);
		}
		if (proj instanceof ExplosiveProjectileEntity fireball) {
			double acc = perfect ? 0.2 : 0.1;
			fireball.powerX = look.x * acc;
			fireball.powerY = look.y * acc;
			fireball.powerZ = look.z * acc;
		}

		Vec3d at = proj.getPos();
		GvFx.at(w, perfect ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK, at, perfect ? 14 : 7, 0.15, 0.15);
		GvFx.at(w, GvFx.CYAN, at, 6, 0.2, 0);
		if (perfect) {
			GvFx.reflectWave(w, p.getEyePos(), look, true);
			GvFx.sound(w, at, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, 1.3f);
			GvFx.sound(w, at, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 2.0f);
			p.sendMessage(Text.translatable("message.gravityvector.perfect").formatted(Formatting.AQUA, Formatting.BOLD), true);
		} else {
			GvFx.sound(w, at, SoundEvents.ITEM_SHIELD_BLOCK, 0.8f, 1.5f);
		}
	}

	private static void pushMob(ServerWorld w, ServerPlayerEntity p, MobEntity mob, Vec3d to, boolean perfect) {
		Vec3d flat = new Vec3d(to.x, 0, to.z);
		Vec3d dir = flat.lengthSquared() > 0.04 ? flat.normalize() : to.normalize();
		double force = perfect ? GvBalance.MOB_PERFECT_PUSH : GvBalance.MOB_PUSH;
		Vec3d push = dir.multiply(force).add(0, perfect ? 0.45 : 0.32, 0);
		mob.setVelocity(mob.getVelocity().multiply(0.2).add(push));
		mob.velocityModified = true;
		mob.getNavigation().stop();
		mob.damage(w.getDamageSources().playerAttack(p), perfect ? 4f : 1.5f);
		Vec3d c = mob.getBoundingBox().getCenter();
		GvFx.at(w, ParticleTypes.SWEEP_ATTACK, c, 1, 0, 0);
		GvFx.at(w, GvFx.CYAN, c, 8, 0.3, 0);
		GvFx.sound(w, c, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.9f, perfect ? 0.8f : 1.1f);
	}

	// ================================================================ 2-b. 중력 특이점

	private static void startSingularity(ServerPlayerEntity p, Session s) {
		if (s.charging || s.singularityCd > 0) return;
		s.charging = true;
		s.charge = 0;
		s.center = aimPoint(p);
		ServerWorld w = p.getServerWorld();
		GvFx.sound(w, s.center, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.0f, 1.6f);
		GvFx.sound(w, s.center, SoundEvents.BLOCK_PORTAL_TRIGGER, 0.25f, 2.0f);
		GvFx.at(w, ParticleTypes.REVERSE_PORTAL, s.center, 40, 1.2, 0.05);
	}

	/** 조준 좌표: 블록에 닿으면 그 앞, 허공이면 14블록 앞. */
	private static Vec3d aimPoint(ServerPlayerEntity p) {
		Vec3d eye = p.getEyePos();
		Vec3d look = p.getRotationVec(1f);
		BlockHitResult hit = raycast(p, GvBalance.SINGULARITY_AIM_RANGE);
		if (hit.getType() == HitResult.Type.BLOCK) {
			Vec3d back = hit.getPos().subtract(look.multiply(1.5));
			return back.squaredDistanceTo(eye) < 4 ? eye.add(look.multiply(2)) : back;
		}
		return eye.add(look.multiply(14));
	}

	/** 특이점에 끌려갈 수 있는 대상. */
	private static boolean pullable(ServerPlayerEntity owner, Entity e) {
		if (e == owner || !e.isAlive() || e.isSpectator()) return false;
		if (e instanceof PlayerEntity pl && (pl.isCreative() || !owner.shouldDamagePlayer(pl))) return false;
		if (e instanceof EnderDragonEntity || e instanceof WitherEntity) return false;
		return e instanceof LivingEntity || e instanceof ItemEntity || e instanceof ProjectileEntity
				|| e instanceof ExperienceOrbEntity || e instanceof FallingBlockEntity || e instanceof TntEntity;
	}

	/** 수축 단계: 중심으로 끌어당기며 소용돌이. */
	private static void contractTick(ServerPlayerEntity p, Session s) {
		ServerWorld w = p.getServerWorld();
		Vec3d center = s.center;
		if (center == null) return;
		float frac = Math.min(1f, s.charge / (float) GvBalance.SINGULARITY_FULL_CHARGE);
		double r = GvBalance.singularityRadius(frac);

		for (Entity e : w.getOtherEntities(p, Box.of(center, r * 2, r * 2, r * 2), e -> pullable(p, e))) {
			Vec3d c = e.getBoundingBox().getCenter();
			Vec3d d = center.subtract(c);
			double dist = d.length();
			if (dist > r) continue;
			Vec3d n = dist < 1.0e-3 ? Vec3d.ZERO : d.multiply(1 / dist);
			double strength = (0.07 + 0.11 * frac) * (1.25 - dist / r);
			Vec3d swirlAxis = n.crossProduct(new Vec3d(0, 1, 0));
			Vec3d swirl = swirlAxis.lengthSquared() < 1.0e-4 ? Vec3d.ZERO : swirlAxis.normalize().multiply(strength * 0.55);
			Vec3d v = e.getVelocity();
			if (dist < 1.0) {
				v = v.multiply(0.45).add(n.multiply(strength * 0.4)); // 핵에 붙잡아 둔다
			} else {
				v = v.multiply(0.88).add(n.multiply(strength)).add(swirl);
			}
			if (!e.hasNoGravity() && !(e instanceof ProjectileEntity)) v = v.add(0, 0.07, 0); // 바닐라 중력 상쇄
			double max = 1.1;
			if (v.lengthSquared() > max * max) v = v.normalize().multiply(max);
			e.setVelocity(v);
			e.velocityModified = true;
			e.fallDistance = 0;
			if (e instanceof MobEntity mob) mob.getNavigation().stop();
			if (e instanceof ServerPlayerEntity sp) {
				((ServerPlayNetworkHandlerAccessor) sp.networkHandler).gravityvector$setFloatingTicks(0);
			}
		}

		// 이펙트: 안쪽으로 감기는 나선 + 검은 핵
		int age = s.charge;
		for (int i = 0; i < 6; i++) {
			double t = age * 0.35 + i * MathHelper.TAU / 6;
			double rr = r * (1 - ((age * 0.04 + i / 6.0) % 1.0));
			Vec3d pt = center.add(Math.cos(t) * rr, Math.sin(t * 0.7) * rr * 0.35, Math.sin(t) * rr);
			Vec3d in = center.subtract(pt).normalize();
			w.spawnParticles(ParticleTypes.REVERSE_PORTAL, pt.x, pt.y, pt.z, 0, in.x, in.y, in.z, 0.35);
		}
		GvFx.at(w, GvFx.VOID, center, 3 + (int) (frac * 4), 0.12 + frac * 0.15, 0);
		if (age % 2 == 0) GvFx.at(w, ParticleTypes.SQUID_INK, center, 1, 0.05, 0.01);
		if (age % 5 == 0) GvFx.at(w, GvFx.CYAN, center, 6, r * 0.5, 0);
		if (age % 16 == 0) GvFx.sound(w, center, SoundEvents.BLOCK_BEACON_AMBIENT, 1.0f, 0.5f + frac);
		if (s.charge == GvBalance.SINGULARITY_FULL_CHARGE) {
			GvFx.sound(w, center, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.0f, 0.6f);
			p.sendMessage(Text.translatable("message.gravityvector.full_charge").formatted(Formatting.DARK_AQUA), true);
		}
	}

	/** 방출 단계: 중심에서 바깥으로 방사형으로 튕겨내며 충격 피해. */
	private static void burst(ServerPlayerEntity p, Session s) {
		s.charging = false;
		s.singularityCd = GvBalance.SINGULARITY_COOLDOWN;
		Vec3d center = s.center;
		s.center = null;
		if (center == null) return;
		ServerWorld w = p.getServerWorld();
		float frac = Math.min(1f, s.charge / (float) GvBalance.SINGULARITY_FULL_CHARGE);
		double r = GvBalance.singularityRadius(frac);

		for (Entity e : w.getOtherEntities(p, Box.of(center, r * 2, r * 2, r * 2), e -> pullable(p, e))) {
			Vec3d c = e.getBoundingBox().getCenter();
			Vec3d d = c.subtract(center);
			double dist = d.length();
			if (dist > r) continue;
			Vec3d dir = dist < 0.3 ? new Vec3d(0, 1, 0) : d.multiply(1 / dist);
			double falloff = MathHelper.clamp(1.0 - dist / (r * 1.1), 0.25, 1.0);
			double power = (0.9 + 1.8 * frac) * falloff;
			Vec3d v = dir.multiply(power).add(0, 0.25 + 0.2 * frac, 0);
			e.setVelocity(v);
			e.velocityModified = true;
			if (e instanceof LivingEntity le) {
				float dmg = (float) ((GvBalance.BURST_MIN_DAMAGE
						+ (GvBalance.BURST_MAX_DAMAGE - GvBalance.BURST_MIN_DAMAGE) * frac) * falloff);
				le.damage(ModDamageTypes.burst(w, p), dmg);
			}
		}

		GvFx.at(w, ParticleTypes.SONIC_BOOM, center, 1, 0, 0);
		GvFx.at(w, frac > 0.6f ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, center, frac > 0.6f ? 1 : 3, 0.4, 0);
		GvFx.at(w, ParticleTypes.END_ROD, center, 30 + (int) (40 * frac), 0.2, 0.35 + 0.4 * frac);
		GvFx.at(w, GvFx.CYAN, center, 40, r * 0.4, 0);
		GvFx.sound(w, center, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1.2f, 1.3f - 0.4f * frac);
		GvFx.sound(w, center, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.0f, 0.6f);
	}

	// ================================================================ 틱

	private static void tick(MinecraftServer server) {
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			Session s = SESSIONS.get(p.getUuid());
			if (s == null) continue;
			if (s.gravityCd > 0) s.gravityCd--;
			if (s.reflectCd > 0) s.reflectCd--;
			if (s.singularityCd > 0) s.singularityCd--;

			if (s.reflectTicks > 0) {
				if (p.isAlive()) reflectTick(p, s);
				s.reflectTicks--;
			}
			if (s.charging) {
				if (!p.isAlive() || s.center == null
						|| s.center.squaredDistanceTo(p.getPos()) > 64 * 64) {
					burst(p, s);
				} else {
					s.charge++;
					contractTick(p, s);
					if (s.charge >= GvBalance.SINGULARITY_MAX_HOLD) burst(p, s);
				}
			}
		}
	}

	/** 클라이언트 HUD 용 (지금은 서버에서만 씀). */
	public static boolean isCharging(ServerPlayerEntity p) {
		Session s = SESSIONS.get(p.getUuid());
		return s != null && s.charging;
	}
}
