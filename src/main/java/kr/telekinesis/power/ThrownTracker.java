package kr.telekinesis.power;

import kr.telekinesis.network.TkNetworking;
import kr.telekinesis.registry.ModDamageTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 투척된 대상의 충돌 판정. 날아가는 동안 부딪힌 생물에게 속도 비례 데미지 + 넉백,
 * 던져진 생물이 벽에 처박히면 그 생물도 충격 데미지.
 */
public final class ThrownTracker {
	private static final int LIFETIME = 50;

	private static final class Thrown {
		final Entity entity;
		final UUID owner;
		final GrabKind kind;
		final double power;
		final Set<Integer> hit = new HashSet<>();
		int ticksLeft = LIFETIME;
		int age;
		int hitsGranted;
		double lastSpeed;

		Thrown(Entity entity, UUID owner, GrabKind kind, double power) {
			this.entity = entity;
			this.owner = owner;
			this.kind = kind;
			this.power = power;
			this.lastSpeed = entity.getVelocity().length();
		}
	}

	private static final List<Thrown> THROWN = new ArrayList<>();

	private ThrownTracker() {
	}

	public static void add(Entity e, ServerPlayerEntity owner, GrabKind kind, double power) {
		THROWN.removeIf(t -> t.entity == e);
		THROWN.add(new Thrown(e, owner.getUuid(), kind, power));
	}

	public static void clear() {
		THROWN.clear();
	}

	public static void tick(MinecraftServer server) {
		Iterator<Thrown> it = THROWN.iterator();
		while (it.hasNext()) {
			Thrown t = it.next();
			Entity e = t.entity;
			ServerPlayerEntity owner = server.getPlayerManager().getPlayer(t.owner);
			if (e.isRemoved() || !(e.getWorld() instanceof ServerWorld world)) {
				it.remove();
				continue;
			}
			t.age++;
			Vec3d v = e.getVelocity();
			double speed = v.length();

			// 날아가며 생물을 들이받음
			if (speed > 0.35) {
				Box sweep = e.getBoundingBox().expand(0.3).stretch(v);
				for (LivingEntity victim : world.getEntitiesByClass(LivingEntity.class, sweep, le ->
						le != e && le.isAlive() && !le.isSpectator() && !le.getUuid().equals(t.owner)
								&& !t.hit.contains(le.getId()))) {
					t.hit.add(victim.getId());
					float mass = t.kind == GrabKind.ITEM ? itemMass((ItemEntity) e) : 1.0f;
					float dmg = (float) ((2.0 + speed * 3.4) * t.power * t.kind.impactMul * mass);
					dmg = MathHelper.clamp(dmg, 1.0f, 22.0f);
					DamageSource src = ModDamageTypes.impact(world, e, owner);
					if (victim.damage(src, dmg)) {
						double kb = 0.35 + speed * 0.45;
						victim.takeKnockback(kb, -v.x, -v.z);
						victim.velocityModified = true;
					}
					impactFx(world, victim.getBoundingBox().getCenter(), speed);
					if (e instanceof LivingEntity thrownLiving) {
						thrownLiving.damage(ModDamageTypes.impact(world, victim, owner), dmg * 0.5f);
						e.setVelocity(v.multiply(0.35));
						e.velocityModified = true;
					} else {
						e.setVelocity(v.multiply(0.45));
						e.velocityModified = true;
					}
					if (owner != null && t.hitsGranted < TelekinesisBalance.XP_HIT_CAP_PER_THROW) {
						t.hitsGranted++;
						TelekinesisManager.grantXp(owner, TelekinesisBalance.XP_HIT);
					}
				}
			}

			// 던져진 생물이 벽에 처박힘
			if (e instanceof LivingEntity living && t.age > 1 && e.horizontalCollision && t.lastSpeed > 0.6) {
				float dmg = (float) MathHelper.clamp(t.lastSpeed * 4.0 * t.power, 2.0, 20.0);
				living.damage(ModDamageTypes.impact(world, null, owner), dmg);
				impactFx(world, living.getBoundingBox().getCenter(), t.lastSpeed);
				finish(e, owner, it);
				continue;
			}

			t.lastSpeed = speed;
			if (--t.ticksLeft <= 0 || (t.age > 4 && speed < 0.12)) {
				finish(e, owner, it);
			}
		}
	}

	private static float itemMass(ItemEntity item) {
		int count = item.getStack().getCount();
		return 0.45f + Math.min(count, 64) / 64f * 0.75f;
	}

	private static void impactFx(ServerWorld w, Vec3d pos, double speed) {
		w.spawnParticles(ParticleTypes.CRIT, pos.x, pos.y, pos.z, 10, 0.25, 0.25, 0.25, 0.3);
		PsyFx.sparks(w, pos, 14, 0.2, 0.25);
		PsyFx.sound(w, pos, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.0f, 0.8f);
		if (speed > 1.2) PsyFx.sound(w, pos, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.35f, 1.6f);
	}

	private static void finish(Entity e, ServerPlayerEntity owner, Iterator<Thrown> it) {
		it.remove();
		TkNetworking.sendLink(e, owner, TkNetworking.LINK_NONE);
	}
}
