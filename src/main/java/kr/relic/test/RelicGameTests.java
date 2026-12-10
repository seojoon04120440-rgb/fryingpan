package kr.relic.test;

import java.util.List;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.BladeConfig;
import kr.relic.blade.BladeData;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeStage;
import kr.relic.blade.CombatLog;
import kr.relic.blade.EvolutionPath;
import kr.relic.skill.EnergyPulse;
import kr.relic.skill.Skills;
import kr.relic.skill.StillDomain;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.effect.StatusEffects;
import kr.relic.blade.Motion;
import kr.relic.cutscene.DrawCutscene;
import kr.relic.cutscene.DrawScript;
import kr.relic.dialogue.DialogueLoader;
import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialoguePool;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicAttachments;
import kr.relic.registry.RelicItems;
import kr.relic.spawn.EmbeddedBladeEntity;
import kr.relic.spawn.FirstSpawn;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** 서버 자동 테스트: 데이터 모델, 진화, 대사, 첫 스폰, 컷신, 전투 기록, 패링, 검기 */
public class RelicGameTests implements FabricGameTest {

	// ───────────────────────── 데이터 모델

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void bladeDataSurvivesSaveAndLoad(TestContext context) {
		BladeData data = BladeData.DEFAULT.withLevel(2).withXp(123)
				.withLog(CombatLog.EMPTY.add(CombatLog.Stat.KILLS, 7).add(CombatLog.Stat.PARRIES, 3))
				.withReadyAnnounced(true).withPath(EvolutionPath.TEMPO);
		var json = BladeData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
		BladeData back = BladeData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		context.assertTrue(back.equals(data), "codec round trip, got " + back);
		// 예전(빈) 데이터도 기본값으로 읽힌다
		BladeData empty = BladeData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow();
		context.assertTrue(empty.equals(BladeData.DEFAULT), "empty json = default");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void stageTableIsOrdered(TestContext context) {
		BladeStage[] stages = BladeStage.values();
		for (int i = 0; i < stages.length; i++) {
			context.assertTrue(stages[i].level == i + 1, "levels 1..n");
			context.assertTrue(BladeStage.byLevel(i + 1) == stages[i], "byLevel");
			if (i > 0) {
				context.assertTrue(stages[i].attackDamage > stages[i - 1].attackDamage, "damage grows");
				context.assertTrue(stages[i].attackSpeed >= stages[i - 1].attackSpeed, "speed grows");
			}
		}
		context.assertTrue(BladeStage.DORMANT.canEvolve() && BladeStage.AWAKENED.canEvolve() && BladeStage.OVERDRIVE.canEvolve(),
				"Lv1~3 can evolve");
		for (BladeStage stage : stages) {
			context.assertTrue(stage.implemented, "implemented " + stage);
		}
		context.assertTrue(BladeStage.OVERDRIVE.has(BladeStage.Ability.DASH_SLASH) && BladeStage.OVERDRIVE.has(BladeStage.Ability.PULSE_ON_HIT),
				"Lv3 dash + pulse");
		context.assertTrue(BladeStage.ASCENDED.has(BladeStage.Ability.ULTIMATE), "Lv4 ultimate");
		context.assertTrue(BladeStage.ASCENDED.isLast() && !BladeStage.ASCENDED.canEvolve(), "Lv4 last");
		context.assertTrue(BladeStage.DORMANT.has(BladeStage.Ability.CRUDE_SWING), "Lv1 crude");
		context.assertTrue(BladeStage.AWAKENED.has(BladeStage.Ability.PARRY) && BladeStage.AWAKENED.has(BladeStage.Ability.THIRD_HIT_WAVE),
				"Lv2 parry + wave");
		context.assertTrue(!BladeStage.AWAKENED.has(BladeStage.Ability.CRUDE_SWING), "Lv2 no longer crude");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void xpStopsAtFullGaugeAndEvolves(TestContext context) {
		BladeProgress.Gain gain = BladeProgress.addXp(BladeData.DEFAULT, 50);
		context.assertTrue(gain.data().xp() == 50 && !gain.becameReady(), "50 xp, not ready");
		gain = BladeProgress.addXp(gain.data(), 10000);
		context.assertTrue(gain.data().xp() == BladeStage.DORMANT.xpToNext, "capped at gauge, got " + gain.data().xp());
		context.assertTrue(gain.becameReady() && gain.data().evolutionReady(), "became ready");
		context.assertTrue(!BladeProgress.addXp(gain.data(), 5).becameReady(), "ready only once");
		context.assertTrue(Math.abs(gain.data().gauge() - 1.0F) < 1e-6, "gauge 100%");

		BladeData lv2 = BladeProgress.evolve(gain.data().withReadyAnnounced(true));
		context.assertTrue(lv2.level() == 2 && lv2.xp() == 0 && !lv2.readyAnnounced(), "evolved to Lv2, got " + lv2);
		context.assertTrue(BladeProgress.evolve(BladeData.DEFAULT) == BladeData.DEFAULT, "not ready -> unchanged");
		BladeData fullLv2 = BladeProgress.addXp(lv2, 100000).data();
		context.assertTrue(fullLv2.evolutionReady() && fullLv2.xp() == BladeStage.AWAKENED.xpToNext, "Lv2 full");
		BladeData lv3 = BladeProgress.evolve(fullLv2);
		context.assertTrue(lv3.level() == 3 && lv3.path().isEmpty(), "Lv3, no branch yet");
		// Lv.3 → Lv.4: 그 순간의 로그로 분기가 정해진다
		BladeData parryStyle = BladeProgress.addXp(lv3.withLog(CombatLog.EMPTY.add(CombatLog.Stat.PARRIES, 40)), 100000).data();
		BladeData lv4 = BladeProgress.evolve(parryStyle);
		context.assertTrue(lv4.level() == 4 && lv4.path().orElse(null) == EvolutionPath.TEMPO, "Lv4 tempo branch, got " + lv4);
		context.assertTrue(!BladeProgress.addXp(lv4, 100000).data().evolutionReady(), "Lv4 is the last stage");
		context.assertTrue(lv4.withCharge(999).charge() == BladeConfig.MAX_CHARGE && lv4.withCharge(-5).charge() == 0, "charge clamp");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void attributesFollowStage(TestContext context) {
		ItemStack lv1 = RelicItems.stackAt(BladeStage.DORMANT);
		ItemStack lv2 = RelicItems.stackAt(BladeStage.AWAKENED);
		context.assertTrue(damage(lv2) > damage(lv1), "Lv2 hits harder: " + damage(lv1) + " -> " + damage(lv2));
		context.assertTrue(Math.abs(damage(lv1) - (BladeStage.DORMANT.attackDamage - 1.0)) < 1e-6, "Lv1 damage");
		context.assertTrue(lv1.getName().getString().length() > 0, "has a name");
		context.complete();
	}

	private static double damage(ItemStack stack) {
		AttributeModifiersComponent mods = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
		double total = 0;
		for (AttributeModifiersComponent.Entry entry : mods.modifiers()) {
			if (entry.attribute().equals(EntityAttributes.ATTACK_DAMAGE)) {
				total += entry.modifier().value();
			}
		}
		return total;
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void evolutionPathFollowsStyle(TestContext context) {
		CombatLog parry = CombatLog.EMPTY.add(CombatLog.Stat.PARRIES, 20).add(CombatLog.Stat.PERFECT_PARRIES, 5)
				.add(CombatLog.Stat.HITS, 10);
		CombatLog fury = CombatLog.EMPTY.add(CombatLog.Stat.CRITS, 30).add(CombatLog.Stat.KILLS, 20).add(CombatLog.Stat.HITS, 50);
		CombatLog absorb = CombatLog.EMPTY.add(CombatLog.Stat.WAVES, 30).add(CombatLog.Stat.ABSORBS, 40);
		context.assertTrue(EvolutionPath.decide(parry) == EvolutionPath.TEMPO, "parry -> tempo");
		context.assertTrue(EvolutionPath.decide(fury) == EvolutionPath.FURY, "crits -> fury");
		context.assertTrue(EvolutionPath.decide(absorb) == EvolutionPath.ABSORB, "waves -> absorb");
		context.complete();
	}

	// ───────────────────────── 대사

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void dialogueFilesAreLoaded(TestContext context) {
		for (String key : new String[] {"1", "2", "3", "4", "4:fury", "4:tempo", "4:absorb"}) {
			context.assertTrue(DialogueManager.pools().containsKey(key), "pool " + key);
		}
		java.util.Set<DialogueTrigger> lv3Only = java.util.EnumSet.of(DialogueTrigger.DASH);
		java.util.Set<DialogueTrigger> lv4Only = java.util.EnumSet.of(DialogueTrigger.ULT, DialogueTrigger.ULT_READY);
		java.util.Set<DialogueTrigger> lv2Only = java.util.EnumSet.of(DialogueTrigger.EVOLVE_DONE, DialogueTrigger.PARRY,
				DialogueTrigger.PERFECT_PARRY, DialogueTrigger.WAVE);
		for (DialogueTrigger trigger : DialogueTrigger.values()) {
			for (EvolutionPath path : EvolutionPath.values()) {
				context.assertTrue(!DialogueManager.linesFor(4, java.util.Optional.of(path), trigger).isEmpty(),
						"Lv4 " + path.key + " has " + trigger.key);
			}
			if (!lv4Only.contains(trigger)) {
				context.assertTrue(!DialogueManager.linesFor(3, trigger).isEmpty(), "Lv3 has " + trigger.key);
			}
			if (!lv4Only.contains(trigger) && !lv3Only.contains(trigger)) {
				context.assertTrue(!DialogueManager.linesFor(2, trigger).isEmpty(), "Lv2 has " + trigger.key);
			}
			if (!lv4Only.contains(trigger) && !lv3Only.contains(trigger) && !lv2Only.contains(trigger)) {
				context.assertTrue(!DialogueManager.linesFor(1, trigger).isEmpty(), "Lv1 has " + trigger.key);
			}
		}
		context.assertTrue(DialogueManager.linesFor(1, DialogueTrigger.BOOT).size() >= 3, "boot sequence");
		// 분기 전용 대사가 분기마다 다르다
		context.assertTrue(!DialogueManager.linesFor(4, java.util.Optional.of(EvolutionPath.FURY), DialogueTrigger.ULT)
				.equals(DialogueManager.linesFor(4, java.util.Optional.of(EvolutionPath.TEMPO), DialogueTrigger.ULT)),
				"branch voices differ");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void dialogueJsonFormat(TestContext context) {
		DialoguePool pool = DialogueLoader.parse(JsonParser.parseString("""
				{"level": 3, "glitch": true, "lines": {
				  "kill": ["a", {"text": "b", "weight": 4, "glitch": false}],
				  "nope": ["ignored"]
				}}""").getAsJsonObject());
		List<DialoguePool.Line> kill = pool.get(DialogueTrigger.KILL);
		context.assertTrue(pool.level() == 3 && pool.glitch(), "header");
		context.assertTrue(kill.size() == 2 && kill.get(1).weight() == 4 && !kill.get(1).glitchOr(true), "lines");
		context.assertTrue(kill.get(0).glitchOr(true), "default glitch");
		context.assertTrue(DialogueManager.readTicks("짧음") >= 40, "min display time");
		context.complete();
	}

	// ───────────────────────── 모델·모션·소리 파일 (jar 안에 들어 있는가)

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void assetsAreInPlace(TestContext context) {
		for (Motion motion : Motion.values()) {
			if (motion == Motion.NONE) {
				continue;
			}
			String json = resource("/assets/relicblade/player_animations/" + motion.file + ".json");
			context.assertTrue(json != null, "player animation " + motion.file);
			context.assertTrue(JsonParser.parseString(json).getAsJsonObject().get("name").getAsString().equals(motion.file),
					"animation name = file name: " + motion.file);
		}
		for (String geo : new String[] {"item/relic_blade_lv1", "item/relic_blade_lv2", "item/relic_blade_lv3",
				"item/relic_blade_lv4_fury", "item/relic_blade_lv4_tempo", "item/relic_blade_lv4_absorb", "entity/embedded_blade"}) {
			String json = resource("/assets/relicblade/geo/" + geo + ".geo.json");
			context.assertTrue(json != null, "model " + geo);
			context.assertTrue(json.contains("\"name\": \"core\""), "core bone in " + geo);
			context.assertTrue(resource("/assets/relicblade/textures/" + geo + ".png") != null, "texture " + geo);
		}
		// Lv.1 과 Lv.2 는 모델이 있어야 한다 (Lv.3·4 는 아래 단계 모델로 대신 보인다)
		context.assertTrue(resource("/assets/relicblade/geo/item/" + BladeStage.AWAKENED.modelKey + ".geo.json") != null,
				"Lv2 model key matches file");
		String sounds = resource("/assets/relicblade/sounds.json");
		context.assertTrue(sounds != null, "sounds.json");
		for (String name : JsonParser.parseString(sounds).getAsJsonObject().keySet()) {
			context.assertTrue(resource("/assets/relicblade/sounds/" + name + ".ogg") != null, "sound " + name);
		}
		context.assertTrue(resource("/assets/relicblade/items/relic_blade.json").contains("geckolib:geckolib"),
				"item uses the GeckoLib special model");
		context.complete();
	}

	private static String resource(String path) {
		try (var in = RelicGameTests.class.getResourceAsStream(path)) {
			return in == null ? null : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		} catch (java.io.IOException e) {
			return null;
		}
	}

	// ───────────────────────── 첫 스폰과 발도 컷신

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void pedestalAndBladeAreBuilt(TestContext context) {
		ServerWorld world = context.getWorld();
		BlockPos ground = context.getAbsolutePos(new BlockPos(2, 0, 2));
		context.setBlockState(new BlockPos(2, 0, 2), Blocks.GRASS_BLOCK);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				context.setBlockState(new BlockPos(2 + dx, 0, 2 + dz), Blocks.GRASS_BLOCK);
			}
		}
		EmbeddedBladeEntity blade = FirstSpawn.placeAt(world, ground, 90.0F);
		context.assertTrue(world.getBlockState(ground).isOf(Blocks.CRACKED_STONE_BRICKS), "cracked stone under the blade");
		context.assertTrue(blade.state() == EmbeddedBladeEntity.IDLE && blade.isAlive(), "blade waiting");
		context.assertTrue(Math.abs(blade.getY() - (ground.getY() + 1.0)) < 1e-6, "stands on the ground");
		context.assertTrue(blade.canHit() && !blade.isPushable(), "clickable, not pushable");
		blade.discard();
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 200)
	public void drawCutsceneGivesTheBlade(TestContext context) {
		ServerWorld world = context.getWorld();
		BlockPos ground = context.getAbsolutePos(new BlockPos(2, 0, 2));
		context.setBlockState(new BlockPos(2, 0, 2), Blocks.STONE);
		EmbeddedBladeEntity blade = FirstSpawn.placeAt(world, ground, 0.0F);
		ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
		player.refreshPositionAndAngles(blade.getX(), blade.getY(), blade.getZ() + 1.0, 180.0F, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(net.minecraft.item.Items.STICK));
		blade.setOwner(player.getUuid());
		context.assertTrue(DrawCutscene.start(player, blade), "cutscene starts");
		context.assertTrue(blade.state() == EmbeddedBladeEntity.DRAWING, "drawing");
		context.assertTrue(!DrawCutscene.start(player, blade), "no double start");
		context.runAtTick(DrawScript.LENGTH + 10, () -> {
			context.assertTrue(!DrawCutscene.isActive(player), "cutscene ended");
			context.assertTrue(player.getMainHandStack().isOf(RelicItems.RELIC_BLADE), "blade in main hand");
			context.assertTrue(BladeProgress.get(player.getMainHandStack()).level() == 1, "Lv1");
			context.assertTrue(player.getInventory().count(net.minecraft.item.Items.STICK) == 1, "old item kept");
			context.assertTrue(blade.state() == EmbeddedBladeEntity.DRAWN, "stone is empty");
			context.assertTrue(RelicAttachments.story(player).drawn(), "story remembers");
			context.assertTrue(player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).getModifiers().isEmpty(),
					"freeze released");
			blade.discard();
			context.complete();
		});
	}

	// ───────────────────────── 전투 기록

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void killsAndWhiffsAreLogged(TestContext context) {
		ServerWorld world = context.getWorld();
		ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
		player.setStackInHand(Hand.MAIN_HAND, RelicItems.stackAt(BladeStage.DORMANT));
		ZombieEntity zombie = context.spawnEntity(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
		zombie.damage(world, world.getDamageSources().playerAttack(player), 1000.0F);
		BladeData data = BladeProgress.get(player.getMainHandStack());
		context.assertTrue(data.log().kills() == 1, "kill logged, got " + data.log());
		context.assertTrue(data.xp() == BladeProgress.killXp(true), "kill xp (hostile 1.5x), got " + data.xp());

		BladeCombat.onSwingPacket(player, new RelicNet.SwingPayload(Motion.LV1_STUMBLE.ordinal(), true));
		context.runAtTick(5, () -> BladeCombat.onSwingPacket(player, new RelicNet.SwingPayload(Motion.LV1_STUMBLE.ordinal(), true)));
		context.runAtTick(10, () -> {
			BladeData after = BladeProgress.get(player.getMainHandStack());
			context.assertTrue(after.log().whiffs() == 2 && after.log().swings() == 2, "two whiffs, got " + after.log());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void readyGaugeAnnouncesOnce(TestContext context) {
		ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
		ItemStack stack = RelicItems.stackAt(BladeStage.DORMANT);
		player.setStackInHand(Hand.MAIN_HAND, stack);
		BladeData data = BladeCombat.award(player, stack, 100000, log -> log);
		context.assertTrue(data.evolutionReady() && data.readyAnnounced(), "ready + announced");
		context.assertTrue(BladeProgress.get(stack).readyAnnounced(), "saved on the item");
		context.complete();
	}

	// ───────────────────────── Lv.2 패링과 검기

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void parryBlocksFrontalHitInWindow(TestContext context) {
		ServerWorld world = context.getWorld();
		ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
		Vec3d at = context.getAbsolute(new Vec3d(2.5, 1, 1.5));
		player.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, 0.0F); // 남쪽(+z)을 본다
		player.setStackInHand(Hand.MAIN_HAND, RelicItems.stackAt(BladeStage.AWAKENED));
		ZombieEntity front = context.spawnEntity(EntityType.ZOMBIE, new BlockPos(2, 1, 3));
		front.setAiDisabled(true);
		ZombieEntity back = context.spawnEntity(EntityType.ZOMBIE, new BlockPos(2, 1, 0));
		back.setAiDisabled(true);

		player.setCurrentHand(Hand.MAIN_HAND);
		BladeCombat.onGuardStart(player);
		context.assertTrue(player.isUsingItem(), "guarding");
		context.assertTrue(BladeCombat.allowDamage(player, world.getDamageSources().mobAttack(back), 5.0F), "back is not parried");
		context.assertTrue(!BladeCombat.allowDamage(player, world.getDamageSources().mobAttack(front), 5.0F), "front is parried");
		context.assertTrue(BladeProgress.get(player.getMainHandStack()).log().perfectParries() == 1, "perfect parry (in window)");
		context.assertTrue(BladeCombat.allowDamage(player, world.getDamageSources().mobAttack(front), 5.0F),
				"one parry per press");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void thirdHitWaveCutsALine(TestContext context) {
		ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
		Vec3d at = context.getAbsolute(new Vec3d(2.5, 1, 0.5));
		player.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
		ItemStack stack = RelicItems.stackAt(BladeStage.AWAKENED);
		player.setStackInHand(Hand.MAIN_HAND, stack);
		ZombieEntity near = context.spawnEntity(EntityType.ZOMBIE, new BlockPos(2, 1, 2));
		ZombieEntity far = context.spawnEntity(EntityType.ZOMBIE, new BlockPos(2, 1, 4));
		ZombieEntity side = context.spawnEntity(EntityType.ZOMBIE, new BlockPos(6, 1, 2));
		near.setAiDisabled(true);
		far.setAiDisabled(true);
		side.setAiDisabled(true);
		float full = near.getHealth();
		BladeCombat.slashWave(player, stack, null);
		context.assertTrue(near.getHealth() < full && far.getHealth() < full, "line targets hit");
		context.assertTrue(side.getHealth() == side.getMaxHealth(), "side target missed");
		context.assertTrue(BladeProgress.get(stack).log().waves() == 1, "wave logged");
		context.assertTrue(BladeConfig.WAVE_RANGE >= 5.0F, "reaches 5 blocks");
		context.complete();
	}

	// ───────────────────────── Lv.3 대시 참격·에너지 파동

	private static ZombieEntity still(TestContext context, int x, int z) {
		ZombieEntity zombie = context.spawnEntity(EntityType.ZOMBIE, new BlockPos(x, 1, z));
		zombie.setAiDisabled(true);
		return zombie;
	}

	private static ServerPlayerEntity playerAt(TestContext context, double x, double z, float pitch, ItemStack blade) {
		ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
		Vec3d at = context.getAbsolute(new Vec3d(x, 1, z));
		player.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, pitch); // 남쪽(+z)을 본다
		player.setStackInHand(Hand.MAIN_HAND, blade);
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void pulseHitsTargetAndSplash(TestContext context) {
		ServerPlayerEntity player = playerAt(context, 4.5, 0.5, 0, RelicItems.stackAt(BladeStage.OVERDRIVE));
		ZombieEntity target = still(context, 4, 3);
		ZombieEntity near = still(context, 5, 4);
		ZombieEntity far = still(context, 0, 7);
		EnergyPulse.fire(player, target, false);
		context.assertTrue(target.getHealth() < target.getMaxHealth(), "pulse hits the target");
		context.assertTrue(near.getHealth() < near.getMaxHealth(), "pulse splashes");
		context.assertTrue(far.getHealth() == far.getMaxHealth(), "far one untouched");
		// Lv.2 에는 파동이 없다
		ServerPlayerEntity lv2 = playerAt(context, 1.5, 0.5, 0, RelicItems.stackAt(BladeStage.AWAKENED));
		float before = far.getHealth();
		EnergyPulse.fire(lv2, far, false);
		context.assertTrue(far.getHealth() == before, "no pulse at Lv2");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 60)
	public void dashSlashCutsAndCoolsDown(TestContext context) {
		ItemStack stack = RelicItems.stackAt(BladeStage.OVERDRIVE);
		ServerPlayerEntity player = playerAt(context, 3.5, 2.5, 0, stack);
		ZombieEntity zombie = still(context, 3, 3);
		context.assertTrue(Skills.tryDash(player, stack), "dash starts");
		context.assertTrue(!Skills.tryDash(player, stack), "no dash while dashing / cooling down");
		context.assertTrue(Skills.dashCooldown(player) > 0, "cooldown set");
		context.assertTrue(!ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(player,
				context.getWorld().getDamageSources().mobAttack(zombie), 4.0F), "invulnerable while dashing");
		context.runAtTick(BladeConfig.DASH_TICKS + 6, () -> {
			context.assertTrue(!Skills.isActive(player), "dash ended");
			context.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "zombie cut");
			context.assertTrue(BladeProgress.get(player.getMainHandStack()).log().dashes() == 1, "dash logged");
			context.assertTrue(!Skills.tryDash(player, RelicItems.stackAt(BladeStage.AWAKENED)), "no dash at Lv2");
			context.complete();
		});
	}

	// ───────────────────────── Lv.4 분기 궁극기

	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 120)
	public void furyUltimateChainsThroughEnemies(TestContext context) {
		ServerPlayerEntity player = playerAt(context, 1.5, 1.5, 0, RelicItems.stackAt(BladeStage.ASCENDED, EvolutionPath.FURY));
		ZombieEntity a = still(context, 4, 4);
		ZombieEntity b = still(context, 6, 6);
		context.assertTrue(Skills.tryUltimate(player), "fury ultimate starts");
		context.assertTrue(Skills.ultCooldown(player) == BladeConfig.ULT_COOLDOWN, "cooldown 30s");
		context.assertTrue(!Skills.tryUltimate(player), "only one at a time");
		context.runAtTick(70, () -> {
			context.assertTrue(!a.isAlive() || a.getHealth() < a.getMaxHealth(), "a struck");
			context.assertTrue(!b.isAlive() || b.getHealth() < b.getMaxHealth(), "b struck");
			context.assertTrue(!Skills.isActive(player), "finished");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 160)
	public void tempoUltimateCountersEverything(TestContext context) {
		ServerPlayerEntity player = playerAt(context, 3.5, 3.5, 0, RelicItems.stackAt(BladeStage.ASCENDED, EvolutionPath.TEMPO));
		ZombieEntity behind = still(context, 3, 1);
		context.assertTrue(Skills.tryUltimate(player), "tempo ultimate starts");
		context.runAtTick(5, () -> {
			context.assertTrue(behind.hasStatusEffect(StatusEffects.SLOWNESS), "enemies slowed");
			boolean allowed = ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(player,
					context.getWorld().getDamageSources().mobAttack(behind), 5.0F);
			context.assertTrue(!allowed, "attack from behind is countered");
			context.assertTrue(((StillDomain) Skills.active(player)).counters() == 1, "counted");
		});
		context.runAtTick(BladeConfig.TEMPO_TICKS + 8, () -> {
			context.assertTrue(!Skills.isActive(player), "domain ended");
			context.assertTrue(!behind.isAlive() || behind.getHealth() < behind.getMaxHealth() - BladeConfig.PARRY_COUNTER_DAMAGE,
					"final flash hit");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 120)
	public void absorbUltimateDevoursWithCharge(TestContext context) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				context.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
		ItemStack stack = RelicItems.stackAt(BladeStage.ASCENDED, EvolutionPath.ABSORB);
		BladeProgress.set(stack, BladeProgress.get(stack).withCharge(60));
		ServerPlayerEntity player = playerAt(context, 3.5, 0.5, 45.0F, stack);
		ZombieEntity zombie = still(context, 3, 3);
		context.assertTrue(Skills.tryUltimate(player), "absorb ultimate starts");
		context.assertTrue(BladeProgress.get(player.getMainHandStack()).charge() == 0, "charge spent");
		context.assertTrue(((kr.relic.skill.VoidDevour) Skills.active(player)).center().distanceTo(zombie.getPos()) < 4.0,
				"black hole lands where you look");
		context.runAtTick(BladeConfig.ABSORB_TICKS + 8, () -> {
			context.assertTrue(!zombie.isAlive() || zombie.getHealth() < zombie.getMaxHealth() - 8, "devoured");
			context.assertTrue(!Skills.isActive(player), "collapsed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void ultimateNeedsLv4(TestContext context) {
		ServerPlayerEntity player = playerAt(context, 1.5, 1.5, 0, RelicItems.stackAt(BladeStage.OVERDRIVE));
		context.assertTrue(!Skills.tryUltimate(player), "no ultimate at Lv3");
		BladeData lv3 = BladeProgress.get(player.getMainHandStack())
				.withLog(CombatLog.EMPTY.add(CombatLog.Stat.CRITS, 10));
		String line = DialogueManager.format("{path} {lean}", player, lv3);
		context.assertTrue(line.startsWith(EvolutionPath.FURY.koName), "leaning shown: " + line);
		context.complete();
	}
}
