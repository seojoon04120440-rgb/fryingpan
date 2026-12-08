package kr.soundwave.test;

import java.util.Arrays;

import kr.soundwave.AltoSaxConfig;
import kr.soundwave.AltoSaxSkills;
import kr.soundwave.AltoSaxSolo;
import kr.soundwave.BassConfig;
import kr.soundwave.BassSkills;
import kr.soundwave.BassSolo;
import kr.soundwave.DistortionGuitarItem;
import kr.soundwave.DjConfig;
import kr.soundwave.DjSkills;
import kr.soundwave.DjSolo;
import kr.soundwave.DjStandEntity;
import kr.soundwave.VocalConfig;
import kr.soundwave.VocalSkills;
import kr.soundwave.VocalSolo;
import kr.soundwave.VocalStandEntity;
import kr.soundwave.DrumConfig;
import kr.soundwave.DrumSeatEntity;
import kr.soundwave.DrumSkills;
import kr.soundwave.DrumSolo;
import kr.soundwave.SynthConfig;
import kr.soundwave.SynthSkills;
import kr.soundwave.SynthSolo;
import kr.soundwave.SynthStandEntity;
import kr.soundwave.GuitarConfig;
import kr.soundwave.Inspect;
import kr.soundwave.Instruments;
import kr.soundwave.party.Party;
import kr.soundwave.GuitarSkills;
import kr.soundwave.OverdriveSolo;
import kr.soundwave.Resonance;
import kr.soundwave.SoundwaveMod;
import kr.soundwave.TabSections;
import kr.soundwave.Vibration;
import kr.soundwave.ViolinConfig;
import kr.soundwave.ViolinSkills;
import kr.soundwave.ViolinSolo;
import kr.soundwave.WaveFx;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/** ./gradlew runGametest: 서버에서 기타의 핵심 동작만 짧게 확인한다. */
public class SoundwaveGameTests implements FabricGameTest {
	private static PlayerEntity guitarist(TestContext context, double x, double z) {
		PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
		Vec3d pos = context.getAbsolute(new Vec3d(x, 2.0, z));
		player.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0.0F, 0.0F); // 남쪽(+z)을 본다
		player.setHeadYaw(0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(SoundwaveMod.DISTORTION_GUITAR));
		return player;
	}

	private static HuskEntity husk(TestContext context, float x, float z) {
		for (int bx = 0; bx < 8; bx++) {
			for (int bz = 0; bz < 8; bz++) {
				context.setBlockState(bx, 1, bz, Blocks.STONE);
			}
		}
		HuskEntity husk = context.spawnEntity(EntityType.HUSK, x, 2.0F, z);
		husk.setAiDisabled(true);
		husk.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(400.0);
		husk.setHealth(400.0F);
		return husk;
	}

	/** 밀려난 표적을 제자리로 */
	private static void pin(TestContext context, HuskEntity husk, double x, double z) {
		Vec3d pos = context.getAbsolute(new Vec3d(x, 2.0, z));
		husk.refreshPositionAndAngles(pos.x, pos.y, pos.z, 180.0F, 0.0F);
		husk.setVelocity(Vec3d.ZERO);
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_recipe")
	public void guitarIsCraftable(TestContext context) {
		ServerWorld world = context.getWorld();
		Item s = Items.STRING;
		Item i = Items.IRON_INGOT;
		Item p = Items.DARK_OAK_PLANKS;
		Item n = Items.NOTE_BLOCK;
		Item r = Items.REDSTONE;
		Item a = Items.AIR;
		CraftingRecipeInput input = CraftingRecipeInput.create(3, 3, Arrays.stream(new Item[] {a, s, i, p, n, s, r, p, a})
				.map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
		ItemStack result = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world)
				.map(entry -> entry.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
		context.assertTrue(result.isOf(SoundwaveMod.DISTORTION_GUITAR), "recipe should give the guitar: " + result);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_chords", tickLimit = 100)
	public void chordsCycleIntoOctave(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = guitarist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 4.5F);
		for (int k = 0; k < 6; k++) {
			int chord = k;
			context.runAtTick(1 + k * 9L, () -> {
				pin(context, husk, 3.5, 4.5);
				context.assertTrue(GuitarSkills.chord(world, player), "chord " + chord + " should play");
				context.assertTrue(!GuitarSkills.chord(world, player), "the same tick is too fast");
			});
		}
		context.runAtTick(60, () -> {
			GuitarSkills.State state = GuitarSkills.state(player);
			context.assertTrue(state.chord == 0 && state.octave, "after B5 the next E5 is an octave orb");
			context.assertTrue(state.tension == 6, "tension " + state.tension);
			context.assertTrue(husk.getHealth() < 400.0F - GuitarConfig.CHORD_DAMAGE * 5, "orbs hit: " + husk.getHealth());
			context.assertTrue(Resonance.stacks(husk) == GuitarConfig.MAX_RESONANCE, "resonance " + Resonance.stacks(husk));
			pin(context, husk, 3.5, 4.5);
			float before = husk.getHealth();
			context.assertTrue(GuitarSkills.chord(world, player), "octave chord");
			context.assertTrue(before - husk.getHealth() >= GuitarConfig.OCTAVE_DAMAGE, "octave hits hard");
			context.assertTrue(!GuitarSkills.state(player).octave && GuitarSkills.state(player).chord == 1, "cycle goes on");
			context.assertTrue(WaveFx.count() > 0, "white orbs are shown");
		});
		context.runAtTick(95, () -> {
			context.assertTrue(WaveFx.count() == 0, "orbs vanish: " + WaveFx.count());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_choke", tickLimit = 40)
	public void chokeBendDetonatesResonance(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = guitarist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 5.5F);
		GuitarSkills.chug(world, player, GuitarConfig.TAP_TICKS);
		context.assertTrue(WaveFx.count() > 0, "a palm-muted chug bursts an orb");
		Resonance.add(husk, 4);
		float before = husk.getHealth();
		context.assertTrue(GuitarSkills.choke(world, player) == 1, "one target pops");
		context.assertTrue(Resonance.stacks(husk) == 0, "stacks are used up");
		context.assertTrue(before - husk.getHealth() >= 4 * GuitarConfig.RESONANCE_BURST - 0.01F,
				"4 stacks burst: " + (before - husk.getHealth()));
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_pinch", tickLimit = 40)
	public void pinchHarmonicShotHits(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = guitarist(context, 3.5, 0.5);
		HuskEntity husk = husk(context, 3.5F, 7.5F);
		context.assertTrue(GuitarSkills.pinch(world, player), "pinch harmonic fires");
		context.assertTrue(!GuitarSkills.pinch(world, player), "pinch has a cooldown");
		context.waitAndRun(12, () -> {
			context.assertTrue(husk.getHealth() < 400.0F, "the shot hits");
			context.assertTrue(Resonance.stacks(husk) == GuitarConfig.MAX_RESONANCE, "direct hit maxes resonance");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_solo", tickLimit = 200)
	public void overdriveSoloPlaysToTheFinale(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = guitarist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 5.5F);
		context.assertTrue(OverdriveSolo.start(world, player), "solo starts");
		context.assertTrue(!OverdriveSolo.start(world, player), "only one solo at a time");
		context.assertTrue(!GuitarSkills.toggleMode(world, player), "no mode switch during a solo");
		context.runAtTick(GuitarConfig.SOLO_FINALE - 2, () ->
				context.assertTrue(husk.getHealth() < 400.0F - GuitarConfig.SOLO_DOWNBEAT_DAMAGE, "beats hit: " + husk.getHealth()));
		context.runAtTick(GuitarConfig.SOLO_FINALE + 3, () ->
				context.assertTrue(husk.getHealth() < 400.0F - GuitarConfig.SOLO_FINALE_DAMAGE, "finale hits: " + husk.getHealth()));
		context.runAtTick(GuitarConfig.SOLO_TICKS + 40, () -> {
			context.assertTrue(!OverdriveSolo.playing(player), "solo ends");
			context.assertTrue(!OverdriveSolo.start(world, player), "solo has a cooldown");
			context.assertTrue(GuitarSkills.toggleMode(world, player) && GuitarSkills.toggleMode(world, player),
					"switch to performance and back");
			context.assertTrue(!OverdriveSolo.start(world, player), "switching modes does not skip the battle cooldown");
			context.assertTrue(WaveFx.count() == 0, "effects are cleaned up: " + WaveFx.count());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_stage", tickLimit = 200)
	public void performanceModeIsJustMusic(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = guitarist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 4.5F);
		context.assertTrue(GuitarSkills.toggleMode(world, player), "mode switches");
		context.assertTrue(DistortionGuitarItem.performance(player.getMainHandStack()), "performance mode is on");
		context.assertTrue(GuitarSkills.chord(world, player), "chords still play");
		context.assertTrue(GuitarSkills.pinch(world, player), "harmonics still play");
		context.assertTrue(OverdriveSolo.start(world, player), "solo still plays");
		context.runAtTick(GuitarConfig.SOLO_FINALE + 3, () -> {
			context.assertTrue(husk.getHealth() == 400.0F, "nobody gets hurt: " + husk.getHealth());
			context.assertTrue(Resonance.stacks(husk) == 0, "no resonance");
		});
		context.runAtTick(GuitarConfig.SOLO_TICKS + 4, () -> {
			context.assertTrue(OverdriveSolo.start(world, player), "the solo can be played again right away");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_inspect", tickLimit = 120)
	public void inspectSequenceAndAimedAnimals(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = guitarist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 6.5F, 4.5F);
		CowEntity aimed = context.spawnEntity(EntityType.COW, 3.5F, 2.0F, 4.5F);
		CowEntity beside = context.spawnEntity(EntityType.COW, 1.5F, 2.0F, 4.5F);
		aimed.setAiDisabled(true);
		beside.setAiDisabled(true);
		player.setPitch(17.0F); // 3블록 앞 소의 몸통을 조준
		context.assertTrue(Inspect.start(world, player), "inspect starts");
		context.assertTrue(!Inspect.start(world, player), "one inspect at a time");
		context.runAtTick(Inspect.TUNE_AT + 4, () -> {
			context.assertTrue(Inspect.active(player), "still tuning");
			pin(context, husk, 6.5, 4.5);
			float cow = aimed.getHealth();
			context.assertTrue(GuitarSkills.chord(world, player), "a chord cuts in");
			context.assertTrue(!Inspect.active(player), "the chord cancels the inspect at once");
			context.assertTrue(aimed.getHealth() < cow || !aimed.isAlive(), "the cow under the crosshair is hit");
			context.assertTrue(beside.getHealth() == beside.getMaxHealth(), "the cow beside it is spared");
			context.assertTrue(husk.getHealth() < 400.0F, "monsters in range are hit as before");
		});
		context.runAtTick(Inspect.TUNE_AT + 10, () -> {
			context.assertTrue(Inspect.start(world, player), "inspect can start again");
		});
		context.runAtTick(Inspect.TUNE_AT + 12 + Inspect.LENGTH, () -> {
			context.assertTrue(!Inspect.active(player), "the sequence ends by itself");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_party", tickLimit = 40)
	public void partyMembersAreSafeAndHealedByMusic(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = guitarist(context, 3.5, 1.5);
		PlayerEntity friend = context.createMockPlayer(GameMode.SURVIVAL);
		Vec3d pos = context.getAbsolute(new Vec3d(3.5, 2.0, 4.0)); // 시선 바로 앞 (음파 구슬 범위 안)
		friend.refreshPositionAndAngles(pos.x, pos.y, pos.z, 180.0F, 0.0F);
		context.assertTrue(Party.form(player, friend), "party formed");
		context.assertTrue(Party.allies(player, friend) && Party.allies(friend, player), "they are allies");
		float health = friend.getHealth();
		friend.damage(world, world.getDamageSources().playerAttack(player), 6.0F);
		context.assertTrue(friend.getHealth() == health, "party members can't hurt each other");
		friend.setHealth(10.0F);
		context.assertTrue(GuitarSkills.chord(world, player), "a chord plays");
		context.assertTrue(friend.getHealth() > 10.0F, "hearing the music heals: " + friend.getHealth());
		Party.leave(friend);
		context.assertTrue(!Party.allies(player, friend), "after leaving they are not allies");
		context.complete();
	}
	private static PlayerEntity bassist(TestContext context, double x, double z) {
		PlayerEntity player = guitarist(context, x, z);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(SoundwaveMod.HEAVY_BASS));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_bass_groove", tickLimit = 100)
	public void bassIsCraftableAndGroovesIntoSubOctave(TestContext context) {
		ServerWorld world = context.getWorld();
		Item i = Items.IRON_INGOT;
		Item s = Items.STRING;
		Item n = Items.NOTE_BLOCK;
		Item p = Items.DARK_OAK_PLANKS;
		Item b = Items.BLACK_DYE;
		Item a = Items.AIR;
		CraftingRecipeInput input = CraftingRecipeInput.create(3, 3, Arrays.stream(new Item[] {a, i, i, s, n, s, p, b, p})
				.map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
		ItemStack result = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world)
				.map(entry -> entry.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
		context.assertTrue(result.isOf(SoundwaveMod.HEAVY_BASS), "recipe should give the bass: " + result);
		// 크리에이티브 탭: 구역마다 배너 줄(9칸) + 악기 줄, 같은 아이템이 두 번 들어가면 여기서 멈춘다.
		SoundwaveMod.ITEM_GROUP.updateEntries(new ItemGroup.DisplayContext(world.getEnabledFeatures(), false,
				world.getRegistryManager()));
		java.util.List<ItemStack> shown = java.util.List.copyOf(SoundwaveMod.ITEM_GROUP.getDisplayStacks());
		context.assertTrue(shown.size() == 144, "eight sections of two rows: " + shown.size());
		context.assertTrue(shown.get(0).isOf(SoundwaveMod.TAB_SECTION) && TabSections.kind(shown.get(0)) == TabSections.HEAD
				&& TabSections.section(shown.get(0)) == 0, "guitar banner first");
		context.assertTrue(shown.get(9).isOf(SoundwaveMod.DISTORTION_GUITAR), "guitar under its banner");
		context.assertTrue(shown.get(18).isOf(SoundwaveMod.TAB_SECTION) && TabSections.section(shown.get(18)) == 1,
				"bass banner starts a new row");
		context.assertTrue(shown.get(27).isOf(SoundwaveMod.HEAVY_BASS), "bass under its banner");
		context.assertTrue(shown.get(36).isOf(SoundwaveMod.TAB_SECTION) && TabSections.section(shown.get(36)) == 2,
				"drum banner starts a new row");
		context.assertTrue(shown.get(45).isOf(SoundwaveMod.FULL_DRUM_KIT), "drum kit under its banner");
		context.assertTrue(shown.get(54).isOf(SoundwaveMod.TAB_SECTION) && TabSections.section(shown.get(54)) == 3,
				"synth banner starts a new row");
		context.assertTrue(shown.get(63).isOf(SoundwaveMod.STAGE_SYNTH), "synth under its banner");
		context.assertTrue(SoundwaveMod.ITEM_GROUP.getSearchTabStacks().stream()
				.noneMatch(stack -> stack.isOf(SoundwaveMod.TAB_SECTION)), "banners are not searchable");
		PlayerEntity player = bassist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 4.5F);
		for (int k = 0; k < 6; k++) {
			int note = k;
			context.runAtTick(1 + k * 9L, () -> {
				pin(context, husk, 3.5, 4.5);
				context.assertTrue(BassSkills.groove(world, player), "note " + note + " should play");
				context.assertTrue(!BassSkills.groove(world, player), "the same tick is too fast");
			});
		}
		context.runAtTick(60, () -> {
			BassSkills.State state = BassSkills.state(player);
			context.assertTrue(state.note == 0 && state.subOctave, "after B1 the next E1 is a sub octave");
			context.assertTrue(husk.getHealth() < 400.0F - BassConfig.GROOVE_DAMAGE * 4, "grooves hit: " + husk.getHealth());
			context.assertTrue(Vibration.active(husk), "sub vibration is on");
			context.assertTrue(husk.hasStatusEffect(StatusEffects.SLOWNESS), "vibration slows");
			context.assertTrue(Resonance.stacks(husk) == 0, "the bass alone leaves no resonance");
			pin(context, husk, 3.5, 4.5);
			float before = husk.getHealth();
			context.assertTrue(BassSkills.groove(world, player), "sub octave");
			context.assertTrue(before - husk.getHealth() >= BassConfig.SUB_DAMAGE * 0.8F, "sub octave hits hard: "
					+ (before - husk.getHealth()));
			context.assertTrue(Vibration.strong(husk), "the sub octave breaks armor");
			context.assertTrue(!GuitarSkills.chord(world, player), "the guitar skill does not fire with the bass");
		});
		context.runAtTick(95, () -> {
			context.assertTrue(WaveFx.count() == 0, "orbs vanish: " + WaveFx.count());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_bass_slap", tickLimit = 40)
	public void bassSlapSetsOffTheEnsembleBurst(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = bassist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 5.5F);
		Resonance.add(husk, 4); // 일렉기타가 남긴 공명
		float before = husk.getHealth();
		context.assertTrue(BassSkills.slap(world, player), "slap & pop");
		context.assertTrue(!BassSkills.slap(world, player), "slap has a cooldown");
		context.assertTrue(Resonance.stacks(husk) == 0, "the ensemble burst uses up the stacks");
		context.assertTrue(before - husk.getHealth() >= 4 * BassConfig.ENSEMBLE_PER_STACK + BassConfig.SLAP_DAMAGE * 0.7F,
				"slap + ensemble burst: " + (before - husk.getHealth()));
		context.assertTrue(Vibration.strong(husk), "the slap breaks armor");
		BassSkills.pulse(world, player, BassConfig.TAP_TICKS);
		context.assertTrue(WaveFx.count() > 0, "a slap pulse shows a ring");
		pin(context, husk, 3.5, 4.5);
		context.assertTrue(BassSkills.subDrop(world, player) == 1, "the sub drop launches the husk");
		context.assertTrue(husk.getVelocity().y > 0.2, "launched up: " + husk.getVelocity().y);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_bass_solo", tickLimit = 200)
	public void deepGrooveHealsAndSteadiesTheParty(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = bassist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 6.5F, 5.5F);
		PlayerEntity friend = context.createMockPlayer(GameMode.SURVIVAL);
		Vec3d pos = context.getAbsolute(new Vec3d(3.5, 2.0, 3.5));
		friend.refreshPositionAndAngles(pos.x, pos.y, pos.z, 180.0F, 0.0F);
		context.assertTrue(Party.form(player, friend), "party formed");
		friend.setHealth(10.0F);
		context.assertTrue(BassSkills.groove(world, player), "a groove plays");
		context.assertTrue(friend.getHealth() > 10.0F && friend.getHealth() <= 11.0F, "the groove heals the friend, not hurts: "
				+ friend.getHealth());
		context.assertTrue(BassSolo.start(world, player), "deep groove starts");
		context.assertTrue(!BassSolo.start(world, player), "one solo at a time");
		context.runAtTick(12, () -> {
			context.assertTrue(BassSolo.steady(friend) && BassSolo.steady(player), "knockback immunity for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.REGENERATION), "regeneration for the party");
		});
		context.runAtTick(BassConfig.SOLO_FINALE + 3, () ->
				context.assertTrue(husk.getHealth() < 400.0F - BassConfig.SOLO_FINALE_DAMAGE * 0.8F, "beats and finale hit: "
						+ husk.getHealth()));
		context.runAtTick(BassConfig.SOLO_TICKS + 25, () -> {
			context.assertTrue(!BassSolo.playing(player), "solo ends");
			context.assertTrue(!BassSolo.steady(friend) && !BassSolo.steady(player), "the buff is taken back");
			context.assertTrue(!BassSolo.start(world, player), "solo has a cooldown");
			context.assertTrue(BassSkills.toggleMode(world, player) && BassSkills.toggleMode(world, player),
					"switch to performance and back");
			context.assertTrue(!BassSolo.start(world, player), "switching modes does not skip the battle cooldown");
			context.assertTrue(WaveFx.count() == 0, "effects are cleaned up: " + WaveFx.count());
			context.complete();
		});
	}
	private static PlayerEntity drummer(TestContext context, double x, double z) {
		PlayerEntity player = guitarist(context, x, z);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(SoundwaveMod.FULL_DRUM_KIT));
		player.setOnGround(true);
		return player;
	}

	private static PlayerEntity friend(TestContext context, PlayerEntity leader) {
		PlayerEntity friend = context.createMockPlayer(GameMode.SURVIVAL);
		Vec3d pos = context.getAbsolute(new Vec3d(1.5, 2.0, 1.5));
		friend.refreshPositionAndAngles(pos.x, pos.y, pos.z, 180.0F, 0.0F);
		context.assertTrue(Party.form(leader, friend), "party formed");
		return friend;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_drum_kit", tickLimit = 100)
	public void drumKitDeploysGroovesAndPacksAway(TestContext context) {
		ServerWorld world = context.getWorld();
		Item g = Items.GOLD_INGOT;
		Item l = Items.LEATHER;
		Item n = Items.NOTE_BLOCK;
		Item s = Items.STICK;
		Item i = Items.IRON_INGOT;
		Item a = Items.AIR;
		CraftingRecipeInput input = CraftingRecipeInput.create(3, 3, Arrays.stream(new Item[] {a, g, a, l, n, l, s, i, s})
				.map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
		ItemStack result = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world)
				.map(entry -> entry.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
		context.assertTrue(result.isOf(SoundwaveMod.FULL_DRUM_KIT), "recipe should give the drum kit: " + result);
		PlayerEntity player = drummer(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 5.5F);
		PlayerEntity friend = friend(context, player);
		context.runAtTick(1, () -> {
			pin(context, husk, 3.5, 4.0);
			context.assertTrue(DrumSkills.beat(world, player), "standing left click clashes the sticks");
			context.assertTrue(!DrumSkills.seated(player), "still standing");
		});
		context.runAtTick(3, () -> {
			context.assertTrue(DrumSkills.deploy(world, player), "the kit is set up");
			context.assertTrue(DrumSkills.seated(player), "sitting on the throne");
			context.assertTrue(!DrumSkills.deploy(world, player), "only one kit");
			friend.setHealth(10.0F);
			husk.setHealth(400.0F);
		});
		for (int k = 0; k < 4; k++) {
			int beat = k;
			context.runAtTick(5 + k * 6L, () -> {
				pin(context, husk, 3.5, 4.5);
				context.assertTrue(DrumSkills.beat(world, player), "beat " + beat + " should play");
				context.assertTrue(!DrumSkills.beat(world, player), "the same tick is too fast");
			});
		}
		context.runAtTick(30, () -> {
			context.assertTrue(DrumSkills.state(player).beat == 0 && DrumSkills.state(player).bars == 1, "one full bar");
			context.assertTrue(husk.getHealth() < 400.0F - DrumConfig.KICK_DAMAGE, "kick wave and snare hit: " + husk.getHealth());
			context.assertTrue(Resonance.stacks(husk) >= 2, "drum hits stack resonance: " + Resonance.stacks(husk));
			context.assertTrue(friend.getHealth() > 10.0F, "the beat heals the friend: " + friend.getHealth());
			context.assertTrue(friend.hasStatusEffect(StatusEffects.SPEED) && friend.hasStatusEffect(StatusEffects.HASTE),
					"tempo master speeds up the party");
			friend.setHealth(10.0F);
			context.assertTrue(DrumSkills.crash(world, player), "crash break");
			context.assertTrue(!DrumSkills.crash(world, player), "crash has a cooldown");
			context.assertTrue(friend.getHealth() >= 10.0F + DrumConfig.HEAL_CRASH - 0.01F, "crash heals at once: "
					+ friend.getHealth());
		});
		context.runAtTick(33, () -> {
			pin(context, husk, 3.5, 4.5);
			DrumSkills.roll(world, player, DrumConfig.TAP_TICKS);
			context.assertTrue(husk.hasStatusEffect(StatusEffects.SLOWNESS), "the roll slows");
		});
		context.runAtTick(35, () -> {
			pin(context, husk, 3.5, 4.5);
			context.assertTrue(DrumSkills.choke(world, player) == 1, "double kick & choke hits");
			context.assertTrue(husk.getVelocity().y > 0.2, "launched up: " + husk.getVelocity().y);
		});
		context.runAtTick(40, () -> {
			DrumSeatEntity seat = DrumSkills.seat(player);
			context.assertTrue(DrumSkills.retract(world, player), "pack the kit away");
			context.assertTrue(!DrumSkills.seated(player) && seat != null && seat.isRemoved(), "the kit is gone");
		});
		context.runAtTick(95, () -> {
			context.assertTrue(WaveFx.count() == 0, "orbs vanish: " + WaveFx.count());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_drum_solo", tickLimit = 220)
	public void thunderousSoloSetsUpTheKitAndPowersTheParty(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = drummer(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 6.5F, 5.5F);
		PlayerEntity friend = friend(context, player);
		context.assertTrue(DrumSolo.start(world, player), "the drum solo starts");
		context.assertTrue(DrumSkills.seated(player), "the solo sets up the kit first");
		context.assertTrue(!DrumSolo.start(world, player), "one solo at a time");
		context.assertTrue(!DrumSkills.toggleMode(world, player), "no mode switch during the solo");
		context.runAtTick(12, () -> {
			context.assertTrue(DrumSolo.steady(friend) && DrumSolo.steady(player), "knockback immunity for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.REGENERATION), "regeneration for the party");
			context.assertTrue(friend.getStatusEffect(StatusEffects.HASTE) != null
					&& friend.getStatusEffect(StatusEffects.HASTE).getAmplifier() == 2, "max attack speed for the party");
		});
		context.runAtTick(DrumConfig.SOLO_FINALE + 3, () ->
				context.assertTrue(husk.getHealth() < 400.0F - DrumConfig.SOLO_FINALE_DAMAGE * 0.8F, "beats and finale hit: "
						+ husk.getHealth()));
		context.runAtTick(DrumConfig.SOLO_TICKS + 25, () -> {
			context.assertTrue(!DrumSolo.playing(player), "solo ends");
			context.assertTrue(!DrumSolo.steady(friend) && !DrumSolo.steady(player), "the buff is taken back");
			context.assertTrue(!DrumSolo.start(world, player), "solo has a cooldown");
			context.assertTrue(DrumSkills.toggleMode(world, player) && DrumSkills.toggleMode(world, player),
					"switch to performance and back");
			context.assertTrue(!DrumSolo.start(world, player), "switching modes does not skip the battle cooldown");
			context.assertTrue(DrumSkills.retract(world, player), "pack the kit away");
			context.assertTrue(WaveFx.count() == 0, "effects are cleaned up: " + WaveFx.count());
			context.complete();
		});
	}
	private static PlayerEntity keyboardist(TestContext context, double x, double z) {
		PlayerEntity player = guitarist(context, x, z);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(SoundwaveMod.STAGE_SYNTH));
		player.setOnGround(true);
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_synth", tickLimit = 100)
	public void stageSynthShootsDeploysAndFolds(TestContext context) {
		ServerWorld world = context.getWorld();
		Item q = Items.QUARTZ;
		Item b = Items.BLACK_DYE;
		Item r = Items.REDSTONE;
		Item n = Items.NOTE_BLOCK;
		Item i = Items.IRON_INGOT;
		Item a = Items.AIR;
		CraftingRecipeInput input = CraftingRecipeInput.create(3, 3, Arrays.stream(new Item[] {q, b, q, r, n, r, i, a, i})
				.map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
		ItemStack result = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world)
				.map(entry -> entry.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
		context.assertTrue(result.isOf(SoundwaveMod.STAGE_SYNTH), "recipe should give the synth: " + result);
		PlayerEntity player = keyboardist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 6.5F);
		PlayerEntity friend = friend(context, player);
		context.runAtTick(1, () -> {
			pin(context, husk, 3.5, 6.5);
			context.assertTrue(SynthSkills.note(world, player), "mini keys fire a small orb");
			context.assertTrue(!SynthSkills.note(world, player), "too fast");
		});
		context.runAtTick(8, () -> {
			context.assertTrue(husk.getHealth() < 400.0F, "the mini orb hits: " + husk.getHealth());
			context.assertTrue(Resonance.stacks(husk) >= 1, "and leaves resonance");
			context.assertTrue(SynthSkills.deploy(world, player), "the keys are set up");
			context.assertTrue(SynthSkills.standing(player), "standing at the keys");
			husk.setHealth(400.0F);
		});
		for (int k = 0; k < 4; k++) {
			int note = k;
			context.runAtTick(10 + k * 6L, () -> {
				pin(context, husk, 3.5, 6.5);
				context.assertTrue(SynthSkills.note(world, player), "riff note " + note);
			});
		}
		context.runAtTick(40, () -> {
			context.assertTrue(SynthSkills.state(player).lead == 0, "the riff wraps after four notes");
			context.assertTrue(husk.getHealth() < 400.0F - SynthConfig.POWER_DAMAGE, "riff orbs and the powered burst hit: "
					+ husk.getHealth());
			friend.setHealth(10.0F);
			pin(context, husk, 3.5, 6.5);
			context.assertTrue(SynthSkills.stab(world, player), "chord stab");
			context.assertTrue(!SynthSkills.stab(world, player), "stab has a cooldown");
			context.assertTrue(friend.getHealth() >= 10.0F + SynthConfig.HEAL_STAB - 0.01F, "stab heals at once: "
					+ friend.getHealth());
		});
		context.runAtTick(48, () -> {
			pin(context, husk, 3.5, 5.5);
			SynthSkills.gliss(world, player, SynthConfig.TAP_TICKS);
			context.assertTrue(husk.hasStatusEffect(StatusEffects.SLOWNESS), "the glissando slows");
		});
		context.runAtTick(50, () -> {
			pin(context, husk, 3.5, 5.5);
			context.assertTrue(SynthSkills.drop(world, player) == 1, "the release shockwave hits");
			context.assertTrue(husk.getVelocity().y > 0.2, "launched up: " + husk.getVelocity().y);
		});
		context.runAtTick(55, () -> {
			SynthStandEntity stand = SynthSkills.stand(player);
			context.assertTrue(SynthSkills.retract(world, player), "fold the keys away");
			context.assertTrue(!SynthSkills.standing(player) && stand != null && stand.isRemoved(), "the stand is gone");
		});
		context.runAtTick(95, () -> {
			context.assertTrue(WaveFx.count() == 0, "orbs vanish: " + WaveFx.count());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_synth_solo", tickLimit = 220)
	public void synthFinaleSetsUpAndPowersTheParty(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = keyboardist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 4.5F, 5.5F);
		PlayerEntity friend = friend(context, player);
		context.assertTrue(SynthSolo.start(world, player), "the synth finale starts");
		context.assertTrue(SynthSkills.standing(player), "the finale sets up the keys first");
		context.assertTrue(!SynthSolo.start(world, player), "one solo at a time");
		context.assertTrue(!SynthSkills.toggleMode(world, player), "no mode switch during the solo");
		context.runAtTick(12, () -> {
			context.assertTrue(SynthSolo.steady(friend) && SynthSolo.steady(player), "knockback immunity for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.STRENGTH), "strength for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.REGENERATION), "regeneration for the party");
		});
		context.runAtTick(SynthConfig.SOLO_FINALE + 12, () ->
				context.assertTrue(husk.getHealth() < 400.0F - SynthConfig.SOLO_FINALE_DAMAGE, "arpeggios and the drop hit: "
						+ husk.getHealth()));
		context.runAtTick(SynthConfig.SOLO_TICKS + 25, () -> {
			context.assertTrue(!SynthSolo.playing(player), "solo ends");
			context.assertTrue(!SynthSolo.steady(friend) && !SynthSolo.steady(player), "the buff is taken back");
			context.assertTrue(!SynthSolo.start(world, player), "solo has a cooldown");
			context.assertTrue(SynthSkills.toggleMode(world, player) && SynthSkills.toggleMode(world, player),
					"switch to performance and back");
			context.assertTrue(!SynthSolo.start(world, player), "switching modes does not skip the battle cooldown");
			context.assertTrue(SynthSkills.retract(world, player), "fold the keys away");
			context.assertTrue(WaveFx.count() == 0, "effects are cleaned up: " + WaveFx.count());
			context.complete();
		});
	}

	private static PlayerEntity violinist(TestContext context, double x, double z) {
		PlayerEntity player = guitarist(context, x, z);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(SoundwaveMod.CONCERT_VIOLIN));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_violin", tickLimit = 120)
	public void concertViolinShootsPlucksAndPierces(TestContext context) {
		ServerWorld world = context.getWorld();
		Item s = Items.STRING;
		Item t = Items.STICK;
		Item p = Items.SPRUCE_PLANKS;
		Item n = Items.NOTE_BLOCK;
		Item a = Items.AIR;
		CraftingRecipeInput input = CraftingRecipeInput.create(3, 3, Arrays.stream(new Item[] {s, t, s, p, n, p, a, p, a})
				.map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
		ItemStack result = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world)
				.map(entry -> entry.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
		context.assertTrue(result.isOf(SoundwaveMod.CONCERT_VIOLIN), "recipe should give the violin: " + result);
		PlayerEntity player = violinist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 6.5F);
		PlayerEntity friend = friend(context, player);
		context.assertTrue(Inspect.start(world, player), "rosin and tune");
		context.runAtTick(1, () -> {
			pin(context, husk, 3.5, 6.5);
			context.assertTrue(ViolinSkills.spiccato(world, player), "spiccato fires a white orb");
			context.assertTrue(!Inspect.active(player), "playing cuts the tuning short");
			context.assertTrue(!ViolinSkills.spiccato(world, player), "too fast");
		});
		context.runAtTick(6, () -> {
			context.assertTrue(husk.getHealth() < 400.0F, "the spiccato orb hits: " + husk.getHealth());
			context.assertTrue(Resonance.stacks(husk) >= 1, "and leaves resonance");
			husk.setHealth(400.0F);
		});
		for (int k = 0; k < 3; k++) {
			int note = k + 1;
			context.runAtTick(8 + k * 6L, () -> {
				pin(context, husk, 3.5, 6.5);
				context.assertTrue(ViolinSkills.spiccato(world, player), "spiccato note " + note);
			});
		}
		context.runAtTick(28, () -> {
			context.assertTrue(ViolinSkills.state(player).note == 0, "the four notes wrap around");
			context.assertTrue(husk.getHealth() < 400.0F - ViolinConfig.ACCENT_DAMAGE, "the accented orb bursts: "
					+ husk.getHealth());
			friend.setHealth(10.0F);
			pin(context, husk, 3.5, 5.5);
			context.assertTrue(ViolinSkills.pizzicato(world, player), "pizzicato");
			context.assertTrue(!ViolinSkills.pizzicato(world, player), "pizzicato has a cooldown");
			context.assertTrue(friend.getHealth() >= 10.0F + ViolinConfig.HEAL_PIZZ - 0.01F, "pizzicato heals at once: "
					+ friend.getHealth());
			Vec3d push = husk.getVelocity();
			context.assertTrue(push.horizontalLength() > 0.3, "the ring wave knocks back: " + push);
		});
		HuskEntity behind = context.spawnEntity(EntityType.HUSK, 3.5F, 2.0F, 7.5F);
		behind.setAiDisabled(true);
		behind.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(400.0);
		behind.setHealth(400.0F);
		context.runAtTick(34, () -> {
			for (int i = 0; i <= ViolinConfig.CHARGE_MAX; i++) {
				ViolinSkills.legato(world, player, ViolinConfig.TAP_TICKS + i * ViolinConfig.CHARGE_INTERVAL);
			}
			context.assertTrue(ViolinSkills.state(player).charge == ViolinConfig.CHARGE_MAX, "the crescendo is full");
			context.assertTrue(Instruments.humming(player), "the legato sound is playing");
		});
		context.runAtTick(36, () -> {
			pin(context, husk, 3.5, 5.0);
			Vec3d at = context.getAbsolute(new Vec3d(3.5, 2.0, 7.5));
			behind.refreshPositionAndAngles(at.x, at.y, at.z, 180.0F, 0.0F);
			behind.setVelocity(Vec3d.ZERO);
			context.assertTrue(ViolinSkills.release(world, player) == 2, "the melody wave pierces both");
			context.assertTrue(ViolinSkills.state(player).charge == 0, "the energy is spent");
			context.assertTrue(!Instruments.humming(player), "letting go cuts the legato sound");
			context.assertTrue(ViolinSkills.release(world, player) == 0, "release has a cooldown");
		});
		context.runAtTick(100, () -> {
			context.assertTrue(ViolinSkills.orbs() == 0 && WaveFx.count() == 0, "orbs vanish: " + WaveFx.count());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_violin_solo", tickLimit = 220)
	public void paganiniCadenzaChasesAndPowersTheParty(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = violinist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 4.5F, 6.5F);
		PlayerEntity friend = friend(context, player);
		context.assertTrue(ViolinSolo.start(world, player), "the cadenza starts");
		context.assertTrue(!ViolinSolo.start(world, player), "one solo at a time");
		context.assertTrue(!ViolinSkills.toggleMode(world, player), "no mode switch during the solo");
		context.runAtTick(12, () -> {
			context.assertTrue(ViolinSolo.steady(friend) && ViolinSolo.steady(player), "knockback immunity for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.STRENGTH), "strength for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.REGENERATION), "regeneration for the party");
			friend.setHealth(8.0F);
		});
		context.runAtTick(40, () -> {
			context.assertTrue(husk.getHealth() < 400.0F, "homing orbs find the husk: " + husk.getHealth());
			context.assertTrue(Resonance.stacks(husk) >= 2, "resonance builds and is amplified: " + Resonance.stacks(husk));
			context.assertTrue(friend.getHealth() >= 14.0F, "the party keeps healing: " + friend.getHealth());
		});
		context.runAtTick(ViolinConfig.SOLO_FINALE + 12, () ->
				context.assertTrue(husk.getHealth() < 400.0F - ViolinConfig.SOLO_FINALE_DAMAGE, "the finale hits: "
						+ husk.getHealth()));
		context.runAtTick(ViolinConfig.SOLO_TICKS + 25, () -> {
			context.assertTrue(!ViolinSolo.playing(player), "solo ends");
			context.assertTrue(!ViolinSolo.steady(friend) && !ViolinSolo.steady(player), "the buff is taken back");
			context.assertTrue(!ViolinSolo.start(world, player), "solo has a cooldown");
			context.assertTrue(ViolinSkills.toggleMode(world, player) && ViolinSkills.toggleMode(world, player),
					"switch to performance and back");
			context.assertTrue(!ViolinSolo.start(world, player), "switching modes does not skip the battle cooldown");
			context.assertTrue(ViolinSkills.orbs() == 0 && WaveFx.count() == 0, "effects are cleaned up: " + WaveFx.count());
			context.complete();
		});
	}

	private static PlayerEntity saxophonist(TestContext context, double x, double z) {
		PlayerEntity player = guitarist(context, x, z);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(SoundwaveMod.ALTO_SAXOPHONE));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_alto", tickLimit = 120)
	public void altoSaxShootsBlastsAndPushes(TestContext context) {
		ServerWorld world = context.getWorld();
		Item b = Items.BAMBOO;
		Item g = Items.GOLD_INGOT;
		Item n = Items.NOTE_BLOCK;
		Item a = Items.AIR;
		CraftingRecipeInput input = CraftingRecipeInput.create(3, 3, Arrays.stream(new Item[] {a, a, b, g, n, g, g, g, a})
				.map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
		ItemStack result = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world)
				.map(entry -> entry.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
		context.assertTrue(result.isOf(SoundwaveMod.ALTO_SAXOPHONE), "recipe should give the alto sax: " + result);
		PlayerEntity player = saxophonist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 6.5F);
		PlayerEntity friend = friend(context, player);
		context.assertTrue(Inspect.start(world, player), "reed check");
		context.runAtTick(1, () -> {
			pin(context, husk, 3.5, 6.5);
			context.assertTrue(AltoSaxSkills.staccato(world, player), "staccato fires a white orb");
			context.assertTrue(!Inspect.active(player), "playing cuts the reed check short");
			context.assertTrue(!AltoSaxSkills.staccato(world, player), "too fast");
		});
		context.runAtTick(7, () -> {
			context.assertTrue(husk.getHealth() < 400.0F, "the staccato orb hits: " + husk.getHealth());
			context.assertTrue(Resonance.stacks(husk) >= 1, "and leaves resonance");
			husk.setHealth(400.0F);
		});
		for (int k = 0; k < 3; k++) {
			int note = k + 1;
			context.runAtTick(9 + k * 6L, () -> {
				pin(context, husk, 3.5, 6.5);
				context.assertTrue(AltoSaxSkills.staccato(world, player), "staccato note " + note);
			});
		}
		context.runAtTick(30, () -> {
			context.assertTrue(AltoSaxSkills.state(player).note == 0, "the four notes wrap around");
			context.assertTrue(husk.getHealth() < 400.0F - AltoSaxConfig.DOIT_DAMAGE, "the doit burst hits: "
					+ husk.getHealth());
			friend.setHealth(10.0F);
			pin(context, husk, 3.5, 4.0);
			context.assertTrue(AltoSaxSkills.blast(world, player), "brass blast");
			context.assertTrue(!AltoSaxSkills.blast(world, player), "blast has a cooldown");
			context.assertTrue(friend.getHealth() >= 10.0F + AltoSaxConfig.HEAL_BLAST - 0.01F, "blast heals at once: "
					+ friend.getHealth());
			Vec3d push = husk.getVelocity();
			context.assertTrue(push.horizontalLength() > 0.4, "the blast shoves back: " + push);
		});
		context.runAtTick(36, () -> {
			for (int i = 0; i <= AltoSaxConfig.CHARGE_MAX; i++) {
				AltoSaxSkills.overblow(world, player, AltoSaxConfig.TAP_TICKS + i * AltoSaxConfig.CHARGE_INTERVAL);
			}
			context.assertTrue(AltoSaxSkills.state(player).charge == AltoSaxConfig.CHARGE_MAX, "full breath");
			context.assertTrue(Instruments.humming(player), "the overblow sound is playing");
		});
		context.runAtTick(38, () -> {
			pin(context, husk, 3.5, 6.0);
			context.assertTrue(AltoSaxSkills.wave(world, player) == 1, "the melody wave hits");
			context.assertTrue(husk.getVelocity().horizontalLength() > 0.4, "and pushes: " + husk.getVelocity());
			context.assertTrue(!Instruments.humming(player), "letting go cuts the overblow sound");
			context.assertTrue(AltoSaxSkills.wave(world, player) == 0, "the wave has a cooldown");
		});
		context.runAtTick(100, () -> {
			context.assertTrue(WaveFx.count() == 0, "effects vanish: " + WaveFx.count());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_alto_solo", tickLimit = 220)
	public void altoBrassFinaleSpeedsUpTheParty(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = saxophonist(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 4.5F, 6.5F);
		PlayerEntity friend = friend(context, player);
		context.assertTrue(AltoSaxSolo.start(world, player), "the finale starts");
		context.assertTrue(!AltoSaxSolo.start(world, player), "one solo at a time");
		context.assertTrue(!AltoSaxSkills.toggleMode(world, player), "no mode switch during the solo");
		context.runAtTick(12, () -> {
			context.assertTrue(friend.hasStatusEffect(StatusEffects.SPEED), "speed for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.HASTE), "attack speed for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.REGENERATION), "regeneration for the party");
			friend.setHealth(8.0F);
		});
		context.runAtTick(40, () -> {
			context.assertTrue(husk.getHealth() < 400.0F, "the orbs find the husk: " + husk.getHealth());
			context.assertTrue(Resonance.stacks(husk) >= 2, "resonance builds fast: " + Resonance.stacks(husk));
			context.assertTrue(friend.getHealth() >= 14.0F, "the party keeps healing: " + friend.getHealth());
		});
		context.runAtTick(AltoSaxConfig.SOLO_FINALE + 12, () ->
				context.assertTrue(husk.getHealth() < 400.0F - AltoSaxConfig.SOLO_FINALE_DAMAGE, "the finale hits: "
						+ husk.getHealth()));
		context.runAtTick(AltoSaxConfig.SOLO_TICKS + 25, () -> {
			context.assertTrue(!AltoSaxSolo.playing(player), "solo ends");
			context.assertTrue(!AltoSaxSolo.start(world, player), "solo has a cooldown");
			context.assertTrue(AltoSaxSkills.toggleMode(world, player) && AltoSaxSkills.toggleMode(world, player),
					"switch to performance and back");
			context.assertTrue(!AltoSaxSolo.start(world, player), "switching modes does not skip the battle cooldown");
			context.assertTrue(WaveFx.count() == 0, "effects are cleaned up: " + WaveFx.count());
			context.complete();
		});
	}

	private static PlayerEntity dj(TestContext context, double x, double z) {
		PlayerEntity player = guitarist(context, x, z);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(SoundwaveMod.DJ_CONTROLLER));
		player.setOnGround(true);
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_dj", tickLimit = 110)
	public void djLaunchpadDeckScratchAndDrop(TestContext context) {
		ServerWorld world = context.getWorld();
		Item r = Items.REDSTONE;
		Item g = Items.GLOWSTONE_DUST;
		Item j = Items.JUKEBOX;
		Item n = Items.NOTE_BLOCK;
		Item i = Items.IRON_INGOT;
		Item a = Items.AIR;
		CraftingRecipeInput input = CraftingRecipeInput.create(3, 3, Arrays.stream(new Item[] {r, g, r, j, n, j, i, a, i})
				.map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
		ItemStack result = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world)
				.map(entry -> entry.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
		context.assertTrue(result.isOf(SoundwaveMod.DJ_CONTROLLER), "recipe should give the DJ controller: " + result);
		PlayerEntity player = dj(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 6.5F);
		PlayerEntity friend = friend(context, player);
		context.runAtTick(1, () -> {
			pin(context, husk, 3.5, 6.5);
			context.assertTrue(DjSkills.note(world, player), "a launchpad sample shot");
			context.assertTrue(!DjSkills.note(world, player), "too fast");
		});
		context.runAtTick(8, () -> {
			context.assertTrue(husk.getHealth() < 400.0F, "the launchpad orb hits: " + husk.getHealth());
			context.assertTrue(Resonance.stacks(husk) >= 1, "and leaves resonance");
			context.assertTrue(DjSkills.deploy(world, player), "the deck is set up");
			context.assertTrue(DjSkills.standing(player), "standing at the deck");
			husk.setHealth(400.0F);
		});
		for (int k = 0; k < 4; k++) {
			int layer = k;
			context.runAtTick(10 + k * 6L, () -> {
				pin(context, husk, 3.5, 6.5);
				context.assertTrue(DjSkills.note(world, player), "loop layer " + layer);
			});
		}
		context.runAtTick(40, () -> {
			context.assertTrue(DjSkills.state(player).pad == 0, "the loop wraps after four layers");
			context.assertTrue(husk.getHealth() < 400.0F - DjConfig.LOOP_DAMAGE, "loop orbs and the powered wave hit: "
					+ husk.getHealth());
			friend.setHealth(10.0F);
			pin(context, husk, 3.5, 4.5);
			context.assertTrue(DjSkills.scratch(world, player), "scratch");
			context.assertTrue(!DjSkills.scratch(world, player), "scratch has a cooldown");
			context.assertTrue(friend.getHealth() >= 10.0F + DjConfig.HEAL_SCRATCH - 0.01F, "scratch heals at once: "
					+ friend.getHealth());
			context.assertTrue(husk.getVelocity().horizontalLength() > 0.3, "and shoves back: " + husk.getVelocity());
		});
		context.runAtTick(48, () -> {
			pin(context, husk, 3.5, 6.5);
			DjSkills.buildup(world, player, DjConfig.TAP_TICKS);
			context.assertTrue(husk.hasStatusEffect(StatusEffects.SLOWNESS), "the build-up slows");
			context.assertTrue(husk.getVelocity().z < 0.0, "and pulls toward the deck: " + husk.getVelocity());
		});
		context.runAtTick(50, () -> {
			pin(context, husk, 3.5, 5.5);
			context.assertTrue(DjSkills.drop(world, player) == 1, "the drop hits");
			context.assertTrue(husk.getVelocity().y > 0.2, "launched up: " + husk.getVelocity().y);
			context.assertTrue(!Instruments.humming(player), "the build-up sound stops");
		});
		context.runAtTick(55, () -> {
			DjStandEntity stand = DjSkills.stand(player);
			context.assertTrue(DjSkills.retract(world, player), "pack the deck away");
			context.assertTrue(!DjSkills.standing(player) && stand != null && stand.isRemoved(), "the stand is gone");
		});
		context.runAtTick(100, () -> {
			context.assertTrue(WaveFx.count() == 0, "effects vanish: " + WaveFx.count());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_dj_solo", tickLimit = 220)
	public void headlinerDropSetsUpAndSpeedsUpTheParty(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = dj(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 4.5F, 5.5F);
		PlayerEntity friend = friend(context, player);
		context.assertTrue(DjSolo.start(world, player), "the headliner drop starts");
		context.assertTrue(DjSkills.standing(player), "it sets up the deck first");
		context.assertTrue(!DjSolo.start(world, player), "one solo at a time");
		context.assertTrue(!DjSkills.toggleMode(world, player), "no mode switch during the solo");
		context.runAtTick(12, () -> {
			context.assertTrue(friend.hasStatusEffect(StatusEffects.SPEED), "speed for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.HASTE), "attack speed for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.REGENERATION), "regeneration for the party");
		});
		context.runAtTick(DjConfig.SOLO_DROP + 14, () ->
				context.assertTrue(husk.getHealth() < 400.0F - DjConfig.SOLO_DROP_DAMAGE, "the drop hits: " + husk.getHealth()));
		context.runAtTick(DjConfig.SOLO_TICKS + 25, () -> {
			context.assertTrue(!DjSolo.playing(player), "solo ends");
			context.assertTrue(!DjSolo.start(world, player), "solo has a cooldown");
			context.assertTrue(DjSkills.toggleMode(world, player) && DjSkills.toggleMode(world, player),
					"switch to performance and back");
			context.assertTrue(!DjSolo.start(world, player), "switching modes does not skip the battle cooldown");
			context.assertTrue(DjSkills.retract(world, player), "pack the deck away");
			context.assertTrue(WaveFx.count() == 0, "effects are cleaned up: " + WaveFx.count());
			context.complete();
		});
	}

	private static PlayerEntity singer(TestContext context, double x, double z) {
		PlayerEntity player = guitarist(context, x, z);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(SoundwaveMod.VOCAL_MIC));
		player.setOnGround(true);
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_vocal", tickLimit = 110)
	public void vocalMicSingsShoutsAndHitsTheHighNote(TestContext context) {
		ServerWorld world = context.getWorld();
		Item b = Items.IRON_BARS;
		Item i = Items.IRON_INGOT;
		Item n = Items.NOTE_BLOCK;
		Item a = Items.AIR;
		CraftingRecipeInput input = CraftingRecipeInput.create(3, 3, Arrays.stream(new Item[] {a, b, a, a, i, a, a, n, a})
				.map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
		ItemStack result = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world)
				.map(entry -> entry.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
		context.assertTrue(result.isOf(SoundwaveMod.VOCAL_MIC), "recipe should give the vocal mic: " + result);
		PlayerEntity player = singer(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 3.5F, 6.5F);
		PlayerEntity friend = friend(context, player);
		context.runAtTick(1, () -> {
			pin(context, husk, 3.5, 6.5);
			context.assertTrue(VocalSkills.note(world, player), "a handheld vocal line");
			context.assertTrue(!VocalSkills.note(world, player), "too fast");
		});
		context.runAtTick(8, () -> {
			context.assertTrue(husk.getHealth() < 400.0F, "the vocal orb hits: " + husk.getHealth());
			context.assertTrue(Resonance.stacks(husk) >= 1, "and leaves resonance");
			context.assertTrue(VocalSkills.deploy(world, player), "the mic stand is set up");
			context.assertTrue(VocalSkills.standing(player), "standing at the mic");
			husk.setHealth(400.0F);
		});
		for (int k = 0; k < 4; k++) {
			int note = k;
			context.runAtTick(10 + k * 6L, () -> {
				pin(context, husk, 3.5, 6.5);
				context.assertTrue(VocalSkills.note(world, player), "scale note " + note);
			});
		}
		context.runAtTick(40, () -> {
			context.assertTrue(VocalSkills.state(player).note == 0, "the scale wraps after four notes");
			context.assertTrue(husk.getHealth() < 400.0F - VocalConfig.NOTE_DAMAGE, "scale orbs and the powered burst hit: "
					+ husk.getHealth());
			friend.setHealth(10.0F);
			pin(context, husk, 3.5, 4.5);
			context.assertTrue(VocalSkills.shout(world, player), "shout");
			context.assertTrue(!VocalSkills.shout(world, player), "shout has a cooldown");
			context.assertTrue(friend.getHealth() >= 10.0F + VocalConfig.HEAL_SHOUT - 0.01F, "the shout heals at once: "
					+ friend.getHealth());
			context.assertTrue(husk.getVelocity().horizontalLength() > 0.3, "and shoves back: " + husk.getVelocity());
		});
		context.runAtTick(48, () -> {
			pin(context, husk, 3.5, 6.5);
			Resonance.consume(husk); // 앞선 연타로 공명이 가득 차 있다
			husk.setHealth(400.0F);
			VocalSkills.highNote(world, player, VocalConfig.TAP_TICKS);
			context.assertTrue(Instruments.humming(player), "the high note sounds");
			context.assertTrue(Resonance.stacks(husk) >= 1, "the high note stacks resonance ahead");
			context.assertTrue(husk.getHealth() < 400.0F, "and hits: " + husk.getHealth());
		});
		context.runAtTick(50, () -> {
			pin(context, husk, 3.5, 7.5);
			husk.setHealth(400.0F);
			context.assertTrue(VocalSkills.release(world, player) >= 1, "the release wave hits");
			context.assertTrue(husk.getHealth() < 400.0F, "release damage: " + husk.getHealth());
			context.assertTrue(!Instruments.humming(player), "the high note sound stops");
		});
		context.runAtTick(55, () -> {
			VocalStandEntity stand = VocalSkills.stand(player);
			context.assertTrue(VocalSkills.retract(world, player), "back to the handheld mic");
			context.assertTrue(!VocalSkills.standing(player) && stand != null && stand.isRemoved(), "the stand is gone");
		});
		context.runAtTick(100, () -> {
			context.assertTrue(WaveFx.count() == 0, "effects vanish: " + WaveFx.count());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sw_vocal_solo", tickLimit = 220)
	public void symphonicFinaleSetsUpAndRallitesTheParty(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = singer(context, 3.5, 1.5);
		HuskEntity husk = husk(context, 4.5F, 6.5F);
		PlayerEntity friend = friend(context, player);
		context.assertTrue(VocalSolo.start(world, player), "the vocal finale starts");
		context.assertTrue(VocalSkills.standing(player), "it sets up the mic stand first");
		context.assertTrue(!VocalSolo.start(world, player), "one solo at a time");
		context.assertTrue(!VocalSkills.toggleMode(world, player), "no mode switch during the solo");
		context.runAtTick(12, () -> {
			context.assertTrue(friend.hasStatusEffect(StatusEffects.STRENGTH), "attack for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.RESISTANCE), "morale for the party");
			context.assertTrue(friend.hasStatusEffect(StatusEffects.REGENERATION), "regeneration for the party");
		});
		context.runAtTick(VocalConfig.SOLO_FINALE + 14, () ->
				context.assertTrue(husk.getHealth() < 400.0F - VocalConfig.SOLO_FINALE_DAMAGE, "the finale hits: " + husk.getHealth()));
		context.runAtTick(VocalConfig.SOLO_TICKS + 25, () -> {
			context.assertTrue(!VocalSolo.playing(player), "solo ends");
			context.assertTrue(!VocalSolo.start(world, player), "solo has a cooldown");
			context.assertTrue(VocalSkills.toggleMode(world, player) && VocalSkills.toggleMode(world, player),
					"switch to performance and back");
			context.assertTrue(!VocalSolo.start(world, player), "switching modes does not skip the battle cooldown");
			context.assertTrue(VocalSkills.retract(world, player), "back to the handheld mic");
			context.assertTrue(WaveFx.count() == 0, "effects are cleaned up: " + WaveFx.count());
			context.complete();
		});
	}
}
