package kr.relic.blade;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

import kr.relic.cutscene.DrawCutscene;
import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicItems;
import kr.relic.registry.RelicSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * 전투 관찰과 단계별 전투 능력.
 *
 * <ul>
 * <li>적중·치명타·난타·헛스윙·처치·피격을 전투 로그({@link CombatLog})에 쌓고 XP 를 준다 (데이터 흡수)</li>
 * <li>Lv.1 막 휘두르기: 맞힐 때 넉백이 들쑥날쑥하고 둔탁한 소리</li>
 * <li>Lv.2 패링: 우클릭 직후 짧은 창 안의 정면 공격을 튕겨냄 (완벽 패링이면 반격·경직)</li>
 * <li>Lv.2 3타째 검기: 이어 맞힌 세 번째 타격이 앞으로 붉은 검기를 날림</li>
 * <li>상황별 대사 트리거 ({@link DialogueManager})</li>
 * </ul>
 */
public final class BladeCombat {
	private static final Map<UUID, State> STATES = new HashMap<>();

	/** 한 사람의 전투 흐름 (저장하지 않음) */
	static final class State {
		long lastSwingPacket = -100;
		int whiffStreak;
		long lastWhiff = -1000;
		int mashStreak;
		long lastMash = -1000;
		int combo;
		long lastComboHit = -1000;
		int killStreak;
		long lastKill = -1000;
		long lastCombat;
		boolean holding;
		long awaySince = -1;
		long guardStart = -1000;
		long guardEnd = -1000;
		boolean parryArmed;
		boolean diedHolding;
		/** 패링 성공 뒤 반격 일격이 가능한 마지막 틱 */
		long counterUntil = -1000;
		/** 대시가 끝난 틱 (연계 베기) */
		long dashEnd = -1000;
		/** 체력 30% 아래로 떨어졌던 적이 있는가 (살아남으면 유대) */
		boolean inDanger;
	}

	private BladeCombat() {
	}

