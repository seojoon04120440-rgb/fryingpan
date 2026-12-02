package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * 화구의 과열 표식. 중첩만큼 타들어 가고 방어력이 약해지며, 가득 차면 열기가 폭발한다.
 * 폭발은 피해를 주던 중이 아니라 틱이 끝날 때 처리한다.
 */
public final class WokHeat {
	private static final Identifier SOFT = FryingPanMod.id("wok_heat_armor");
	private static final ParticleEffect EMBER = new DustParticleEffect(0xFF8A10, 1.2F);

	private static final class Mark {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int marks;
		int expires;
		int burnAt;
		int lockedUntil;
		boolean bursting;
	}

	private static final Map<UUID, Mark> MARKS = new HashMap<>();

	private WokHeat() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WokHeat::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			MARKS.values().forEach(mark -> soften(mark.target, 0));
			MARKS.clear();
		});
	}

	public static int marks(LivingEntity target) {
		Mark mark = MARKS.get(target.getUuid());
		return mark != null && mark.target == target ? mark.marks : 0;
	}

	static void add(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int amount) {
		if (!target.isAlive()) {
			return;
		}
		int now = world.getServer().getTicks();
		Mark mark = MARKS.get(target.getUuid());
		if (mark == null || mark.target != target) {
			mark = new Mark();
			mark.target = target;
			MARKS.put(target.getUuid(), mark);
		}
		if (now < mark.lockedUntil || mark.bursting) {
			return;
		}
		if (mark.marks == 0) {
			mark.burnAt = now + WokConfig.MARK_BURN_INTERVAL;
		}
		mark.owner = owner;
		mark.stack = stack;
		mark.marks = Math.min(WokConfig.MAX_MARKS, mark.marks + amount);
		mark.expires = now + WokConfig.MARK_TICKS
				+ WokConfig.BLUE_FLAME_TICKS * KitchenEnchants.level(stack, KitchenEnchants.BLUE_FLAME);
		mark.bursting = mark.marks >= WokConfig.MAX_MARKS;
		soften(target, mark.marks);
	}

	/** 중첩만큼 방어력을 낮춘다. */
	private static void soften(LivingEntity target, int marks) {
		EntityAttributeInstance armor = target.getAttributeInstance(EntityAttributes.ARMOR);
		if (armor == null) {
			return;
		}
		armor.removeModifier(SOFT);
		if (marks > 0) {
			armor.addTemporaryModifier(new EntityAttributeModifier(SOFT, -WokConfig.ARMOR_PER_MARK * marks,
					EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void explode(ServerWorld world, Mark mark) {
		PlayerEntity owner = mark.owner;
		LivingEntity target = mark.target;
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 40, 0.5, 0.5, 0.5, 0.18);
		world.spawnParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 12, 0.4, 0.4, 0.4, 0.0);
		ShearSkills.play(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.7F, 1.4F);
		List<LivingEntity> around = new ArrayList<>(Targets.find(world, owner,
				new Box(at, at).expand(WokConfig.BURST_RADIUS + 1.5), false));
		if (WokSkills.burn(world, owner, mark.stack, target, WokSkills.FLAME, WokConfig.BURST_DAMAGE)
				&& target.isAlive()) {
			target.setOnFireFor(WokConfig.SPRAY_BURN_SECONDS);
			Stuns.stunOnLanding(world, target, 1, WokConfig.BURST_STUN);
		}
		for (LivingEntity other : around) {
			Vec3d to = other.getBoundingBox().getCenter();
			if (other == target || to.distanceTo(at) > WokConfig.BURST_RADIUS + other.getWidth() / 2.0
					|| !ShearSkills.mayHit(owner, other) || !target.canSee(other)) { // 벽 너머는 안 맞는다.
				continue;
			}
			if (WokSkills.burn(world, owner, mark.stack, other, WokSkills.FLAME, WokConfig.BURST_SPLASH)
					&& other.isAlive()) {
				other.setOnFireFor(WokConfig.SPRAY_BURN_SECONDS);
				Vec3d away = to.subtract(at);
				Strikes.knockback(world, owner, mark.stack, other, WokConfig.BURST_KNOCKBACK, away.x, away.z);
			}
		}
		HitFeel.shake(owner, 0.9F);
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		// 터지면서 새 표식이 생길 수 있으므로 지금 터질 것만 먼저 꺼낸다.
		List<Mark> bursts = new ArrayList<>();
		for (Mark mark : List.copyOf(MARKS.values())) {
			LivingEntity target = mark.target;
			if (target.isRemoved() || !target.isAlive() || now >= mark.expires && now >= mark.lockedUntil) {
				soften(target, 0);
				MARKS.remove(target.getUuid(), mark);
				continue;
			}
			if (mark.bursting) {
				mark.bursting = false;
				mark.marks = 0;
				mark.lockedUntil = now + WokConfig.BURST_LOCK;
				mark.expires = mark.lockedUntil;
				soften(target, 0);
				bursts.add(mark);
				continue;
			}
			if (mark.marks == 0 || !(target.getWorld() instanceof ServerWorld world)) {
				continue;
			}
			if (now % 5 == 0) {
				world.spawnParticles(EMBER, target.getX(), target.getY() + target.getHeight() + 0.25, target.getZ(),
						mark.marks, 0.25, 0.05, 0.25, 0.0);
			}
			if (now >= mark.burnAt) {
				mark.burnAt = now + WokConfig.MARK_BURN_INTERVAL;
				if (mark.owner.isAlive() && mark.owner.getWorld() == world) {
					int regen = target.timeUntilRegen; // 타는 피해가 다른 공격을 막지 않게
					WokSkills.burn(world, mark.owner, mark.stack, target, WokSkills.FLAME,
							WokConfig.MARK_BURN_DAMAGE * mark.marks);
					target.timeUntilRegen = regen;
				}
			}
		}
		for (Mark mark : bursts) {
			if (mark.target.isAlive() && mark.owner.getWorld() == mark.target.getWorld()
					&& mark.target.getWorld() instanceof ServerWorld world) {
				explode(world, mark);
			}
		}
	}
}
