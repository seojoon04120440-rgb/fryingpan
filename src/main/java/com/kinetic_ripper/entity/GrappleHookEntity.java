package com.kinetic_ripper.entity;

import com.kinetic_ripper.RipperConfig;
import com.kinetic_ripper.combat.RipperCombat;
import com.kinetic_ripper.item.KineticRipperItem;
import com.kinetic_ripper.registry.ModEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** 손목에서 나가는 와이어 훅. 끌려가는 움직임은 주인의 클라이언트가 계산하고, 여기서는 고정 지점만 관리한다. */
public class GrappleHookEntity extends ProjectileEntity {
	private static final TrackedData<Boolean> LATCHED = DataTracker.registerData(GrappleHookEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
	private static final TrackedData<Integer> TARGET = DataTracker.registerData(GrappleHookEntity.class, TrackedDataHandlerRegistry.INTEGER);

	private double travelled;
	private int latchedTicks;
	@Nullable
	private BlockPos anchorBlock;

	public GrappleHookEntity(EntityType<? extends GrappleHookEntity> type, World world) {
		super(type, world);
		this.noClip = true;
	}

	public GrappleHookEntity(ServerPlayerEntity owner, Vec3d direction) {
		this(ModEntities.GRAPPLE_HOOK, owner.getWorld());
		setOwner(owner);
		setPosition(owner.getEyePos().add(0, -0.2, 0).add(direction.multiply(0.4)));
		setVelocity(direction.multiply(RipperConfig.HOOK_SPEED));
	}

	@Override
	protected void initDataTracker() {
		this.dataTracker.startTracking(LATCHED, false);
		this.dataTracker.startTracking(TARGET, -1);
	}

	public boolean isLatched() {
		return this.dataTracker.get(LATCHED);
	}

	/** 걸린 몹. 블록에 걸렸으면 null. */
	@Nullable
	public Entity getHookedEntity() {
		int id = this.dataTracker.get(TARGET);
		return id < 0 ? null : getWorld().getEntityById(id);
	}

	public boolean isHookedToEntity() {
		return this.dataTracker.get(TARGET) >= 0;
	}

	@Override
	public void tick() {
		super.tick();
		if (getWorld().isClient) {
			clientTick();
			return;
		}
		if (!(getOwner() instanceof ServerPlayerEntity owner) || !owner.isAlive() || owner.isRemoved()
				|| owner.getWorld() != getWorld() || !KineticRipperItem.isHeld(owner)
				|| squaredDistanceTo(owner) > RipperConfig.HOOK_BREAK_RANGE * RipperConfig.HOOK_BREAK_RANGE) {
			discard();
			return;
		}
		if (isLatched()) {
			tickLatched(owner);
		} else {
			tickFlying(owner);
		}
	}

	private void clientTick() {
		Entity target = getHookedEntity();
		if (target != null) {
			setPosition(anchorOn(target));
		} else if (!isLatched()) {
			setPosition(getPos().add(getVelocity()));
		}
	}

	private void tickFlying(ServerPlayerEntity owner) {
		Vec3d from = getPos();
		Vec3d to = from.add(getVelocity());
		BlockHitResult block = getWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
		if (block.getType() != HitResult.Type.MISS) {
			to = block.getPos();
		}
		EntityHitResult entity = ProjectileUtil.getEntityCollision(getWorld(), this, from, to,
				getBoundingBox().stretch(getVelocity()).expand(1.0), e -> e instanceof LivingEntity living && RipperCombat.canHurt(owner, living));
		if (entity != null) {
			this.dataTracker.set(TARGET, entity.getEntity().getId());
			latch(owner, anchorOn(entity.getEntity()));
			return;
		}
		if (block.getType() != HitResult.Type.MISS) {
			this.anchorBlock = block.getBlockPos();
			// 벽에 파묻히지 않게 표면에서 조금 띄운다
			latch(owner, to.add(Vec3d.of(block.getSide().getVector()).multiply(0.06)));
			return;
		}
		setPosition(to);
		this.travelled += getVelocity().length();
		if (this.travelled > RipperConfig.HOOK_RANGE) {
			RipperCombat.onHookLost(owner, this);
		}
	}

	private void latch(ServerPlayerEntity owner, Vec3d pos) {
		setPosition(pos);
		setVelocity(Vec3d.ZERO);
		this.velocityDirty = true;
		this.dataTracker.set(LATCHED, true);
		RipperCombat.onHookLatched(owner, this);
	}

	private void tickLatched(ServerPlayerEntity owner) {
		this.latchedTicks++;
		boolean lost = this.latchedTicks > RipperConfig.HOOK_MAX_LATCH_TICKS;
		if (isHookedToEntity()) {
			Entity target = getHookedEntity();
			if (target == null || !target.isAlive()) {
				lost = true;
			} else {
				setPosition(anchorOn(target));
			}
		} else if (this.anchorBlock != null && getWorld().getBlockState(this.anchorBlock).getCollisionShape(getWorld(), this.anchorBlock).isEmpty()) {
			lost = true;
		}
		if (lost) {
			RipperCombat.onHookLost(owner, this);
		}
	}

	private static Vec3d anchorOn(Entity target) {
		return target.getPos().add(0, target.getHeight() * 0.6, 0);
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 128 * 128;
	}

	@Override
	public boolean canHit() {
		return false;
	}

	@Override
	public boolean canUsePortals() {
		return false;
	}
}
