package kr.relic.skill;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.ElderGuardianEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** 스킬이 노리는 대상 고르기 */
public final class Targets {
	private Targets() {
	}

	/**
	 * 적: 적대적인 몹, 나를 노리는 몹. (가축·주민·플레이어·내 펫은 아님)
	 * 궁극기·영역 효과처럼 저절로 맞는 기술에 쓴다.
	 */
	public static boolean isEnemy(Entity entity, ServerPlayerEntity player) {
		if (!(entity instanceof LivingEntity living) || !living.isAlive() || entity == player || entity.isTeammate(player)) {
			return false;
		}
		if (entity instanceof TameableEntity pet && player.getUuid().equals(pet.getOwnerUuid())) {
			return false;
		}
		if (entity instanceof PlayerEntity) {
			return false;
		}
		return entity instanceof Monster || entity instanceof MobEntity mob && mob.getTarget() == player;
	}

	/**
	 * 직접 휘두른 길에 있는 것 (대시·검기): 적 + 내가 노린 동물도 맞는다. 플레이어는 PvP 설정을 따른다.
	 */
	public static boolean isSwingTarget(Entity entity, ServerPlayerEntity player) {
		if (!(entity instanceof LivingEntity living) || !living.isAlive() || entity == player || entity.isTeammate(player)) {
			return false;
		}
		if (entity instanceof TameableEntity pet && player.getUuid().equals(pet.getOwnerUuid())) {
			return false;
		}
		if (entity instanceof PlayerEntity other) {
			return !other.isSpectator() && !other.isCreative() && player.shouldDamagePlayer(other);
		}
		return !(entity instanceof net.minecraft.entity.decoration.ArmorStandEntity);
	}

	/** 끌려가거나 멈추지 않는 보스급 */
	public static boolean isBoss(Entity entity) {
		return entity instanceof EnderDragonEntity || entity instanceof WitherEntity || entity instanceof WardenEntity
				|| entity instanceof ElderGuardianEntity;
	}

	public static List<LivingEntity> enemiesAround(ServerPlayerEntity player, Vec3d center, double radius) {
		ServerWorld world = player.getServerWorld();
		List<LivingEntity> list = new ArrayList<>(world.getEntitiesByClass(LivingEntity.class, new Box(center, center).expand(radius),
				e -> isEnemy(e, player) && e.getPos().squaredDistanceTo(center) <= radius * radius));
		list.sort(Comparator.comparingDouble(e -> e.getPos().squaredDistanceTo(center)));
		return list;
	}
}
