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
		context.assertTrue(BladeStage.DORMANT.canEvolve(), "Lv1 can evolve");
		context.assertTrue(!BladeStage.AWAKENED.canEvolve(), "Lv2 -> Lv3 locked in prototype");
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
		context.assertTrue(!fullLv2.evolutionReady(), "Lv3 locked: not ready even at full gauge");
		context.assertTrue(BladeProgress.evolve(fullLv2).level() == 2, "stays Lv2");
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
		context.assertTrue(DialogueManager.pools().containsKey(1) && DialogueManager.pools().containsKey(2), "lv1, lv2 pools");
		for (DialogueTrigger trigger : DialogueTrigger.values()) {
			context.assertTrue(!DialogueManager.linesFor(2, trigger).isEmpty(), "Lv2 has lines for " + trigger.key);
			// Lv.1 에는 패링·검기·진화 완료가 없다 (그 능력이 Lv.2 부터)
			boolean lv1Situation = trigger != DialogueTrigger.EVOLVE_DONE && trigger != DialogueTrigger.PARRY
					&& trigger != DialogueTrigger.PERFECT_PARRY && trigger != DialogueTrigger.WAVE;
			if (lv1Situation) {
				context.assertTrue(!DialogueManager.linesFor(1, trigger).isEmpty(), "Lv1 has lines for " + trigger.key);
			}
		}
		context.assertTrue(DialogueManager.linesFor(1, DialogueTrigger.BOOT).size() >= 3, "boot sequence");
		// Lv.3 대사가 없는 상황은 Lv.2 로 내려가서 찾는다
		context.assertTrue(!DialogueManager.linesFor(3, DialogueTrigger.KILL).isEmpty(), "fallback to lower stage");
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
		for (String geo : new String[] {"item/relic_blade_lv1", "item/relic_blade_lv2", "entity/embedded_blade"}) {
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
}