	public static void register() {
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (!world.isClient && player instanceof ServerPlayerEntity serverPlayer) {
				onAttack(serverPlayer, entity);
			}
			return ActionResult.PASS;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register(BladeCombat::afterDamage);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(BladeCombat::allowDamage);
		ServerLivingEntityEvents.AFTER_DEATH.register(BladeCombat::afterDeath);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			State state = STATES.get(newPlayer.getUuid());
			if (state != null && state.diedHolding) {
				state.diedHolding = false;
				ItemStack blade = findBlade(newPlayer);
				if (!blade.isEmpty()) {
					DialogueManager.say(newPlayer, BladeProgress.get(blade), DialogueTrigger.RESPAWN);
				}
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(BladeCombat::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
		ServerPlayNetworking.registerGlobalReceiver(RelicNet.SwingPayload.ID,
				(payload, context) -> onSwingPacket(context.player(), payload));
	}

	static State state(ServerPlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	/** 주 손에 든 '???' (없으면 EMPTY) */
	public static ItemStack heldBlade(PlayerEntity player) {
		ItemStack main = player.getMainHandStack();
		return main.isOf(RelicItems.RELIC_BLADE) ? main : ItemStack.EMPTY;
	}

	/** 가방 어디든 있는 '???' (부활 대사용) */
	static ItemStack findBlade(PlayerEntity player) {
		for (int i = 0; i < player.getInventory().size(); i++) {
			ItemStack stack = player.getInventory().getStack(i);
			if (stack.isOf(RelicItems.RELIC_BLADE)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	private static long now(ServerPlayerEntity player) {
		return player.getServer() == null ? player.age : player.getServer().getTicks();
	}

	/**
	 * 로그를 고치고 XP 를 준다. 게이지가 이번에 100% 가 되면 진화 준비 대사.
	 * @return 바뀐 데이터
	 */
	public static BladeData award(ServerPlayerEntity player, ItemStack stack, int xp, UnaryOperator<CombatLog> logChange) {
		BladeData data = BladeProgress.get(stack);
		data = data.withLog(logChange.apply(data.log()));
		if (xp > 0) {
			// 스타일 랭크(랭크당 +10%)와 유대 '신뢰' 이상(+15%) 보너스
			float mult = 1.0F + StyleMeter.xpBonus(player) + (data.bondTier() >= Bond.XP_TIER ? 0.15F : 0.0F);
			xp = Math.round(xp * mult);
		}
		BladeProgress.Gain gain = BladeProgress.addXp(data, xp);
		data = gain.data();
		if (gain.becameReady() && !data.readyAnnounced()) {
			data = data.withReadyAnnounced(true);
			BladeProgress.set(stack, data);
			DialogueManager.say(player, data, DialogueTrigger.EVOLVE_READY);
			player.sendMessage(net.minecraft.text.Text.translatable("message.relicblade.evolve_hint")
					.formatted(net.minecraft.util.Formatting.RED), true);
			return data;
		}
		BladeProgress.set(stack, data);
		return data;
	}

	/** 유대도를 더한다. 단계가 오르면 대사와 연출 */
	public static BladeData bond(ServerPlayerEntity player, ItemStack stack, int amount) {
		BladeData data = BladeProgress.get(stack);
		int before = data.bondTier();
		data = data.withBond(data.bond() + amount);
		BladeProgress.set(stack, data);
		if (data.bondTier() > before) {
			DialogueManager.say(player, data, DialogueTrigger.BOND_UP);
			kr.relic.fx.Fx.glow(player.getServerWorld(), player.getPos().add(0, 1.2, 0), 0xFFD27A, 2.4F, 14);
			kr.relic.fx.Fx.screen(player, RelicNet.ScreenFxPayload.PULSE, 0x90FFC860, 20);
			player.sendMessage(net.minecraft.text.Text.translatable("message.relicblade.bond_up",
					net.minecraft.text.Text.translatable("bond.relicblade." + data.bondTier())).formatted(net.minecraft.util.Formatting.GOLD),
					true);
		}
		return data;
	}

	public static void markDashEnd(ServerPlayerEntity player) {
		state(player).dashEnd = now(player);
	}

	// ───────────────────────── 공격

	/** 공격 키로 대상을 쳤을 때 (피해 계산 전, 공격 게이지가 아직 남아 있을 때) */
	static void onAttack(ServerPlayerEntity player, Entity target) {
		ItemStack stack = heldBlade(player);
		if (stack.isEmpty() || !(target instanceof LivingEntity living) || !living.isAlive() || player.isSpectator()
				|| DrawCutscene.isActive(player) || EvolutionSequence.isActive(player)) {
			return;
		}
		State state = state(player);
		long now = now(player);
		state.lastCombat = now;
		state.whiffStreak = 0;
		float charge = player.getAttackCooldownProgress(0.5F);
		boolean crit = isCritical(player, charge);
		boolean mash = charge < BladeConfig.MASH_THRESHOLD;

		BladeData before = BladeProgress.get(stack);
		int xp = mash ? 1 : BladeConfig.XP_HIT + (crit ? BladeConfig.XP_CRIT_BONUS : 0);
		BladeData data = award(player, stack, xp, log -> {
			CombatLog l = log.add(CombatLog.Stat.SWINGS).add(CombatLog.Stat.HITS);
			if (crit) {
				l = l.add(CombatLog.Stat.CRITS);
			}
			if (mash) {
				l = l.add(CombatLog.Stat.MASHES);
			}
			return l;
		});

		// 스타일·유대
		if (!mash) {
			StyleMeter.add(player, crit ? StyleMeter.Act.CRIT : StyleMeter.Act.HIT);
		}
		if (crit) {
			data = bond(player, stack, Bond.CRIT);
		}
		// 연계: 패링 직후 반격 일격 / 대시 직후 연계 베기
		if (!mash && now <= state.counterUntil) {
			state.counterUntil = -1000;
			counterStrike(player, stack, living);
		} else if (!mash && now - state.dashEnd <= BladeConfig.DASH_LINK_WINDOW) {
			state.dashEnd = -1000;
			dashLink(player, stack, living);
		}

		// 대사
		if (mash) {
			state.mashStreak = now - state.lastMash < BladeConfig.STREAK_WINDOW ? state.mashStreak + 1 : 1;
			state.lastMash = now;
			if (state.mashStreak >= 4) {
				state.mashStreak = 0;
				DialogueManager.say(player, data, DialogueTrigger.MASH);
			}
		} else if (crit) {
			DialogueManager.say(player, data, DialogueTrigger.CRIT);
		} else {
			DialogueManager.say(player, data, DialogueTrigger.HIT);
		}

		// Lv.3+: 에너지 파동 (한 틱 뒤)
		BladeStage stage = before.stage();
		if (stage.has(BladeStage.Ability.PULSE_ON_HIT) && !mash) {
			kr.relic.skill.EnergyPulse.schedule(player, living, crit);
		}

		// Lv.2+: 3타째 검기
		if (stage.has(BladeStage.Ability.THIRD_HIT_WAVE) && !mash) {
			state.combo = now - state.lastComboHit <= BladeConfig.COMBO_WINDOW ? state.combo + 1 : 1;
			state.lastComboHit = now;
			if (state.combo >= 3) {
				state.combo = 0;
				slashWave(player, stack, living);
			}
		}
	}

	/** 패링 직후 반격 일격: 방어구 무시 추가 피해 + 하얀 초승달 */
	static void counterStrike(ServerPlayerEntity player, ItemStack stack, LivingEntity target) {
		ServerWorld world = player.getServerWorld();
		kr.relic.skill.ServerTasks.later(1, () -> {
			if (!target.isAlive()) {
				return;
			}
			target.timeUntilRegen = 0;
			target.damage(world, world.getDamageSources().indirectMagic(player, player), BladeConfig.COUNTER_DAMAGE);
			if (!kr.relic.skill.Targets.isBoss(target)) {
				target.takeKnockback(0.7, player.getX() - target.getX(), player.getZ() - target.getZ());
			}
		});
		Vec3d c = target.getBoundingBox().getCenter();
		kr.relic.fx.Fx.slash(world, c, target.getPos().subtract(player.getPos()), 0xFFFFFF, 2.2F,
				world.getRandom().nextBoolean() ? 35 : -35, 6, 0);
		kr.relic.fx.Fx.spark(world, c, 0xFFFFFF, 1.4F, 4);
		world.playSound(null, c.x, c.y, c.z, RelicSounds.PARRY_CLANG, SoundCategory.PLAYERS, 0.8F, 1.6F);
		StyleMeter.add(player, StyleMeter.Act.COUNTER);
		DialogueManager.say(player, BladeProgress.get(stack), DialogueTrigger.COUNTER);
	}

	/** 대시 직후 연계 베기: 대상 둘레를 휩쓴다 */
	static void dashLink(ServerPlayerEntity player, ItemStack stack, LivingEntity target) {
		ServerWorld world = player.getServerWorld();
		Vec3d c = target.getPos();
		int color = kr.relic.skill.DashSlash.colorOf(BladeProgress.get(stack));
		kr.relic.skill.ServerTasks.later(1, () -> {
			for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, target.getBoundingBox().expand(2.5),
					e -> e != target && kr.relic.skill.Targets.isSwingTarget(e, player))) {
				e.damage(world, world.getDamageSources().playerAttack(player), BladeConfig.DASH_LINK_DAMAGE);
			}
		});
		kr.relic.fx.Phantoms.Ghost spin = kr.relic.fx.Fx.slash(world, c.add(0, 1.0, 0), player.getRotationVector(), color, 3.2F, 0, 7, 0);
		float base = player.getYaw();
		spin.step = g -> g.rot = kr.relic.fx.Fx.flat(base + 300 * g.progress(), 0);
		StyleMeter.add(player, StyleMeter.Act.LINK);
	}

	/** 바닐라 치명타 조건 (떨어지는 중, 땅·사다리·물·탈것 아님, 달리기 아님, 게이지 거의 참) */
	static boolean isCritical(PlayerEntity player, float charge) {
		return charge > 0.9F && player.fallDistance > 0.0F && !player.isOnGround() && !player.isClimbing()
				&& !player.isTouchingWater() && !player.hasStatusEffect(StatusEffects.BLINDNESS) && !player.hasVehicle()
				&& !player.isSprinting();
	}

	/** 클라이언트가 보낸 공격 키 신호: 헛스윙 기록, 다른 사람 화면에 모션 */
	public static void onSwingPacket(ServerPlayerEntity player, RelicNet.SwingPayload payload) {
		ItemStack stack = heldBlade(player);
		if (stack.isEmpty() || DrawCutscene.isActive(player) || EvolutionSequence.isActive(player)) {
			return;
		}
		State state = state(player);
		long now = now(player);
		if (now - state.lastSwingPacket < 2) {
			return; // 너무 잦은 신호는 무시
		}
		state.lastSwingPacket = now;
		Motion motion = Motion.byId(payload.motion());
		if (motion.isSwing()) {
			RelicNet.sendToTracking(player, new RelicNet.MotionPayload(player.getId(), motion.ordinal(), false));
		}
		if (!payload.miss()) {
			return;
		}
		ServerWorld world = player.getServerWorld();
		world.playSound(null, player.getX(), player.getEyeY(), player.getZ(), RelicSounds.WHIFF, SoundCategory.PLAYERS, 0.7F,
				0.85F + world.getRandom().nextFloat() * 0.3F);
		state.whiffStreak = now - state.lastWhiff < BladeConfig.STREAK_WINDOW ? state.whiffStreak + 1 : 1;
		state.lastWhiff = now;
		state.lastCombat = now;
		BladeData data = award(player, stack, 0, log -> log.add(CombatLog.Stat.SWINGS).add(CombatLog.Stat.WHIFFS));
		if (state.whiffStreak >= BladeConfig.WHIFF_STREAK) {
			state.whiffStreak = 0;
			DialogueManager.say(player, data, DialogueTrigger.WHIFF_STREAK);
		}
	}

	/** Lv.2 3타째: 앞으로 뻗는 붉은 검기. 맞은 대상마다 약한 피해 */
	public static void slashWave(ServerPlayerEntity player, ItemStack stack, LivingEntity firstTarget) {
		ServerWorld world = player.getServerWorld();
		Vec3d look = player.getRotationVector();
		Vec3d dir = new Vec3d(look.x, look.y * 0.35, look.z).normalize();
		Vec3d start = player.getEyePos().add(0, -0.35, 0);
		Vec3d end = start.add(dir.multiply(BladeConfig.WAVE_RANGE));
		Box box = new Box(start, end).expand(BladeConfig.WAVE_RADIUS);
		int hits = 0;
		DamageSource source = world.getDamageSources().playerAttack(player);
		for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, box, e -> e != player && e.isAlive()
				&& !e.isTeammate(player) && !(e instanceof PlayerEntity p && (p.isSpectator() || p.isCreative())))) {
			if (distanceToSegment(target.getBoundingBox().getCenter(), start, end) > BladeConfig.WAVE_RADIUS + target.getWidth() / 2) {
				continue;
			}
			if (target == firstTarget) {
				// 방금 벤 대상은 무적 시간이 있으니 피해 대신 밀어내기만
				target.takeKnockback(0.35, -dir.x, -dir.z);
				continue;
			}
			if (target.damage(world, source, BladeConfig.WAVE_DAMAGE)) {
				target.takeKnockback(0.3, -dir.x, -dir.z);
				hits++;
			}
		}
		// 붉은 초승달 궤적
		Vec3d side = new Vec3d(-dir.z, 0, dir.x).normalize();
		for (int i = 0; i <= 14; i++) {
			double f = i / 14.0;
			double arc = Math.sin(f * Math.PI) * 0.9;
			Vec3d p = start.add(dir.multiply(1.0 + f * (BladeConfig.WAVE_RANGE - 1.0))).add(side.multiply((f - 0.5) * 1.6))
					.add(0, arc * 0.25, 0);
			world.spawnParticles(new DustParticleEffect(0xFF2030, 1.3F), p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0.0);
			if (i % 4 == 0) {
				world.spawnParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			}
		}
		world.playSound(null, player.getX(), player.getEyeY(), player.getZ(), RelicSounds.WAVE_SLASH, SoundCategory.PLAYERS,
				1.0F, 1.0F);
		int waveColor = kr.relic.skill.DashSlash.colorOf(BladeProgress.get(stack), 0xFF2030);
		kr.relic.fx.Fx.slash(world, start.add(dir.multiply(1.2)).add(0, -0.2, 0), dir, waveColor, 2.6F, -18.0F, 8,
				BladeConfig.WAVE_RANGE - 1.5);
		StyleMeter.add(player, StyleMeter.Act.WAVE);
		int waveHits = hits;
		BladeData data = award(player, stack, waveHits * BladeConfig.XP_WAVE_HIT,
				log -> log.add(CombatLog.Stat.WAVES).add(CombatLog.Stat.ABSORBS, waveHits));
		DialogueManager.say(player, data, DialogueTrigger.WAVE);
	}

	static double distanceToSegment(Vec3d p, Vec3d a, Vec3d b) {
		Vec3d ab = b.subtract(a);
		double len = ab.lengthSquared();
		if (len < 1.0E-6) {
			return p.distanceTo(a);
		}
		double t = MathHelper.clamp(p.subtract(a).dotProduct(ab) / len, 0.0, 1.0);
		return p.distanceTo(a.add(ab.multiply(t)));
	}

	// ───────────────────────── 피해

	/** 패링: 우클릭 직후 짧은 창 안에 들어온 정면 공격을 막는다 */
	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayerEntity player) || !player.isUsingItem()) {
			return true;
		}
		ItemStack active = player.getActiveItem();
		if (!active.isOf(RelicItems.RELIC_BLADE) || !BladeProgress.get(active).stage().has(BladeStage.Ability.PARRY)) {
			return true;
		}
		if (source.isIn(DamageTypeTags.BYPASSES_SHIELD) || !fromFront(player, source)) {
			return true;
		}
		State state = state(player);
		long elapsed = now(player) - state.guardStart;
		BladeData data = BladeProgress.get(active);
		// Lv.4 패링·기동: 패링 창이 두 배
		int mult = data.level() >= BladeStage.ASCENDED.level && data.pathOrLeaning() == EvolutionPath.TEMPO
				? BladeConfig.TEMPO_PARRY_MULTIPLIER : 1;
		if (!state.parryArmed || elapsed > BladeConfig.PARRY_TICKS * mult) {
			return true;
		}
		boolean perfect = elapsed <= BladeConfig.PERFECT_PARRY_TICKS * mult;
		parry(player, active, source, perfect);
		return false;
	}

	private static boolean fromFront(ServerPlayerEntity player, DamageSource source) {
		Vec3d from = source.getPosition();
		if (from == null) {
			return false;
		}
		Vec3d to = from.subtract(player.getPos());
		Vec3d look = player.getRotationVec(1.0F);
		Vec3d flatTo = new Vec3d(to.x, 0, to.z);
		Vec3d flatLook = new Vec3d(look.x, 0, look.z);
		if (flatTo.lengthSquared() < 1.0E-4 || flatLook.lengthSquared() < 1.0E-4) {
			return true;
		}
		return flatTo.normalize().dotProduct(flatLook.normalize()) > Math.cos(Math.toRadians(70));
	}

	static void parry(ServerPlayerEntity player, ItemStack stack, DamageSource source, boolean perfect) {
		ServerWorld world = player.getServerWorld();
		State state = state(player);
		state.parryArmed = false; // 한 번 누를 때 한 번
		state.lastCombat = now(player);
		Vec3d look = player.getRotationVector();
		Vec3d spark = player.getEyePos().add(look.multiply(0.8)).add(0, -0.3, 0);
		world.spawnParticles(ParticleTypes.CRIT, spark.x, spark.y, spark.z, perfect ? 18 : 8, 0.2, 0.2, 0.2, 0.4);
		world.spawnParticles(new DustParticleEffect(perfect ? 0xFFFFFF : 0xFF3030, 1.2F), spark.x, spark.y, spark.z, 10, 0.25,
				0.25, 0.25, 0.0);
		world.playSound(null, player.getX(), player.getEyeY(), player.getZ(), RelicSounds.PARRY_CLANG, SoundCategory.PLAYERS,
				1.0F, perfect ? 1.25F : 1.0F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.LV2_PARRY.ordinal(), false));
		RelicNet.send(player, new RelicNet.ShakePayload(perfect ? 0.45F : 0.2F, 6));
		kr.relic.fx.Fx.spark(world, spark, perfect ? 0xFFFFFF : 0xFF6050, perfect ? 1.6F : 1.0F, 5);
		kr.relic.fx.Phantoms.Ghost shield = kr.relic.fx.Phantoms.spawn(world, kr.relic.fx.Phantoms.Kind.RING, perfect ? 0xBFF8FF : 0xFF5040,
				spark, kr.relic.fx.Fx.facing(look), 0.6F, 6, false);
		shield.grow = 2.2F;
		shield.fade = 1;
		if (perfect) {
			kr.relic.fx.Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0x60FFFFFF, 5);
		}
		state.counterUntil = now(player) + BladeConfig.COUNTER_WINDOW;
		StyleMeter.add(player, perfect ? StyleMeter.Act.PERFECT : StyleMeter.Act.PARRY);
		bond(player, stack, perfect ? Bond.PERFECT_PARRY : Bond.PARRY);

		Entity attacker = source.getAttacker();
		if (perfect && attacker instanceof LivingEntity living && living.squaredDistanceTo(player) < 25) {
			// 완벽 패링: 반격 + 경직
			living.damage(world, world.getDamageSources().playerAttack(player), BladeConfig.PARRY_COUNTER_DAMAGE);
			living.takeKnockback(0.8, player.getX() - living.getX(), player.getZ() - living.getZ());
			living.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, BladeConfig.PARRY_STUN_TICKS, 4));
			living.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, BladeConfig.PARRY_STUN_TICKS, 1));
		}
		BladeData data = award(player, stack, perfect ? BladeConfig.XP_PERFECT_PARRY : BladeConfig.XP_PARRY, log -> {
			CombatLog l = log.add(CombatLog.Stat.PARRIES);
			return perfect ? l.add(CombatLog.Stat.PERFECT_PARRIES) : l;
		});
		DialogueManager.say(player, data, perfect ? DialogueTrigger.PERFECT_PARRY : DialogueTrigger.PARRY);
	}

	public static void onGuardStart(ServerPlayerEntity player) {
		State state = state(player);
		long now = now(player);
		state.parryArmed = now - state.guardEnd >= BladeConfig.PARRY_COOLDOWN;
		state.guardStart = now;
	}

	/** 우클릭을 뗐다. 오래 누르고 있었으면(차지) 발도 일섬 */
	public static void onGuardEnd(ServerPlayerEntity player, int usedTicks) {
		state(player).guardEnd = now(player);
		if (usedTicks >= BladeConfig.IAI_CHARGE) {
			ItemStack stack = heldBlade(player);
			if (!stack.isEmpty()) {
				kr.relic.skill.Skills.tryIai(player, stack);
			}
		}
	}

	/** 맞은 쪽: 검을 든 주인이 맞으면 배운다 / Lv.1 으로 때린 쪽은 막 휘두르기 넉백 */
	private static void afterDamage(LivingEntity entity, DamageSource source, float base, float taken, boolean blocked) {
		if (entity instanceof ServerPlayerEntity player && taken > 0.0F) {
			ItemStack stack = heldBlade(player);
			if (!stack.isEmpty()) {
				State state = state(player);
				state.lastCombat = now(player);
				StyleMeter.hurt(player);
				if (player.getHealth() / player.getMaxHealth() < BladeConfig.LOW_HEALTH) {
					state.inDanger = true;
				}
				BladeData data = award(player, stack, BladeConfig.XP_HURT, log -> log.add(CombatLog.Stat.HURT));
				// Lv.4 속성 흡수: 받은 피해를 충전으로
				if (data.level() >= BladeStage.ASCENDED.level && data.pathOrLeaning() == EvolutionPath.ABSORB) {
					data = data.withCharge(data.charge() + Math.max(1, Math.round(taken * 3)));
					BladeProgress.set(stack, data);
				}
				if (player.getHealth() / player.getMaxHealth() < BladeConfig.LOW_HEALTH) {
					DialogueManager.say(player, data, DialogueTrigger.LOW_HEALTH);
				} else {
					DialogueManager.say(player, data, DialogueTrigger.HURT);
				}
			}
		}
		if (source.getAttacker() instanceof ServerPlayerEntity attacker && source.getSource() == attacker) {
			ItemStack stack = heldBlade(attacker);
			if (!stack.isEmpty() && BladeProgress.get(stack).stage().has(BladeStage.Ability.CRUDE_SWING)) {
				crudeImpact(attacker, entity);
			}
		}
	}

	/** Lv.1 막 휘두르기: 넉백 방향·세기가 제멋대로 + 둔탁한 소리 + 나무 부스러기 */
	static void crudeImpact(ServerPlayerEntity attacker, LivingEntity target) {
		ServerWorld world = attacker.getServerWorld();
		float spread = 0.4F + world.getRandom().nextFloat() * BladeConfig.CRUDE_KNOCKBACK_SPREAD;
		double angle = (world.getRandom().nextFloat() - 0.5F) * 1.2F;
		double dx = attacker.getX() - target.getX();
		double dz = attacker.getZ() - target.getZ();
		double cos = Math.cos(angle);
		double sin = Math.sin(angle);
		target.takeKnockback(spread * 0.5, dx * cos - dz * sin, dx * sin + dz * cos);
		world.playSound(null, target.getX(), target.getBodyY(0.6), target.getZ(), RelicSounds.CRUDE_THUNK, SoundCategory.PLAYERS,
				0.9F, 0.8F + world.getRandom().nextFloat() * 0.3F);
		world.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,
				net.minecraft.block.Blocks.DARK_OAK_PLANKS.getDefaultState()), target.getX(), target.getBodyY(0.6), target.getZ(),
				6, 0.2, 0.2, 0.2, 0.05);
	}

	private static void afterDeath(LivingEntity entity, DamageSource source) {
		if (entity instanceof ServerPlayerEntity dead && !heldBlade(dead).isEmpty()) {
			state(dead).diedHolding = true;
			state(dead).inDanger = false;
			bond(dead, heldBlade(dead), Bond.DEATH);
		}
		if (!(source.getAttacker() instanceof ServerPlayerEntity player) || entity == player) {
			return;
		}
		ItemStack stack = heldBlade(player);
		if (stack.isEmpty()) {
			return;
		}
		State state = state(player);
		long now = now(player);
		state.lastCombat = now;
		state.killStreak = now - state.lastKill < 200 ? state.killStreak + 1 : 1;
		state.lastKill = now;
		StyleMeter.add(player, StyleMeter.Act.KILL);
		bond(player, stack, Bond.KILL);
		BladeData data = award(player, stack, BladeProgress.killXp(entity instanceof Monster),
				log -> log.add(CombatLog.Stat.KILLS));
		if (data.level() >= BladeStage.ASCENDED.level) {
			switch (data.pathOrLeaning()) {
				case FURY -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, BladeConfig.FURY_KILL_STRENGTH, 0));
				case ABSORB -> {
					data = data.withCharge(data.charge() + 5);
					BladeProgress.set(stack, data);
				}
				default -> {
				}
			}
		}
		if (state.killStreak >= 3) {
			state.killStreak = 0;
			DialogueManager.say(player, data, DialogueTrigger.KILL_STREAK);
		} else {
			DialogueManager.say(player, data, DialogueTrigger.KILL);
		}
	}

	// ───────────────────────── 매 틱: 들기/내려놓기, 심심함

	private static void tick(MinecraftServer server) {
		long now = server.getTicks();
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			ItemStack stack = heldBlade(player);
			boolean holding = !stack.isEmpty();
			State state = STATES.get(player.getUuid());
			if (state == null) {
				if (!holding) {
					continue;
				}
				state = state(player);
				state.lastCombat = now;
			}
			if (holding != state.holding) {
				state.holding = holding;
				if (holding) {
					if (state.awaySince >= 0 && now - state.awaySince > 20 * 30) {
						DialogueManager.say(player, BladeProgress.get(stack), DialogueTrigger.RETURN);
					}
					state.lastCombat = Math.max(state.lastCombat, now - BladeConfig.IDLE_TICKS / 2);
				} else {
					state.awaySince = now;
					if (now - state.lastCombat < 20 * 20) {
						ItemStack anyBlade = findBlade(player);
						if (!anyBlade.isEmpty()) {
							DialogueManager.say(player, BladeProgress.get(anyBlade), DialogueTrigger.SWITCH_AWAY);
						}
					}
				}
			}
			// 위험에서 살아남아 절반 넘게 회복하면 유대
			if (holding && state.inDanger && player.getHealth() / player.getMaxHealth() > 0.5F) {
				state.inDanger = false;
				bond(player, stack, Bond.SURVIVED);
			}
			if (holding && now - state.lastCombat > BladeConfig.IDLE_TICKS && !DialogueManager.busy(player)) {
				state.lastCombat = now;
				DialogueManager.say(player, BladeProgress.get(stack), DialogueTrigger.IDLE);
			}
		}
	}
}
