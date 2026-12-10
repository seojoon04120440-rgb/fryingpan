package kr.relic.spawn;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import kr.relic.cutscene.DrawCutscene;
import kr.relic.registry.RelicSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 금 간 바위 거치대에 꽂힌 미지의 검 '???'.
 *
 * <p>상태(STATE): 0 대기(코어 깜빡임, 붉은 스파크, 부팅 대기음), 1 뽑히는 중(컷신), 2 뽑힘(빈 바위만 남음).
 * 모델·애니메이션은 GeckoLib: geo/entity/embedded_blade.geo.json, animations/entity/embedded_blade.animation.json
 * (애니메이션 이름 idle / struggle / drawn). 클라이언트 EmbeddedBladeRenderer 가 그린다.
 *
 * <p>주인(owner): 이 검을 받은 플레이어. 주인만 뽑을 수 있다 (친구는 각자 자기 검을 받는다).
 */
public class EmbeddedBladeEntity extends Entity implements GeoEntity {
	public static final int IDLE = 0;
	public static final int DRAWING = 1;
	public static final int DRAWN = 2;

	private static final TrackedData<Integer> STATE = DataTracker.registerData(EmbeddedBladeEntity.class,
			TrackedDataHandlerRegistry.INTEGER);

	private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation ANIM_STRUGGLE = RawAnimation.begin().thenPlayAndHold("struggle");
	private static final RawAnimation ANIM_DRAWN = RawAnimation.begin().thenLoop("drawn");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	@Nullable
	private UUID owner;

	public EmbeddedBladeEntity(EntityType<?> type, World world) {
		super(type, world);
		this.setNoGravity(true);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(STATE, IDLE);
	}

	public int state() {
		return this.dataTracker.get(STATE);
	}

	public void setState(int state) {
		this.dataTracker.set(STATE, state);
	}

	public void setOwner(@Nullable UUID owner) {
		this.owner = owner;
	}

	@Nullable
	public UUID owner() {
		return owner;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.getWorld() instanceof ServerWorld world)) {
			return;
		}
		int state = state();
		if (state == IDLE) {
			// 미세한 붉은 스파크 (손잡이 틈새의 코어 높이)
			if (this.age % 6 == 0) {
				world.spawnParticles(new DustParticleEffect(0xFF2A1A, 0.55F), this.getX(), this.getY() + 1.15, this.getZ(),
						2, 0.08, 0.12, 0.08, 0.0);
			}
			if (this.age % 37 == 0) {
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.15, this.getZ(), 3, 0.1, 0.1,
						0.1, 0.05);
			}
			// 부팅 대기음: 3.5초마다, 가까이 있어야 들린다
			if (this.age % 70 == 0) {
				world.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), RelicSounds.BOOT_WAIT, SoundCategory.NEUTRAL,
						0.55F, 1.0F);
			}
		} else if (state == DRAWN && this.age % 40 == 0) {
			world.spawnParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.6, this.getZ(), 1, 0.1, 0.05, 0.1, 0.0);
		}
	}

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		if (hand != Hand.MAIN_HAND || state() != IDLE) {
			return ActionResult.PASS;
		}
		if (!(player instanceof ServerPlayerEntity serverPlayer)) {
			return ActionResult.SUCCESS;
		}
		if (owner != null && !owner.equals(player.getUuid())) {
			player.sendMessage(Text.translatable("message.relicblade.not_yours").formatted(Formatting.GRAY,
					Formatting.ITALIC), true);
			return ActionResult.FAIL;
		}
		return DrawCutscene.start(serverPlayer, this) ? ActionResult.SUCCESS : ActionResult.FAIL;
	}

	@Override
	public boolean canHit() {
		// 조준·우클릭이 되도록 (부딪치지는 않는다)
		return state() == IDLE;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		setState(nbt.getInt("State"));
		this.owner = nbt.containsUuid("Owner") ? nbt.getUuid("Owner") : null;
		// 컷신 도중 저장된 검은 다시 뽑을 수 있게
		if (state() == DRAWING) {
			setState(IDLE);
		}
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		nbt.putInt("State", state());
		if (owner != null) {
			nbt.putUuid("Owner", owner);
		}
	}

	// ── GeckoLib

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		// 전환 0틱: 뽑히는 순간 바위의 검이 바로 사라지고 손에 쥔 검으로 이어진다
		controllers.add(new AnimationController<>(this, "main", 0, anim -> switch (this.state()) {
			case DRAWING -> anim.setAndContinue(ANIM_STRUGGLE);
			case DRAWN -> anim.setAndContinue(ANIM_DRAWN);
			default -> anim.setAndContinue(ANIM_IDLE);
		}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
