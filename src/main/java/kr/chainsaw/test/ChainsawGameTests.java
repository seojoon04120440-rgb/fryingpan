package kr.chainsaw.test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import kr.chainsaw.AwakeningScript;
import kr.chainsaw.Betrayal;
import kr.chainsaw.Contract;
import kr.chainsaw.CsmContent;
import kr.chainsaw.Form;
import kr.chainsaw.PochitaEntity;
import kr.chainsaw.TrashCanBlock;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

public class ChainsawGameTests implements FabricGameTest {
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "tame")
	public void jamToastTamesPochitaAndStartsContract(TestContext context) {
		PlayerEntity player = player(context, 2.5, 2.5);
		PochitaEntity pochita = pochita(context);
		context.assertTrue(pochita.isInjured() || pochita.getHealth() > 0.0F, "pochita should exist");
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(CsmContent.JAM_TOAST, 2));
		pochita.interactMob(player, Hand.MAIN_HAND);
		context.assertTrue(pochita.ownedBy(player), "jam toast should always tame");
		context.assertTrue(player.getMainHandStack().getCount() == 1, "one toast should be eaten");
		Contract contract = Contract.of(player);
		context.assertTrue(contract.stage() == Contract.BOUND, "taming should bind the contract");
		context.assertTrue(contract.days(context.getWorld()) == 0, "no days together yet");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pochita_death")
	public void pochitaDeathBreaksContract(TestContext context) {
		PlayerEntity player = player(context, 2.5, 2.5);
		PochitaEntity pochita = pochita(context);
		pochita.tameBy(player);
		ServerWorld world = context.getWorld();
		pochita.damage(world, world.getDamageSources().generic(), 1000.0F);
		context.assertTrue(!pochita.isAlive(), "pochita should die");
		context.assertTrue(Contract.of(player).stage() == Contract.NONE, "contract should break");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "betrayal", tickLimit = 200)
	public void yakuzaTurnIntoTheHorde(TestContext context) {
		PlayerEntity player = player(context, 2.5, 2.5);
		PochitaEntity pochita = pochita(context);
		pochita.tameBy(player);
		Betrayal.Run run = Betrayal.start(player, context.getWorld(), pochita);
		context.assertTrue(run.yakuza.size() == 3, "three yakuza should come");
		context.assertTrue(pochita.isInvulnerable(), "pochita is protected during the event");
		context.waitAndRun(Betrayal.TURN_AT + 5, () -> {
			context.assertTrue(run.yakuza.isEmpty(), "yakuza should turn");
			context.assertTrue(run.devil != null, "the zombie devil should appear");
			context.assertTrue(run.horde.size() >= Betrayal.FIRST_HORDE, "a horde should come: " + run.horde.size());
			Betrayal.abort(run);
			context.assertTrue(!pochita.isInvulnerable(), "abort should restore pochita");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "awakening", tickLimit = AwakeningScript.LENGTH + 80)
	public void fallingInTheEventAwakensInTheTrashCan(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 3.5);
		PochitaEntity pochita = pochita(context);
		pochita.tameBy(player);
		Betrayal.Run run = Betrayal.start(player, world, pochita);
		player.damage(world, world.getDamageSources().generic(), 1000.0F);
		context.assertTrue(player.isAlive(), "the player should not die in the event");
		context.assertTrue(Betrayal.inCutscene(player), "the cutscene should start");
		context.assertTrue(run.can != null && world.getBlockState(run.can).isOf(CsmContent.TRASH_CAN), "a trash can");
		context.assertTrue(world.getBlockState(run.can).get(TrashCanBlock.OCCUPIED), "someone is inside");
		context.assertTrue(pochita.isRemoved(), "pochita becomes the heart");
		float health = player.getHealth();
		player.timeUntilRegen = 0;
		player.damage(world, world.getDamageSources().generic(), 5.0F);
		context.assertTrue(player.getHealth() == health, "no damage during the cutscene");
		context.waitAndRun(AwakeningScript.LENGTH + 5, () -> {
			context.assertTrue(!Betrayal.inCutscene(player), "the cutscene should end");
			context.assertTrue(Contract.of(player).stage() == Contract.AWAKENED, "awakened");
			context.assertTrue(Contract.of(player).blood() >= Contract.MAX_BLOOD - 5, "full of blood");
			context.assertTrue(Form.isActive(player), "wakes up transformed");
			context.assertTrue(player.getHealth() == player.getMaxHealth(), "healed");
			BlockState can = world.getBlockState(run.can);
			context.assertTrue(can.get(TrashCanBlock.OPEN) && !can.get(TrashCanBlock.OCCUPIED), "the lid is gone");
			context.assertTrue(!player.hasStatusEffect(StatusEffects.INVISIBILITY), "visible again");
			Form.deactivate(player, false);
			Betrayal.abort(run);
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "toggle", tickLimit = 80)
	public void cordNeedsAContractAndTogglesTheForm(TestContext context) {
		PlayerEntity player = player(context, 2.5, 2.5);
		context.assertTrue(!Form.toggle(player), "no contract, no transformation");
		awaken(player, 100);
		double base = player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
		context.assertTrue(Form.toggle(player) && Form.isActive(player), "should transform");
		context.assertTrue(player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE) >= base + 3.5, "chainsaw arms hit hard");
		context.assertTrue(player.getAttributeValue(EntityAttributes.ATTACK_SPEED) > 50.0, "no attack cooldown bar");
		context.assertTrue(!Form.toggle(player), "too soon to toggle again");
		context.waitAndRun(Form.TOGGLE_COOLDOWN + 2, () -> {
			context.assertTrue(Form.toggle(player) && !Form.isActive(player), "should turn back");
			context.assertTrue(Math.abs(player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE) - base) < 0.01,
					"boosts should be removed");
			Contract.set(player, Contract.of(player).withBlood(Form.MIN_BLOOD - 1));
			context.waitAndRun(Form.TOGGLE_COOLDOWN + 2, () -> {
				context.assertTrue(!Form.toggle(player), "not enough blood");
				context.complete();
			});
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "drink")
	public void chainsawHitsDrinkBlood(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 2.5, 2.5);
		awaken(player, 40);
		Form.activate(player, world, false);
		ZombieEntity zombie = zombie(context, 3.5F, 3.5F);
		player.setHealth(10.0F);
		zombie.damage(world, world.getDamageSources().playerAttack(player), 10.0F);
		context.assertTrue(player.getHealth() > 10.0F, "should heal from the hit: " + player.getHealth());
		context.assertTrue(Contract.of(player).blood() > 40, "blood should fill: " + Contract.of(player).blood());
		Form.deactivate(player, false);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "last_stand")
	public void bloodKeepsATransformedPlayerStanding(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 2.5, 2.5);
		awaken(player, 80);
		Form.activate(player, world, false);
		player.damage(world, world.getDamageSources().generic(), 1000.0F);
		context.assertTrue(player.isAlive(), "should survive on blood");
		context.assertTrue(player.getHealth() >= Form.LAST_STAND_HEALTH - 0.01F, "health: " + player.getHealth());
		context.assertTrue(Contract.of(player).blood() == 80 - Form.LAST_STAND_COST, "blood spent");
		Form.deactivate(player, false);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "spin")
	public void spinCutsEverythingAround(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 3.5);
		awaken(player, 100);
		context.assertTrue(Form.spin(player) < 0, "spin needs the form");
		Form.activate(player, world, false);
		ZombieEntity a = zombie(context, 5.0F, 3.5F);
		ZombieEntity b = zombie(context, 2.0F, 3.5F);
		ZombieEntity far = zombie(context, 3.5F, 9.0F);
		float health = far.getHealth();
		int hits = Form.spin(player);
		context.assertTrue(hits >= 2, "both near zombies should be cut: " + hits);
		context.assertTrue(a.getHealth() < a.getMaxHealth() && b.getHealth() < b.getMaxHealth(), "damaged");
		context.assertTrue(far.getHealth() == health, "far zombie is safe");
		context.assertTrue(Form.spin(player) < 0 && Form.spinCooldown(player) > 0, "cooldown");
		Form.deactivate(player, false);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "drain", tickLimit = 120)
	public void runningOutOfBloodEndsTheForm(TestContext context) {
		PlayerEntity player = player(context, 2.5, 2.5);
		awaken(player, 2);
		Form.activate(player, context.getWorld(), false);
		context.waitAndRun(Form.DRAIN_EVERY * 3 + 2, () -> {
			context.assertTrue(!Form.isActive(player), "form should end");
			context.assertTrue(player.hasStatusEffect(StatusEffects.WEAKNESS), "exhausted");
			context.assertTrue(Contract.of(player).blood() == 0, "no blood left");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "script")
	public void heartbeatSpeedsUpBeforeTheChainsawStarts(TestContext context) {
		var beats = AwakeningScript.BEATS;
		context.assertTrue(beats.size() >= 8, "enough beats: " + beats.size());
		int lastGap = Integer.MAX_VALUE;
		for (int i = 1; i < beats.size(); i++) {
			int gap = beats.getInt(i) - beats.getInt(i - 1);
			context.assertTrue(gap > 0 && gap <= lastGap, "beats should speed up");
			lastGap = gap;
		}
		context.assertTrue(beats.getInt(beats.size() - 1) < AwakeningScript.CORD, "beats end before the cord");
		context.assertTrue(AwakeningScript.CORD < AwakeningScript.REV && AwakeningScript.REV < AwakeningScript.BURST
				&& AwakeningScript.BURST < AwakeningScript.LENGTH, "order of events");
		context.assertTrue(AwakeningScript.pulse(beats.getInt(0)) == 1.0F, "pulse on the beat");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "dash")
	public void shortRightClickDashesThroughEnemies(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 1.5, 1.5);
		awaken(player, 100);
		context.assertTrue(Form.dash(player) < 0, "dash needs the form");
		Form.activate(player, world, false);
		ZombieEntity inPath = zombie(context, 1.5F, 4.5F);
		ZombieEntity aside = zombie(context, 6.5F, 1.5F);
		int hits = Form.dash(player);
		context.assertTrue(hits >= 1 && inPath.getHealth() < inPath.getMaxHealth(), "the zombie in front is cut: " + hits);
		context.assertTrue(aside.getHealth() == aside.getMaxHealth(), "the zombie to the side is safe");
		context.assertTrue(player.getVelocity().horizontalLength() > 0.5, "the player lunges forward");
		context.assertTrue(Form.dash(player) < 0, "dash has a cooldown");
		Form.deactivate(player, false);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "grind", tickLimit = 200)
	public void holdingRightClickGrindsUntilReleased(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 1.5, 1.5);
		awaken(player, 100);
		Form.activate(player, world, false);
		ZombieEntity zombie = zombie(context, 1.5F, 3.5F);
		zombie.setHealth(zombie.getMaxHealth());
		double speed = player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
		context.assertTrue(Form.startGrind(player) && Form.isGrinding(player), "grinding starts");
		context.assertTrue(player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) < speed, "slowed while grinding");
		context.waitAndRun(Form.GRIND_EVERY * 4 + 1, () -> {
			context.assertTrue(zombie.getHealth() < zombie.getMaxHealth() - Form.GRIND_DAMAGE * 2, "ground several times: "
					+ zombie.getHealth());
			context.assertTrue(Form.stopGrind(player) && !Form.isGrinding(player), "release stops");
			context.assertTrue(Math.abs(player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) - speed) < 1.0E-6, "speed back");
			context.assertTrue(!Form.startGrind(player), "a short rest before grinding again");
			Form.deactivate(player, false);
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "chain")
	public void chainPullsAnEnemyIn(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 1.5, 1.5);
		awaken(player, 100);
		Form.activate(player, world, false);
		ZombieEntity zombie = zombie(context, 1.5F, 7.5F);
		player.setPitch(0.0F);
		player.setYaw(0.0F);
		Vec3d eye = player.getEyePos();
		player.refreshPositionAndAngles(player.getX(), zombie.getY() + zombie.getHeight() * 0.5 - (eye.y - player.getY()),
				player.getZ(), 0.0F, 0.0F);
		context.assertTrue(Form.chain(player), "the chain hits");
		context.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "damaged");
		context.assertTrue(zombie.getVelocity().z < -0.1, "pulled toward the player: " + zombie.getVelocity());
		context.assertTrue(!Form.chain(player), "cooldown");
		Form.deactivate(player, false);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "rampage", tickLimit = Form.RAMPAGE_TICKS + 40)
	public void rampageSpendsBloodAndWearsOff(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 2.5, 2.5);
		awaken(player, 20);
		Form.activate(player, world, false);
		context.assertTrue(!Form.rampage(player), "not enough blood");
		Contract.set(player, Contract.of(player).withBlood(100));
		double speed = player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
		context.assertTrue(Form.rampage(player) && Form.isRampaging(player), "rampage starts");
		context.assertTrue(Contract.of(player).blood() == 100 - Form.RAMPAGE_COST, "blood spent");
		context.assertTrue(player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE) > speed + 1.5, "stronger");
		context.waitAndRun(Form.RAMPAGE_TICKS + 2, () -> {
			context.assertTrue(!Form.isRampaging(player), "wears off");
			context.assertTrue(Math.abs(player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE) - speed) < 1.0E-6, "damage back");
			Form.deactivate(player, false);
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "rapid", tickLimit = 40)
	public void chainsawHitsLandWithoutInvulnerability(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 2.5, 2.5);
		awaken(player, 100);
		Form.activate(player, world, false);
		ZombieEntity zombie = zombie(context, 2.5F, 3.5F);
		float start = zombie.getHealth();
		zombie.damage(world, world.getDamageSources().playerAttack(player), 4.0F);
		float first = start - zombie.getHealth();
		zombie.damage(world, world.getDamageSources().playerAttack(player), 4.0F);
		float second = start - first - zombie.getHealth();
		context.assertTrue(first > 3.0F && Math.abs(second - first) < 0.01F,
				"the second hit lands in full right away: " + first + " / " + second);
		context.assertTrue(Form.tryMeleeHit(player), "first swing");
		context.assertTrue(!Form.tryMeleeHit(player), "a swing faster than the interval is ignored");
		context.waitAndRun(Form.HIT_INTERVAL, () -> {
			context.assertTrue(Form.tryMeleeHit(player), "next swing after the interval");
			Form.deactivate(player, false);
			context.complete();
		});
	}

	/** 모델·애니메이션·소리 파일이 서로 맞는지: 애니메이션이 없는 뼈를 움직이거나, 소리 파일이 빠지면 실패 */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "assets")
	public void modelsAnimationsAndSoundsMatch(TestContext context) {
		checkModel(context, "entity/chainsaw_form", Set.of("head", "head_mount", "body", "right_arm", "right_forearm",
				"right_mount", "left_arm", "left_forearm", "left_mount", "right_leg", "right_shin", "left_leg", "left_shin",
				"tongue", "right_blade", "left_blade"),
				Set.of("idle", "walk", "run", "sneak", "fall", "attack_right", "attack_left", "spin", "transform", "roar",
						"tongue_in", "tongue_out", "dash", "grind", "chain_throw", "rampage", "chain_idle", "chain_fast"));
		checkModel(context, "entity/pochita", Set.of("head", "head_mount", "body", "tail"),
				Set.of("idle", "walk", "sit", "injured", "bite"));
		checkModel(context, "block/trash_can", Set.of("can", "lid"), Set.of("shut", "open", "beat", "burst"));
		JsonObject sounds = json(context, "assets/chainsawman/sounds.json");
		for (Map.Entry<String, JsonElement> entry : sounds.entrySet()) {
			context.assertTrue(asset(context, "assets/chainsawman/sounds/" + entry.getKey() + ".ogg") != null,
					"missing sound " + entry.getKey());
		}
		JsonObject en = json(context, "assets/chainsawman/lang/en_us.json");
		JsonObject ko = json(context, "assets/chainsawman/lang/ko_kr.json");
		context.assertTrue(en.keySet().equals(ko.keySet()), "both languages should have the same keys");
		context.complete();
	}

	private static void checkModel(TestContext context, String name, Set<String> bones, Set<String> anims) {
		JsonObject geo = json(context, "assets/chainsawman/geo/" + name + ".geo.json");
		Set<String> have = new HashSet<>();
		for (JsonElement bone : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
			have.add(bone.getAsJsonObject().get("name").getAsString());
		}
		context.assertTrue(have.containsAll(bones), name + " is missing bones: " + bones);
		JsonObject animations = json(context, "assets/chainsawman/animations/" + name + ".animation.json")
				.getAsJsonObject("animations");
		context.assertTrue(animations.keySet().containsAll(anims), name + " is missing animations");
		for (Map.Entry<String, JsonElement> anim : animations.entrySet()) {
			for (String bone : anim.getValue().getAsJsonObject().getAsJsonObject("bones").keySet()) {
				context.assertTrue(have.contains(bone), name + "/" + anim.getKey() + " moves unknown bone " + bone);
			}
		}
	}

	private static JsonObject json(TestContext context, String path) {
		Path file = asset(context, path);
		context.assertTrue(file != null, "missing " + path);
		try (Reader reader = Files.newBufferedReader(file)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static Path asset(TestContext context, String path) {
		return FabricLoader.getInstance().getModContainer("chainsawman").flatMap(mod -> mod.findPath(path)).orElse(null);
	}

	private static void awaken(PlayerEntity player, int blood) {
		Contract.set(player, new Contract(Contract.AWAKENED, 0L, blood));
	}

	private static PochitaEntity pochita(TestContext context) {
		PochitaEntity pochita = context.spawnEntity(CsmContent.POCHITA, 4.5F, 2.0F, 4.5F);
		pochita.setAiDisabled(true);
		return pochita;
	}

	private static ZombieEntity zombie(TestContext context, float x, float z) {
		ZombieEntity zombie = context.spawnEntity(EntityType.ZOMBIE, x, 2.0F, z);
		zombie.setAiDisabled(true);
		return zombie;
	}

	private static PlayerEntity player(TestContext context, double x, double z) {
		PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
		Vec3d pos = context.getAbsolute(new Vec3d(x, 2.0, z));
		player.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0.0F, 0.0F);
		player.setHeadYaw(0.0F);
		return player;
	}
}
