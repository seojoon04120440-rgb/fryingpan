package kr.relic.blade;

import java.util.List;

import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.net.RelicNet;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * '???' 무기 아이템. 단계·XP·로그는 아이템의 {@link BladeData} 컴포넌트에 있다.
 *
 * <p>우클릭: Lv.1 = 검을 툭 친다(시비 대사), Lv.2 = 패링 자세(누르는 동안), 게이지 100% 에서 웅크리고 우클릭 = 진화.
 *
 * <p><b>3D 모델 연결 지점:</b> 이 아이템은 GeckoLib 아이템이다. 단계별 모델 파일은 클라이언트의
 * {@code kr.relic.client.render.BladeModels} 에서 정하고, 렌더러는 {@link #renderProvider} 로 들어온다
 * (서버 쪽 코드가 클라이언트 클래스를 몰라도 되게 하는 자리).
 */
public class RelicBladeItem extends Item implements GeoItem {
	/** 클라이언트가 시작할 때 GeoRenderProvider 를 넣는다 (RelicClient). 서버에서는 null */
	public static Object renderProvider;

	/** 코어 점멸 (단계와 상관없이 모든 모델에 core 뼈가 있다) */
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	/** 진화 게이지 100%: 코어가 빠르게 깜빡이고 균열이 빛난다 */
	private static final RawAnimation READY = RawAnimation.begin().thenLoop("ready");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public RelicBladeItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		if (hand != Hand.MAIN_HAND) {
			return ActionResult.PASS;
		}
		BladeData data = BladeProgress.get(stack);
		if (player.isSneaking() && data.evolutionReady()) {
			if (player instanceof ServerPlayerEntity serverPlayer) {
				EvolutionSequence.start(serverPlayer, stack);
			}
			return ActionResult.CONSUME;
		}
		// Lv.3+: 웅크리고 우클릭 = 대시 참격
		if (player.isSneaking() && data.stage().has(BladeStage.Ability.DASH_SLASH)) {
			if (player instanceof ServerPlayerEntity serverPlayer) {
				kr.relic.skill.Skills.tryDash(serverPlayer, stack);
			}
			return ActionResult.CONSUME;
		}
		if (data.stage().has(BladeStage.Ability.PARRY)) {
			player.setCurrentHand(hand);
			if (player instanceof ServerPlayerEntity serverPlayer) {
				BladeCombat.onGuardStart(serverPlayer);
			}
			return ActionResult.CONSUME;
		}
		// Lv.1: 툭 쳐 본다
		if (player instanceof ServerPlayerEntity serverPlayer) {
			if (data.evolutionReady()) {
				serverPlayer.sendMessage(Text.translatable("message.relicblade.evolve_hint").formatted(Formatting.RED), true);
			}
			DialogueManager.say(serverPlayer, data, DialogueTrigger.POKE);
			RelicNet.sendToSelfAndTracking(serverPlayer, new RelicNet.MotionPayload(player.getId(), Motion.LV1_POKE.ordinal(), false));
			player.getItemCooldownManager().set(stack, 24);
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return BladeProgress.get(stack).stage().has(BladeStage.Ability.PARRY) ? 72000 : 0;
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		// 자세는 playerAnimator 모션(lv2_guard)이 맡는다
		return UseAction.NONE;
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (user instanceof ServerPlayerEntity player) {
			BladeCombat.onGuardEnd(player, getMaxUseTime(stack, user) - remainingUseTicks);
		}
		return false;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		// 발도 일섬 차지 완료 순간: 칼날에 빛이 모인다
		if (world instanceof ServerWorld serverWorld && getMaxUseTime(stack, user) - remainingUseTicks == BladeConfig.IAI_CHARGE) {
			Vec3d hand = user.getEyePos().add(user.getRotationVector().multiply(0.6)).add(0, -0.4, 0);
			kr.relic.fx.Fx.spark(serverWorld, hand, kr.relic.skill.DashSlash.colorOf(BladeProgress.get(stack)), 1.2F, 6);
			serverWorld.playSound(null, user.getX(), user.getEyeY(), user.getZ(), kr.relic.registry.RelicSounds.PULSE,
					net.minecraft.sound.SoundCategory.PLAYERS, 0.8F, 1.8F);
		}
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		// GeckoLib: 검마다 따로 애니메이션 상태를 갖도록 번호를 붙인다
		if (world instanceof ServerWorld serverWorld) {
			GeoItem.getOrAssignId(stack, serverWorld);
		}
	}

	@Override
	public boolean hasGlint(ItemStack stack) {
		return false;
	}

	@Override
	public Text getName(ItemStack stack) {
		BladeData data = BladeProgress.get(stack);
		return Text.translatable(nameKey(data)).formatted(data.stage().color);
	}

	/** 이름 번역 키 (Lv.4 는 분기마다 이름이 다르다) */
	public static String nameKey(BladeData data) {
		String key = "item.relicblade.relic_blade." + data.stage().key;
		return data.level() >= BladeStage.ASCENDED.level && data.path().isPresent() ? key + "." + data.path().get().key : key;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		BladeData data = BladeProgress.get(stack);
		BladeStage stage = data.stage();
		tooltip.add(Text.translatable("tooltip.relicblade.stage", stage.level, Text.translatable(stage.translationKey()))
				.formatted(Formatting.GRAY));
		if (stage.xpToNext > 0) {
			tooltip.add(gaugeLine(data));
		}
		if (data.evolutionReady()) {
			tooltip.add(Text.translatable("tooltip.relicblade.ready").formatted(Formatting.RED, Formatting.BOLD));
		} else if (stage.xpToNext > 0 && data.xp() >= stage.xpToNext) {
			tooltip.add(Text.translatable("tooltip.relicblade.locked").formatted(Formatting.DARK_GRAY));
		}
		for (BladeStage.Ability ability : BladeStage.Ability.values()) {
			if (stage.has(ability)) {
				tooltip.add(Text.literal(" • ").formatted(Formatting.DARK_GRAY)
						.append(Text.translatable("ability.relicblade." + ability.name().toLowerCase())
								.formatted(stage.implemented ? Formatting.WHITE : Formatting.DARK_GRAY)));
			}
		}
		if (stage == BladeStage.OVERDRIVE) {
			// 다음 진화의 분기를 미리 보여 준다
			float[] shares = EvolutionPath.shares(data.log());
			MutableText lean = Text.translatable("tooltip.relicblade.leaning").formatted(Formatting.GRAY);
			for (EvolutionPath path : EvolutionPath.values()) {
				lean.append(Text.literal("  ")).append(Text.translatable("path.relicblade.short." + path.key)
						.withColor(path.color)).append(Text.literal(" " + Math.round(shares[path.ordinal()] * 100) + "%")
						.formatted(Formatting.GRAY));
			}
			tooltip.add(lean);
		}
		if (stage.level >= BladeStage.ASCENDED.level && data.pathOrLeaning() == EvolutionPath.ABSORB) {
			tooltip.add(Text.translatable("tooltip.relicblade.charge", data.charge(), BladeConfig.MAX_CHARGE)
					.withColor(EvolutionPath.ABSORB.color));
		}
		CombatLog log = data.log();
		tooltip.add(Text.translatable("tooltip.relicblade.log", log.kills(), log.hits(), log.whiffs(), log.parries())
				.formatted(Formatting.DARK_GRAY));
		data.path().ifPresent(path -> {
			tooltip.add(Text.translatable("path.relicblade." + path.key).withColor(path.color));
			tooltip.add(Text.translatable("ult.relicblade." + path.key).formatted(Formatting.GRAY));
			if (stage.has(BladeStage.Ability.ULTIMATE_TWO)) {
				tooltip.add(Text.translatable("ult2.relicblade." + path.key).formatted(Formatting.GOLD));
			}
		});
		// 유대
		int tier = data.bondTier();
		tooltip.add(Text.translatable("tooltip.relicblade.bond", Text.translatable("bond.relicblade." + tier),
				Math.round(Bond.progress(data.bond()) * 100)).withColor(0xFFC860));
		if (stage.has(BladeStage.Ability.PARRY)) {
			tooltip.add(Text.translatable("tooltip.relicblade.moves").formatted(Formatting.DARK_GRAY));
		}
	}

	private static Text gaugeLine(BladeData data) {
		int filled = Math.round(data.gauge() * 20);
		MutableText bar = Text.literal("[").formatted(Formatting.DARK_GRAY);
		bar.append(Text.literal("|".repeat(filled)).formatted(data.stage().color));
		bar.append(Text.literal("|".repeat(20 - filled)).formatted(Formatting.DARK_GRAY));
		bar.append(Text.literal("] ").formatted(Formatting.DARK_GRAY));
		bar.append(Text.literal(data.xp() + " / " + data.stage().xpToNext).formatted(Formatting.GRAY));
		return Text.translatable("tooltip.relicblade.sync").formatted(Formatting.GRAY).append(" ").append(bar);
	}

	// ── GeckoLib

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "core", 4, state -> {
			ItemStack stack = state.getData(DataTickets.ITEMSTACK);
			boolean ready = stack != null && BladeProgress.get(stack).evolutionReady();
			return state.setAndContinue(ready ? READY : IDLE);
		}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public Object getRenderProvider() {
		return renderProvider;
	}
}
