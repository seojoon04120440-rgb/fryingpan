package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Tameable;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;

final class Targets {
	private Targets() {
	}

	/** area 안에서 때려도 되는 대상만 고른다. (자신, 아군, 내 펫, 갑옷 거치대는 제외. needSight 면 벽 뒤도 제외) */
	static List<LivingEntity> find(ServerWorld world, PlayerEntity attacker, Box area, boolean needSight) {
		return world.getEntitiesByClass(LivingEntity.class, area, target ->
				target != attacker
						&& target.isAlive()
						&& !target.isSpectator()
						&& !(target instanceof ArmorStandEntity)
						&& !attacker.isTeammate(target)
						&& !(target instanceof Tameable pet && attacker.getUuid().equals(pet.getOwnerUuid()))
						&& (!needSight || attacker.canSee(target)));
	}
}
