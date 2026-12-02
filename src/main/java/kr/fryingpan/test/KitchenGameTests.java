package kr.fryingpan.test;

import kr.fryingpan.motion.Keyframes;
import kr.fryingpan.motion.PoseBlender;
import kr.fryingpan.KitchenMotion;
import kr.fryingpan.KitchenTabLayout;
import kr.fryingpan.EnchantTab;
import net.minecraft.util.Identifier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.ItemGroups;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.HashSet;
import kr.fryingpan.MeatHookConfig;
import kr.fryingpan.MeatHookMath;
import kr.fryingpan.MeatHookSkills;
import kr.fryingpan.ModelFlag;
import kr.fryingpan.KnifeBlockItem;
import kr.fryingpan.KnifeConfig;
import kr.fryingpan.KnifeSkills;
import kr.fryingpan.PizzaConfig;
import kr.fryingpan.PizzaCutterItem;
import kr.fryingpan.PizzaSkills;
import kr.fryingpan.Orders;
import kr.fryingpan.CustomerEntity;
import kr.fryingpan.FoodMonsters;
import kr.fryingpan.FoodMonsterEntity;
import kr.fryingpan.KitchenRewards;
import kr.fryingpan.CleaverBleed;
import kr.fryingpan.ShearSkills;
import kr.fryingpan.Overheat;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.recipe.input.SmithingRecipeInput;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.Entity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.Block;
import java.util.Map;
import kr.fryingpan.Synergy;
import kr.fryingpan.MadChefEntity;
import kr.fryingpan.KitchenMaterials;
import kr.fryingpan.KitchenBoss;
import kr.fryingpan.FryingPanMod;
import kr.fryingpan.BoneLadleItem;
import kr.fryingpan.EspressoConfig;
import kr.fryingpan.EspressoMachineItem;
import kr.fryingpan.EspressoOverdose;
import kr.fryingpan.LadleGeyser;
import kr.fryingpan.NoodleConfig;
import kr.fryingpan.PurgatoryConfig;
import kr.fryingpan.PurgatoryCleaverItem;
import kr.fryingpan.NoodleFeast;
import kr.fryingpan.NoodleMakerItem;
import kr.fryingpan.BasketConfig;
import kr.fryingpan.BreadConfig;
import kr.fryingpan.BreadSlice;
import kr.fryingpan.CarverConfig;
import kr.fryingpan.CarverFlurry;
import kr.fryingpan.CarverItem;
import kr.fryingpan.SkewerConfig;
import kr.fryingpan.SkewerInferno;
import kr.fryingpan.BasketHaul;
import kr.fryingpan.FryBasketItem;
import kr.fryingpan.WaffleConfig;
import kr.fryingpan.WaffleIronItem;
import kr.fryingpan.WafflePress;
import kr.fryingpan.WaffleSkills;
import kr.fryingpan.LadleSkills;
import kr.fryingpan.LadleConfig;
import kr.fryingpan.PressureCookerItem;
import kr.fryingpan.PressureOverdrive;
import kr.fryingpan.PressureSkills;
import kr.fryingpan.PressureConfig;
import kr.fryingpan.ElectricChainsawItem;
import kr.fryingpan.ChainsawReaper;
import kr.fryingpan.ChainsawSkills;
import kr.fryingpan.ChainsawConfig;
import kr.fryingpan.GloveRush;
import kr.fryingpan.HammerSkills;
import kr.fryingpan.InductionSkills;
import kr.fryingpan.KitchenEnchants;
import kr.fryingpan.IronWokBlast;
import kr.fryingpan.IronWokConfig;
import kr.fryingpan.IronWokItem;
import kr.fryingpan.HexCurse;
import kr.fryingpan.HexDollConfig;
import kr.fryingpan.HexDollItem;
import kr.fryingpan.HexFinisher;
import kr.fryingpan.HexRitual;
import kr.fryingpan.HexSkills;
import kr.fryingpan.KitchenWeapons;
import net.minecraft.block.LeveledCauldronBlock;
import kr.fryingpan.KitchenFoods;
import kr.fryingpan.ColdSnap;
import kr.fryingpan.FridgeChill;
import kr.fryingpan.FridgeConfig;
import kr.fryingpan.FridgeItem;
import kr.fryingpan.FridgeSkills;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.mob.PathAwareEntity;
import kr.fryingpan.KitchenTestHooks;
import kr.fryingpan.GluttonyConfig;
import kr.fryingpan.HarvestConfig;
import kr.fryingpan.HarvestItem;
import kr.fryingpan.EclipseConfig;
import kr.fryingpan.EclipseItem;
import kr.fryingpan.RevolveConfig;
import kr.fryingpan.RevolveItem;
import kr.fryingpan.TwinConfig;
import kr.fryingpan.TwinItem;
import kr.fryingpan.HourglassConfig;
import kr.fryingpan.HourglassItem;
import kr.fryingpan.SilverwareItem;
import kr.fryingpan.MixerSkills;
import kr.fryingpan.RecipeUnlock;
import kr.fryingpan.SkillCooldowns;
import kr.fryingpan.Stuns;
import kr.fryingpan.Tenderize;
import kr.fryingpan.TongsSkills;
import kr.fryingpan.PizzaWheelItem;
import kr.fryingpan.WheelConfig;
import kr.fryingpan.WheelShredder;
import kr.fryingpan.WheelSkills;
import kr.fryingpan.WokConfig;
import kr.fryingpan.WokHeat;
import kr.fryingpan.WokSkills;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.entity.SpawnReason;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.EnchantmentTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Direction;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/** ./gradlew runGametest 로 실제 서버에서 확인하는 자동 테스트 */
public class KitchenGameTests implements FabricGameTest {
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "shield")
	public void panShieldBlocksOnlyFrontAttacks(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 3.5, 0.0F);
		PlayerEntity front = player(context, 3.5, 5.5, 180.0F);
		PlayerEntity back = player(context, 3.5, 1.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.FRYING_PAN));
		player.getMainHandStack().use(world, player, Hand.MAIN_HAND);
		context.assertTrue(player.isUsingItem(), "right click should raise the pan");

		float health = player.getHealth();
		player.damage(world, world.getDamageSources().playerAttack(front), 6.0F);
		context.assertTrue(player.getHealth() == health, "front attack should be blocked");

		player.timeUntilRegen = 0;
		player.damage(world, world.getDamageSources().playerAttack(back), 4.0F);
		context.assertTrue(player.getHealth() < health, "attack from behind should hurt");

		health = player.getHealth();
		player.timeUntilRegen = 0;
		player.stopUsingItem();
		player.damage(world, world.getDamageSources().playerAttack(front), 4.0F);
		context.assertTrue(player.getHealth() < health, "lowered pan should not block");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "roll", tickLimit = 60)
	public void giantRollHitsSeveralTargets(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 0.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.ROLLING_PIN));
		CowEntity left = cow(context, 2.5F, 3.5F);
		CowEntity right = cow(context, 4.5F, 4.5F);
		KitchenTestHooks.roll(player);
		context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) > 0, "giant pin should appear");
		context.waitAndRun(30, () -> {
			context.assertTrue(left.getHealth() < left.getMaxHealth(), "left cow should be hit");
			context.assertTrue(right.getHealth() < right.getMaxHealth(), "right cow should be hit");
			context.assertTrue(left.isAlive() && right.isAlive(), "roll damage should be low");
			context.assertTrue(left.getVelocity().z > 0.3, "roll should knock targets forward");
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 0, "giant pin should be removed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "press", tickLimit = 60)
	public void pressDamagesAndSlows(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 0.5, 0.0F);
		player.setPitch(28.0F); // 약 3블록 앞 바닥을 조준
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.ROLLING_PIN));
		CowEntity cow = cow(context, 3.5F, 4.0F);
		KitchenTestHooks.press(player);
		context.waitAndRun(35, () -> {
			context.assertTrue(!cow.isAlive() || cow.hasStatusEffect(StatusEffects.SLOWNESS), "press should flatten the cow");
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 0, "giant pin should be removed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "spin", tickLimit = 60)
	public void rightClickSpinHitsAllAround(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 3.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.ROLLING_PIN));
		CowEntity front = cow(context, 3.5F, 5.5F);
		CowEntity back = cow(context, 3.5F, 1.5F);
		CowEntity far = cow(context, 7.5F, 7.5F); // 범위 밖
		player.getMainHandStack().use(world, player, Hand.MAIN_HAND);
		context.assertTrue(KitchenTestHooks.giantPins(world) == 1, "giant pin should appear");
		context.assertTrue(player.getItemCooldownManager().isCoolingDown(player.getMainHandStack()), "cooldown should start");
		player.getMainHandStack().use(world, player, Hand.MAIN_HAND);
		context.assertTrue(KitchenTestHooks.giantPins(world) == 1, "cooldown should stop a second spin");
		context.waitAndRun(20, () -> {
			context.assertTrue(front.getHealth() < front.getMaxHealth(), "front cow should be hit");
			context.assertTrue(back.getHealth() < back.getMaxHealth(), "back cow should be hit");
			context.assertTrue(far.getHealth() == far.getMaxHealth(), "far cow should be safe");
			context.assertTrue(back.getVelocity().z < -0.3, "targets should be pushed outward");
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "giant pin should be removed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "flame", tickLimit = 60)
	public void torchBurnsOnlyAheadAndCooksKills(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 2.5, 0.0F);
		player.setPitch(25.0F);
		ItemStack torch = new ItemStack(FryingPanMod.CULINARY_TORCH);
		player.setStackInHand(Hand.MAIN_HAND, torch);
		CowEntity front = cow(context, 3.5F, 4.5F);
		CowEntity back = cow(context, 3.5F, 0.8F);
		front.setHealth(2.0F);
		torch.use(world, player, Hand.MAIN_HAND);
		context.assertTrue(player.isUsingItem(), "right click should start spraying");
		torch.getItem().usageTick(world, player, torch, torch.getMaxUseTime(player));
		context.assertTrue(!front.isAlive(), "front cow should die to the flame");
		context.assertTrue(back.getHealth() == back.getMaxHealth() && !back.isOnFire(), "cow behind should be safe");
		context.waitAndRun(10, () -> {
			context.assertTrue(items(context, Items.COOKED_BEEF) > 0, "torched cow should drop cooked beef");
			context.assertTrue(items(context, Items.BEEF) == 0, "no raw beef expected");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "cook", tickLimit = 60)
	public void torchCooksDroppedMeat(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setPitch(31.0F);
		ItemStack torch = new ItemStack(FryingPanMod.CULINARY_TORCH);
		player.setStackInHand(Hand.MAIN_HAND, torch);
		Vec3d pos = context.getAbsolute(new Vec3d(3.5, 2.1, 4.0));
		ItemEntity meat = new ItemEntity(world, pos.x, pos.y, pos.z, new ItemStack(Items.PORKCHOP, 3), 0.0, 0.0, 0.0);
		world.spawnEntity(meat);
		for (int tick = 0; tick < 25; tick++) {
			torch.getItem().usageTick(world, player, torch, torch.getMaxUseTime(player) - tick);
		}
		context.assertTrue(meat.getStack().isOf(Items.COOKED_PORKCHOP) && meat.getStack().getCount() == 3,
				"dropped meat should be cooked, was " + meat.getStack());
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "bomb", tickLimit = 80)
	public void gasCanisterExplodesAndReloads(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 0.5, 0.0F);
		player.setPitch(25.0F);
		ItemStack torch = new ItemStack(FryingPanMod.CULINARY_TORCH);
		player.setStackInHand(Hand.MAIN_HAND, torch);
		CowEntity first = cow(context, 2.5F, 4.5F);
		CowEntity second = cow(context, 4.5F, 4.5F);
		KitchenTestHooks.bomb(player);
		context.assertTrue(KitchenTestHooks.giantPins(world) == 1, "canister should be flying");
		context.assertTrue(player.getItemCooldownManager().isCoolingDown(torch), "reload should start");
		torch.use(world, player, Hand.MAIN_HAND);
		context.assertTrue(!player.isUsingItem(), "cannot spray while reloading");
		context.waitAndRun(45, () -> {
			context.assertTrue(first.getHealth() < first.getMaxHealth() || !first.isAlive(), "blast should hit first cow");
			context.assertTrue(second.getHealth() < second.getMaxHealth() || !second.isAlive(), "blast should hit second cow");
			context.assertTrue(player.getHealth() == player.getMaxHealth(), "owner should be safe");
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "canister should be gone");
			context.expectBlock(Blocks.STONE, 3, 1, 4);
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "combo", tickLimit = 60)
	public void mixerHitsEveryTimeWithoutKnockback(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		ItemStack mixer = new ItemStack(FryingPanMod.HAND_MIXER);
		player.setStackInHand(Hand.MAIN_HAND, mixer);
		CowEntity cow = cow(context, 3.5F, 3.0F);
		chargeAttack(player);
		player.attack(cow);
		float first = cow.getHealth();
		context.assertTrue(first < cow.getMaxHealth(), "first hit should land");
		chargeAttack(player);
		player.attack(cow);
		context.assertTrue(cow.getHealth() < first, "second hit in the same tick should land too");
		context.assertTrue(cow.getVelocity().horizontalLength() < 0.01, "no knockback, was " + cow.getVelocity());
		context.waitAndRun(3, () -> {
			context.assertTrue(KitchenTestHooks.spinning(player.getMainHandStack()), "beaters should be spinning");
			context.assertTrue(!cow.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE)
					.hasModifier(MixerSkills.BRACE_ID), "temporary resistance should be removed");
		});
		context.waitAndRun(20, () -> {
			context.assertTrue(!KitchenTestHooks.spinning(player.getMainHandStack()), "beaters should stop");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "vortex", tickLimit = 60)
	public void vortexPullsOnlyTargetsAhead(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 2.0, 0.0F);
		player.setPitch(10.0F);
		ItemStack mixer = new ItemStack(FryingPanMod.HAND_MIXER);
		player.setStackInHand(Hand.MAIN_HAND, mixer);
		CowEntity front = cow(context, 3.5F, 6.5F);
		CowEntity back = cow(context, 3.5F, 0.5F);
		mixer.use(world, player, Hand.MAIN_HAND);
		context.assertTrue(player.isUsingItem(), "right click should start the vortex");
		mixer.getItem().usageTick(world, player, mixer, mixer.getMaxUseTime(player));
		context.assertTrue(front.getVelocity().z < -0.2, "front cow should be pulled, was " + front.getVelocity());
		context.assertTrue(front.getHealth() < front.getMaxHealth(), "front cow should be hurt");
		context.assertTrue(back.getHealth() == back.getMaxHealth() && back.getVelocity().z < 0.01, "back cow is safe");
		context.waitAndRun(5, () -> {
			player.stopUsingItem();
		});
		context.waitAndRun(10, () -> {
			context.assertTrue(player.getItemCooldownManager().isCoolingDown(player.getMainHandStack()),
					"cooldown should start after release");
			player.getMainHandStack().use(world, player, Hand.MAIN_HAND);
			context.assertTrue(!player.isUsingItem(), "cannot restart while cooling down");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "turbo", tickLimit = 150)
	public void turboShocksThenOverheats(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		ItemStack mixer = new ItemStack(FryingPanMod.HAND_MIXER);
		player.setStackInHand(Hand.MAIN_HAND, mixer);
		CowEntity cow = cow(context, 3.5F, 3.0F);
		double speed = player.getAttributeValue(EntityAttributes.ATTACK_SPEED);
		KitchenTestHooks.turbo(player);
		context.assertTrue(player.getAttributeValue(EntityAttributes.ATTACK_SPEED) > speed + 5.0, "turbo speed");
		chargeAttack(player);
		player.attack(cow);
		context.assertTrue(cow.getHealth() <= cow.getMaxHealth() - 1.9F, "melee plus shock, was " + cow.getHealth());
		context.assertTrue(cow.hasStatusEffect(StatusEffects.SLOWNESS), "shock should stun");
		context.waitAndRun(110, () -> {
			context.assertTrue(player.getAttributeValue(EntityAttributes.ATTACK_SPEED) < speed + 0.1, "turbo ended");
			context.assertTrue(player.hasStatusEffect(StatusEffects.SLOWNESS), "overheat should slow the user");
			context.assertTrue(player.getItemCooldownManager().isCoolingDown(player.getMainHandStack()), "overheat lock");
			KitchenTestHooks.turbo(player);
			context.assertTrue(player.getAttributeValue(EntityAttributes.ATTACK_SPEED) < speed + 0.1, "turbo on cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pinch", tickLimit = 60)
	public void tongsPinchStunsAndCloses(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.KITCHEN_TONGS));
		CowEntity cow = tough(cow(context, 3.5F, 3.0F), 40.0F);
		chargeAttack(player);
		player.attack(cow);
		context.assertTrue(cow.getHealth() < cow.getMaxHealth(), "pinch should hurt");
		context.assertTrue(cow.hasStatusEffect(StatusEffects.SLOWNESS), "pinch should stun");
		context.waitAndRun(2, () -> context.assertTrue(KitchenTestHooks.spinning(player.getMainHandStack()),
				"tongs should close"));
		context.waitAndRun(20, () -> {
			context.assertTrue(!KitchenTestHooks.spinning(player.getMainHandStack()), "tongs should open again");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "flip", tickLimit = 60)
	public void tongsFlipAndWellDone(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setPitch(25.0F);
		ItemStack tongs = new ItemStack(FryingPanMod.KITCHEN_TONGS);
		player.setStackInHand(Hand.MAIN_HAND, tongs);
		CowEntity cow = tough(cow(context, 3.5F, 3.5F), 40.0F);
		tongs.use(world, player, Hand.MAIN_HAND);
		context.assertTrue(cow.getVelocity().y > 0.5, "cow should fly up, was " + cow.getVelocity());
		context.assertTrue(cow.isOnFire() && cow.getHealth() >= 29.5F, "raw flip has no blast, was " + cow.getHealth());
		context.assertTrue(player.getItemCooldownManager().isCoolingDown(tongs), "flip cooldown");

		PlayerEntity second = player(context, 1.5, 4.5, -90.0F);
		second.setPitch(25.0F);
		ItemStack other = new ItemStack(FryingPanMod.KITCHEN_TONGS);
		second.setStackInHand(Hand.MAIN_HAND, other);
		cow.discard();
		CowEntity burning = tough(cow(context, 3.5F, 4.5F), 22.0F);
		CowEntity near = cow(context, 5.0F, 4.5F);
		burning.setOnFireFor(5.0F);
		other.use(world, second, Hand.MAIN_HAND);
		context.assertTrue(!burning.isAlive(), "well done should finish a burning cow, was " + burning.getHealth());
		context.assertTrue(near.getHealth() < near.getMaxHealth() && near.isOnFire(), "blast should reach the neighbour");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "grab", tickLimit = 60)
	public void tongsGrabDragsAndThrows(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setPitch(15.0F);
		ItemStack tongs = new ItemStack(FryingPanMod.KITCHEN_TONGS);
		player.setStackInHand(Hand.MAIN_HAND, tongs);
		CowEntity cow = tough(cow(context, 3.5F, 4.0F), 40.0F);
		KitchenTestHooks.grab(player);
		context.assertTrue(TongsSkills.isHeld(cow), "cow should be grabbed");
		context.assertTrue(cow.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) == 0.0, "held cow cannot walk");
		CowEntity bystander = cow(context, 1.0F, 5.5F);
		bystander.damage(world, world.getDamageSources().mobAttack(cow), 4.0F);
		context.assertTrue(bystander.getHealth() == bystander.getMaxHealth(), "held cow cannot attack");
		player.setYaw(-90.0F); // 오른쪽을 보면 따라온다
		context.waitAndRun(3, () -> {
			Vec3d offset = cow.getPos().subtract(player.getPos());
			context.assertTrue(offset.x > 1.2 && Math.abs(offset.z) < 0.5, "cow should follow the view, was " + offset);
			float before = cow.getHealth();
			tongs.use(world, player, Hand.MAIN_HAND);
			context.assertTrue(!TongsSkills.isHeld(cow), "throw releases");
			context.assertTrue(cow.getVelocity().x > 1.0, "thrown along the view, was " + cow.getVelocity());
			context.assertTrue(cow.getHealth() < before, "throw hurts");
			context.assertTrue(cow.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) > 0.0, "speed restored");
			KitchenTestHooks.grab(player);
			context.assertTrue(!TongsSkills.isHeld(cow), "grab is on cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "slam", tickLimit = 60)
	public void tongsSlamHitsHard(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.KITCHEN_TONGS));
		CowEntity cow = tough(cow(context, 3.5F, 3.5F), 60.0F);
		KitchenTestHooks.grab(player);
		context.waitAndRun(3, () -> {
			KitchenTestHooks.slam(player);
			context.assertTrue(!TongsSkills.isHeld(cow), "slam releases");
			context.assertTrue(cow.getHealth() <= 42.5F, "slam damage, was " + cow.getHealth());
			context.assertTrue(Math.abs(cow.getY() - context.getAbsolute(new Vec3d(0.0, 2.0, 0.0)).y) < 0.1,
					"cow should be on the floor, was " + cow.getY());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "escape", tickLimit = 200)
	public void grabbedPlayerCanStruggleFree(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity caster = player(context, 3.5, 1.5, 0.0F);
		ServerPlayerEntity victim = context.createMockCreativeServerPlayerInWorld();
		Vec3d start = context.getAbsolute(new Vec3d(3.5, 2.0, 3.5));
		victim.requestTeleport(start.x, start.y, start.z);
		caster.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.KITCHEN_TONGS));
		KitchenTestHooks.grab(caster);
		context.assertTrue(TongsSkills.isHeld(victim), "player should be grabbed");
		for (int tick = 3; tick <= 60; tick += 3) {
			context.waitAndRun(tick, () -> KitchenTestHooks.struggle(victim));
		}
		context.waitAndRun(10, () -> {
			context.assertTrue(TongsSkills.isHeld(victim), "a few presses are not enough");
			double distance = victim.getEyePos().distanceTo(caster.getEyePos());
			context.assertTrue(distance < 2.8, "victim should hang in front, was " + distance);
		});
		context.waitAndRun(65, () -> {
			context.assertTrue(!TongsSkills.isHeld(victim), "mashing should break free");
			context.assertTrue(victim.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) > 0.0, "speed restored");
			PlayerEntity another = player(context, 3.5, 1.5, 0.0F);
			another.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.KITCHEN_TONGS));
			victim.requestTeleport(start.x, start.y, start.z);
			KitchenTestHooks.grab(another);
			context.assertTrue(!TongsSkills.isHeld(victim), "briefly immune after escaping");
			world.getServer().getPlayerManager().remove(victim);
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "enchant")
	public void enchantmentsFitTheRightWeapon(TestContext context) {
		ItemStack pan = new ItemStack(FryingPanMod.FRYING_PAN);
		ItemStack pin = new ItemStack(FryingPanMod.ROLLING_PIN);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.WEIGHT, KitchenEnchants.RIPOSTE, KitchenEnchants.SIZZLE)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(pan) && !entry.value().isAcceptableItem(pin), "pan only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.GIANT, KitchenEnchants.LONG_ROLL, KitchenEnchants.STICKY)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(pin) && !entry.value().isAcceptableItem(pan), "pin only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		for (RegistryKey<Enchantment> key : List.of(Enchantments.SHARPNESS, Enchantments.FIRE_ASPECT,
				Enchantments.KNOCKBACK, Enchantments.LOOTING)) {
			Enchantment vanilla = enchantment(context, key).value();
			context.assertTrue(vanilla.isAcceptableItem(pan) && vanilla.isAcceptableItem(pin), "vanilla: " + key.getValue());
		}
		ItemStack torch = new ItemStack(FryingPanMod.CULINARY_TORCH);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.HIGH_HEAT, KitchenEnchants.LONG_NOZZLE,
				KitchenEnchants.BIG_BLAST, KitchenEnchants.QUICK_RELOAD)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(torch) && !entry.value().isAcceptableItem(pan)
					&& !entry.value().isAcceptableItem(pin), "torch only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.LOOTING).value().isAcceptableItem(torch), "looting on torch");
		ItemStack mixer = new ItemStack(FryingPanMod.HAND_MIXER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.BEATER_EDGE, KitchenEnchants.STRONG_SUCTION,
				KitchenEnchants.HIGH_VOLTAGE, KitchenEnchants.COOLING_FAN)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(mixer) && !entry.value().isAcceptableItem(pan)
					&& !entry.value().isAcceptableItem(torch), "mixer only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(!enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(mixer),
				"no sharpness on the mixer");
		ItemStack tongs = new ItemStack(FryingPanMod.KITCHEN_TONGS);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.FIRM_GRIP, KitchenEnchants.LONG_TONGS,
				KitchenEnchants.WELL_DONE, KitchenEnchants.POWER_THROW)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(tongs) && !entry.value().isAcceptableItem(pan)
					&& !entry.value().isAcceptableItem(mixer), "tongs only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(tongs),
				"sharpness on tongs");
		ItemStack gloves = new ItemStack(FryingPanMod.RUBBER_GLOVES);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.COMBO_BURST, KitchenEnchants.WEAVING,
				KitchenEnchants.RETURN_THROW, KitchenEnchants.RUSH_MASTER)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(gloves) && !entry.value().isAcceptableItem(pan)
					&& !entry.value().isAcceptableItem(tongs), "gloves only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		for (RegistryKey<Enchantment> key : List.of(Enchantments.SHARPNESS, Enchantments.FIRE_ASPECT,
				Enchantments.KNOCKBACK, Enchantments.LOOTING)) {
			context.assertTrue(enchantment(context, key).value().isAcceptableItem(gloves), "vanilla on gloves: " + key.getValue());
		}
		pan.addEnchantment(enchantment(context, KitchenEnchants.WEIGHT), 3);
		context.assertTrue(KitchenEnchants.level(pan, KitchenEnchants.WEIGHT) == 3, "weight level should be read");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "critical")
	public void panCriticalOnlyWhileFalling(TestContext context) {
		PlayerEntity player = player(context, 3.5, 3.5, 0.0F);
		CowEntity cow = cow(context, 3.5F, 5.5F);
		DamageSource source = context.getWorld().getDamageSources().playerAttack(player);
		float base = (float) player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE);

		player.setOnGround(true);
		context.assertTrue(FryingPanMod.FRYING_PAN.getBonusAttackDamage(cow, base, source) == 0.0F, "no crit on ground");
		player.setOnGround(false);
		player.fallDistance = 1.0F;
		float total = (base + FryingPanMod.FRYING_PAN.getBonusAttackDamage(cow, base, source)) * 1.5F;
		context.assertTrue(Math.abs(total - base * 2.0F) < 0.001F, "falling crit should be 2x");
		context.assertTrue(FryingPanMod.FRYING_PAN.getBonusAttackDamage(cow, base * 0.5F, source) == 0.0F, "no crit when not charged");

		// 실제 공격 과정에서도 2배가 들어가는지 확인
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.FRYING_PAN));
		chargeAttack(player);
		float health = cow.getHealth();
		player.attack(cow);
		float dealt = health - cow.getHealth();
		context.assertTrue(Math.abs(dealt - base * 2.0F) < 0.001F, "real critical hit should deal 2x, dealt " + dealt);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "riposte")
	public void riposteReturnsDamage(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 3.5, 0.0F);
		PlayerEntity front = player(context, 3.5, 5.5, 180.0F);
		ItemStack pan = new ItemStack(FryingPanMod.FRYING_PAN);
		pan.addEnchantment(enchantment(context, KitchenEnchants.RIPOSTE), 2);
		player.setStackInHand(Hand.MAIN_HAND, pan);
		pan.use(world, player, Hand.MAIN_HAND);
		float mine = player.getHealth();
		float theirs = front.getHealth();
		player.damage(world, world.getDamageSources().playerAttack(front), 6.0F);
		context.assertTrue(player.getHealth() == mine, "attack should be blocked");
		context.assertTrue(front.getHealth() < theirs, "attacker should take damage back");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "giant", tickLimit = 100)
	public void giantEnchantWidensRoll(TestContext context) {
		floor(context);
		CowEntity far = cow(context, 4.4F, 3.5F); // 기본 폭 바깥
		PlayerEntity plain = player(context, 0.5, 0.5, 0.0F);
		plain.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.ROLLING_PIN));
		KitchenTestHooks.roll(plain);
		context.waitAndRun(30, () -> {
			context.assertTrue(far.getHealth() == far.getMaxHealth(), "plain roll should miss");
			PlayerEntity giant = player(context, 0.5, 0.5, 0.0F);
			ItemStack pin = new ItemStack(FryingPanMod.ROLLING_PIN);
			pin.addEnchantment(enchantment(context, KitchenEnchants.GIANT), 3);
			giant.setStackInHand(Hand.MAIN_HAND, pin);
			KitchenTestHooks.roll(giant);
			context.waitAndRun(40, () -> {
				context.assertTrue(far.getHealth() < far.getMaxHealth(), "giant roll should reach");
				context.complete();
			});
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "recipe")
	public void harderRecipesCraft(TestContext context) {
		Item d = Items.DIAMOND;
		Item c = KitchenMaterials.CHROME_INGOT;
		Item k = KitchenMaterials.KITCHEN_CORE;
		Item s = Items.STICK;
		Item n = Items.AIR;
		craft(context, FryingPanMod.FRYING_PAN, n, d, c, d, k, d, Items.LEATHER, n, n);
		craft(context, FryingPanMod.ROLLING_PIN, c, d, s, d, Items.OAK_LOG, d, s, d, c);
		craft(context, FryingPanMod.CULINARY_TORCH, n, c, Items.FLINT_AND_STEEL, d, k, d, n, c, n);
		craft(context, FryingPanMod.HAND_MIXER, n, k, n, d, Items.REDSTONE_BLOCK, d, c, n, c);
		craft(context, FryingPanMod.KITCHEN_TONGS, c, n, c, d, n, d, n, k, n);
		Item p2 = Items.PINK_DYE;
		Item sl = Items.SLIME_BALL;
		craft(context, FryingPanMod.RUBBER_GLOVES, p2, n, p2, sl, k, sl, d, c, d);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "glovecombo", tickLimit = 40)
	public void gloveThirdPunchBurstsThroughAndPushes(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 2.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.RUBBER_GLOVES));
		CowEntity main = tough(cow(context, 3.5F, 4.0F), 100.0F);
		CowEntity side = tough(cow(context, 5.0F, 4.0F), 100.0F);
		CowEntity back = tough(cow(context, 3.5F, 0.8F), 100.0F);
		for (int step = 0; step < 2; step++) {
			KitchenTestHooks.punch(player, step);
			chargeAttack(player);
			player.attack(main);
		}
		context.assertTrue(main.getHealth() < 100.0F, "jab and straight should hurt");
		context.assertTrue(main.getVelocity().horizontalLength() < 0.05, "first two punches should not push");
		context.assertTrue(side.getHealth() == 100.0F, "no area damage before the third punch");
		float before = main.getHealth();
		KitchenTestHooks.punch(player, 2);
		chargeAttack(player);
		player.attack(main);
		context.assertTrue(before - main.getHealth() >= 6.9F, "third punch should add burst damage: " + (before - main.getHealth()));
		context.assertTrue(main.getVelocity().z > 0.5, "third punch should push hard");
		context.assertTrue(side.getHealth() < 100.0F, "burst should reach a target beside");
		context.assertTrue(back.getHealth() == 100.0F, "burst should not reach behind");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "gloveorder", tickLimit = 40)
	public void gloveComboNeedsTheRightOrder(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 2.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.RUBBER_GLOVES));
		CowEntity main = tough(cow(context, 3.5F, 4.0F), 100.0F);
		CowEntity side = tough(cow(context, 5.0F, 4.0F), 100.0F);
		for (int step : new int[] {0, 2, 2}) {
			KitchenTestHooks.punch(player, step);
			chargeAttack(player);
			player.attack(main);
		}
		context.assertTrue(side.getHealth() == 100.0F, "skipping a punch should not burst");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "gloveweave")
	public void gloveWeavingDodgesSometimes(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 3.5, 0.0F);
		PlayerEntity enemy = player(context, 3.5, 5.5, 180.0F);
		ItemStack gloves = new ItemStack(FryingPanMod.RUBBER_GLOVES);
		player.setStackInHand(Hand.MAIN_HAND, gloves);
		context.assertTrue(Math.abs(KitchenTestHooks.dodgeChance(player) - 0.25F) < 0.001F, "idle dodge 25%");

		int dodged = 0;
		for (int i = 0; i < 600; i++) {
			player.setHealth(player.getMaxHealth());
			player.timeUntilRegen = 0;
			KitchenTestHooks.forgetDodge(player);
			player.damage(world, world.getDamageSources().playerAttack(enemy), 2.0F);
			if (player.getHealth() == player.getMaxHealth()) {
				dodged++;
			}
		}
		context.assertTrue(dodged > 90 && dodged < 210, "about a quarter should be dodged: " + dodged);

		gloves.use(world, player, Hand.MAIN_HAND);
		context.assertTrue(player.isUsingItem(), "right click should guard");
		context.assertTrue(Math.abs(KitchenTestHooks.dodgeChance(player) - 0.45F) < 0.001F, "guard dodge 45%");
		float taken = 0.0F;
		for (int i = 0; i < 100 && taken == 0.0F; i++) {
			player.setHealth(player.getMaxHealth());
			player.timeUntilRegen = 0;
			KitchenTestHooks.forgetDodge(player);
			player.damage(world, world.getDamageSources().playerAttack(enemy), 10.0F);
			taken = player.getMaxHealth() - player.getHealth();
		}
		context.assertTrue(Math.abs(taken - 4.0F) < 0.01F, "guard should cut damage by 60%: " + taken);

		player.stopUsingItem();
		gloves.addEnchantment(enchantment(context, KitchenEnchants.WEAVING), 3);
		context.assertTrue(Math.abs(KitchenTestHooks.dodgeChance(player) - 0.40F) < 0.001F, "weaving enchant");

		player.setHealth(player.getMaxHealth());
		player.timeUntilRegen = 0;
		player.damage(world, world.getDamageSources().onFire(), 5.0F);
		context.assertTrue(Math.abs(player.getMaxHealth() - player.getHealth() - 1.0F) < 0.01F, "fire cut by 80%");
		player.setHealth(player.getMaxHealth());
		player.timeUntilRegen = 0;
		player.damage(world, world.getDamageSources().lightningBolt(), 10.0F);
		context.assertTrue(Math.abs(player.getMaxHealth() - player.getHealth() - 2.0F) < 0.01F, "shock cut by 80%");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "glovecatch", tickLimit = 40)
	public void gloveCatchesAndThrowsBackArrows(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		ItemStack gloves = new ItemStack(FryingPanMod.RUBBER_GLOVES);
		player.setStackInHand(Hand.MAIN_HAND, gloves);
		gloves.use(world, player, Hand.MAIN_HAND);
		ArrowEntity arrow = new ArrowEntity(world, player.getX(), player.getY() + 1.2, player.getZ() + 2.0,
				new ItemStack(Items.ARROW), null);
		arrow.setVelocity(0.0, 0.0, -1.0);
		world.spawnEntity(arrow);
		gloves.getItem().usageTick(world, player, gloves, gloves.getMaxUseTime(player));
		context.assertTrue(arrow.isRemoved(), "guard should grab the arrow");
		context.assertTrue(KitchenTestHooks.caught(player) == 1, "one arrow should be held");
		player.stopUsingItem();
		context.waitAndRun(2, () -> {
			context.assertTrue(KitchenTestHooks.caught(player) == 0, "release should throw it");
			List<? extends ArrowEntity> thrown = world.getEntitiesByType(EntityType.ARROW,
					entity -> entity.getOwner() == player);
			context.assertTrue(thrown.size() == 1, "thrown arrow should belong to the player");
			context.assertTrue(thrown.get(0).getVelocity().z > 1.5, "thrown arrow should fly twice as fast forward");
			thrown.get(0).discard();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "glovebehind", tickLimit = 40)
	public void gloveCannotCatchFromBehind(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 3.5, 0.0F);
		ItemStack gloves = new ItemStack(FryingPanMod.RUBBER_GLOVES);
		player.setStackInHand(Hand.MAIN_HAND, gloves);
		gloves.use(world, player, Hand.MAIN_HAND);
		ArrowEntity arrow = new ArrowEntity(world, player.getX(), player.getY() + 1.2, player.getZ() - 2.0,
				new ItemStack(Items.ARROW), null);
		arrow.setVelocity(0.0, 0.0, 1.0);
		world.spawnEntity(arrow);
		gloves.getItem().usageTick(world, player, gloves, gloves.getMaxUseTime(player));
		context.assertTrue(!arrow.isRemoved(), "arrows from behind are not caught");
		arrow.discard();
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "gloverush", tickLimit = 90)
	public void gloveRushHitsRepeatedlyThenBursts(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.RUBBER_GLOVES));
		CowEntity front = tough(cow(context, 3.5F, 3.5F), 200.0F);
		CowEntity back = tough(cow(context, 3.5F, 0.4F), 200.0F);
		KitchenTestHooks.rush(player);
		context.assertTrue(GloveRush.isRushing(player), "F should start the rush");
		context.waitAndRun(25, () -> {
			context.assertTrue(front.getHealth() < 190.0F, "barrage should keep hitting: " + front.getHealth());
			context.assertTrue(front.getVelocity().horizontalLength() < 0.05, "barrage should hold the target in place");
		});
		context.waitAndRun(60, () -> {
			context.assertTrue(200.0F - front.getHealth() >= 40.0F, "18 hits and a finisher: " + front.getHealth());
			context.assertTrue(back.getHealth() == 200.0F, "target behind is safe");
			context.assertTrue(front.getVelocity().z > 0.8, "finisher should launch the target");
			context.assertTrue(!GloveRush.isRushing(player), "rush should end");
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 0, "fists should be cleaned up");
			KitchenTestHooks.rush(player);
			context.assertTrue(!GloveRush.isRushing(player), "cooldown should block a second rush");
			context.complete();
		});
	}

	/** 테스트용 플레이어는 시간이 흐르지 않으므로 공격 게이지와 타격 간격을 직접 푼다. */
	private static void chargeAttack(PlayerEntity player) {
		KitchenTestHooks.readyAttack(player);
		try {
			Field field = LivingEntity.class.getDeclaredField("lastAttackedTicks");
			field.setAccessible(true);
			field.setInt(player, 100);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "cleavercombo")
	public void cleaverThirdChopHitsInALine(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 1.2, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.CHINESE_CLEAVER));
		CowEntity main = tough(cow(context, 3.5F, 2.8F), 200.0F);
		CowEntity behind = tough(cow(context, 3.5F, 5.0F), 200.0F);
		CowEntity side = tough(cow(context, 6.5F, 3.5F), 200.0F);
		for (int step = 0; step < 2; step++) {
			cleave(player, main, step);
		}
		context.assertTrue(behind.getHealth() == 200.0F, "no line damage before the third chop");
		float before = main.getHealth();
		cleave(player, main, 2);
		context.assertTrue(before - main.getHealth() >= 6.9F, "third chop should add damage: " + (before - main.getHealth()));
		context.assertTrue(200.0F - behind.getHealth() >= 15.9F, "line should deal 1.6x: " + (200.0F - behind.getHealth()));
		context.assertTrue(side.getHealth() == 200.0F, "line should not reach aside");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "cleaverguard")
	public void cleaverThirdChopBreaksGuard(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 1.2, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.CHINESE_CLEAVER));
		CowEntity cow = tough(cow(context, 3.5F, 2.8F), 200.0F);
		cleave(player, cow, 0);
		cleave(player, cow, 1);
		PlayerEntity guard = player(context, 3.5, 3.0, 180.0F);
		guard.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.FRYING_PAN));
		guard.getMainHandStack().use(world, guard, Hand.MAIN_HAND);
		context.assertTrue(guard.isUsingItem(), "pan should be raised");
		float health = guard.getHealth();
		cleave(player, guard, 2);
		context.assertTrue(!guard.isUsingItem(), "third chop should break the guard");
		context.assertTrue(guard.getHealth() < health, "third chop should land");
		context.assertTrue(guard.getItemCooldownManager().isCoolingDown(guard.getMainHandStack()), "guard should be disabled");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "cleaverbleed", tickLimit = 60)
	public void cleaverBleedStacksTicksAndBursts(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.CHINESE_CLEAVER));
		player.setHealth(10.0F);
		CowEntity cow = tough(cow(context, 3.5F, 3.0F), 200.0F);
		for (int i = 0; i < 5; i++) {
			cow.timeUntilRegen = 0;
			chargeAttack(player);
			player.attack(cow);
		}
		context.assertTrue(CleaverBleed.stacks(cow) == 5, "stacks should cap at five: " + CleaverBleed.stacks(cow));
		float health = cow.getHealth();
		context.waitAndRun(15, () -> {
			context.assertTrue(health - cow.getHealth() >= 1.9F, "bleeding should tick: " + (health - cow.getHealth()));
			float before = cow.getHealth();
			cow.timeUntilRegen = 0;
			chargeAttack(player);
			player.attack(cow);
			context.assertTrue(before - cow.getHealth() >= 10.9F, "burst should hurt: " + (before - cow.getHealth()));
			context.assertTrue(CleaverBleed.stacks(cow) == 0, "burst should consume stacks");
			context.assertTrue(player.getHealth() >= 12.9F, "burst should heal");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "cleaverdash")
	public void cleaverDrawDashCutsThroughAndProtects(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 0.5, 0.0F);
		ItemStack cleaver = new ItemStack(FryingPanMod.CHINESE_CLEAVER);
		player.setStackInHand(Hand.MAIN_HAND, cleaver);
		CowEntity first = tough(cow(context, 3.5F, 2.5F), 200.0F);
		CowEntity second = tough(cow(context, 4.0F, 5.0F), 200.0F);
		int max = cleaver.getMaxUseTime(player);
		double start = player.getZ();
		cleaver.getItem().onStoppedUsing(cleaver, world, player, max - 5);
		context.assertTrue(player.getZ() == start, "short charge should not dash");
		cleaver.getItem().onStoppedUsing(cleaver, world, player, max - 12);
		context.assertTrue(player.getZ() - start > 6.0, "should dash forward: " + (player.getZ() - start));
		for (CowEntity cow : List.of(first, second)) {
			context.assertTrue(200.0F - cow.getHealth() >= 15.9F, "path target should be cut");
			context.assertTrue(CleaverBleed.stacks(cow) == 3, "path target should bleed");
		}
		float health = player.getHealth();
		player.damage(world, world.getDamageSources().mobAttack(first), 5.0F);
		context.assertTrue(player.getHealth() == health, "dash should be invulnerable");
		context.assertTrue(player.getItemCooldownManager().isCoolingDown(cleaver), "dash cooldown");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "cleaverstorm", tickLimit = 80)
	public void cleaverStormStrikesAndCleansUp(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 0.5, 0.0F);
		player.setPitch(11.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.CHINESE_CLEAVER));
		CowEntity cow = tough(cow(context, 3.5F, 5.0F), 200.0F);
		KitchenTestHooks.cleaverStorm(player);
		context.assertTrue(KitchenTestHooks.giantPins(world) == 16, "sixteen blades: " + KitchenTestHooks.giantPins(world));
		KitchenTestHooks.cleaverStorm(player);
		context.assertTrue(KitchenTestHooks.giantPins(world) == 16, "no second storm");
		context.waitAndRun(50, () -> {
			context.assertTrue(200.0F - cow.getHealth() >= 33.0F, "storm should hit many times: " + (200.0F - cow.getHealth()));
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "blades should be removed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "cleaverenchant")
	public void cleaverHasEnchantsAndRecipe(TestContext context) {
		ItemStack cleaver = new ItemStack(FryingPanMod.CHINESE_CLEAVER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.DEEP_CUT, KitchenEnchants.BUTCHER,
				KitchenEnchants.QUICK_DRAW, KitchenEnchants.THOUSAND_BLADES)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(cleaver)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.RUBBER_GLOVES)), "cleaver only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		for (RegistryKey<Enchantment> key : List.of(Enchantments.SHARPNESS, Enchantments.FIRE_ASPECT,
				Enchantments.KNOCKBACK, Enchantments.LOOTING)) {
			context.assertTrue(enchantment(context, key).value().isAcceptableItem(cleaver), "vanilla: " + key.getValue());
		}
		craft(context, FryingPanMod.CHINESE_CLEAVER, Items.DIAMOND, Items.DIAMOND, KitchenMaterials.CHROME_INGOT,
				Items.DIAMOND, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.CHROME_INGOT, Items.STICK, Items.AIR, Items.AIR);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "gauge")
	public void kitchenWeaponsHaveNoAttackGauge(TestContext context) {
		PlayerEntity player = player(context, 3.5, 3.5, 0.0F);
		for (Item item : List.of(FryingPanMod.FRYING_PAN, FryingPanMod.CULINARY_TORCH, FryingPanMod.HAND_MIXER,
				FryingPanMod.KITCHEN_TONGS, FryingPanMod.RUBBER_GLOVES, FryingPanMod.CHINESE_CLEAVER, FryingPanMod.INDUCTION)) {
			player.setStackInHand(Hand.MAIN_HAND, new ItemStack(item));
			player.resetLastAttackedTicks();
			context.assertTrue(player.getAttackCooldownProgress(0.0F) == 1.0F, "no gauge: " + item);
		}
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
		player.resetLastAttackedTicks();
		context.assertTrue(player.getAttackCooldownProgress(0.0F) < 1.0F, "swords keep the gauge");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pace", tickLimit = 40)
	public void attackPaceIgnoresTooFastHits(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.FRYING_PAN));
		CowEntity cow = tough(cow(context, 3.5F, 3.0F), 200.0F);
		KitchenTestHooks.readyAttack(player);
		player.attack(cow);
		float first = cow.getHealth();
		context.assertTrue(first < 200.0F, "first hit should land");
		player.attack(cow);
		context.assertTrue(cow.getHealth() == first, "instant second hit should be ignored");
		context.waitAndRun(12, () -> {
			player.attack(cow); // 간격이 지나면 대상의 무적 시간과 상관없이 들어간다.
			context.assertTrue(cow.getHealth() < first, "hit after the interval should land");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "inductionbash")
	public void inductionBashBuildsPowerAndShocks(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		ItemStack induction = new ItemStack(FryingPanMod.INDUCTION);
		player.setStackInHand(Hand.MAIN_HAND, induction);
		CowEntity cow = tough(cow(context, 3.5F, 3.0F), 400.0F);
		CowEntity near = tough(cow(context, 5.0F, 3.0F), 400.0F);
		chargeAttack(player);
		player.attack(cow);
		context.assertTrue(InductionSkills.power(player) == 1, "power 1: " + InductionSkills.power(player));
		context.assertTrue(cow.hasStatusEffect(StatusEffects.SLOWNESS), "bash should stagger");
		context.assertTrue(near.getHealth() == 400.0F, "no burst at low power");
		for (int i = 0; i < 10; i++) {
			chargeAttack(player);
			player.attack(cow);
		}
		context.assertTrue(InductionSkills.power(player) == 9, "power caps at nine");
		context.assertTrue(near.getHealth() < 400.0F, "full power should burst around");
		CustomModelDataComponent data = induction.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		context.assertTrue(data != null && data.getFloat(0) == 9.0F, "model should show nine");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "inductionpulse", tickLimit = 40)
	public void inductionPulseHitsConeAndEatsArrows(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 1.2, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.INDUCTION));
		CowEntity front = tough(cow(context, 3.5F, 4.0F), 100.0F);
		CowEntity back = tough(cow(context, 3.5F, 0.3F), 100.0F);
		ArrowEntity arrow = context.spawnEntity(EntityType.ARROW, 3.5F, 3.5F, 3.0F);
		arrow.setVelocity(0.0, 0.0, -0.6);
		player.getMainHandStack().use(world, player, Hand.MAIN_HAND);
		context.assertTrue(front.getHealth() <= 94.1F, "pulse should shock: " + front.getHealth());
		context.assertTrue(front.hasStatusEffect(StatusEffects.SLOWNESS)
				&& front.hasStatusEffect(StatusEffects.MINING_FATIGUE), "pulse should paralyze");
		context.assertTrue(back.getHealth() == 100.0F, "target behind is safe");
		context.assertTrue(arrow.isRemoved(), "arrow should vaporize");
		context.assertTrue(player.getItemCooldownManager().isCoolingDown(player.getMainHandStack()), "pulse cooldown");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "inductionult", tickLimit = 120)
	public void inductionOverdriveStunsAndRestores(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.INDUCTION));
		CreeperEntity creeper = context.spawnEntity(EntityType.CREEPER, 3.5F, 2.0F, 5.0F);
		creeper.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(200.0);
		creeper.setHealth(200.0F);
		creeper.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 600));
		creeper.setFuseSpeed(1);
		KitchenTestHooks.overdrive(player);
		context.waitAndRun(15, () -> {
			context.assertTrue(creeper.getHealth() <= 182.1F, "overdrive damage: " + creeper.getHealth());
			context.assertTrue(Stuns.isStunned(creeper) && creeper.isAiDisabled(), "creeper should be stunned");
			context.assertTrue(!creeper.hasStatusEffect(StatusEffects.STRENGTH), "buffs should be stripped");
			context.assertTrue(creeper.getFuseSpeed() < 0, "fuse should reset");
			context.assertTrue(InductionSkills.power(player) == 9, "overdrive leaves full power");
		});
		context.waitAndRun(90, () -> {
			context.assertTrue(!Stuns.isStunned(creeper) && !creeper.isAiDisabled(), "AI should come back");
			creeper.discard();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "inductionenchant")
	public void inductionAndNewGloveEnchants(TestContext context) {
		ItemStack induction = new ItemStack(FryingPanMod.INDUCTION);
		ItemStack gloves = new ItemStack(FryingPanMod.RUBBER_GLOVES);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.OVERCLOCK, KitchenEnchants.WIDE_COIL,
				KitchenEnchants.RESIDUAL_FIELD, KitchenEnchants.FAST_CHARGE)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(induction) && !entry.value().isAcceptableItem(gloves),
					"induction only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.SHOCKWAVE, KitchenEnchants.TASTY_HIT)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(gloves) && !entry.value().isAcceptableItem(induction),
					"gloves only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		for (RegistryKey<Enchantment> key : List.of(Enchantments.SHARPNESS, Enchantments.FIRE_ASPECT,
				Enchantments.KNOCKBACK, Enchantments.LOOTING)) {
			context.assertTrue(enchantment(context, key).value().isAcceptableItem(induction), "vanilla: " + key.getValue());
		}
		Item g = Items.BLACK_STAINED_GLASS;
		Item d = Items.DIAMOND;
		craft(context, FryingPanMod.INDUCTION, g, g, g, d, KitchenMaterials.KITCHEN_CORE, d, KitchenMaterials.CHROME_INGOT,
				Items.REDSTONE_BLOCK, KitchenMaterials.CHROME_INGOT);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sauceketchup", tickLimit = 40)
	public void ketchupMarksTargetAndKeepsItsPace(TestContext context) {
		floor(context);
		PlayerEntity player = sauce(context);
		CowEntity cow = tough(cow(context, 3.5F, 4.0F), 100.0F);
		KitchenTestHooks.ketchup(player);
		KitchenTestHooks.ketchup(player); // 간격이 안 지나 무시된다.
		context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 1, "one blob in flight");
		context.waitAndRun(8, () -> {
			context.assertTrue(Math.abs(100.0F - cow.getHealth() - 9.0F) < 0.1F, "one ketchup hit: " + cow.getHealth());
			context.assertTrue(cow.hasStatusEffect(StatusEffects.GLOWING) && cow.hasStatusEffect(StatusEffects.SLOWNESS), "marked");
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 0, "blob removed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "saucemix", tickLimit = 60)
	public void bothSaucesExplodeAroundTheTarget(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = sauce(context);
		ItemStack bottles = player.getMainHandStack();
		CowEntity cow = tough(cow(context, 3.5F, 4.0F), 100.0F);
		CowEntity near = tough(cow(context, 5.2F, 4.0F), 100.0F);
		bottles.getItem().usageTick(world, player, bottles, bottles.getMaxUseTime(player));
		context.waitAndRun(6, () -> {
			context.assertTrue(cow.getHealth() < 100.0F && near.getHealth() == 100.0F, "mustard alone does not explode");
			KitchenTestHooks.ketchup(player);
		});
		context.waitAndRun(24, () -> {
			context.assertTrue(100.0F - near.getHealth() >= 4.9F, "explosion should splash: " + near.getHealth());
			context.assertTrue(100.0F - cow.getHealth() >= 15.6F, "mustard, ketchup and blast: " + cow.getHealth());
			float before = near.getHealth();
			bottles.getItem().usageTick(world, player, bottles, bottles.getMaxUseTime(player));
			context.waitAndRun(6, () -> {
				context.assertTrue(near.getHealth() < before, "mustard on ketchup mark explodes again");
				context.complete();
			});
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sauceflood", tickLimit = 160)
	public void sauceFloodLeavesAPuddleAndCleansUp(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = sauce(context);
		player.setPitch(25.0F);
		CowEntity cow = tough(cow(context, 3.5F, 4.5F), 400.0F);
		KitchenTestHooks.flood(player);
		context.waitAndRun(20, () -> context.assertTrue(cow.hasStatusEffect(StatusEffects.SLOWNESS), "puddle should slow"));
		context.waitAndRun(130, () -> {
			context.assertTrue(400.0F - cow.getHealth() >= 30.0F, "barrage and puddle: " + (400.0F - cow.getHealth()));
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "blobs removed");
			float health = cow.getHealth();
			KitchenTestHooks.flood(player);
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0 && cow.getHealth() == health, "flood cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "sauceenchant")
	public void sauceHasEnchantsAndRecipe(TestContext context) {
		ItemStack bottles = new ItemStack(FryingPanMod.SAUCE_BOTTLES);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.THICK_SAUCE, KitchenEnchants.SWEET_BURST,
				KitchenEnchants.STICKY_SAUCE, KitchenEnchants.SQUEEZE_MASTER)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(bottles)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.INDUCTION)), "sauce only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.LOOTING).value().isAcceptableItem(bottles), "looting");
		craft(context, FryingPanMod.SAUCE_BOTTLES, Items.RED_DYE, Items.AIR, Items.YELLOW_DYE, Items.DIAMOND,
				Items.SLIME_BALL, Items.DIAMOND, KitchenMaterials.CHROME_INGOT, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.CHROME_INGOT);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hammerstack", tickLimit = 200)
	public void tenderizerShredsArmorAndRaisesDamage(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = hammer(context);
		CowEntity cow = tough(cow(context, 3.5F, 3.0F), 200.0F);
		cow.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(10.0);
		pound(player, cow, 0);
		context.assertTrue(Tenderize.stacks(cow) == 1, "first hit gives one stack: " + Tenderize.stacks(cow));
		context.assertTrue(200.0F - cow.getHealth() >= 4.0F, "armored target takes true damage: " + cow.getHealth());
		context.assertTrue(!cow.hasStatusEffect(StatusEffects.SLOWNESS), "first hit does not stagger");
		pound(player, cow, 1);
		context.assertTrue(Tenderize.stacks(cow) == 3, "second hit gives two stacks: " + Tenderize.stacks(cow));
		context.assertTrue(cow.hasStatusEffect(StatusEffects.SLOWNESS), "second hit staggers");
		pound(player, cow, 0);
		pound(player, cow, 0);
		context.assertTrue(Tenderize.stacks(cow) == 4, "stacks are capped");
		context.assertTrue(Math.abs(cow.getAttributeValue(EntityAttributes.ARMOR) - 4.0) < 0.01, "armor -60%");
		cow.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(0.0);
		float before = cow.getHealth();
		cow.timeUntilRegen = 0;
		cow.damage(world, world.getDamageSources().generic(), 10.0F);
		context.assertTrue(Math.abs(before - cow.getHealth() - 13.2F) < 0.1F, "+32% damage: " + (before - cow.getHealth()));
		cow.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(10.0);
		context.waitAndRun(130, () -> {
			context.assertTrue(Tenderize.stacks(cow) == 0, "stacks expire");
			context.assertTrue(Math.abs(cow.getAttributeValue(EntityAttributes.ARMOR) - 10.0) < 0.01, "armor restored");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hammerquake", tickLimit = 60)
	public void quakeSmashHitsLineAndCircle(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = hammer(context);
		ItemStack hammer = player.getMainHandStack();
		CowEntity front = tough(cow(context, 3.5F, 5.8F), 100.0F);
		CowEntity beside = tough(cow(context, 1.4F, 1.2F), 100.0F);
		CowEntity outside = tough(cow(context, 7.2F, 5.0F), 100.0F);
		hammer.getItem().onStoppedUsing(hammer, world, player, hammer.getMaxUseTime(player) - 3);
		context.assertTrue(!player.getItemCooldownManager().isCoolingDown(hammer), "short charge does nothing");
		hammer.getItem().onStoppedUsing(hammer, world, player, hammer.getMaxUseTime(player) - 12);
		context.assertTrue(player.getItemCooldownManager().isCoolingDown(hammer), "quake has a cooldown");
		context.waitAndRun(8, () -> {
			context.assertTrue(100.0F - front.getHealth() >= 12.9F, "line hit: " + front.getHealth());
			context.assertTrue(100.0F - beside.getHealth() >= 12.9F, "circle hit: " + beside.getHealth());
			context.assertTrue(outside.getHealth() == 100.0F, "outside is safe: " + outside.getHealth());
			context.assertTrue(Tenderize.stacks(front) == 1, "quake tenderizes");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hammerrush", tickLimit = 100)
	public void mincingRushPinsThenBlastsAway(TestContext context) {
		floor(context);
		PlayerEntity player = hammer(context);
		CowEntity cow = tough(cow(context, 3.5F, 3.8F), 300.0F);
		KitchenTestHooks.hammerRush(player);
		context.assertTrue(HammerSkills.isRushing(player), "rush starts");
		context.waitAndRun(18, () -> {
			context.assertTrue(cow.getHealth() < 300.0F && Stuns.isStunned(cow), "pinned and hit: " + cow.getHealth());
		});
		context.waitAndRun(45, () -> {
			context.assertTrue(300.0F - cow.getHealth() >= 44.0F, "twelve hits and finisher: " + (300.0F - cow.getHealth()));
			context.assertTrue(!HammerSkills.isRushing(player) && !Stuns.isStunned(cow), "rush ends and releases");
			context.assertTrue(cow.getVelocity().horizontalLengthSquared() > 0.1, "blasted away: " + cow.getVelocity());
			KitchenTestHooks.hammerRush(player);
			context.assertTrue(!HammerSkills.isRushing(player), "rush cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hammerpig", tickLimit = 60)
	public void tenderizedPigsDropCutletsThatTorchCooks(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = hammer(context);
		PigEntity pig = context.spawnEntity(EntityType.PIG, 3.5F, 2.0F, 4.0F);
		pig.setAiDisabled(true);
		pig.damage(world, world.getDamageSources().playerAttack(player), 100.0F);
		context.waitAndRun(2, () -> {
			context.assertTrue(items(context, KitchenFoods.RAW_PORK_CUTLET) == 1, "pig drops a cutlet");
			PlayerEntity cook = player(context, 3.5, 1.5, 0.0F);
			cook.setPitch(31.0F);
			ItemStack torch = new ItemStack(FryingPanMod.CULINARY_TORCH);
			cook.setStackInHand(Hand.MAIN_HAND, torch);
			Vec3d pos = context.getAbsolute(new Vec3d(3.5, 2.1, 4.0));
			ItemEntity meat = new ItemEntity(world, pos.x, pos.y, pos.z,
					new ItemStack(KitchenFoods.RAW_PORK_CUTLET, 2), 0.0, 0.0, 0.0);
			world.spawnEntity(meat);
			for (int tick = 0; tick < 25; tick++) {
				torch.getItem().usageTick(world, cook, torch, torch.getMaxUseTime(cook) - tick);
			}
			context.assertTrue(meat.getStack().isOf(KitchenFoods.CRISPY_TONKATSU) && meat.getStack().getCount() == 2,
					"torch fries the cutlet, was " + meat.getStack());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hammerfood")
	public void tenderizerEnchantsFoodAndRecipes(TestContext context) {
		ServerWorld world = context.getWorld();
		ItemStack hammer = new ItemStack(FryingPanMod.MEAT_TENDERIZER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.HEAVY_HEAD, KitchenEnchants.TENDER_MASTER,
				KitchenEnchants.EARTHQUAKE, KitchenEnchants.MINCE_GOD)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(hammer)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.INDUCTION)), "hammer only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(hammer), "sharpness");
		craft(context, FryingPanMod.MEAT_TENDERIZER, KitchenMaterials.CHROME_INGOT, Items.DIAMOND, KitchenMaterials.CHROME_INGOT, Items.DIAMOND,
				KitchenMaterials.KITCHEN_CORE, Items.DIAMOND, Items.AIR, Items.STICK, Items.AIR);
		SingleStackRecipeInput raw = new SingleStackRecipeInput(new ItemStack(KitchenFoods.RAW_PORK_CUTLET));
		for (var type : List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING)) {
			context.assertTrue(world.getRecipeManager().getFirstMatch(type, raw, world)
					.map(entry -> entry.value().craft(raw, world.getRegistryManager()))
					.orElse(ItemStack.EMPTY).isOf(KitchenFoods.CRISPY_TONKATSU), "cooking recipe: " + type);
		}
		ItemStack tonkatsu = new ItemStack(KitchenFoods.CRISPY_TONKATSU);
		FoodComponent food = tonkatsu.get(DataComponentTypes.FOOD);
		context.assertTrue(food != null && food.nutrition() == 10, "ten hunger points");
		PlayerEntity eater = player(context, 3.5, 1.5, 0.0F);
		tonkatsu.finishUsing(world, eater);
		context.assertTrue(eater.hasStatusEffect(StatusEffects.STRENGTH) && eater.hasStatusEffect(StatusEffects.RESISTANCE),
				"hearty meal buff");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "kitchentab")
	public void kitchenTabListsEverythingInOrder(TestContext context) {
		ItemGroup group = Registries.ITEM_GROUP.get(FryingPanMod.KITCHEN_GROUP.getValue());
		context.assertTrue(group != null, "kitchen tab is registered");
		group.updateEntries(new ItemGroup.DisplayContext(context.getWorld().getEnabledFeatures(), false,
				context.getWorld().getRegistryManager()));
		List<Item> shown = group.getDisplayStacks().stream().map(ItemStack::getItem).toList();
		List<Item> expected = new ArrayList<>();
		for (KitchenTabLayout.Section section : KitchenTabLayout.Section.values()) {
			expected.addAll(KitchenTabLayout.items(section));
		}
		context.assertTrue(shown.equals(expected), "tab order: " + shown);
		// 빠지거나 두 번 들어간 아이템이 없다.
		Set<Item> all = new HashSet<>(KitchenMaterials.all());
		all.addAll(KitchenFoods.all());
		all.addAll(KitchenRewards.all());
		context.assertTrue(shown.containsAll(all) && shown.size() == all.size() + 39, "every item once: " + shown.size());
		context.assertTrue(KitchenTabLayout.items(KitchenTabLayout.Section.WEAPONS).size() == 31, "weapons");
		context.assertTrue(KitchenTabLayout.items(KitchenTabLayout.Section.LEGENDARY)
				.equals(List.of(FryingPanMod.HEX_DOLL, FryingPanMod.PURGATORY_CLEAVER, FryingPanMod.GLUTTONY_SILVERWARE,
						FryingPanMod.HOURGLASS_RUIN, FryingPanMod.BANQUET_HARVESTER, FryingPanMod.TWIN_CARVERS, FryingPanMod.REVOLVING_SCYTHE,
						FryingPanMod.ECLIPSE_CLEAVER)), "legendary weapons");
		context.assertTrue(KitchenTabLayout.Section.LEGENDARY.ordinal()
				== KitchenTabLayout.Section.WEAPONS.ordinal() + 1, "legendary sits right below the weapons");
		// 화면 배치: 구역마다 빈 배너 줄 하나, 그다음 줄부터 그 구역의 아이템
		List<ItemStack> arranged = KitchenTabLayout.arrange(List.copyOf(group.getDisplayStacks()));
		int at = 0;
		for (KitchenTabLayout.Section section : KitchenTabLayout.Section.values()) {
			at = (at + 8) / 9 * 9;
			for (int i = 0; i < 9; i++) {
				context.assertTrue(arranged.get(at + i).isEmpty(), "banner row of " + section);
			}
			at += 9;
			for (Item item : KitchenTabLayout.items(section)) {
				context.assertTrue(arranged.get(at++).isOf(item), "item in " + section);
			}
			String texture = "/assets/fryingpan/textures/gui/tab_banner/" + section.id() + ".png";
			context.assertTrue(KitchenGameTests.class.getResource(texture) != null, "banner art: " + texture);
		}
		context.assertTrue(at == arranged.size(), "nothing after the last section");
		for (String motion : KitchenMotion.ALL) {
			String file = "/assets/fryingpan/player_animations/" + motion + ".json";
			context.assertTrue(KitchenGameTests.class.getResource(file) != null, "motion file: " + file);
		}
		context.assertTrue(KitchenMotion.ALL.containsAll(KitchenMotion.SKILLS), "skill motions");
		context.assertTrue(group.getIcon().isOf(FryingPanMod.FRYING_PAN), "tab icon");
		context.complete();
	}

	/** 발전 과제 파일이 모두 읽히고, 무기마다 하나씩 있다. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "advancements")
	public void advancementsLoadForEveryWeapon(TestContext context) {
		var loader = context.getWorld().getServer().getAdvancementLoader();
		for (String name : new String[] { "root", "cursed_wheat", "mad_chef", "collector" }) {
			context.assertTrue(loader.get(FryingPanMod.id(name)) != null, "missing advancement " + name);
		}
		int weapons = 0;
		for (var item : Registries.ITEM) {
			if (KitchenWeapons.isWeapon(item.getDefaultStack())) {
				Identifier id = Registries.ITEM.getId(item);
				context.assertTrue(loader.get(id) != null, "missing advancement for " + id);
				weapons++;
			}
		}
		context.assertTrue(loader.get(FryingPanMod.id("collector")).value().criteria().size() == weapons,
				"collector must ask for every weapon");
		context.complete();
	}

	/** 키프레임은 값을 넘지 않고, 같은 방향으로 이어지는 칸에서는 멈칫하지 않는다. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "motionkeys")
	public void keyframesFlowWithoutOvershoot(TestContext context) {
		float[][] keys = { { 0.0F, 0.0F }, { 0.25F, 1.0F }, { 0.5F, 2.0F }, { 1.0F, 0.0F } };
		float[] out = new float[1];
		float last = 0.0F;
		for (int i = 0; i <= 400; i++) {
			Keyframes.sample(keys, i / 400.0F, out);
			context.assertTrue(out[0] >= -0.001F && out[0] <= 2.001F, "overshoot " + out[0]);
			context.assertTrue(Math.abs(out[0] - last) < 0.03F, "jump at " + i);
			last = out[0];
		}
		context.assertTrue(Math.abs(last) < 0.001F, "end");
		float[] before = new float[1];
		Keyframes.sample(keys, 0.24F, before);
		Keyframes.sample(keys, 0.26F, out);
		context.assertTrue(out[0] - before[0] > 0.06F, "should keep moving through the middle key");
		context.complete();
	}

	/** 1인칭 자세는 동작이 시작되고, 바뀌고, 끝날 때 이어진다. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "motionblend")
	public void firstPersonPosesDoNotSnap(TestContext context) {
		PoseBlender blender = new PoseBlender();
		Object weapon = new Object();
		blender.update(weapon, null, new float[] { 0.0F }, 1000L);
		float start = blender.update(weapon, "swing", new float[] { 1.0F }, 1010L)[0];
		context.assertTrue(start < 0.01F, "must start from the resting pose, got " + start);
		float middle = blender.update(weapon, "swing", new float[] { 1.0F }, 1045L)[0];
		context.assertTrue(middle > 0.2F && middle < 0.8F, "half way " + middle);
		context.assertTrue(blender.update(weapon, "swing", new float[] { 1.0F }, 1090L)[0] == 1.0F, "arrived");
		float release = blender.update(weapon, null, new float[] { 0.0F }, 1100L)[0];
		context.assertTrue(release > 0.99F && blender.blending(), "must ease back, got " + release);
		blender.update(weapon, null, new float[] { 0.0F }, 1200L);
		context.assertTrue(blender.update(weapon, null, new float[] { 0.0F }, 1270L)[0] == 0.0F
				&& !blender.blending(), "back at rest");
		context.assertTrue(blender.update(new Object(), "swing", new float[] { 1.0F }, 1280L)[0] == 1.0F,
				"another weapon starts fresh");
		context.complete();
	}

	/** 다리를 크게 휘두르거나 몸 전체를 젖히면 발이 들려 발차기처럼 보인다. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "motionfeet")
	public void motionsKeepTheFeetDown(TestContext context) {
		Path folder = FabricLoader.getInstance().getModContainer("fryingpan").orElseThrow()
				.findPath("assets/fryingpan/player_animations").orElseThrow();
		List<String> wrong = new java.util.ArrayList<>();
		int checked = 0;
		try (var files = Files.list(folder)) {
			for (Path file : files.toList()) {
				checked++;
				for (var element : JsonParser.parseString(Files.readString(file)).getAsJsonObject()
						.getAsJsonObject("emote").getAsJsonArray("moves")) {
					for (var part : element.getAsJsonObject().entrySet()) {
						boolean leg = part.getKey().endsWith("Leg");
						if (!leg && !part.getKey().equals("body")) {
							continue;
						}
						for (var axis : part.getValue().getAsJsonObject().entrySet()) {
							float value = axis.getValue().getAsFloat();
							float limit = switch (axis.getKey()) {
								case "pitch" -> leg ? 12.0F : 8.0F;
								case "roll" -> leg ? 4.0F : 10.0F;
								case "x" -> leg ? Float.MAX_VALUE : 0.2F;
								case "z" -> leg ? Float.MAX_VALUE : 0.15F;
								default -> Float.MAX_VALUE;
							};
							boolean sunk = !leg && axis.getKey().equals("y") && value < -0.041F;
							if (sunk || Math.abs(value) > limit + 0.001F) {
								wrong.add(file.getFileName() + " " + part.getKey() + "." + axis.getKey() + "=" + value);
							}
						}
					}
				}
			}
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		context.assertTrue(checked > 100, "motions found: " + checked);
		context.assertTrue(wrong.isEmpty(), "kicking motions: " + wrong.stream().limit(5).toList());
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "enchanttab")
	public void enchantTabShowsOneRowPerWeapon(TestContext context) {
		ItemGroup.DisplayContext display = new ItemGroup.DisplayContext(context.getWorld().getEnabledFeatures(), false,
				context.getWorld().getRegistryManager());
		ItemGroup group = Registries.ITEM_GROUP.get(EnchantTab.KEY.getValue());
		context.assertTrue(group != null, "enchant tab is registered");
		group.updateEntries(display);
		List<ItemStack> shown = List.copyOf(group.getDisplayStacks());
		ItemGroup kitchen = Registries.ITEM_GROUP.get(FryingPanMod.KITCHEN_GROUP.getValue());
		kitchen.updateEntries(display);
		List<Item> weapons = kitchen.getDisplayStacks().stream().map(ItemStack::getItem).limit(15).toList();
		context.assertTrue(shown.size() == 39 * 9, "thirty-nine full rows: " + shown.size());
		Set<String> best = new HashSet<>();
		for (int row = 0; row < 15; row++) {
			ItemStack weapon = shown.get(row * 9);
			context.assertTrue(weapon.isOf(weapons.get(row)), "row starts with its weapon: " + weapon);
			for (int column = 1; column < 9; column++) {
				ItemStack book = shown.get(row * 9 + column);
				context.assertTrue(EnchantTab.isKitchenBook(book), "book: " + book);
				var stored = book.get(DataComponentTypes.STORED_ENCHANTMENTS);
				for (RegistryEntry<Enchantment> entry : stored.getEnchantments()) {
					context.assertTrue(entry.value().isAcceptableItem(weapon), "belongs to the row: " + entry.getIdAsString());
					if (stored.getLevel(entry) == entry.value().getMaxLevel()) {
						best.add(entry.getIdAsString());
					}
				}
			}
		}
		context.assertTrue(best.size() == 60, "every enchantment at its best level: " + best.size());
		ItemGroup ingredients = Registries.ITEM_GROUP.get(ItemGroups.INGREDIENTS.getValue());
		ingredients.updateEntries(display);
		context.assertTrue(ingredients.getDisplayStacks().stream().noneMatch(EnchantTab::isKitchenBook),
				"no longer scattered in ingredients");
		context.assertTrue(ingredients.getDisplayStacks().stream().anyMatch(stack -> stack.isOf(Items.ENCHANTED_BOOK)),
				"vanilla books stay");
		context.assertTrue(ingredients.getSearchTabStacks().stream().anyMatch(EnchantTab::isKitchenBook),
				"still searchable");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "kitchendrops", tickLimit = 40)
	public void kitchenWeaponKillsDropIngredients(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 1.2, 0.0F);
		// 맞지 않는 조합은 아무것도 더 나오지 않는다.
		slay(context, player, FryingPanMod.FRYING_PAN, EntityType.COW);
		slay(context, player, FryingPanMod.CHINESE_CLEAVER, EntityType.CHICKEN);
		slay(context, player, Items.DIAMOND_SWORD, EntityType.SHEEP);
		slay(context, player, FryingPanMod.CHINESE_CLEAVER, EntityType.COW);
		slay(context, player, FryingPanMod.CHINESE_CLEAVER, EntityType.MOOSHROOM);
		slay(context, player, FryingPanMod.FRYING_PAN, EntityType.CHICKEN);
		slay(context, player, FryingPanMod.HAND_MIXER, EntityType.SHEEP);
		slay(context, player, FryingPanMod.HAND_MIXER, EntityType.RABBIT);
		slay(context, player, FryingPanMod.SAUCE_BOTTLES, EntityType.SHEEP);
		slay(context, player, FryingPanMod.SAUCE_BOTTLES, EntityType.SQUID);
		slay(context, player, FryingPanMod.SAUCE_BOTTLES, EntityType.COD);
		// 프라이팬으로 때린 뒤 불에 타 죽어도 인정한다.
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.FRYING_PAN));
		LivingEntity burnt = context.spawnEntity(EntityType.CHICKEN, 3.5F, 2.0F, 4.0F);
		burnt.damage(world, world.getDamageSources().playerAttack(player), 1.0F);
		burnt.timeUntilRegen = 0;
		burnt.damage(world, world.getDamageSources().onFire(), 100.0F);
		context.waitAndRun(2, () -> {
			context.assertTrue(count(context, KitchenFoods.TRIMMED_PRIME_BEEF) == 2, "beef from cow and mooshroom");
			context.assertTrue(count(context, KitchenFoods.PREPPED_CHICKEN_DRUMSTICK) == 2, "drumsticks");
			context.assertTrue(count(context, KitchenFoods.WHIPPED_MERINGUE_BATTER) == 2, "batter from sheep and rabbit");
			context.assertTrue(count(context, KitchenFoods.MARINATED_RAW_SKEWER) == 3, "skewers from sheep, squid, cod");
			context.assertTrue(count(context, Items.BEEF) > 0, "vanilla drops stay");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "kitchenrecipes")
	public void newFoodsCookInFurnacesAndBatterIsCraftable(TestContext context) {
		ServerWorld world = context.getWorld();
		Item[][] dishes = {{KitchenFoods.TRIMMED_PRIME_BEEF, KitchenFoods.JUICY_CUBE_STEAK},
				{KitchenFoods.PREPPED_CHICKEN_DRUMSTICK, KitchenFoods.GOLDEN_CRISPY_CHICKEN},
				{KitchenFoods.WHIPPED_MERINGUE_BATTER, KitchenFoods.SWEET_MERINGUE_COOKIE},
				{KitchenFoods.MARINATED_RAW_SKEWER, KitchenFoods.CHARGRILLED_SAUCE_SKEWER}};
		for (Item[] dish : dishes) {
			SingleStackRecipeInput raw = new SingleStackRecipeInput(new ItemStack(dish[0]));
			for (var type : List.of(RecipeType.SMELTING, RecipeType.SMOKING)) {
				context.assertTrue(world.getRecipeManager().getFirstMatch(type, raw, world)
						.map(entry -> entry.value().craft(raw, world.getRegistryManager()))
						.orElse(ItemStack.EMPTY).isOf(dish[1]), "cooking " + dish[0] + " in " + type);
			}
			context.assertTrue(world.getRecipeManager().getFirstMatch(RecipeType.CAMPFIRE_COOKING, raw, world).isPresent()
					== (dish[0] != KitchenFoods.WHIPPED_MERINGUE_BATTER), "campfire: " + dish[0]);
		}
		craft(context, KitchenFoods.WHIPPED_MERINGUE_BATTER, Items.EGG, Items.SUGAR, Items.AIR, Items.AIR, Items.AIR,
				Items.AIR, Items.AIR, Items.AIR, Items.AIR);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "kitchenmeals")
	public void newDishesGiveTheirBuffs(TestContext context) {
		eat(context, KitchenFoods.JUICY_CUBE_STEAK, 10, 700, StatusEffects.STRENGTH, 0, StatusEffects.REGENERATION, 0);
		eat(context, KitchenFoods.GOLDEN_CRISPY_CHICKEN, 8, 700, StatusEffects.SPEED, 1, StatusEffects.JUMP_BOOST, 0);
		eat(context, KitchenFoods.SWEET_MERINGUE_COOKIE, 6, 600, StatusEffects.HASTE, 1, StatusEffects.SLOW_FALLING, 0);
		eat(context, KitchenFoods.CHARGRILLED_SAUCE_SKEWER, 8, 700, StatusEffects.FIRE_RESISTANCE, 0,
				StatusEffects.NIGHT_VISION, 0);
		context.assertTrue(new ItemStack(KitchenFoods.SWEET_MERINGUE_COOKIE).get(DataComponentTypes.CONSUMABLE)
				.consumeSeconds() == 0.8F, "cookie is eaten twice as fast");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "kitchencook", tickLimit = 60)
	public void torchAndInductionCookTheirIngredients(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setPitch(31.0F);
		ItemEntity drumstick = drop(context, KitchenFoods.PREPPED_CHICKEN_DRUMSTICK);
		ItemEntity beef = drop(context, KitchenFoods.TRIMMED_PRIME_BEEF);
		ItemEntity skewer = drop(context, KitchenFoods.MARINATED_RAW_SKEWER);
		ItemEntity batter = drop(context, KitchenFoods.WHIPPED_MERINGUE_BATTER);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.INDUCTION));
		player.getMainHandStack().use(world, player, Hand.MAIN_HAND);
		context.assertTrue(drumstick.getStack().isOf(KitchenFoods.GOLDEN_CRISPY_CHICKEN), "induction cooks drumsticks");
		context.assertTrue(beef.getStack().isOf(KitchenFoods.TRIMMED_PRIME_BEEF), "induction leaves beef raw");
		ItemEntity second = drop(context, KitchenFoods.PREPPED_CHICKEN_DRUMSTICK);
		ItemStack torch = new ItemStack(FryingPanMod.CULINARY_TORCH);
		player.setStackInHand(Hand.MAIN_HAND, torch);
		for (int tick = 0; tick < 25; tick++) {
			torch.getItem().usageTick(world, player, torch, torch.getMaxUseTime(player) - tick);
		}
		context.assertTrue(second.getStack().isOf(KitchenFoods.GOLDEN_CRISPY_CHICKEN), "torch cooks drumsticks");
		context.assertTrue(beef.getStack().isOf(KitchenFoods.JUICY_CUBE_STEAK), "torch cooks beef");
		context.assertTrue(skewer.getStack().isOf(KitchenFoods.CHARGRILLED_SAUCE_SKEWER), "torch cooks skewers");
		context.assertTrue(batter.getStack().isOf(KitchenFoods.WHIPPED_MERINGUE_BATTER), "batter needs an oven");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "deathtext")
	public void deathMessagesHaveTextEvenForRenamedWeapons(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity attacker = player(context, 3.5, 1.5, 0.0F);
		ItemStack renamed = new ItemStack(FryingPanMod.INDUCTION);
		renamed.set(DataComponentTypes.CUSTOM_NAME, Text.literal("내 무기"));
		CowEntity victim = cow(context, 3.5F, 4.0F);
		List<JsonObject> languages = List.of(language("ko_kr"), language("en_us"));
		for (String name : List.of("rubber_burst", "bleeding", "emp", "sauce", "sauce_burst", "tenderize", "mince", "toast")) {
			RegistryEntry<DamageType> type = world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE)
					.getOrThrow(RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id(name)));
			for (ItemStack held : List.of(ItemStack.EMPTY, renamed)) {
				attacker.setStackInHand(Hand.MAIN_HAND, held);
				translated(context, languages, new DamageSource(type, attacker).getDeathMessage(victim));
			}
			context.assertTrue(languages.get(0).has("death.attack.fryingpan." + name + ".player"), "player: " + name);
		}
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "alltext")
	public void everyTooltipAndEnchantHasText(TestContext context) {
		List<JsonObject> languages = List.of(language("ko_kr"), language("en_us"));
		int tooltips = 0;
		for (Item item : Registries.ITEM.stream()
				.filter(item -> Registries.ITEM.getId(item).getNamespace().equals(FryingPanMod.MOD_ID)).toList()) {
			List<Text> lines = new ArrayList<>();
			item.appendTooltip(new ItemStack(item), Item.TooltipContext.DEFAULT, lines, TooltipType.BASIC);
			context.assertTrue(!lines.isEmpty(), "tooltip: " + item);
			for (Text line : lines) {
				translated(context, languages, line);
				tooltips++;
			}
		}
		context.assertTrue(tooltips > 40, "weapon and food tooltips: " + tooltips);
		int enchants = 0;
		for (RegistryKey<Enchantment> key : context.getWorld().getRegistryManager()
				.getOrThrow(RegistryKeys.ENCHANTMENT).getKeys()) {
			if (!key.getValue().getNamespace().equals(FryingPanMod.MOD_ID)) {
				continue;
			}
			for (JsonObject language : languages) {
				context.assertTrue(language.has("enchantment.fryingpan." + key.getValue().getPath() + ".desc"),
						"description: " + key.getValue());
			}
			enchants++;
		}
		context.assertTrue(enchants == 156, "enchantments: " + enchants);
		context.complete();
	}

	@SuppressWarnings("removal")
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "recipebook")
	public void joiningUnlocksEveryModRecipe(TestContext context) {
		List<RecipeEntry<?>> recipes = RecipeUnlock.recipes(context.getWorld().getServer());
		context.assertTrue(recipes.size() == 98, "mod recipes: " + recipes.size());
		ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
		long locked = recipes.stream().filter(entry -> !player.getRecipeBook().isUnlocked(entry.id())).count();
		context.getWorld().getServer().getPlayerManager().remove(player);
		context.assertTrue(locked == 0, "locked after joining: " + locked);
		context.complete();
	}

	@SuppressWarnings("removal")
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "cooldownhud", tickLimit = 120)
	public void everySpecialAttackReportsItsCooldown(TestContext context) {
		floor(context);
		ServerPlayerEntity cook = context.createMockCreativeServerPlayerInWorld();
		Vec3d pos = context.getAbsolute(new Vec3d(3.5, 2.0, 1.5));
		cook.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0.0F, 0.0F);
		cook.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.FRYING_PAN));
		KitchenTestHooks.special(cook);
		int pan = SkillCooldowns.remaining(cook, FryingPanMod.FRYING_PAN);
		context.getWorld().getServer().getPlayerManager().remove(cook);
		context.assertTrue(pan > 0, "frying pan");

		reports(context, FryingPanMod.ROLLING_PIN, KitchenTestHooks::press);
		reports(context, FryingPanMod.CULINARY_TORCH, KitchenTestHooks::bomb);
		reports(context, FryingPanMod.HAND_MIXER, KitchenTestHooks::turbo);
		reports(context, FryingPanMod.RUBBER_GLOVES, KitchenTestHooks::rush);
		reports(context, FryingPanMod.CHINESE_CLEAVER, KitchenTestHooks::cleaverStorm);
		reports(context, FryingPanMod.INDUCTION, KitchenTestHooks::overdrive);
		reports(context, FryingPanMod.SAUCE_BOTTLES, KitchenTestHooks::flood);
		reports(context, FryingPanMod.MEAT_TENDERIZER, KitchenTestHooks::hammerRush);
		reports(context, FryingPanMod.TOASTER_LAUNCHER, KitchenTestHooks::toastRain);
		reports(context, FryingPanMod.KITCHEN_SHEARS, KitchenTestHooks::finale);
		reports(context, FryingPanMod.MICROWAVE_CANNON, KitchenTestHooks::microwaveFoil);
		reports(context, FryingPanMod.CHEESE_GRATER, KitchenTestHooks::graterBlizzard);
		husk(context, 3.5F, 5.5F); // 갈고리 필살기는 낚아챌 적이 있어야 나간다.
		reports(context, FryingPanMod.MEAT_HOOK, KitchenTestHooks::hookFinale);
		reports(context, FryingPanMod.PIZZA_CUTTER, KitchenTestHooks::pizzaFinale);
		reports(context, FryingPanMod.KNIFE_BLOCK, player -> {
			KitchenTestHooks.knifeRain(player);
			player.setHealth(0.0F); // 다음 시험에 칼비가 남지 않게
		});
		reports(context, FryingPanMod.WOK_BURNER, player -> {
			KitchenTestHooks.wokStorm(player);
			player.setHealth(0.0F); // 다음 시험에 용오름이 남지 않게
		});
		reports(context, FryingPanMod.PIZZA_WHEEL, player -> {
			KitchenTestHooks.wheelShred(player);
			player.setHealth(0.0F); // 다음 시험에 도는 휠이 남지 않게
		});
		reports(context, FryingPanMod.CAST_IRON_WOK, player -> {
			KitchenTestHooks.ironWokBlast(player);
			player.setHealth(0.0F); // 다음 시험에 폭발이 남지 않게
		});
		reports(context, FryingPanMod.REFRIGERATOR, player -> {
			KitchenTestHooks.fridgeSnap(player);
			player.setHealth(0.0F); // 다음 시험에 한파가 남지 않게
		});
		reports(context, FryingPanMod.ELECTRIC_CHAINSAW, player -> {
			KitchenTestHooks.chainsawReaper(player);
			player.setHealth(0.0F); // 다음 시험에 돌진이 남지 않게
		});
		reports(context, FryingPanMod.PRESSURE_COOKER, player -> {
			KitchenTestHooks.pressureOverdrive(player);
			player.setHealth(0.0F); // 다음 시험에 폭발이 남지 않게
		});
		reports(context, FryingPanMod.BONE_LADLE, player -> {
			KitchenTestHooks.ladleFill(player, 3);
			KitchenTestHooks.ladleGeyser(player);
			player.setHealth(0.0F); // 다음 시험에 간헐천이 남지 않게
		});
		reports(context, FryingPanMod.WAFFLE_IRON, player -> {
			KitchenTestHooks.waffleFill(player, 3);
			KitchenTestHooks.wafflePress(player);
		});
		reports(context, FryingPanMod.FRY_BASKET, player -> {
			KitchenTestHooks.basketFill(player, 3);
			KitchenTestHooks.basketHaul(player);
		});
		reports(context, FryingPanMod.CHEF_CARVER, KitchenTestHooks::carverFlurry);
		reports(context, FryingPanMod.ROTISSERIE_SKEWER, KitchenTestHooks::skewerInferno);
		reports(context, FryingPanMod.BREAD_KNIFE, KitchenTestHooks::breadSlice);
		reports(context, FryingPanMod.ESPRESSO_MACHINE, player -> {
			KitchenTestHooks.espressoOverdose(player);
			player.setHealth(0.0F); // 다음 시험에 과다 섭취가 남지 않게
		});
		reports(context, FryingPanMod.NOODLE_MAKER, player -> {
			KitchenTestHooks.noodleFeast(player);
			player.setHealth(0.0F); // 다음 시험에 과다 섭취가 남지 않게
		});
		reports(context, FryingPanMod.PURGATORY_CLEAVER, player -> {
			KitchenTestHooks.purgatoryJudgment(player);
			player.setHealth(0.0F); // 다음 시험에 심판이 남지 않게
		});
		reports(context, FryingPanMod.GLUTTONY_SILVERWARE, player -> {
			KitchenTestHooks.gluttonyFeast(player);
			player.setHealth(0.0F); // 다음 시험에 만찬이 남지 않게
		});
		reports(context, FryingPanMod.HOURGLASS_RUIN, player -> {
			KitchenTestHooks.hourglassEpoch(player);
			player.setHealth(0.0F); // 다음 시험에 종말의 시각이 남지 않게
		});
		reports(context, FryingPanMod.BANQUET_HARVESTER, player -> {
			KitchenTestHooks.harvestFinale(player);
			player.setHealth(0.0F); // 다음 시험에 사신이 남지 않게
		});
		reports(context, FryingPanMod.TWIN_CARVERS, player -> {
			KitchenTestHooks.twinFinale(player);
			player.setHealth(0.0F); // 다음 시험에 종막이 남지 않게
		});
		reports(context, FryingPanMod.REVOLVING_SCYTHE, player -> {
			KitchenTestHooks.revolveFinale(player);
			player.setHealth(0.0F); // 다음 시험에 월식이 남지 않게
		});
		reports(context, FryingPanMod.ECLIPSE_CLEAVER, player -> {
			KitchenTestHooks.eclipseFinale(player);
			player.setHealth(0.0F); // 다음 시험에 개기일식이 남지 않게
		});
		reports(context, FryingPanMod.HEX_DOLL, player -> {
			KitchenTestHooks.hexFinish(player);
			player.setHealth(0.0F); // 다음 시험에 의식이 남지 않게
		});
		cow(context, 3.5F, 3.5F);
		reports(context, FryingPanMod.KITCHEN_TONGS, player -> {
			KitchenTestHooks.grab(player);
			KitchenTestHooks.grab(player); // 내려놓으면 쿨타임 시작
		});
		context.waitAndRun(80, context::complete); // 남은 공격이 끝날 때까지
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "inductiondisplay")
	public void inductionDisplayDoesNotStayLit(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		ItemStack induction = new ItemStack(FryingPanMod.INDUCTION);
		player.setStackInHand(Hand.MAIN_HAND, induction);
		CowEntity cow = tough(cow(context, 3.5F, 3.5F), 200.0F);
		chargeAttack(player);
		player.attack(cow);
		context.assertTrue(induction.get(DataComponentTypes.CUSTOM_MODEL_DATA) != null, "hit should light the cooktop");

		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.STICK));
		induction.inventoryTick(world, player, 1, false);
		context.assertTrue(induction.get(DataComponentTypes.CUSTOM_MODEL_DATA) == null, "put away: display off");
		player.setStackInHand(Hand.MAIN_HAND, induction);
		induction.inventoryTick(world, player, 0, true);
		context.assertTrue(induction.get(DataComponentTypes.CUSTOM_MODEL_DATA) != null, "held again: power shows");

		PlayerEntity rejoined = player(context, 3.5, 1.5, 0.0F); // 출력 기록이 없는 새 접속
		rejoined.setStackInHand(Hand.MAIN_HAND, induction);
		induction.inventoryTick(world, rejoined, 0, true);
		context.assertTrue(induction.get(DataComponentTypes.CUSTOM_MODEL_DATA) == null, "stale display cleared");
		context.complete();
	}

	private static void reports(TestContext context, Item weapon, Consumer<PlayerEntity> skill) {
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(weapon));
		context.assertTrue(SkillCooldowns.remaining(player, weapon) == 0, "ready at first: " + weapon);
		skill.accept(player);
		context.assertTrue(SkillCooldowns.remaining(player, weapon) > 0, "cooldown reported: " + weapon);
	}

	private static JsonObject language(String code) {
		try (Reader reader = new InputStreamReader(KitchenGameTests.class
				.getResourceAsStream("/assets/fryingpan/lang/" + code + ".json"), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void translated(TestContext context, List<JsonObject> languages, Text text) {
		context.assertTrue(text.getContent() instanceof TranslatableTextContent, "translatable: " + text);
		String key = ((TranslatableTextContent) text.getContent()).getKey();
		for (JsonObject language : languages) {
			context.assertTrue(language.has(key), "missing text: " + key);
		}
	}

	private static void slay(TestContext context, PlayerEntity player, Item weapon,
			EntityType<? extends LivingEntity> type) {
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(weapon));
		LivingEntity animal = context.spawnEntity(type, 3.5F, 2.0F, 4.0F);
		animal.damage(context.getWorld(), context.getWorld().getDamageSources().playerAttack(player), 100.0F);
		context.assertTrue(!animal.isAlive(), "should die: " + type);
	}

	/** 근처에 떨어진 아이템의 총 개수 */
	private static int count(TestContext context, Item item) {
		return context.getWorld().getEntitiesByType(EntityType.ITEM,
				entity -> entity.getStack().isOf(item)
						&& entity.squaredDistanceTo(context.getAbsolute(new Vec3d(3.5, 2.0, 4.0))) < 25.0)
				.stream().mapToInt(entity -> entity.getStack().getCount()).sum();
	}

	private static ItemEntity drop(TestContext context, Item item) {
		Vec3d pos = context.getAbsolute(new Vec3d(3.5, 2.1, 4.0));
		ItemEntity entity = new ItemEntity(context.getWorld(), pos.x, pos.y, pos.z, new ItemStack(item), 0.0, 0.0, 0.0);
		context.getWorld().spawnEntity(entity);
		return entity;
	}

	private static void eat(TestContext context, Item item, int nutrition, int ticks,
			RegistryEntry<StatusEffect> first, int firstLevel, RegistryEntry<StatusEffect> second, int secondLevel) {
		ItemStack stack = new ItemStack(item);
		FoodComponent food = stack.get(DataComponentTypes.FOOD);
		context.assertTrue(food != null && food.nutrition() == nutrition, "nutrition: " + item);
		PlayerEntity eater = player(context, 3.5, 1.5, 0.0F);
		stack.finishUsing(context.getWorld(), eater);
		StatusEffectInstance a = eater.getStatusEffect(first);
		StatusEffectInstance b = eater.getStatusEffect(second);
		context.assertTrue(a != null && a.getAmplifier() == firstLevel && a.getDuration() == ticks, "first buff: " + item);
		context.assertTrue(b != null && b.getAmplifier() == secondLevel && b.getDuration() == ticks, "second buff: " + item);
	}

	private static PlayerEntity hammer(TestContext context) {
		PlayerEntity player = player(context, 3.5, 1.2, 0.0F);
		player.setPitch(18.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.MEAT_TENDERIZER));
		return player;
	}

	private static void pound(PlayerEntity player, LivingEntity target, int step) {
		target.timeUntilRegen = 0;
		KitchenTestHooks.hammerSwing(player, step);
		chargeAttack(player);
		player.attack(target);
	}

	private static PlayerEntity sauce(TestContext context) {
		PlayerEntity player = player(context, 3.5, 1.2, 0.0F);
		player.setPitch(18.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.SAUCE_BOTTLES));
		return player;
	}

	private static PlayerEntity shears(TestContext context) {
		PlayerEntity player = player(context, 3.5, 1.2, 0.0F);
		player.setPitch(10.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.KITCHEN_SHEARS));
		return player;
	}

	/** 멈춰 있는 화살. 속도를 주면 그 방향으로 날아오는 것으로 친다. */
	private static ArrowEntity flyingArrow(TestContext context, double z, double speed) {
		ArrowEntity arrow = context.spawnEntity(EntityType.ARROW, 3.5F, 3.0F, (float) z);
		arrow.setNoGravity(true);
		arrow.setVelocity(0.0, 0.0, speed);
		return arrow;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "shearsnip", tickLimit = 80)
	public void shearsSnipTwiceBleedAndFinishTheWeak(TestContext context) {
		floor(context);
		PlayerEntity player = shears(context);
		HuskEntity fresh = husk(context, 2.8F, 3.2F);
		HuskEntity weak = husk(context, 4.2F, 3.2F);
		weak.setHealth(100.0F); // 40% 이하
		KitchenTestHooks.snip(player);
		float first = 300.0F - fresh.getHealth();
		float finished = 100.0F - weak.getHealth();
		context.assertTrue(first >= 5.0F && first <= 5.51F, "first snip: " + first);
		context.assertTrue(finished >= first * 1.25F, "finishing cut: " + finished + " / " + first);
		context.assertTrue(ShearSkills.isBleeding(fresh), "bleeding");
		KitchenTestHooks.snip(player); // 간격이 안 지나 무시된다.
		context.assertTrue(300.0F - fresh.getHealth() == first, "interval");
		context.waitAndRun(8, () -> context.assertTrue(300.0F - fresh.getHealth() >= first * 1.9F,
				"second snip: " + (300.0F - fresh.getHealth())));
		context.waitAndRun(70, () -> {
			context.assertTrue(300.0F - fresh.getHealth() >= first * 2.0F + 4.0F,
					"bleed damage: " + (300.0F - fresh.getHealth()));
			context.assertTrue(!ShearSkills.isBleeding(fresh), "bleed ends");
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 0, "scissor effect removed");
			context.assertTrue(!player.getMainHandStack().contains(DataComponentTypes.CUSTOM_MODEL_DATA), "closed again");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "shearparry", tickLimit = 40)
	public void shearParryCutsProjectilesFromTheFront(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = shears(context);
		ItemStack stack = player.getMainHandStack();
		ArrowEntity front = flyingArrow(context, 3.6, -0.8);
		context.assertTrue(KitchenTestHooks.parry(player), "parry starts");
		context.assertTrue(front.isRemoved(), "front arrow cut");
		context.assertTrue(!player.getItemCooldownManager().isCoolingDown(stack), "cooldown reset");
		ArrowEntity behind = flyingArrow(context, 0.1, 0.8);
		KitchenTestHooks.parry(player);
		context.assertTrue(!behind.isRemoved(), "arrow from behind stays");
		context.assertTrue(player.getItemCooldownManager().isCoolingDown(stack), "cooldown after a miss");
		behind.discard();
		// 코앞까지 와서 맞는 순간에도 막는다.
		ArrowEntity hitting = flyingArrow(context, 2.0, 0.0);
		float health = player.getHealth();
		player.damage(world, world.getDamageSources().arrow(hitting, null), 6.0F);
		context.assertTrue(player.getHealth() == health && hitting.isRemoved(), "blocked on contact");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "shearcounter", tickLimit = 40)
	public void shearParryCountersMeleeThroughArmor(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = shears(context);
		HuskEntity far = husk(context, 3.5F, 5.8F); // 바로 베기에는 멀다.
		KitchenTestHooks.parry(player);
		context.assertTrue(far.getHealth() == 300.0F, "out of reach");
		float health = player.getHealth();
		player.damage(world, world.getDamageSources().mobAttack(far), 6.0F);
		context.assertTrue(player.getHealth() == health, "attack parried");
		context.waitAndRun(12, () -> {
			context.assertTrue(300.0F - far.getHealth() >= 12.0F, "timed counter: " + (300.0F - far.getHealth()));
			far.discard();
			HuskEntity near = husk(context, 3.5F, 3.0F);
			near.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20.0);
			KitchenTestHooks.parry(player);
			context.assertTrue(Math.abs(300.0F - near.getHealth() - 6.0F) < 0.01F,
					"counter ignores armor: " + (300.0F - near.getHealth()));
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "shearfinale", tickLimit = 80)
	public void giantShearsCutEveryoneAhead(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = shears(context);
		HuskEntity a = husk(context, 1.8F, 4.0F);
		HuskEntity b = husk(context, 5.0F, 6.0F);
		HuskEntity behind = husk(context, 3.5F, 0.45F); // 구조물 벽에는 닿지 않게
		a.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20.0);
		KitchenTestHooks.finale(player);
		context.assertTrue(KitchenTestHooks.giantPins(world) == 2, "two giant blades");
		KitchenTestHooks.snip(player); // 시전 중에는 가위질을 못 한다.
		context.assertTrue(a.getHealth() == 300.0F, "busy");
		context.waitAndRun(23, () -> {
			context.assertTrue(Math.abs(300.0F - a.getHealth() - 22.0F) < 0.01F, "fixed damage: " + (300.0F - a.getHealth()));
			context.assertTrue(300.0F - b.getHealth() >= 22.0F, "far target: " + (300.0F - b.getHealth()));
			context.assertTrue(Stuns.isStunned(a) && a.hasStatusEffect(StatusEffects.SLOWNESS), "stunned and slowed");
			context.assertTrue(behind.getHealth() == 300.0F, "behind is safe: " + behind.getHealth() + " " + behind.getRecentDamageSource());
		});
		context.waitAndRun(50, () -> {
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "blades removed");
			KitchenTestHooks.finale(player);
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "shearextras", tickLimit = 40)
	public void shearsHaveEnchantsRecipeAndExtraIngredients(TestContext context) {
		floor(context);
		ItemStack shears = new ItemStack(FryingPanMod.KITCHEN_SHEARS);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.RAZOR_EDGE, KitchenEnchants.CLEAN_FINISH,
				KitchenEnchants.QUICK_SNIP, KitchenEnchants.GRAND_CUT)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(shears)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.TOASTER_LAUNCHER)), "shears only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(shears), "sharpness");
		craft(context, FryingPanMod.KITCHEN_SHEARS, Items.DIAMOND, Items.AIR, Items.DIAMOND,
				KitchenMaterials.CHROME_INGOT, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.CHROME_INGOT,
				KitchenMaterials.EMBER_CRYSTAL, Items.AIR, KitchenMaterials.EMBER_CRYSTAL);
		PlayerEntity player = shears(context);
		for (int i = 0; i < 30; i++) {
			slay(context, player, FryingPanMod.KITCHEN_SHEARS, EntityType.PIG);
		}
		slay(context, player, FryingPanMod.KITCHEN_SHEARS, EntityType.COW);
		slay(context, player, FryingPanMod.KITCHEN_SHEARS, EntityType.CHICKEN);
		context.waitAndRun(2, () -> {
			int pork = count(context, KitchenFoods.RAW_PORK_CUTLET);
			context.assertTrue(pork > 30 && pork <= 60, "bonus cutlets: " + pork);
			context.assertTrue(count(context, KitchenFoods.TRIMMED_PRIME_BEEF) >= 1, "beef");
			context.assertTrue(count(context, KitchenFoods.PREPPED_CHICKEN_DRUMSTICK) >= 1, "drumstick");
			context.complete();
		});
	}

	private static PlayerEntity grater(TestContext context) {
		PlayerEntity player = player(context, 3.5, 1.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.CHEESE_GRATER));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "graterswing", tickLimit = 60)
	public void graterSmashesScrapesAndSlows(TestContext context) {
		floor(context);
		PlayerEntity player = grater(context);
		HuskEntity target = husk(context, 3.5F, 3.6F);
		HuskEntity behind = husk(context, 3.5F, 0.45F);
		target.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20.0);
		KitchenTestHooks.graterAttack(player);
		KitchenTestHooks.graterAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "hit comes with the downswing");
		context.waitAndRun(8, () -> {
			float dealt = 300.0F - target.getHealth();
			// 방어구 20 이면 후려치기는 많이 깎이지만 긁힘 3 은 그대로 들어간다.
			context.assertTrue(dealt > 4.0F && dealt < 8.0F, "smash and scrape: " + dealt);
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "slowed");
			context.assertTrue(behind.getHealth() == 300.0F, "behind is safe");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "graterguard", tickLimit = 60)
	public void graterGuardCutsDamageAndScratchesAttackers(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = grater(context);
		HuskEntity front = husk(context, 3.5F, 3.2F);
		HuskEntity back = husk(context, 3.5F, 0.45F);
		player.setCurrentHand(Hand.MAIN_HAND);
		float full = player.getHealth();
		player.damage(world, world.getDamageSources().mobAttack(back), 8.0F);
		float fromBehind = full - player.getHealth();
		player.setHealth(full);
		player.timeUntilRegen = 0;
		player.damage(world, world.getDamageSources().mobAttack(front), 8.0F);
		float fromFront = full - player.getHealth();
		context.assertTrue(fromBehind > 0.0F && Math.abs(fromFront - fromBehind * 0.25F) < 0.05F,
				"75% less from the front: " + fromFront + " / " + fromBehind);
		context.waitAndRun(3, () -> {
			context.assertTrue(Math.abs(300.0F - front.getHealth() - 5.0F) < 0.01F,
					"scratched: " + (300.0F - front.getHealth()));
			context.assertTrue(CleaverBleed.stacks(front) == 2, "bleeding");
			context.assertTrue(Stuns.isStunned(front), "staggered");
			context.assertTrue(back.getHealth() == 300.0F, "no reflect behind");
		});
		context.waitAndRun(25, () -> {
			context.assertTrue(!Stuns.isStunned(front), "stagger is short");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "graterdeflect", tickLimit = 40)
	public void graterDeflectsProjectilesFromTheFront(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = grater(context);
		player.setCurrentHand(Hand.MAIN_HAND);
		ArrowEntity front = flyingArrow(context, 3.6, -0.8);
		ArrowEntity behind = flyingArrow(context, 0.1, 0.8);
		KitchenTestHooks.graterDeflect(player);
		context.assertTrue(!front.isRemoved() && front.getVelocity().z > 0.2, "bounced back: " + front.getVelocity());
		context.assertTrue(front.getOwner() == player, "now ours");
		context.assertTrue(behind.getVelocity().z > 0.7, "arrow from behind keeps flying");
		front.discard();
		behind.discard();
		ArrowEntity hitting = flyingArrow(context, 2.0, -0.8);
		float health = player.getHealth();
		player.damage(world, world.getDamageSources().arrow(hitting, null), 6.0F);
		context.assertTrue(player.getHealth() == health, "no damage on contact");
		hitting.discard();
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "graterbash", tickLimit = 60)
	public void graterShieldBashChargesAndStuns(TestContext context) {
		floor(context);
		PlayerEntity player = grater(context);
		HuskEntity target = husk(context, 3.5F, 3.6F);
		player.setCurrentHand(Hand.MAIN_HAND);
		double start = player.getZ();
		KitchenTestHooks.graterAttack(player);
		context.assertTrue(player.getZ() - start > 3.4, "charged: " + (player.getZ() - start));
		float dealt = 300.0F - target.getHealth();
		context.assertTrue(dealt >= 6.0F, "rammed: " + dealt);
		context.assertTrue(target.getVelocity().z > 0.5, "knocked back: " + target.getVelocity());
		context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "slowed");
		double after = player.getZ();
		KitchenTestHooks.graterAttack(player); // 재사용 대기
		context.assertTrue(player.getZ() == after, "cooldown");
		context.waitAndRun(30, () -> {
			context.assertTrue(Stuns.isStunned(target), "stunned after flying");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "graterblizzard", tickLimit = 160)
	public void parmesanBlizzardFreezesTheCone(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = grater(context);
		HuskEntity target = husk(context, 3.5F, 5.5F);
		HuskEntity behind = husk(context, 3.5F, 0.45F);
		HuskEntity aside = husk(context, 6.4F, 2.0F);
		float health = player.getHealth();
		KitchenTestHooks.graterBlizzard(player);
		context.assertTrue(KitchenTestHooks.giantPins(world) == 1, "giant grater");
		KitchenTestHooks.graterAttack(player); // 시전 중에는 못 때린다.
		context.waitAndRun(45, () -> {
			context.assertTrue(target.getHealth() < 300.0F, "grated");
			context.assertTrue(target.hasStatusEffect(StatusEffects.BLINDNESS), "blinded");
			context.assertTrue(target.getStatusEffect(StatusEffects.SLOWNESS) != null
					&& target.getStatusEffect(StatusEffects.SLOWNESS).getAmplifier() == 6, "rooted");
			context.assertTrue(target.getFrozenTicks() > 0 && CleaverBleed.stacks(target) > 0, "frost and bleeding");
		});
		context.waitAndRun(125, () -> {
			context.assertTrue(300.0F - target.getHealth() >= 20.0F, "all hits: " + (300.0F - target.getHealth()));
			context.assertTrue(behind.getHealth() == 300.0F, "behind is safe: " + behind.getHealth());
			context.assertTrue(aside.getHealth() == 300.0F, "outside the cone: " + aside.getHealth());
			context.assertTrue(player.getHealth() == health, "caster is safe");
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "grater removed");
			KitchenTestHooks.graterBlizzard(player);
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "graterextras", tickLimit = 40)
	public void graterHasEnchantsRecipeAndMakesGratin(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		ItemStack grater = new ItemStack(FryingPanMod.CHEESE_GRATER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.FINE_BLADES, KitchenEnchants.SPIKED_GUARD,
				KitchenEnchants.BULLDOZER, KitchenEnchants.AGED_CHEESE)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(grater)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.MICROWAVE_CANNON)), "grater only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(grater), "sharpness");
		craft(context, FryingPanMod.CHEESE_GRATER, Items.AIR, Items.IRON_INGOT, Items.AIR,
				KitchenMaterials.CHROME_INGOT, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.CHROME_INGOT,
				KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT, KitchenMaterials.CHROME_INGOT);
		PlayerEntity player = grater(context);
		HuskEntity target = husk(context, 3.5F, 4.0F);
		target.damage(world, world.getDamageSources().playerAttack(player), 1.0F);
		target.timeUntilRegen = 0;
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.CULINARY_TORCH));
		target.damage(world, world.getDamageSources().playerAttack(player), 1.0F);
		context.waitAndRun(3, () -> {
			context.assertTrue(300.0F - target.getHealth() >= 8.0F, "gratin: " + (300.0F - target.getHealth()));
			context.assertTrue(target.isOnFire() && target.hasStatusEffect(StatusEffects.SLOWNESS), "melted cheese");
			context.complete();
		});
	}

	private static PlayerEntity hook(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.MEAT_HOOK));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hookwhip", tickLimit = 60)
	public void hookWhipMarksBleedsAndRuptures(TestContext context) {
		floor(context);
		PlayerEntity player = hook(context);
		HuskEntity target = husk(context, 3.5F, 4.4F);
		target.setAiDisabled(true);
		target.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20.0);
		KitchenTestHooks.hookAttack(player);
		context.assertTrue(ModelFlag.isSet(player.getMainHandStack()), "hook leaves the handle");
		context.assertTrue(target.getHealth() == 300.0F, "chain needs time to reach");
		context.waitAndRun(7, () -> {
			context.assertTrue(target.getHealth() < 300.0F, "reaches past a sword");
			context.assertTrue(MeatHookSkills.isMarked(target), "marked");
			context.assertTrue(CleaverBleed.stacks(target) == 1, "bleeding");
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "slowed");
			context.assertTrue(!player.hasStatusEffect(StatusEffects.SPEED), "no rupture yet");
		});
		float[] before = new float[1];
		context.waitAndRun(16, () -> {
			context.assertTrue(!ModelFlag.isSet(player.getMainHandStack()), "hook is back");
			before[0] = target.getHealth();
			KitchenTestHooks.hookAttack(player);
		});
		context.waitAndRun(22, () -> {
			float dealt = before[0] - target.getHealth();
			context.assertTrue(dealt > MeatHookConfig.RUPTURE_DAMAGE, "rupture ignores armor: " + dealt);
			context.assertTrue(!MeatHookSkills.isMarked(target), "mark torn out");
			context.assertTrue(player.hasStatusEffect(StatusEffects.SPEED), "speed up");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hookpull", tickLimit = 60)
	public void hookGrabPullsTheEnemyClose(TestContext context) {
		floor(context);
		PlayerEntity player = hook(context);
		HuskEntity target = husk(context, 3.5F, 7.0F);
		target.setAiDisabled(false);
		context.assertTrue(KitchenTestHooks.hookThrow(player), "thrown");
		context.assertTrue(!KitchenTestHooks.hookThrow(player), "one hook at a time");
		boolean[] stunned = new boolean[1];
		for (int tick = 1; tick <= 24; tick++) {
			context.waitAndRun(tick, () -> stunned[0] |= Stuns.isStunned(target));
		}
		context.waitAndRun(8, () -> context.assertTrue(target.distanceTo(player) < 3.5F,
				"yanked fast: " + target.distanceTo(player)));
		context.waitAndRun(25, () -> {
			context.assertTrue(target.distanceTo(player) < 3.0F, "dragged close: " + target.distanceTo(player));
			context.assertTrue(stunned[0], "held in place");
			context.assertTrue(target.getHealth() < 300.0F && MeatHookSkills.isMarked(target), "hurt and marked");
			context.assertTrue(!ModelFlag.isSet(player.getMainHandStack()), "hook is back");
			context.assertTrue(!KitchenTestHooks.hookThrow(player), "cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hookwire", tickLimit = 130)
	public void hookWireFliesToTerrainWithoutFallDamage(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		for (int x = 2; x <= 4; x++) {
			for (int y = 2; y <= 5; y++) {
				context.setBlockState(x, y, 7, Blocks.STONE);
			}
		}
		PlayerEntity player = hook(context);
		Vec3d start = player.getPos().add(0.0, 0.9, 0.0);
		Vec3d wall = start.add(0.0, 2.0, 6.0);
		Vec3d velocity = MeatHookMath.reel(start, wall, 5, false, false);
		context.assertTrue(velocity.z > 1.0 && velocity.y > 0.3
				&& velocity.length() <= MeatHookConfig.REEL_SPEED + 0.001, "flies toward the anchor: " + velocity);
		context.assertTrue(KitchenTestHooks.hookThrow(player), "thrown");
		context.waitAndRun(4, () -> {
			context.assertTrue(KitchenTestHooks.hookReeling(player), "stuck in the wall");
			float health = player.getHealth();
			player.damage(world, world.getDamageSources().fall(), 8.0F);
			context.assertTrue(player.getHealth() == health, "no fall damage on the wire");
		});
		context.waitAndRun(40, () -> {
			context.assertTrue(!KitchenTestHooks.hookReeling(player), "wire released");
			context.assertTrue(KitchenTestHooks.hookFallSafe(player), "safe until landing");
			context.assertTrue(!ModelFlag.isSet(player.getMainHandStack()), "hook is back");
		});
		context.waitAndRun(MeatHookConfig.WIRE_COOLDOWN + 5, () -> {
			// 다른 아이템으로 바꾸면 날아가던 갈고리는 거둬진다.
			context.assertTrue(KitchenTestHooks.hookThrow(player), "again");
			ItemStack stack = player.getMainHandStack();
			player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
			context.waitAndRun(3, () -> {
				context.assertTrue(!KitchenTestHooks.hookReeling(player) && !ModelFlag.isSet(stack), "cancelled");
				context.complete();
			});
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hookfinale", tickLimit = 80)
	public void hookFinaleHoistsAndSlams(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 1.5, 1.5, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.MEAT_HOOK));
		HuskEntity near = husk(context, 4.5F, 1.5F);
		HuskEntity behind = husk(context, 1.5F, 4.5F);
		HuskEntity far = husk(context, 7.5F, 7.5F);
		near.setAiDisabled(false);
		behind.setAiDisabled(false);
		double ground = near.getY();
		double[] highest = new double[1];
		KitchenTestHooks.hookFinale(player);
		KitchenTestHooks.hookAttack(player); // 시전 중에는 못 때린다.
		for (int tick = 1; tick <= 9; tick++) {
			context.waitAndRun(tick, () -> highest[0] = Math.max(highest[0], near.getY() - ground));
		}
		context.waitAndRun(21, () -> {
			context.assertTrue(highest[0] > 2.0, "hoisted: " + highest[0]);
			context.assertTrue(near.getY() - ground < 1.0, "slammed down: " + (near.getY() - ground));
			for (HuskEntity target : List.of(near, behind)) {
				float dealt = 300.0F - target.getHealth();
				context.assertTrue(dealt >= MeatHookConfig.FINALE_PIERCE + 5.0F, "slam damage: " + dealt);
				context.assertTrue(MeatHookSkills.isMarked(target), "marked");
				context.assertTrue(Stuns.isStunned(target), "stunned");
			}
			context.assertTrue(far.getHealth() == 300.0F, "out of reach");
			KitchenTestHooks.hookFinale(player); // 재사용 대기
			context.assertTrue(!ModelFlag.isSet(player.getMainHandStack()), "chains gone");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hookextras", tickLimit = 20)
	public void hookHasEnchantsAndRecipe(TestContext context) {
		ItemStack hook = new ItemStack(FryingPanMod.MEAT_HOOK);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.RIP_MASTER, KitchenEnchants.LONG_CHAIN,
				KitchenEnchants.FAST_WINCH, KitchenEnchants.SLAUGHTERHOUSE)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(hook)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.CHEESE_GRATER)), "hook only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(hook), "sharpness");
		craft(context, FryingPanMod.MEAT_HOOK, Items.IRON_INGOT, KitchenMaterials.CHROME_INGOT, KitchenMaterials.CHROME_INGOT,
				Items.AIR, Items.CHAIN, KitchenMaterials.CHROME_INGOT,
				KitchenMaterials.KITCHEN_CORE, Items.CHAIN, Items.AIR);
		context.complete();
	}

	private static PlayerEntity pizza(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.PIZZA_CUTTER));
		return player;
	}

	private static HuskEntity dummy(TestContext context, float x, float z) {
		HuskEntity target = husk(context, x, z);
		target.setAiDisabled(true);
		return target;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pizzaslash", tickLimit = 60)
	public void pizzaSlashBuildsAndSpendsTorque(TestContext context) {
		floor(context);
		PlayerEntity player = pizza(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		target.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20.0);
		float[] dealt = new float[2];
		KitchenTestHooks.pizzaAttack(player);
		context.assertTrue(target.getHealth() == 300.0F, "the blade needs a moment");
		context.waitAndRun(6, () -> {
			dealt[0] = 300.0F - target.getHealth();
			context.assertTrue(dealt[0] > 0.0F, "slashed");
			context.assertTrue(PizzaSkills.torque(player) == PizzaConfig.HIT_GAIN, "torque: " + PizzaSkills.torque(player));
			context.assertTrue(CleaverBleed.stacks(target) == 0, "no bleed at low torque");
		});
		context.waitAndRun(14, () -> KitchenTestHooks.pizzaAttack(player));
		context.waitAndRun(20, () -> {
			context.assertTrue(PizzaSkills.torque(player) == 2 * PizzaConfig.HIT_GAIN - PizzaConfig.SPEND,
					"spends one: " + PizzaSkills.torque(player));
			context.assertTrue(CleaverBleed.stacks(target) == 1, "spent torque cuts open");
			KitchenTestHooks.pizzaCharge(player, 100);
			context.assertTrue(PizzaSkills.torque(player) == PizzaConfig.TORQUE_MAX, "capped");
			context.assertTrue(PizzaCutterItem.look(player.getMainHandStack()) == PizzaCutterItem.TURBO, "full speed");
		});
		context.waitAndRun(30, () -> {
			target.setHealth(300.0F);
			KitchenTestHooks.pizzaAttack(player);
		});
		context.waitAndRun(37, () -> {
			dealt[1] = 300.0F - target.getHealth();
			float extra = PizzaConfig.TORQUE_PIERCE * PizzaConfig.TORQUE_MAX + PizzaConfig.SPEND_PIERCE;
			context.assertTrue(dealt[1] >= dealt[0] + extra - 0.01F, "torque cuts through armor: " + dealt[0] + " " + dealt[1]);
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pizzawalk", tickLimit = 20)
	public void pizzaWalkingBuildsTorque(TestContext context) {
		floor(context);
		PlayerEntity player = pizza(context);
		for (int i = 0; i <= 3; i++) {
			Vec3d at = context.getAbsolute(new Vec3d(3.5, 2.0, 0.8 + i * 2.0));
			player.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
			KitchenTestHooks.pizzaWalk(player);
		}
		context.assertTrue(PizzaSkills.torque(player) == 1, "walked six blocks: " + PizzaSkills.torque(player));
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pizzadash", tickLimit = 60)
	public void pizzaDashCutsAlongThePath(TestContext context) {
		floor(context);
		PlayerEntity player = pizza(context);
		HuskEntity first = dummy(context, 3.5F, 2.6F);
		HuskEntity second = dummy(context, 3.5F, 6.4F);
		HuskEntity aside = dummy(context, 7.5F, 3.5F);
		context.assertTrue(KitchenTestHooks.pizzaDash(player), "dash");
		context.assertTrue(!KitchenTestHooks.pizzaDash(player), "already dashing");
		context.assertTrue(player.hasStatusEffect(StatusEffects.RESISTANCE), "guarded while rushing");
		context.assertTrue(PizzaCutterItem.look(player.getMainHandStack()) == PizzaCutterItem.TURBO, "full speed");
		float[] health = new float[1];
		context.waitAndRun(3, () -> {
			health[0] = first.getHealth();
			context.assertTrue(health[0] < 300.0F, "front target");
			context.assertTrue(second.getHealth() == 300.0F, "not there yet");
			// 달려간 자리를 흉내 낸다.
			Vec3d at = context.getAbsolute(new Vec3d(3.5, 2.0, 5.0));
			player.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
		});
		context.waitAndRun(14, () -> {
			context.assertTrue(second.getHealth() < 300.0F, "cut on the way");
			context.assertTrue(first.getHealth() == health[0], "once each");
			context.assertTrue(aside.getHealth() == 300.0F, "off the path");
			context.assertTrue(PizzaSkills.torque(player) == 2, "torque: " + PizzaSkills.torque(player));
			context.assertTrue(player.hasStatusEffect(StatusEffects.SPEED), "speed after the dash");
			context.assertTrue(PizzaCutterItem.look(player.getMainHandStack()) == PizzaCutterItem.NORMAL, "slows down");
			context.assertTrue(!KitchenTestHooks.pizzaDash(player), "cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pizzaboomerang", tickLimit = 80)
	public void pizzaBoomerangCutsBothWaysAndReturns(TestContext context) {
		floor(context);
		PlayerEntity player = pizza(context);
		ItemStack stack = player.getMainHandStack();
		HuskEntity target = dummy(context, 3.5F, 4.4F);
		KitchenTestHooks.pizzaFinale(player);
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.PIZZA_CUTTER) > 0, "cooldown");
		List<Float> health = new ArrayList<>();
		boolean[] handle = new boolean[1];
		for (int tick = 1; tick <= 45; tick++) {
			context.waitAndRun(tick, () -> {
				if (health.isEmpty() || health.get(health.size() - 1) != target.getHealth()) {
					health.add(target.getHealth());
				}
				if (KitchenTestHooks.pizzaBlade(player) != null) {
					handle[0] |= PizzaCutterItem.look(stack) == PizzaCutterItem.HANDLE;
					KitchenTestHooks.pizzaAttack(player); // 날이 없으면 못 벤다.
				}
			});
		}
		context.waitAndRun(46, () -> {
			context.assertTrue(handle[0], "only the shaft stays in hand");
			context.assertTrue(KitchenTestHooks.pizzaBlade(player) == null, "blade is back");
			int cuts = 0; // 출혈보다 훨씬 큰 피해가 두 번
			for (int i = 1; i < health.size(); i++) {
				cuts += health.get(i - 1) - health.get(i) >= 5.0F ? 1 : 0;
			}
			context.assertTrue(cuts == 2, "cut going and coming back: " + health);
			context.assertTrue(CleaverBleed.stacks(target) >= 1, "bleeding");
			context.assertTrue(PizzaSkills.torque(player) == PizzaConfig.RETURN_TORQUE,
					"recharged: " + PizzaSkills.torque(player));
			context.assertTrue(PizzaCutterItem.look(stack) == PizzaCutterItem.TURBO, "spinning fast again");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pizzadrop", tickLimit = 40)
	public void pizzaBoomerangIsLostWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = pizza(context);
		ItemStack stack = player.getMainHandStack();
		KitchenTestHooks.pizzaFinale(player);
		context.waitAndRun(10, () -> {
			context.assertTrue(KitchenTestHooks.pizzaBlade(player) != null, "flying");
			player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		});
		context.waitAndRun(13, () -> {
			context.assertTrue(KitchenTestHooks.pizzaBlade(player) == null, "gone");
			context.assertTrue(PizzaCutterItem.look(stack) == PizzaCutterItem.NORMAL, "blade restored");
			context.assertTrue(PizzaSkills.torque(player) == 0, "no recharge");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pizzaextras", tickLimit = 20)
	public void pizzaHasEnchantsAndRecipe(TestContext context) {
		ItemStack cutter = new ItemStack(FryingPanMod.PIZZA_CUTTER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.SHARP_TEETH, KitchenEnchants.HIGH_TORQUE_MOTOR,
				KitchenEnchants.LONG_SHAFT, KitchenEnchants.MEGA_CUTTER)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(cutter)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.MEAT_HOOK)), "cutter only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(cutter), "sharpness");
		craft(context, FryingPanMod.PIZZA_CUTTER, Items.AIR, KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT,
				Items.AIR, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.CHROME_INGOT,
				Items.STICK, Items.AIR, Items.AIR);
		context.complete();
	}

	private static PlayerEntity wheelCook(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.PIZZA_WHEEL));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wheelslash", tickLimit = 170)
	public void wheelSlashBleedsAndSpeedsUp(TestContext context) {
		floor(context);
		PlayerEntity player = wheelCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		target.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20.0);
		HuskEntity far = dummy(context, 3.5F, 5.8F);
		float[] dealt = new float[2];
		boolean[] staggered = new boolean[1];
		KitchenTestHooks.wheelAttack(player);
		KitchenTestHooks.wheelAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the wheel needs a moment");
		context.assertTrue(PizzaWheelItem.look(player.getMainHandStack()) == PizzaWheelItem.SPIN, "spinning");
		context.waitAndRun(4, () -> {
			dealt[0] = 300.0F - target.getHealth();
			context.assertTrue(dealt[0] > 0.0F, "slashed");
			context.assertTrue(far.getHealth() == 300.0F, "short reach");
			context.assertTrue(KitchenTestHooks.wheelStacks(player) == 1, "once: " + KitchenTestHooks.wheelStacks(player));
			context.assertTrue(CleaverBleed.stacks(target) == 1, "bleeding: " + CleaverBleed.stacks(target));
		});
		for (int tick = 1; tick <= 30; tick++) {
			context.waitAndRun(tick, () -> staggered[0] |= Stuns.isStunned(target));
		}
		for (int i = 1; i < 6; i++) {
			context.waitAndRun(i * 10, () -> KitchenTestHooks.wheelAttack(player));
		}
		context.waitAndRun(60, () -> {
			context.assertTrue(staggered[0], "staggered");
			context.assertTrue(KitchenTestHooks.wheelStacks(player) == WheelConfig.MAX_STACKS,
					"full speed: " + KitchenTestHooks.wheelStacks(player));
			context.assertTrue(PizzaWheelItem.look(player.getMainHandStack()) == PizzaWheelItem.TURBO, "turbo");
			context.assertTrue(WheelSkills.interval(0) == 9 && WheelSkills.interval(WheelConfig.MAX_STACKS) == 6, "faster");
			target.setHealth(300.0F);
			KitchenTestHooks.wheelAttack(player);
		});
		context.waitAndRun(64, () -> {
			dealt[1] = 300.0F - target.getHealth();
			float extra = WheelConfig.STACK_PIERCE * WheelConfig.MAX_STACKS;
			context.assertTrue(dealt[1] >= dealt[0] + extra - 0.01F, "sharper: " + dealt[0] + " " + dealt[1]);
		});
		context.waitAndRun(70 + WheelConfig.STACK_TICKS, () -> {
			context.assertTrue(KitchenTestHooks.wheelStacks(player) == 0, "cooled off");
			context.assertTrue(PizzaWheelItem.look(player.getMainHandStack()) == PizzaWheelItem.IDLE, "stopped");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wheeldash", tickLimit = 40)
	public void wheelDashCutsOnceAndAllowsAFollowUp(TestContext context) {
		floor(context);
		PlayerEntity player = wheelCook(context);
		HuskEntity first = dummy(context, 3.5F, 2.4F);
		HuskEntity second = dummy(context, 3.5F, 4.8F);
		HuskEntity aside = dummy(context, 6.8F, 2.4F);
		context.assertTrue(KitchenTestHooks.wheelDash(player), "dash");
		context.assertTrue(!KitchenTestHooks.wheelDash(player), "already dashing");
		context.assertTrue(PizzaWheelItem.look(player.getMainHandStack()) == PizzaWheelItem.TURBO, "turbo");
		context.waitAndRun(2, () -> {
			context.assertTrue(first.getHealth() < 300.0F, "front target");
			context.assertTrue(second.getHealth() == 300.0F, "not there yet");
			// 달려간 자리를 흉내 낸다.
			Vec3d at = context.getAbsolute(new Vec3d(3.5, 2.0, 3.6));
			player.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
		});
		context.waitAndRun(WheelConfig.DASH_TICKS + 3, () -> {
			context.assertTrue(second.getHealth() < 300.0F, "cut on the way");
			context.assertTrue(aside.getHealth() == 300.0F, "off the path");
			context.assertTrue(KitchenTestHooks.wheelStacks(player) == 2,
					"once each: " + KitchenTestHooks.wheelStacks(player));
			context.assertTrue(player.hasStatusEffect(StatusEffects.SPEED), "hit and run");
			context.assertTrue(PizzaWheelItem.look(player.getMainHandStack()) == PizzaWheelItem.SPIN, "slows down");
			context.assertTrue(!KitchenTestHooks.wheelDash(player), "cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wheelshred", tickLimit = 60)
	public void wheelShredderCutsManyTimesThenFinishes(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = wheelCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		HuskEntity beside = dummy(context, 1.2F, 0.8F);
		HuskEntity far = dummy(context, 3.5F, 7.4F);
		KitchenTestHooks.wheelShred(player);
		context.assertTrue(WheelShredder.isActive(player), "shredding");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.PIZZA_WHEEL) > 0, "cooldown");
		context.assertTrue(KitchenTestHooks.giantPins(world) == 3, "three wheels: " + KitchenTestHooks.giantPins(world));
		context.assertTrue(!KitchenTestHooks.wheelDash(player), "no dash while shredding");
		int[] cuts = new int[1];
		float[] last = {300.0F};
		for (int tick = 1; tick <= WheelConfig.FINISH_TICK + 1; tick++) {
			context.waitAndRun(tick, () -> {
				if (last[0] - target.getHealth() >= 1.5F) {
					cuts[0]++;
				}
				last[0] = target.getHealth();
			});
		}
		context.waitAndRun(WheelConfig.FINISH_TICK + 2, () -> {
			context.assertTrue(!WheelShredder.isActive(player), "over");
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "wheels removed");
			context.assertTrue(cuts[0] >= 11, "ten cuts and a finisher: " + cuts[0]);
			context.assertTrue(300.0F - target.getHealth() >= 22.0F, "damage: " + (300.0F - target.getHealth()));
			context.assertTrue(beside.getHealth() < 300.0F, "at the side");
			context.assertTrue(far.getHealth() == 300.0F, "out of reach");
			context.assertTrue(CleaverBleed.stacks(target) >= 2, "bleeding: " + CleaverBleed.stacks(target));
			context.assertTrue(target.getVelocity().z > 0.5, "thrown back: " + target.getVelocity());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wheelcancel", tickLimit = 60)
	public void wheelShredderStopsWhenPutAway(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = wheelCook(context);
		ItemStack stack = player.getMainHandStack();
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		KitchenTestHooks.wheelShred(player);
		context.waitAndRun(8, () -> {
			context.assertTrue(target.getHealth() < 300.0F, "cutting");
			player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		});
		context.waitAndRun(11, () -> {
			context.assertTrue(!WheelShredder.isActive(player), "stopped");
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "wheels removed");
			context.assertTrue(PizzaWheelItem.look(stack) == PizzaWheelItem.IDLE, "stopped spinning");
		});
		context.waitAndRun(WheelConfig.FINISH_TICK + 3, () -> {
			context.assertTrue(target.getVelocity().z < 0.5, "no finisher: " + target.getVelocity());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wheelextras", tickLimit = 20)
	public void wheelHasEnchantsAndRecipe(TestContext context) {
		ItemStack wheel = new ItemStack(FryingPanMod.PIZZA_WHEEL);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.WHEEL_HONE, KitchenEnchants.BALL_BEARING,
				KitchenEnchants.QUICK_STEP, KitchenEnchants.SHRED_MASTER)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(wheel)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.PIZZA_CUTTER)), "wheel only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(wheel), "sharpness");
		craft(context, FryingPanMod.PIZZA_WHEEL, Items.AIR, KitchenMaterials.CHROME_INGOT, Items.AIR,
				KitchenMaterials.CHROME_INGOT, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.CHROME_INGOT,
				Items.AIR, Items.IRON_INGOT, Items.AIR);
		context.complete();
	}

	/** 모델 파일이 게임에서 읽히지 않는 흔한 실수(허용되지 않는 회전 각도, 범위를 벗어난 좌표)를 잡는다. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "modelrules", tickLimit = 20)
	public void itemModelsFollowTheGameRules(TestContext context) {
		java.util.List<String> bad = new java.util.ArrayList<>();
		try {
			java.nio.file.Path dir = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("fryingpan")
					.orElseThrow().findPath("assets/fryingpan/models/item").orElseThrow();
			try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files.list(dir)) {
				for (java.nio.file.Path file : files.toList()) {
					com.google.gson.JsonObject model = com.google.gson.JsonParser
							.parseString(java.nio.file.Files.readString(file)).getAsJsonObject();
					if (!model.has("elements")) {
						continue;
					}
					for (com.google.gson.JsonElement element : model.getAsJsonArray("elements")) {
						com.google.gson.JsonObject box = element.getAsJsonObject();
						for (String edge : new String[] {"from", "to"}) {
							for (com.google.gson.JsonElement v : box.getAsJsonArray(edge)) {
								if (v.getAsDouble() < -16.0 || v.getAsDouble() > 32.0) {
									bad.add(file.getFileName() + " range " + v);
								}
							}
						}
						if (box.has("rotation")) {
							double angle = box.getAsJsonObject("rotation").get("angle").getAsDouble();
							if (Math.abs(angle) > 45.0 || angle % 22.5 != 0.0) {
								bad.add(file.getFileName() + " angle " + angle);
							}
						}
					}
				}
			}
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
		context.assertTrue(bad.isEmpty(), "invalid item models: " + bad);
		context.complete();
	}

	private static PlayerEntity ladleCook(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.BONE_LADLE));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ladleswing", tickLimit = 420)
	public void ladleSwingScaldsAndFillsTheBowl(TestContext context) {
		floor(context);
		PlayerEntity player = ladleCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.6F);
		HuskEntity far = dummy(context, 3.5F, 6.0F);
		float[] health = new float[2];
		KitchenTestHooks.ladleAttack(player);
		KitchenTestHooks.ladleAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		context.waitAndRun(LadleConfig.HIT_DELAY + 1, () -> {
			health[0] = target.getHealth();
			context.assertTrue(health[0] < 300.0F, "reached across 3 blocks");
			context.assertTrue(far.getHealth() == 300.0F, "limited reach");
			context.assertTrue(KitchenTestHooks.ladleBroth(player) == 1, "scooped: " + KitchenTestHooks.ladleBroth(player));
			context.assertTrue(KitchenTestHooks.ladleScalds(target) == 1, "scalded");
			context.assertTrue(BoneLadleItem.look(player.getMainHandStack()) == BoneLadleItem.FILLED, "steaming");
		});
		context.waitAndRun(18, () -> context.assertTrue(target.getHealth() < health[0], "the scald keeps burning"));
		context.waitAndRun(20, () -> {
			KitchenTestHooks.ladleFill(player, 2);
			KitchenTestHooks.ladleAttack(player);
		});
		context.waitAndRun(20 + LadleConfig.HIT_DELAY + 1, () -> {
			context.assertTrue(KitchenTestHooks.ladleScalds(target) == LadleConfig.MAX_SCALD,
					"rich broth scalds twice: " + KitchenTestHooks.ladleScalds(target));
			context.assertTrue(KitchenTestHooks.ladleBroth(player) == 4, "four ladles");
		});
		context.waitAndRun(30 + LadleConfig.HOLD_TICKS + LadleConfig.COOL_EVERY * 5, () -> {
			context.assertTrue(KitchenTestHooks.ladleBroth(player) == 0, "cooled: " + KitchenTestHooks.ladleBroth(player));
			context.assertTrue(BoneLadleItem.look(player.getMainHandStack()) == BoneLadleItem.EMPTY, "empty again");
			KitchenTestHooks.ladleClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ladlesplash", tickLimit = 80)
	public void ladleSplashMakesAScaldingPuddle(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = ladleCook(context);
		HuskEntity target = dummy(context, 3.5F, 5.8F);
		HuskEntity far = dummy(context, 3.5F, 15.0F);
		float[] health = new float[1];
		context.assertTrue(!KitchenTestHooks.ladleSplash(world, player), "no broth, no splash");
		KitchenTestHooks.ladleFill(player, 2);
		context.assertTrue(KitchenTestHooks.ladleSplash(world, player), "splashed");
		context.assertTrue(KitchenTestHooks.ladleBroth(player) == 1, "one ladle spent");
		context.assertTrue(!KitchenTestHooks.ladleSplash(world, player), "needs a breather");
		health[0] = target.getHealth();
		context.assertTrue(health[0] <= 300.0F - LadleConfig.SPLASH_DAMAGE * 0.8F, "splash damage: " + health[0]);
		context.assertTrue(KitchenTestHooks.ladleScalds(target) == 1, "scalded");
		context.assertTrue(far.getHealth() == 300.0F, "out of the puddle");
		context.waitAndRun(40, () -> {
			context.assertTrue(target.getHealth() < health[0] - LadleConfig.POOL_DAMAGE, "the puddle keeps scalding");
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "stuck in the puddle");
			context.assertTrue(far.getHealth() == 300.0F, "far one untouched");
			KitchenTestHooks.ladleClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ladlegeyser", tickLimit = 100)
	public void ladleGeyserErupts(TestContext context) {
		floor(context);
		PlayerEntity player = ladleCook(context);
		HuskEntity target = dummy(context, 3.5F, 10.8F);
		HuskEntity far = dummy(context, 3.5F, 24.0F);
		float[] health = new float[1];
		KitchenTestHooks.ladleFill(player, 4);
		KitchenTestHooks.ladleGeyser(player);
		context.assertTrue(LadleGeyser.isActive(player), "boiling up");
		context.assertTrue(KitchenTestHooks.ladleBroth(player) == 0, "all broth used");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.BONE_LADLE) > 0, "cooldown");
		context.waitAndRun(LadleConfig.GEYSER_DELAY - 3, () -> context.assertTrue(target.getHealth() == 300.0F, "still building"));
		context.waitAndRun(LadleConfig.GEYSER_DELAY + 2, () -> {
			context.assertTrue(!LadleGeyser.isActive(player), "over");
			health[0] = target.getHealth();
			float expected = LadleConfig.GEYSER_DAMAGE + LadleConfig.GEYSER_STEP * 4;
			context.assertTrue(300.0F - health[0] >= expected * 0.8F, "damage: " + (300.0F - health[0]));
			context.assertTrue(target.getVelocity().y > 0.5, "launched: " + target.getVelocity());
			context.assertTrue(far.getHealth() == 300.0F, "out of reach");
		});
		context.waitAndRun(LadleConfig.GEYSER_DELAY + 40, () -> {
			context.assertTrue(target.getHealth() < health[0], "the puddle stays");
			KitchenTestHooks.ladleClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ladlecancel", tickLimit = 60)
	public void ladleGeyserStopsWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = ladleCook(context);
		HuskEntity target = dummy(context, 3.5F, 10.8F);
		KitchenTestHooks.ladleFill(player, 3);
		KitchenTestHooks.ladleGeyser(player);
		context.waitAndRun(4, () -> player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY));
		context.waitAndRun(LadleConfig.GEYSER_DELAY + 4, () -> {
			context.assertTrue(!LadleGeyser.isActive(player), "stopped");
			context.assertTrue(target.getHealth() == 300.0F, "no eruption: " + target.getHealth());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ladleextras", tickLimit = 20)
	public void ladleHasEnchantsAndRecipe(TestContext context) {
		ItemStack ladle = new ItemStack(FryingPanMod.BONE_LADLE);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.THICK_STOCK, KitchenEnchants.DEEP_BOWL,
				KitchenEnchants.LONG_THROW, KitchenEnchants.BOILING_GEYSER)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(ladle)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.PRESSURE_COOKER)), "ladle only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(ladle), "sharpness");
		craft(context, FryingPanMod.BONE_LADLE, Items.AIR, KitchenMaterials.CHROME_INGOT, KitchenMaterials.CHROME_INGOT,
				Items.AIR, KitchenMaterials.KITCHEN_CORE, Items.BONE, Items.STICK, Items.AIR, Items.AIR);
		context.complete();
	}

	private static PlayerEntity waffleCook(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.WAFFLE_IRON));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "waffleswing", tickLimit = 420)
	public void waffleSwingGridsAndFillsTheBowl(TestContext context) {
		floor(context);
		PlayerEntity player = waffleCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.6F);
		HuskEntity far = dummy(context, 3.5F, 6.0F);
		float[] health = new float[2];
		KitchenTestHooks.waffleAttack(player);
		KitchenTestHooks.waffleAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		context.waitAndRun(WaffleConfig.HIT_DELAY + 1, () -> {
			health[0] = target.getHealth();
			context.assertTrue(health[0] < 300.0F, "reached across 3 blocks");
			context.assertTrue(far.getHealth() == 300.0F, "limited reach");
			context.assertTrue(KitchenTestHooks.waffleBatter(player) == 1, "scooped: " + KitchenTestHooks.waffleBatter(player));
			context.assertTrue(KitchenTestHooks.waffleGrids(target) == 1, "grided");
			context.assertTrue(WaffleIronItem.look(player.getMainHandStack()) == WaffleIronItem.FILLED, "steaming");
		});
		context.waitAndRun(18, () -> context.assertTrue(target.getHealth() < health[0], "the grid keeps burning"));
		context.waitAndRun(20, () -> {
			KitchenTestHooks.waffleFill(player, 2);
			KitchenTestHooks.waffleAttack(player);
		});
		context.waitAndRun(20 + WaffleConfig.HIT_DELAY + 1, () -> {
			context.assertTrue(KitchenTestHooks.waffleGrids(target) == WaffleConfig.MAX_GRID,
					"rich batter grids twice: " + KitchenTestHooks.waffleGrids(target));
			context.assertTrue(KitchenTestHooks.waffleBatter(player) == 4, "four waffles");
		});
		context.waitAndRun(30 + WaffleConfig.HOLD_TICKS + WaffleConfig.COOL_EVERY * 5, () -> {
			context.assertTrue(KitchenTestHooks.waffleBatter(player) == 0, "cooled: " + KitchenTestHooks.waffleBatter(player));
			context.assertTrue(WaffleIronItem.look(player.getMainHandStack()) == WaffleIronItem.EMPTY, "empty again");
			KitchenTestHooks.waffleClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wafflesplash", tickLimit = 80)
	public void waffleSplashMakesAGridingPuddle(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = waffleCook(context);
		HuskEntity target = dummy(context, 3.5F, 5.8F);
		HuskEntity far = dummy(context, 3.5F, 15.0F);
		float[] health = new float[1];
		context.assertTrue(!KitchenTestHooks.waffleSplash(world, player), "no batter, no splash");
		KitchenTestHooks.waffleFill(player, 2);
		context.assertTrue(KitchenTestHooks.waffleSplash(world, player), "splashed");
		context.assertTrue(KitchenTestHooks.waffleBatter(player) == 1, "one waffle spent");
		context.assertTrue(!KitchenTestHooks.waffleSplash(world, player), "needs a breather");
		health[0] = target.getHealth();
		context.assertTrue(health[0] <= 300.0F - WaffleConfig.SPLASH_DAMAGE * 0.8F, "splash damage: " + health[0]);
		context.assertTrue(KitchenTestHooks.waffleGrids(target) == 1, "grided");
		context.assertTrue(far.getHealth() == 300.0F, "out of the puddle");
		context.waitAndRun(40, () -> {
			context.assertTrue(target.getHealth() < health[0] - WaffleConfig.POOL_DAMAGE, "the puddle keeps griding");
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "stuck in the puddle");
			context.assertTrue(far.getHealth() == 300.0F, "far one untouched");
			KitchenTestHooks.waffleClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wafflepress", tickLimit = 100)
	public void wafflePressErupts(TestContext context) {
		floor(context);
		PlayerEntity player = waffleCook(context);
		HuskEntity target = dummy(context, 3.5F, 6.8F);
		HuskEntity far = dummy(context, 3.5F, 24.0F);
		float[] health = new float[1];
		KitchenTestHooks.waffleFill(player, 4);
		KitchenTestHooks.wafflePress(player);
		context.assertTrue(WafflePress.isActive(player), "boiling up");
		context.assertTrue(KitchenTestHooks.waffleBatter(player) == 0, "all batter used");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.WAFFLE_IRON) > 0, "cooldown");
		context.waitAndRun(WaffleConfig.PRESS_DELAY - 3, () -> context.assertTrue(target.getHealth() == 300.0F, "still building"));
		context.waitAndRun(WaffleConfig.PRESS_DELAY + 2, () -> {
			context.assertTrue(!WafflePress.isActive(player), "over");
			health[0] = target.getHealth();
			float expected = WaffleConfig.PRESS_DAMAGE + WaffleConfig.PRESS_STEP * 4;
			context.assertTrue(300.0F - health[0] >= expected * 0.8F, "damage: " + (300.0F - health[0]));
			context.assertTrue(target.getVelocity().y > 0.5, "launched: " + target.getVelocity());
			context.assertTrue(far.getHealth() == 300.0F, "out of reach");
		});
		context.waitAndRun(WaffleConfig.PRESS_DELAY + 40, () -> {
			context.assertTrue(target.getHealth() < health[0], "the puddle stays");
			KitchenTestHooks.waffleClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wafflecancel", tickLimit = 60)
	public void wafflePressStopsWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = waffleCook(context);
		HuskEntity target = dummy(context, 3.5F, 10.8F);
		KitchenTestHooks.waffleFill(player, 3);
		KitchenTestHooks.wafflePress(player);
		context.waitAndRun(4, () -> player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY));
		context.waitAndRun(WaffleConfig.PRESS_DELAY + 4, () -> {
			context.assertTrue(!WafflePress.isActive(player), "stopped");
			context.assertTrue(target.getHealth() == 300.0F, "no eruption: " + target.getHealth());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "waffleextras", tickLimit = 20)
	public void waffleHasEnchantsAndRecipe(TestContext context) {
		ItemStack waffle = new ItemStack(FryingPanMod.WAFFLE_IRON);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.CRISP_GRID, KitchenEnchants.DEEP_POCKET,
				KitchenEnchants.SYRUP_FLING, KitchenEnchants.HEAVY_PRESS)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(waffle)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.PRESSURE_COOKER)), "waffle only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(waffle), "sharpness");
		craft(context, FryingPanMod.WAFFLE_IRON, KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT, Items.AIR,
				Items.IRON_INGOT, KitchenMaterials.KITCHEN_CORE, Items.IRON_INGOT, Items.AIR, Items.IRON_INGOT, KitchenMaterials.CHROME_INGOT);
		context.complete();
	}

	private static PlayerEntity basketCook(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.FRY_BASKET));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "basketswing", tickLimit = 420)
	public void basketScoopLiftsAndFries(TestContext context) {
		floor(context);
		PlayerEntity player = basketCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		HuskEntity far = dummy(context, 3.5F, 6.0F);
		float[] health = new float[2];
		KitchenTestHooks.basketAttack(player);
		KitchenTestHooks.basketAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		context.waitAndRun(BasketConfig.HIT_DELAY + 1, () -> {
			health[0] = target.getHealth();
			context.assertTrue(health[0] < 300.0F, "reached across 3 blocks");
			context.assertTrue(target.getVelocity().y > 0.1, "scooped up: " + target.getVelocity());
			context.assertTrue(far.getHealth() == 300.0F, "limited reach");
			context.assertTrue(KitchenTestHooks.basketBatter(player) == 1, "scooped: " + KitchenTestHooks.basketBatter(player));
			context.assertTrue(KitchenTestHooks.basketGrids(target) == 1, "grided");
			context.assertTrue(FryBasketItem.look(player.getMainHandStack()) == FryBasketItem.FILLED, "steaming");
		});
		context.waitAndRun(18, () -> context.assertTrue(target.getHealth() < health[0], "the grid keeps burning"));
		context.waitAndRun(20, () -> {
			KitchenTestHooks.basketFill(player, 2);
			KitchenTestHooks.basketAttack(player);
		});
		context.waitAndRun(20 + BasketConfig.HIT_DELAY + 1, () -> {
			context.assertTrue(KitchenTestHooks.basketGrids(target) == BasketConfig.MAX_GRID,
					"rich batter grids twice: " + KitchenTestHooks.basketGrids(target));
			context.assertTrue(KitchenTestHooks.basketBatter(player) == 4, "four baskets");
		});
		context.waitAndRun(30 + BasketConfig.HOLD_TICKS + BasketConfig.COOL_EVERY * 5, () -> {
			context.assertTrue(KitchenTestHooks.basketBatter(player) == 0, "cooled: " + KitchenTestHooks.basketBatter(player));
			context.assertTrue(FryBasketItem.look(player.getMainHandStack()) == FryBasketItem.EMPTY, "empty again");
			KitchenTestHooks.basketClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "basketsplash", tickLimit = 80)
	public void basketSplashMakesAGridingPuddle(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = basketCook(context);
		HuskEntity target = dummy(context, 3.5F, 5.3F);
		HuskEntity far = dummy(context, 3.5F, 15.0F);
		float[] health = new float[1];
		context.assertTrue(!KitchenTestHooks.basketSplash(world, player), "no batter, no splash");
		KitchenTestHooks.basketFill(player, 2);
		context.assertTrue(KitchenTestHooks.basketSplash(world, player), "splashed");
		context.assertTrue(KitchenTestHooks.basketBatter(player) == 1, "one basket spent");
		context.assertTrue(!KitchenTestHooks.basketSplash(world, player), "needs a breather");
		health[0] = target.getHealth();
		context.assertTrue(health[0] <= 300.0F - BasketConfig.SPLASH_DAMAGE * 0.8F, "splash damage: " + health[0]);
		context.assertTrue(KitchenTestHooks.basketGrids(target) == 1, "grided");
		context.assertTrue(far.getHealth() == 300.0F, "out of the puddle");
		context.waitAndRun(40, () -> {
			context.assertTrue(target.getHealth() < health[0] - BasketConfig.POOL_DAMAGE, "the puddle keeps griding");
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "stuck in the puddle");
			context.assertTrue(far.getHealth() == 300.0F, "far one untouched");
			KitchenTestHooks.basketClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "basketpress", tickLimit = 100)
	public void basketHaulErupts(TestContext context) {
		floor(context);
		PlayerEntity player = basketCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.8F);
		HuskEntity far = dummy(context, 3.5F, 24.0F);
		float[] health = new float[1];
		KitchenTestHooks.basketFill(player, 4);
		KitchenTestHooks.basketHaul(player);
		context.assertTrue(BasketHaul.isActive(player), "boiling up");
		context.assertTrue(KitchenTestHooks.basketBatter(player) == 0, "all batter used");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.FRY_BASKET) > 0, "cooldown");
		context.waitAndRun(BasketConfig.PRESS_DELAY - 3, () -> context.assertTrue(target.getHealth() == 300.0F, "still building"));
		context.waitAndRun(BasketConfig.PRESS_DELAY + 2, () -> {
			context.assertTrue(!BasketHaul.isActive(player), "over");
			health[0] = target.getHealth();
			float expected = BasketConfig.PRESS_DAMAGE + BasketConfig.PRESS_STEP * 4;
			context.assertTrue(300.0F - health[0] >= expected * 0.8F, "damage: " + (300.0F - health[0]));
			context.assertTrue(target.getVelocity().y > 0.5, "launched: " + target.getVelocity());
			context.assertTrue(far.getHealth() == 300.0F, "out of reach");
		});
		context.waitAndRun(BasketConfig.PRESS_DELAY + 40, () -> {
			context.assertTrue(target.getHealth() < health[0], "the puddle stays");
			KitchenTestHooks.basketClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "basketcancel", tickLimit = 60)
	public void basketHaulStopsWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = basketCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.8F);
		KitchenTestHooks.basketFill(player, 3);
		KitchenTestHooks.basketHaul(player);
		context.waitAndRun(4, () -> player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY));
		context.waitAndRun(BasketConfig.PRESS_DELAY + 4, () -> {
			context.assertTrue(!BasketHaul.isActive(player), "stopped");
			context.assertTrue(target.getHealth() == 300.0F, "no eruption: " + target.getHealth());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "basketextras", tickLimit = 20)
	public void basketHasEnchantsAndRecipe(TestContext context) {
		ItemStack basket = new ItemStack(FryingPanMod.FRY_BASKET);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.CRISP_FRY, KitchenEnchants.BIG_BASKET,
				KitchenEnchants.OIL_SPLATTER, KitchenEnchants.DOUBLE_FRY)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(basket)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.PRESSURE_COOKER)), "basket only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(basket), "sharpness");
		craft(context, FryingPanMod.FRY_BASKET, KitchenMaterials.CHROME_INGOT, Items.IRON_BARS, KitchenMaterials.CHROME_INGOT,
				Items.IRON_BARS, KitchenMaterials.KITCHEN_CORE, Items.IRON_BARS, Items.AIR, Items.STICK, Items.AIR);
		context.complete();
	}

	private static PlayerEntity carverChef(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.CHEF_CARVER));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "carverswing", tickLimit = 200)
	public void carverCrossCarvesBleedsAndBuildsKeenness(TestContext context) {
		floor(context);
		PlayerEntity player = carverChef(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		HuskEntity far = dummy(context, 3.5F, 7.0F);
		KitchenTestHooks.carverAttack(player);
		KitchenTestHooks.carverAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		context.waitAndRun(CarverConfig.SECOND_DELAY + 2, () -> {
			float lost = 300.0F - target.getHealth();
			context.assertTrue(lost >= CarverConfig.DAMAGE * 2 * 0.8F, "two slashes: " + lost);
			context.assertTrue(far.getHealth() == 300.0F, "limited reach");
			context.assertTrue(KitchenTestHooks.carverEdge(player) == 2, "keenness: " + KitchenTestHooks.carverEdge(player));
			context.assertTrue(KitchenTestHooks.carverBleeds(target) >= 1, "bleeding");
			context.assertTrue(CarverItem.look(player.getMainHandStack()) == CarverItem.EMPTY, "plain blade");
		});
		context.waitAndRun(CarverConfig.SECOND_DELAY + 30, () -> {
			context.assertTrue(300.0F - target.getHealth() > CarverConfig.DAMAGE * 2.4F, "the bleed keeps cutting");
			KitchenTestHooks.carverClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "carverhone", tickLimit = 160)
	public void carverHoneBuffsAndGuaranteesCrits(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = carverChef(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		float[] health = new float[1];
		context.assertTrue(KitchenTestHooks.carverHone(world, player), "honed");
		context.assertTrue(!KitchenTestHooks.carverHone(world, player), "needs to cool");
		context.assertTrue(KitchenTestHooks.carverCrits(player) == CarverConfig.HONE_CRITS, "crits ready");
		context.assertTrue(player.hasStatusEffect(StatusEffects.STRENGTH) && player.hasStatusEffect(StatusEffects.HASTE)
				&& player.hasStatusEffect(StatusEffects.SPEED), "buffs");
		context.assertTrue(CarverItem.look(player.getMainHandStack()) == CarverItem.HONED, "glowing blade");
		health[0] = target.getHealth();
		KitchenTestHooks.carverAttack(player);
		context.waitAndRun(CarverConfig.SECOND_DELAY + 2, () -> {
			context.assertTrue(300.0F - health[0] < 0.0F || target.getHealth() < health[0] - CarverConfig.DAMAGE * 2 * CarverConfig.CRIT_MULT * 0.8F,
					"crit slashes: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.carverCrits(player) == CarverConfig.HONE_CRITS - 2, "crits spent: " + KitchenTestHooks.carverCrits(player));
			context.assertTrue(KitchenTestHooks.carverBleeds(target) >= 2, "extra bleed");
			KitchenTestHooks.carverClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "carverflurry", tickLimit = 120)
	public void carverFlurryCutsRepeatedlyAndFinishesWithAnX(TestContext context) {
		floor(context);
		PlayerEntity player = carverChef(context);
		HuskEntity target = dummy(context, 3.5F, 4.2F);
		HuskEntity far = dummy(context, 3.5F, 24.0F);
		float[] health = new float[1];
		KitchenTestHooks.carverFlurry(player);
		context.assertTrue(CarverFlurry.isActive(player), "rushing in");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.CHEF_CARVER) > 0, "cooldown");
		context.waitAndRun(CarverConfig.FINISH_AT - 2, () -> {
			health[0] = target.getHealth();
			context.assertTrue(health[0] < 300.0F, "flurry slashes landed: " + health[0]);
			context.assertTrue(CarverFlurry.isActive(player), "not finished yet");
		});
		context.waitAndRun(CarverConfig.FINISH_AT + 3, () -> {
			context.assertTrue(!CarverFlurry.isActive(player), "over");
			context.assertTrue(health[0] - target.getHealth() >= CarverConfig.FINISH_DAMAGE * 0.7F,
					"finisher: " + (health[0] - target.getHealth()));
			context.assertTrue(KitchenTestHooks.carverBleeds(target) == 0, "bleed burst");
			context.assertTrue(far.getHealth() == 300.0F, "out of reach");
			KitchenTestHooks.carverClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "carvercancel", tickLimit = 60)
	public void carverFlurryStopsWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = carverChef(context);
		HuskEntity target = dummy(context, 3.5F, 5.0F);
		KitchenTestHooks.carverFlurry(player);
		context.waitAndRun(2, () -> player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY));
		context.waitAndRun(CarverConfig.FINISH_AT + 4, () -> {
			context.assertTrue(!CarverFlurry.isActive(player), "stopped");
			context.assertTrue(target.getHealth() == 300.0F, "no finisher: " + target.getHealth());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "carverextras", tickLimit = 20)
	public void carverHasEnchantsAndRecipe(TestContext context) {
		ItemStack carver = new ItemStack(FryingPanMod.CHEF_CARVER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.KEEN_GRAIN, KitchenEnchants.FINE_HONE,
				KitchenEnchants.BLEEDING_EDGE, KitchenEnchants.MASTER_FINISH)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(carver)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.FRY_BASKET)), "carver only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(carver), "sharpness");
		craft(context, FryingPanMod.CHEF_CARVER, Items.AIR, Items.AIR, KitchenMaterials.CHROME_INGOT,
				Items.AIR, KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT, Items.STICK, Items.IRON_INGOT, Items.AIR);
		context.complete();
	}

	private static PlayerEntity spitCook(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.ROTISSERIE_SKEWER));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "skewerthrust", tickLimit = 120)
	public void skewerThrustPiercesEveryoneInTheLine(TestContext context) {
		floor(context);
		PlayerEntity player = spitCook(context);
		HuskEntity first = dummy(context, 3.5F, 3.4F);
		HuskEntity second = dummy(context, 3.5F, 4.9F);
		HuskEntity far = dummy(context, 3.5F, 7.5F);
		HuskEntity side = dummy(context, 5.5F, 3.4F);
		second.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20.0);
		KitchenTestHooks.skewerAttack(player);
		KitchenTestHooks.skewerAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(first.getHealth() == 300.0F, "the thrust takes a moment");
		context.waitAndRun(SkewerConfig.HIT_DELAY + 1, () -> {
			context.assertTrue(300.0F - first.getHealth() >= SkewerConfig.DAMAGE * 0.8F, "front: " + first.getHealth());
			context.assertTrue(300.0F - second.getHealth() >= 4.0F, "armor pierced: " + second.getHealth());
			context.assertTrue(far.getHealth() == 300.0F, "beyond the reach");
			context.assertTrue(side.getHealth() == 300.0F, "off the line");
			context.assertTrue(KitchenTestHooks.skewerHeat(player) == 1, "heat: " + KitchenTestHooks.skewerHeat(player));
		});
		context.waitAndRun(SkewerConfig.INTERVAL + SkewerConfig.HIT_DELAY + 2, () -> {
			KitchenTestHooks.skewerFill(player, 3);
			KitchenTestHooks.skewerAttack(player);
		});
		context.waitAndRun(SkewerConfig.INTERVAL * 2 + SkewerConfig.HIT_DELAY + 4, () -> {
			context.assertTrue(first.isOnFire(), "hot skewer ignites");
			KitchenTestHooks.skewerClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "skewerlunge", tickLimit = 120)
	public void skewerLungePiercesBurnsAndWeakensArmor(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = spitCook(context);
		HuskEntity target = dummy(context, 3.5F, 2.4F); // 시험용 플레이어는 움직이지 않으니 닿는 거리에 둔다.
		context.assertTrue(KitchenTestHooks.skewerLunge(world, player), "lunged");
		context.assertTrue(!KitchenTestHooks.skewerLunge(world, player), "needs a breather");
		context.waitAndRun(SkewerConfig.LUNGE_TICKS + 3, () -> {
			context.assertTrue(300.0F - target.getHealth() >= SkewerConfig.LUNGE_DAMAGE * 0.8F, "damage: " + target.getHealth());
			context.assertTrue(target.isOnFire(), "burning");
			context.assertTrue(KitchenTestHooks.skewerWeakened(target), "armor weakened");
			context.assertTrue(KitchenTestHooks.skewerHeat(player) >= 1, "heat gained");
			KitchenTestHooks.skewerClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "skewerinferno", tickLimit = 140)
	public void skewerInfernoSpinsThenBlasts(TestContext context) {
		floor(context);
		PlayerEntity player = spitCook(context);
		HuskEntity target = dummy(context, 3.5F, 2.6F);
		HuskEntity far = dummy(context, 3.5F, 30.0F);
		float[] health = new float[1];
		KitchenTestHooks.skewerFill(player, 4);
		KitchenTestHooks.skewerInferno(player);
		context.assertTrue(SkewerInferno.isActive(player), "spinning");
		context.assertTrue(KitchenTestHooks.skewerHeat(player) == 0, "heat stored in the cast");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.ROTISSERIE_SKEWER) > 0, "cooldown");
		context.waitAndRun(SkewerConfig.BLAST_AT - 2, () -> {
			health[0] = target.getHealth();
			context.assertTrue(health[0] < 300.0F, "the spin cut: " + health[0]);
			context.assertTrue(SkewerInferno.isActive(player), "not blasted yet");
		});
		context.waitAndRun(SkewerConfig.BLAST_AT + 3, () -> {
			context.assertTrue(!SkewerInferno.isActive(player), "over");
			context.assertTrue(health[0] - target.getHealth() >= SkewerConfig.BLAST_DAMAGE * 0.8F,
					"blast: " + (health[0] - target.getHealth()));
			context.assertTrue(target.isOnFire(), "burning");
			context.assertTrue(far.getHealth() == 300.0F, "out of reach");
			KitchenTestHooks.skewerClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "skewercancel", tickLimit = 80)
	public void skewerInfernoStopsWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = spitCook(context);
		HuskEntity target = dummy(context, 3.5F, 6.8F);
		KitchenTestHooks.skewerInferno(player);
		context.waitAndRun(2, () -> player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY));
		context.waitAndRun(SkewerConfig.BLAST_AT + 4, () -> {
			context.assertTrue(!SkewerInferno.isActive(player), "stopped");
			context.assertTrue(target.getHealth() == 300.0F, "no blast: " + target.getHealth());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "skewerextras", tickLimit = 20)
	public void skewerHasEnchantsAndRecipe(TestContext context) {
		ItemStack skewer = new ItemStack(FryingPanMod.ROTISSERIE_SKEWER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.GRILL_MASTER, KitchenEnchants.LONG_SPIT,
				KitchenEnchants.SEAR_MASTER, KitchenEnchants.INFERNO_SPIT)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(skewer)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.CHEF_CARVER)), "skewer only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(skewer), "sharpness");
		craft(context, FryingPanMod.ROTISSERIE_SKEWER, Items.AIR, Items.AIR, KitchenMaterials.CHROME_INGOT,
				Items.AIR, Items.BLAZE_ROD, Items.AIR, Items.IRON_INGOT, KitchenMaterials.CHROME_INGOT, Items.AIR);
		context.complete();
	}

	private static PlayerEntity baker(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.BREAD_KNIFE));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "breadsweep", tickLimit = 200)
	public void breadSweepBreaksTheCrustAndBleeds(TestContext context) {
		floor(context);
		PlayerEntity player = baker(context);
		HuskEntity target = dummy(context, 3.5F, 4.4F);
		HuskEntity far = dummy(context, 3.5F, 7.4F);
		KitchenTestHooks.breadAttack(player);
		KitchenTestHooks.breadAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		context.waitAndRun(BreadConfig.HIT_DELAY + 2, () -> {
			context.assertTrue(300.0F - target.getHealth() >= BreadConfig.DAMAGE * 0.8F, "long sweep: " + target.getHealth());
			context.assertTrue(far.getHealth() == 300.0F, "limited reach");
			context.assertTrue(KitchenTestHooks.breadCrust(target) == 1, "crust: " + KitchenTestHooks.breadCrust(target));
			context.assertTrue(KitchenTestHooks.breadBleeds(target) == 1, "serrated cut");
			context.assertTrue(target.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.ARMOR)
					< target.getAttributeBaseValue(net.minecraft.entity.attribute.EntityAttributes.ARMOR), "armor weakened");
		});
		context.waitAndRun(BreadConfig.HIT_DELAY + 30, () -> {
			context.assertTrue(300.0F - target.getHealth() > BreadConfig.DAMAGE * 1.1F, "the cut keeps bleeding");
			KitchenTestHooks.breadClear();
			context.assertTrue(target.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.ARMOR)
					== target.getAttributeBaseValue(net.minecraft.entity.attribute.EntityAttributes.ARMOR), "armor restored");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "breadsaw", tickLimit = 160)
	public void breadSawingHitsRepeatedlyAndPrimesACrit(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = baker(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		HuskEntity far = dummy(context, 3.5F, 7.4F);
		context.assertTrue(KitchenTestHooks.breadSaw(world, player), "sawed");
		context.assertTrue(!KitchenTestHooks.breadSaw(world, player), "needs a breather");
		context.waitAndRun(BreadConfig.SAW_HITS * BreadConfig.SAW_EVERY + 3, () -> {
			context.assertTrue(300.0F - target.getHealth() >= BreadConfig.SAW_DAMAGE * 3 * 0.8F, "many cuts: " + target.getHealth());
			context.assertTrue(far.getHealth() == 300.0F, "short reach");
			context.assertTrue(KitchenTestHooks.breadCrust(target) >= 3, "crust piled up: " + KitchenTestHooks.breadCrust(target));
			context.assertTrue(KitchenTestHooks.breadCrits(player) == 1, "next sweep is a crit");
			KitchenTestHooks.breadClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "breadslice", tickLimit = 120)
	public void breadPerfectSlicingCutsRepeatedlyThenFinishes(TestContext context) {
		floor(context);
		PlayerEntity player = baker(context);
		HuskEntity target = dummy(context, 3.5F, 4.4F);
		HuskEntity far = dummy(context, 3.5F, 24.0F);
		float[] health = new float[1];
		KitchenTestHooks.breadSlice(player);
		context.assertTrue(BreadSlice.isActive(player), "slicing");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.BREAD_KNIFE) > 0, "cooldown");
		context.waitAndRun(BreadConfig.FINISH_AT - 2, () -> {
			health[0] = target.getHealth();
			context.assertTrue(health[0] < 300.0F, "slices landed: " + health[0]);
			context.assertTrue(KitchenTestHooks.breadCrust(target) >= 1, "crust built");
			context.assertTrue(BreadSlice.isActive(player), "not finished yet");
		});
		context.waitAndRun(BreadConfig.FINISH_AT + 3, () -> {
			context.assertTrue(!BreadSlice.isActive(player), "over");
			context.assertTrue(health[0] - target.getHealth() >= BreadConfig.FINISH_DAMAGE * 0.7F,
					"finisher: " + (health[0] - target.getHealth()));
			context.assertTrue(KitchenTestHooks.breadCrust(target) == 0, "crust burst");
			context.assertTrue(far.getHealth() == 300.0F, "out of reach");
			KitchenTestHooks.breadClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "breadcancel", tickLimit = 60)
	public void breadSlicingStopsWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = baker(context);
		HuskEntity target = dummy(context, 3.5F, 5.0F);
		KitchenTestHooks.breadSlice(player);
		context.waitAndRun(2, () -> player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY));
		context.waitAndRun(BreadConfig.FINISH_AT + 4, () -> {
			context.assertTrue(!BreadSlice.isActive(player), "stopped");
			context.assertTrue(target.getHealth() == 300.0F, "no finisher: " + target.getHealth());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "breadextras", tickLimit = 20)
	public void breadHasEnchantsAndRecipe(TestContext context) {
		ItemStack bread = new ItemStack(FryingPanMod.BREAD_KNIFE);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.FINE_SERRATION, KitchenEnchants.CRUST_BREAKER,
				KitchenEnchants.SAW_MASTER, KitchenEnchants.PERFECT_SLICE)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(bread)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.CHEF_CARVER)), "bread only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(bread), "sharpness");
		craft(context, FryingPanMod.BREAD_KNIFE, Items.AIR, Items.AIR, KitchenMaterials.CHROME_INGOT,
				Items.AIR, KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT, Items.OAK_PLANKS, Items.STICK, Items.AIR);
		context.complete();
	}

	private static PlayerEntity barista(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.ESPRESSO_MACHINE));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "espressoshot", tickLimit = 320)
	public void espressoShotHitsTheFirstTargetAndBuildsCaffeine(TestContext context) {
		floor(context);
		PlayerEntity player = barista(context);
		HuskEntity target = dummy(context, 3.5F, 4.6F);
		HuskEntity behind = dummy(context, 3.5F, 7.0F);
		KitchenTestHooks.espressoAttack(player);
		KitchenTestHooks.espressoAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() < 300.0F, "shot lands: " + target.getHealth());
		context.assertTrue(behind.getHealth() == 300.0F, "stops at the first target");
		context.assertTrue(target.hasStatusEffect(StatusEffects.GLOWING), "glowing");
		context.assertTrue(KitchenTestHooks.espressoCaffeine(player) == 1, "one shot, one caffeine: " + KitchenTestHooks.espressoCaffeine(player));
		context.assertTrue(EspressoMachineItem.look(player.getMainHandStack()) == EspressoMachineItem.BREWING, "brewing");
		context.waitAndRun(10, () -> KitchenTestHooks.espressoAttack(player));
		context.waitAndRun(12, () -> context.assertTrue(KitchenTestHooks.espressoCaffeine(player) == 2, "second shot: " + KitchenTestHooks.espressoCaffeine(player)));
		context.waitAndRun(12 + EspressoConfig.HOLD_TICKS + EspressoConfig.COOL_EVERY * 4, () -> {
			context.assertTrue(KitchenTestHooks.espressoCaffeine(player) == 0, "cooled: " + KitchenTestHooks.espressoCaffeine(player));
			context.assertTrue(EspressoMachineItem.look(player.getMainHandStack()) == EspressoMachineItem.COLD, "cold again");
			KitchenTestHooks.espressoClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "espressowand", tickLimit = 80)
	public void espressoSteamWandScaldsSlowsAndHeals(TestContext context) {
		floor(context);
		PlayerEntity player = barista(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		player.setHealth(10.0F);
		for (int tick = 1; tick <= 24; tick++) {
			int elapsed = tick;
			context.waitAndRun(tick, () -> context.assertTrue(KitchenTestHooks.espressoWand(player, elapsed), "keeps spraying"));
		}
		context.waitAndRun(26, () -> {
			context.assertTrue(target.getHealth() < 300.0F - EspressoConfig.WAND_DAMAGE, "scalded: " + target.getHealth());
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "slowed");
			context.assertTrue(player.getHealth() > 10.0F, "healed: " + player.getHealth());
			context.assertTrue(KitchenTestHooks.espressoCaffeine(player) >= 2, "caffeine: " + KitchenTestHooks.espressoCaffeine(player));
			KitchenTestHooks.espressoClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "espressoover", tickLimit = 300)
	public void espressoOverdoseBuffsAlliesThenCrashes(TestContext context) {
		floor(context);
		PlayerEntity player = barista(context);
		ServerPlayerEntity ally = context.createMockCreativeServerPlayerInWorld(); // 세상에 들어와 있는 동료
		Vec3d allyPos = context.getAbsolute(new Vec3d(5.0, 2.0, 1.5));
		ally.refreshPositionAndAngles(allyPos.x, allyPos.y, allyPos.z, 0.0F, 0.0F);
		KitchenTestHooks.espressoOverdose(player);
		context.assertTrue(EspressoOverdose.isActive(player), "active");
		context.assertTrue(KitchenTestHooks.espressoCaffeine(player) == EspressoConfig.MAX_CAFFEINE, "full");
		context.assertTrue(player.hasStatusEffect(StatusEffects.SPEED) && ally.hasStatusEffect(StatusEffects.SPEED), "speed for both");
		context.assertTrue(ally.hasStatusEffect(StatusEffects.HASTE) && ally.hasStatusEffect(StatusEffects.JUMP_BOOST), "haste and jump");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.ESPRESSO_MACHINE) > 0, "cooldown");
		context.waitAndRun(EspressoConfig.OVERDOSE_TICKS + 6, () -> {
			context.assertTrue(!EspressoOverdose.isActive(player), "over");
			context.assertTrue(player.hasStatusEffect(StatusEffects.SLOWNESS) && player.hasStatusEffect(StatusEffects.WEAKNESS), "crash");
			context.assertTrue(KitchenTestHooks.espressoCaffeine(player) == 0, "empty");
			context.getWorld().getServer().getPlayerManager().remove(ally);
			KitchenTestHooks.espressoClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "espressoextras", tickLimit = 20)
	public void espressoHasEnchantsAndRecipe(TestContext context) {
		ItemStack machine = new ItemStack(FryingPanMod.ESPRESSO_MACHINE);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.DOUBLE_SHOT, KitchenEnchants.BIG_BOILER,
				KitchenEnchants.STEAM_PRESSURE, KitchenEnchants.BARISTA_MASTER)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(machine)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.BONE_LADLE)), "machine only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		craft(context, FryingPanMod.ESPRESSO_MACHINE, Items.AIR, KitchenMaterials.CHROME_INGOT, KitchenMaterials.CHROME_INGOT,
				Items.REDSTONE, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT, Items.AIR, Items.AIR);
		context.complete();
	}

	private static PlayerEntity pasta(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.NOODLE_MAKER));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "noodleshot", tickLimit = 320)
	public void noodleShotHitsTheFirstTargetAndBuildsFlour(TestContext context) {
		floor(context);
		PlayerEntity player = pasta(context);
		HuskEntity target = dummy(context, 3.5F, 4.6F);
		HuskEntity behind = dummy(context, 3.5F, 7.0F);
		KitchenTestHooks.noodleAttack(player);
		KitchenTestHooks.noodleAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() < 300.0F, "shot lands: " + target.getHealth());
		context.assertTrue(behind.getHealth() == 300.0F, "stops at the first target");
		context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "glowing");
		context.assertTrue(KitchenTestHooks.noodleFlour(player) == 1, "one shot, one flour: " + KitchenTestHooks.noodleFlour(player));
		context.assertTrue(NoodleMakerItem.look(player.getMainHandStack()) == NoodleMakerItem.BREWING, "brewing");
		context.waitAndRun(10, () -> KitchenTestHooks.noodleAttack(player));
		context.waitAndRun(12, () -> context.assertTrue(KitchenTestHooks.noodleFlour(player) == 2, "second shot: " + KitchenTestHooks.noodleFlour(player)));
		context.waitAndRun(12 + NoodleConfig.HOLD_TICKS + NoodleConfig.COOL_EVERY * 4, () -> {
			context.assertTrue(KitchenTestHooks.noodleFlour(player) == 0, "cooled: " + KitchenTestHooks.noodleFlour(player));
			context.assertTrue(NoodleMakerItem.look(player.getMainHandStack()) == NoodleMakerItem.COLD, "cold again");
			KitchenTestHooks.noodleClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "noodleextruder", tickLimit = 80)
	public void noodleSteamExtruderScaldsSlowsAndHeals(TestContext context) {
		floor(context);
		PlayerEntity player = pasta(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		player.setHealth(10.0F);
		for (int tick = 1; tick <= 24; tick++) {
			int elapsed = tick;
			context.waitAndRun(tick, () -> context.assertTrue(KitchenTestHooks.noodleExtruder(player, elapsed), "keeps spraying"));
		}
		context.waitAndRun(26, () -> {
			context.assertTrue(target.getHealth() < 300.0F - NoodleConfig.EXTRUDER_DAMAGE, "scalded: " + target.getHealth());
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "slowed");
			context.assertTrue(player.getHealth() > 10.0F, "healed: " + player.getHealth());
			context.assertTrue(KitchenTestHooks.noodleFlour(player) >= 2, "flour: " + KitchenTestHooks.noodleFlour(player));
			KitchenTestHooks.noodleClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "noodleover", tickLimit = 300)
	public void noodleFeastBuffsAlliesThenCrashes(TestContext context) {
		floor(context);
		PlayerEntity player = pasta(context);
		ServerPlayerEntity ally = context.createMockCreativeServerPlayerInWorld(); // 세상에 들어와 있는 동료
		Vec3d allyPos = context.getAbsolute(new Vec3d(5.0, 2.0, 1.5));
		ally.refreshPositionAndAngles(allyPos.x, allyPos.y, allyPos.z, 0.0F, 0.0F);
		KitchenTestHooks.noodleFeast(player);
		context.assertTrue(NoodleFeast.isActive(player), "active");
		context.assertTrue(KitchenTestHooks.noodleFlour(player) == NoodleConfig.MAX_FLOUR, "full");
		context.assertTrue(player.hasStatusEffect(StatusEffects.RESISTANCE) && ally.hasStatusEffect(StatusEffects.RESISTANCE), "speed for both");
		context.assertTrue(ally.hasStatusEffect(StatusEffects.REGENERATION) && ally.hasStatusEffect(StatusEffects.SPEED), "haste and jump");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.NOODLE_MAKER) > 0, "cooldown");
		context.waitAndRun(NoodleConfig.FEAST_TICKS + 6, () -> {
			context.assertTrue(!NoodleFeast.isActive(player), "over");
			context.assertTrue(player.hasStatusEffect(StatusEffects.SLOWNESS) && player.hasStatusEffect(StatusEffects.WEAKNESS), "crash");
			context.assertTrue(KitchenTestHooks.noodleFlour(player) == 0, "empty");
			context.getWorld().getServer().getPlayerManager().remove(ally);
			KitchenTestHooks.noodleClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "noodleextras", tickLimit = 20)
	public void noodleHasEnchantsAndRecipe(TestContext context) {
		ItemStack machine = new ItemStack(FryingPanMod.NOODLE_MAKER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.THICK_NOODLE, KitchenEnchants.BIG_DOUGH,
				KitchenEnchants.EXTRUDER_PRESSURE, KitchenEnchants.PASTA_MASTER)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(machine)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.BONE_LADLE)), "machine only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		craft(context, FryingPanMod.NOODLE_MAKER, Items.IRON_INGOT, KitchenMaterials.CHROME_INGOT, KitchenMaterials.CHROME_INGOT,
				Items.AIR, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.CHROME_INGOT, Items.STICK, Items.AIR, Items.AIR);
		context.complete();
	}

	private static PlayerEntity purgatory(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.PURGATORY_CLEAVER));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "purgatoryslash", tickLimit = 400)
	public void purgatorySlashBuildsHeatAndBlackFlame(TestContext context) {
		floor(context);
		PlayerEntity player = purgatory(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		HuskEntity far = dummy(context, 3.5F, 7.0F);
		KitchenTestHooks.purgatoryAttack(player);
		KitchenTestHooks.purgatoryAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		context.waitAndRun(PurgatoryConfig.HIT_DELAY + 1, () -> {
			context.assertTrue(target.getHealth() < 300.0F - PurgatoryConfig.DAMAGE + 1.0F, "slashed: " + target.getHealth());
			context.assertTrue(far.getHealth() == 300.0F, "short reach");
			context.assertTrue(KitchenTestHooks.purgatoryHeat(player) >= PurgatoryConfig.HEAT_PER_HIT, "heat: " + KitchenTestHooks.purgatoryHeat(player));
			context.assertTrue(KitchenTestHooks.purgatoryScorch(target) >= 1, "black flame");
			KitchenTestHooks.purgatoryHeatAdd(player, 100);
			context.assertTrue(PurgatoryCleaverItem.look(player.getMainHandStack()) == PurgatoryCleaverItem.BLAZE, "white hot");
			KitchenTestHooks.purgatoryHeatAdd(player, -92); // 식는 것만 보면 되니 거의 식혀 둔다.
		});
		context.waitAndRun(PurgatoryConfig.HIT_DELAY + PurgatoryConfig.SCORCH_TICKS + 30, () -> {
			context.assertTrue(KitchenTestHooks.purgatoryScorch(target) == 0, "flame out");
			context.assertTrue(target.getHealth() < 300.0F - PurgatoryConfig.DAMAGE - 1.0F, "burned too: " + target.getHealth());
		});
		context.waitAndRun(PurgatoryConfig.HIT_DELAY + 1 + PurgatoryConfig.HEAT_HOLD_TICKS
				+ PurgatoryConfig.HEAT_COOL_EVERY * 14 + 30, () -> {
			context.assertTrue(KitchenTestHooks.purgatoryHeat(player) < 5, "cooled: " + KitchenTestHooks.purgatoryHeat(player));
			context.assertTrue(PurgatoryCleaverItem.look(player.getMainHandStack()) == PurgatoryCleaverItem.COLD, "cold again");
			KitchenTestHooks.purgatoryClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "purgatoryguard", tickLimit = 80)
	public void purgatoryParryBlocksFrontAttackAndCounters(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = purgatory(context);
		HuskEntity front = dummy(context, 3.5F, 2.2F);
		HuskEntity back = dummy(context, 3.5F, -1.4F);
		context.assertTrue(KitchenTestHooks.purgatoryGuard(player), "guard up");
		float health = player.getHealth();
		context.assertTrue(!player.damage(world, world.getDamageSources().mobAttack(front), 6.0F), "front blocked");
		context.assertTrue(player.getHealth() == health, "no damage taken");
		context.waitAndRun(3, () -> {
			context.assertTrue(front.getHealth() < 300.0F, "countered: " + front.getHealth());
			context.assertTrue(KitchenTestHooks.purgatoryHeat(player) >= PurgatoryConfig.PARRY_HEAT, "heat from parry");
		});
		context.waitAndRun(PurgatoryConfig.PARRY_TICKS + 4, () -> {
			player.timeUntilRegen = 0;
			context.assertTrue(player.damage(world, world.getDamageSources().mobAttack(back), 6.0F) || player.getHealth() < health,
					"guard ended");
			KitchenTestHooks.purgatoryClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "purgatoryskills", tickLimit = 200)
	public void purgatorySkillsTemperQuenchAndForge(TestContext context) {
		floor(context);
		PlayerEntity player = purgatory(context);
		HuskEntity near = dummy(context, 3.5F, 2.6F);
		KitchenTestHooks.purgatorySkill(player, 0); // 화염 담금질
		context.assertTrue(KitchenTestHooks.purgatoryHeat(player) == PurgatoryConfig.EMBER_HEAT, "ember heat: " + KitchenTestHooks.purgatoryHeat(player));
		context.assertTrue(KitchenTestHooks.purgatoryCooldown(player, 0) > 0, "ember cooldown");
		context.assertTrue(near.getHealth() < 300.0F, "ember burst: " + near.getHealth());
		context.waitAndRun(12, () -> {
			KitchenTestHooks.purgatorySkill(player, 1); // 냉각 경화
			context.assertTrue(KitchenTestHooks.purgatoryHeat(player) == PurgatoryConfig.EMBER_HEAT - PurgatoryConfig.QUENCH_COST, "quench spends heat");
			context.assertTrue(player.hasStatusEffect(StatusEffects.RESISTANCE), "hardened");
			context.assertTrue(near.hasStatusEffect(StatusEffects.SLOWNESS), "steam slows");
		});
		context.waitAndRun(24, () -> {
			KitchenTestHooks.purgatorySkill(player, 4); // 온도가 모자라 안 나간다.
			context.assertTrue(KitchenTestHooks.purgatoryCooldown(player, 4) == 0, "forge needs heat");
			KitchenTestHooks.purgatoryHeatAdd(player, 60);
			player.setHealth(8.0F);
			KitchenTestHooks.purgatorySkill(player, 4); // 불꽃 제련 회수
			context.assertTrue(player.getHealth() > 12.0F, "healed: " + player.getHealth());
			context.assertTrue(KitchenTestHooks.purgatoryCooldown(player, 4) > 0, "forge cooldown");
			KitchenTestHooks.purgatoryClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "purgatoryiaido", tickLimit = 120)
	public void purgatoryIaidoDashesThroughAndLeavesAFlameLine(TestContext context) {
		floor(context);
		PlayerEntity player = purgatory(context);
		HuskEntity target = dummy(context, 3.5F, 4.2F);
		double startZ = player.getZ();
		KitchenTestHooks.purgatorySkill(player, 2);
		context.assertTrue(player.getZ() - startZ > 4.0, "dashed: " + (player.getZ() - startZ));
		context.assertTrue(target.getHealth() < 300.0F - PurgatoryConfig.IAIDO_DAMAGE + 1.0F, "cut on the way: " + target.getHealth());
		float[] after = new float[1];
		after[0] = target.getHealth();
		context.waitAndRun(PurgatoryConfig.IAIDO_DELAY + 3, () -> {
			context.assertTrue(target.getHealth() < after[0], "the afterglow line burst: " + target.getHealth());
			KitchenTestHooks.purgatoryClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "purgatoryfurnace", tickLimit = 120)
	public void purgatoryFurnaceCleaveLiftsAndShreds(TestContext context) {
		floor(context);
		PlayerEntity player = purgatory(context);
		HuskEntity target = dummy(context, 3.5F, 6.0F);
		HuskEntity aside = dummy(context, 7.5F, 6.0F);
		KitchenTestHooks.purgatorySkill(player, 3);
		context.assertTrue(target.getHealth() == 300.0F, "windup first");
		context.waitAndRun(PurgatoryConfig.FURNACE_DELAY + 2, () -> {
			context.assertTrue(target.getHealth() < 300.0F - PurgatoryConfig.FURNACE_DAMAGE + 1.0F, "cleaved: " + target.getHealth());
			context.assertTrue(aside.getHealth() == 300.0F, "narrow lane");
			context.assertTrue(KitchenTestHooks.purgatoryShredded(target), "armor shredded");
			context.assertTrue(KitchenTestHooks.purgatoryScorch(target) >= 2, "burning");
			KitchenTestHooks.purgatoryClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "purgatoryjudge", tickLimit = 200)
	public void purgatoryJudgmentChargesThenSlashesThreeTimes(TestContext context) {
		floor(context);
		PlayerEntity player = purgatory(context);
		HuskEntity target = dummy(context, 3.5F, 7.0F);
		HuskEntity aside = dummy(context, 7.5F, 7.0F);
		KitchenTestHooks.purgatoryHeatAdd(player, 60);
		KitchenTestHooks.purgatoryJudgment(player);
		context.assertTrue(KitchenTestHooks.purgatoryJudging(player), "charging");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.PURGATORY_CLEAVER) > 0, "cooldown");
		context.assertTrue(target.getHealth() == 300.0F, "charge first");
		context.waitAndRun(PurgatoryConfig.JUDGE_CHARGE + 14, () -> {
			context.assertTrue(!KitchenTestHooks.purgatoryJudging(player), "over");
			context.assertTrue(target.getHealth() < 300.0F - PurgatoryConfig.JUDGE_FINAL - 2 * PurgatoryConfig.JUDGE_SLASH, "three cuts and a finish: " + target.getHealth());
			context.assertTrue(aside.getHealth() == 300.0F, "narrow lane");
			context.assertTrue(KitchenTestHooks.purgatoryHeat(player) == 0, "heat spent");
			context.assertTrue(KitchenTestHooks.purgatoryScorch(target) == PurgatoryConfig.MAX_SCORCH, "scorched");
			KitchenTestHooks.purgatoryClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "purgatoryextras", tickLimit = 20)
	public void purgatoryHasEnchantsAndRecipe(TestContext context) {
		ItemStack cleaver = new ItemStack(FryingPanMod.PURGATORY_CLEAVER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.TEMPER_ART, KitchenEnchants.BLACK_FLAME,
				KitchenEnchants.STEEL_PARRY, KitchenEnchants.FURNACE_LORD)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(cleaver)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.HEX_DOLL)), "cleaver only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		craft(context, FryingPanMod.PURGATORY_CLEAVER, Items.OBSIDIAN, KitchenMaterials.EMBER_CRYSTAL, Items.OBSIDIAN,
				KitchenMaterials.CHROME_INGOT, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.CHROME_INGOT,
				Items.NETHERITE_INGOT, KitchenMaterials.MAD_CHEF_CORE, Items.NETHERITE_INGOT);
		context.complete();
	}

	private static PlayerEntity gluttony(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.GLUTTONY_SILVERWARE));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "gluttonyknife", tickLimit = 200)
	public void gluttonyKnifeStacksBleedsAndReturns(TestContext context) {
		floor(context);
		PlayerEntity player = gluttony(context);
		HuskEntity target = dummy(context, 3.5F, 6.0F);
		HuskEntity aside = dummy(context, 7.0F, 6.0F);
		context.assertTrue(KitchenTestHooks.gluttonyReady(player) == GluttonyConfig.UTENSILS, "all six float");
		KitchenTestHooks.gluttonyAttack(player);
		KitchenTestHooks.gluttonyAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the throw takes a moment");
		context.waitAndRun(GluttonyConfig.HIT_DELAY + 1, () -> {
			context.assertTrue(target.getHealth() < 300.0F - GluttonyConfig.KNIFE_DAMAGE + 1.0F, "pierced: " + target.getHealth());
			context.assertTrue(aside.getHealth() == 300.0F, "straight line only");
			context.assertTrue(KitchenTestHooks.gluttonyStacks(player) >= 1, "stack: " + KitchenTestHooks.gluttonyStacks(player));
			context.assertTrue(KitchenTestHooks.gluttonyBleed(target) >= 1, "bleeding");
			context.assertTrue(KitchenTestHooks.gluttonyReady(player) == GluttonyConfig.UTENSILS - 1, "one is out");
			KitchenTestHooks.gluttonyStacksAdd(player, 9);
			context.assertTrue(SilverwareItem.look(player.getMainHandStack()) == SilverwareItem.RAVENOUS, "ravenous look");
			KitchenTestHooks.gluttonyStacksAdd(player, -9);
		});
		context.waitAndRun(GluttonyConfig.BLEED_TICKS + 12, () -> {
			context.assertTrue(KitchenTestHooks.gluttonyReady(player) == GluttonyConfig.UTENSILS, "it came back");
			context.assertTrue(KitchenTestHooks.gluttonyBleed(target) == 0, "bleeding stopped");
			KitchenTestHooks.gluttonyClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "gluttonyfork", tickLimit = 80)
	public void gluttonyForkBindsAndWeakensArmor(TestContext context) {
		floor(context);
		PlayerEntity player = gluttony(context);
		HuskEntity target = dummy(context, 3.5F, 3.0F);
		context.assertTrue(KitchenTestHooks.gluttonyFork(player), "fork thrown");
		context.assertTrue(target.getHealth() < 300.0F, "impaled: " + target.getHealth());
		context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "bound");
		context.assertTrue(KitchenTestHooks.purgatoryShredded(target), "armor weakened");
		context.assertTrue(!KitchenTestHooks.gluttonyFork(player), "cooldown");
		KitchenTestHooks.gluttonyClear();
		KitchenTestHooks.purgatoryClear();
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "gluttonyskills", tickLimit = 200)
	public void gluttonyBarrageAegisAndDevour(TestContext context) {
		floor(context);
		PlayerEntity player = gluttony(context);
		HuskEntity front = dummy(context, 3.5F, 5.0F);
		HuskEntity near = dummy(context, 3.5F, 2.2F);
		KitchenTestHooks.gluttonySkill(player, 0); // 원탁의 장벽
		context.assertTrue(KitchenTestHooks.gluttonyAegis(player), "aegis up");
		context.assertTrue(player.hasStatusEffect(StatusEffects.RESISTANCE), "resistance");
		context.waitAndRun(14, () -> {
			context.assertTrue(near.getHealth() < 300.0F, "the spinning silver cuts: " + near.getHealth());
			KitchenTestHooks.gluttonySkill(player, 1); // 일제 사격
			context.assertTrue(KitchenTestHooks.gluttonyReady(player) == 0, "every utensil fired");
		});
		float[] before = new float[1];
		context.waitAndRun(14 + GluttonyConfig.UTENSILS * 2 + 4, () -> {
			context.assertTrue(front.getHealth() < 300.0F - 3 * GluttonyConfig.BARRAGE_DAMAGE, "barrage: " + front.getHealth());
			context.assertTrue(KitchenTestHooks.gluttonyStacks(player) >= 4, "stacks: " + KitchenTestHooks.gluttonyStacks(player));
			context.assertTrue(KitchenTestHooks.gluttonyCooldown(player, 1) > 0, "barrage cooldown");
			player.setHealth(8.0F);
			before[0] = KitchenTestHooks.gluttonyStacks(player);
			KitchenTestHooks.gluttonySkill(player, 4); // 회수와 탐식
			context.assertTrue(player.getHealth() > 8.0F + GluttonyConfig.DEVOUR_HEAL, "devoured: " + player.getHealth());
			context.assertTrue(KitchenTestHooks.gluttonyStacks(player) < before[0], "stacks spent");
			context.assertTrue(KitchenTestHooks.gluttonyReady(player) == GluttonyConfig.UTENSILS, "recalled");
			KitchenTestHooks.gluttonyClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "gluttonyzones", tickLimit = 160)
	public void gluttonyVortexPullsAndGuillotineStuns(TestContext context) {
		floor(context);
		PlayerEntity player = gluttony(context);
		HuskEntity pulled = dummy(context, 6.0F, 5.0F);
		KitchenTestHooks.gluttonySkill(player, 2); // 소용돌이는 앞 6.5칸 지점
		context.waitAndRun(GluttonyConfig.VORTEX_EVERY + 6, () -> {
			context.assertTrue(pulled.getHealth() < 300.0F, "ground to bits: " + pulled.getHealth());
			context.assertTrue(KitchenTestHooks.gluttonyStacks(player) >= 1, "fed on it");
			KitchenTestHooks.gluttonyClear();
		});
		context.waitAndRun(GluttonyConfig.VORTEX_TICKS + 4, () -> {
			KitchenTestHooks.gluttonySkill(player, 3); // 사형 선고
			context.assertTrue(KitchenTestHooks.gluttonyCooldown(player, 3) > 0, "guillotine cooldown");
		});
		context.waitAndRun(GluttonyConfig.VORTEX_TICKS + 4 + GluttonyConfig.GUILLOTINE_DELAY + 2, () -> {
			context.assertTrue(pulled.getHealth() < 300.0F - GluttonyConfig.GUILLOTINE_DAMAGE * 0.5F, "executed: " + pulled.getHealth());
			context.assertTrue(Stuns.isStunned(pulled), "stunned");
			KitchenTestHooks.gluttonyClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "gluttonyfeast", tickLimit = 200)
	public void gluttonyFeastChargesThenRainsAndSpendsStacks(TestContext context) {
		floor(context);
		PlayerEntity player = gluttony(context);
		HuskEntity target = dummy(context, 3.5F, 7.0F);
		HuskEntity aside = dummy(context, 7.5F, 7.0F);
		KitchenTestHooks.gluttonyStacksAdd(player, 6);
		KitchenTestHooks.gluttonyFeast(player);
		context.assertTrue(KitchenTestHooks.gluttonyFeasting(player), "charging");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.GLUTTONY_SILVERWARE) > 0, "cooldown");
		context.assertTrue(target.getHealth() == 300.0F, "charge first");
		context.waitAndRun(GluttonyConfig.FEAST_CHARGE + 22, () -> {
			context.assertTrue(!KitchenTestHooks.gluttonyFeasting(player), "over");
			context.assertTrue(target.getHealth() < 300.0F - 4 * GluttonyConfig.FEAST_WAVE, "five waves and a finale: " + target.getHealth());
			context.assertTrue(aside.getHealth() > target.getHealth(), "the rain is a narrow lane");
			context.assertTrue(KitchenTestHooks.gluttonyStacks(player) == 0, "stacks spent");
			context.assertTrue(KitchenTestHooks.gluttonyReady(player) == GluttonyConfig.UTENSILS, "every utensil home");
			KitchenTestHooks.gluttonyClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "gluttonyextras", tickLimit = 20)
	public void gluttonyHasEnchantsAndRecipe(TestContext context) {
		ItemStack set = new ItemStack(FryingPanMod.GLUTTONY_SILVERWARE);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.SILVER_EDGE, KitchenEnchants.DEEP_HUNGER,
				KitchenEnchants.SWIFT_RECALL, KitchenEnchants.BANQUET_HOST)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(set)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.PURGATORY_CLEAVER)), "silverware only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		craft(context, FryingPanMod.GLUTTONY_SILVERWARE, KitchenMaterials.CHROME_INGOT, Items.NETHER_STAR, KitchenMaterials.CHROME_INGOT,
				KitchenMaterials.BLACK_IRON_TACK, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.BLACK_IRON_TACK,
				Items.NETHERITE_INGOT, KitchenMaterials.MAD_CHEF_CORE, Items.NETHERITE_INGOT);
		context.complete();
	}

	private static PlayerEntity hourglass(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.HOURGLASS_RUIN));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hourglassstrike", tickLimit = 260)
	public void hourglassStrikeCracksSlowsAndFades(TestContext context) {
		floor(context);
		PlayerEntity player = hourglass(context);
		HuskEntity target = dummy(context, 3.5F, 3.5F);
		HuskEntity far = dummy(context, 3.5F, 7.0F);
		KitchenTestHooks.hourglassAttack(player);
		KitchenTestHooks.hourglassAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		context.waitAndRun(HourglassConfig.HIT_DELAY + 1, () -> {
			context.assertTrue(target.getHealth() < 300.0F - HourglassConfig.STRIKE_DAMAGE + 1.0F, "struck: " + target.getHealth());
			context.assertTrue(far.getHealth() == 300.0F, "short reach");
			context.assertTrue(KitchenTestHooks.hourglassCracks(target) == 1, "one rift: " + KitchenTestHooks.hourglassCracks(target));
			KitchenTestHooks.hourglassCracksAdd(player, target, 4);
			context.assertTrue(KitchenTestHooks.hourglassCracks(target) == 5, "five rifts");
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS) && target.hasStatusEffect(StatusEffects.WEAKNESS),
					"slowed and weakened");
		});
		context.waitAndRun(HourglassConfig.HIT_DELAY + 1 + HourglassConfig.SLOW_COOLDOWN, () -> {
			context.assertTrue(KitchenTestHooks.hourglassSlow(player), "wave sent");
			context.assertTrue(!KitchenTestHooks.hourglassSlow(player), "cooldown");
			context.assertTrue(Stuns.isStunned(target), "halted for a moment");
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "slowed by the wave");
			context.assertTrue(KitchenTestHooks.hourglassCracks(target) >= 6, "rifts: " + KitchenTestHooks.hourglassCracks(target));
		});
		context.waitAndRun(HourglassConfig.HIT_DELAY + 1 + HourglassConfig.SLOW_COOLDOWN + HourglassConfig.CRACK_HOLD + 14, () -> {
			context.assertTrue(KitchenTestHooks.hourglassCracks(target) == 0, "rifts faded");
			context.assertTrue(!Stuns.isStunned(target), "free again");
			KitchenTestHooks.hourglassClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hourglassreckon", tickLimit = 220)
	public void hourglassFieldReckoningAndRewind(TestContext context) {
		floor(context);
		PlayerEntity player = hourglass(context);
		HuskEntity target = dummy(context, 3.5F, 6.0F);
		net.minecraft.util.math.Vec3d start = player.getPos();
		KitchenTestHooks.hourglassSkill(player, 0); // 쇠퇴의 모래장은 앞 5칸 지점
		context.assertTrue(KitchenTestHooks.hourglassCooldown(player, 0) > 0, "field cooldown");
		context.waitAndRun(HourglassConfig.FIELD_EVERY + 6, () -> {
			context.assertTrue(target.getHealth() < 300.0F, "eaten away: " + target.getHealth());
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "slowed in the field");
			KitchenTestHooks.hourglassCracksAdd(player, target, 4);
			float before = target.getHealth();
			KitchenTestHooks.hourglassSkill(player, 1); // 인과 정산
			context.assertTrue(before - target.getHealth() > HourglassConfig.RECKON_BASE, "reckoned: " + (before - target.getHealth()));
			context.assertTrue(KitchenTestHooks.hourglassCracks(target) == 0, "rifts spent");
			context.assertTrue(KitchenTestHooks.hourglassCooldown(player, 1) > 0, "reckon cooldown");
		});
		context.waitAndRun(HourglassConfig.FIELD_EVERY + 20, () -> {
			player.setPosition(start.x, start.y, start.z + 2.5);
			player.setHealth(8.0F);
			player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(StatusEffects.POISON, 200, 1));
			KitchenTestHooks.hourglassSkill(player, 2); // 시간 회귀
			context.assertTrue(player.getPos().distanceTo(start) < 1.0, "back where it was: " + player.getPos() + " " + start);
			context.assertTrue(player.getHealth() > 8.0F + HourglassConfig.REWIND_FLAT, "restored: " + player.getHealth());
			context.assertTrue(!player.hasStatusEffect(StatusEffects.POISON), "cleansed");
			context.assertTrue(KitchenTestHooks.hourglassCooldown(player, 2) > 0, "rewind cooldown");
			KitchenTestHooks.hourglassClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hourglasssunder", tickLimit = 200)
	public void hourglassSunderAndInvertedHaste(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 3.0, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.HOURGLASS_RUIN));
		HuskEntity target = dummy(context, 3.5F, 7.0F);
		HuskEntity behind = dummy(context, 3.5F, 1.2F);
		KitchenTestHooks.hourglassSkill(player, 3); // 모래 폭풍 단절
		context.assertTrue(KitchenTestHooks.hourglassCooldown(player, 3) > 0, "sunder cooldown");
		context.assertTrue(target.getHealth() == 300.0F, "the fault takes a moment");
		context.waitAndRun(HourglassConfig.SUNDER_DELAY + 2, () -> {
			context.assertTrue(target.getHealth() < 300.0F - HourglassConfig.SUNDER_DAMAGE * 0.5F, "split: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.hourglassCracks(target) >= 2, "rifts: " + KitchenTestHooks.hourglassCracks(target));
			context.assertTrue(KitchenTestHooks.purgatoryShredded(target), "armor weakened");
			context.assertTrue(behind.getHealth() == 300.0F, "behind is safe");
		});
		context.waitAndRun(HourglassConfig.SUNDER_DELAY + 8, () -> {
			int rifts = KitchenTestHooks.hourglassCracks(target);
			KitchenTestHooks.hourglassSkill(player, 4); // 반전과 가속
			context.assertTrue(KitchenTestHooks.hourglassHasted(player), "hasted");
			context.assertTrue(player.hasStatusEffect(StatusEffects.SPEED), "speed");
			context.assertTrue(HourglassItem.look(player.getMainHandStack()) == HourglassItem.INVERTED, "sand flows upward");
			context.assertTrue(KitchenTestHooks.hourglassCracks(target) > rifts, "enemy time stretched");
			context.assertTrue(KitchenTestHooks.hourglassCooldown(player, 3) < HourglassConfig.COOLDOWN[3] - 60, "cooldown rewound");
			KitchenTestHooks.hourglassClear();
			KitchenTestHooks.purgatoryClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hourglassepoch", tickLimit = 200)
	public void hourglassEpochFreezesThenCollapses(TestContext context) {
		floor(context);
		PlayerEntity player = hourglass(context);
		HuskEntity target = dummy(context, 3.5F, 6.0F);
		KitchenTestHooks.hourglassCracksAdd(player, target, 4);
		KitchenTestHooks.hourglassEpoch(player);
		context.assertTrue(KitchenTestHooks.hourglassEpoching(player), "charging");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.HOURGLASS_RUIN) > 0, "cooldown");
		context.assertTrue(HourglassItem.look(player.getMainHandStack()) == HourglassItem.RUIN, "ruin look");
		context.assertTrue(target.getHealth() == 300.0F, "charge first");
		context.waitAndRun(HourglassConfig.EPOCH_CHARGE + 3, () -> {
			context.assertTrue(Stuns.isStunned(target), "time stops");
			context.assertTrue(KitchenTestHooks.hourglassCracks(target) >= 6, "rifts deepen: " + KitchenTestHooks.hourglassCracks(target));
		});
		context.waitAndRun(HourglassConfig.EPOCH_CHARGE + HourglassConfig.EPOCH_COLLAPSE + 4, () -> {
			context.assertTrue(!KitchenTestHooks.hourglassEpoching(player), "over");
			context.assertTrue(target.getHealth() < 300.0F - HourglassConfig.EPOCH_FINAL * 0.8F, "collapsed: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.hourglassCracks(target) == 0, "rifts spent");
			context.assertTrue(!Stuns.isStunned(target), "released");
			context.assertTrue(HourglassItem.look(player.getMainHandStack()) == HourglassItem.PLAIN, "plain again");
			KitchenTestHooks.hourglassClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hourglassextras", tickLimit = 20)
	public void hourglassHasEnchantsAndRecipe(TestContext context) {
		ItemStack glass = new ItemStack(FryingPanMod.HOURGLASS_RUIN);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.TEMPORAL_EDGE, KitchenEnchants.DEEP_RIFT,
				KitchenEnchants.SWIFT_SAND, KitchenEnchants.EPOCH_LORD)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(glass)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.GLUTTONY_SILVERWARE)), "hourglass only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		craft(context, FryingPanMod.HOURGLASS_RUIN, KitchenMaterials.CHROME_INGOT, Items.ECHO_SHARD, KitchenMaterials.CHROME_INGOT,
				KitchenMaterials.KITCHEN_CORE, Items.CLOCK, KitchenMaterials.KITCHEN_CORE,
				Items.NETHERITE_INGOT, KitchenMaterials.MAD_CHEF_CORE, Items.NETHERITE_INGOT);
		context.complete();
	}

	private static PlayerEntity harvester(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.BANQUET_HARVESTER));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "harveststrike", tickLimit = 260)
	public void harvestSweepStacksBleedsAndSpinPulls(TestContext context) {
		floor(context);
		PlayerEntity player = harvester(context);
		HuskEntity target = dummy(context, 3.5F, 3.5F);
		HuskEntity far = dummy(context, 3.5F, 7.2F);
		KitchenTestHooks.harvestAttack(player);
		KitchenTestHooks.harvestAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		float[] seen = new float[1];
		context.waitAndRun(HarvestConfig.HIT_DELAY + 2, () -> {
			context.assertTrue(target.getHealth() < 300.0F - 5.0F, "reaped: " + target.getHealth());
			context.assertTrue(far.getHealth() == 300.0F, "short reach");
			context.assertTrue(KitchenTestHooks.harvestStacks(player) >= 1, "stack gained: " + KitchenTestHooks.harvestStacks(player));
			context.assertTrue(KitchenTestHooks.harvestBleeding(target), "bleeding");
			seen[0] = target.getHealth();
		});
		context.waitAndRun(HarvestConfig.HIT_DELAY + 2 + HarvestConfig.BLEED_EVERY + 4, () -> {
			context.assertTrue(target.getHealth() < seen[0], "bled: " + target.getHealth() + " < " + seen[0]);
			context.assertTrue(KitchenTestHooks.harvestSpin(player), "spin");
			context.assertTrue(!KitchenTestHooks.harvestSpin(player), "spin cooldown");
			seen[0] = target.getHealth();
		});
		context.waitAndRun(HarvestConfig.HIT_DELAY + 2 + HarvestConfig.BLEED_EVERY + 4 + HarvestConfig.SPIN_PULSES[1] + 3, () -> {
			context.assertTrue(target.getHealth() < seen[0], "spun: " + target.getHealth());
			KitchenTestHooks.harvestClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "harvestmark", tickLimit = 200)
	public void harvestMarkDoublesStacksAndDashStarts(TestContext context) {
		floor(context);
		PlayerEntity player = harvester(context);
		HuskEntity target = dummy(context, 3.5F, 3.5F);
		KitchenTestHooks.harvestSkill(player, 0); // 수확의 표식
		context.assertTrue(KitchenTestHooks.harvestMarked(target), "marked");
		context.assertTrue(KitchenTestHooks.harvestCooldown(player, 0) > 0, "mark cooldown");
		context.waitAndRun(10, () -> {
			KitchenTestHooks.harvestAttack(player);
		});
		context.waitAndRun(10 + HarvestConfig.HIT_DELAY + 2, () -> {
			context.assertTrue(KitchenTestHooks.harvestStacks(player) >= 2, "marked hits stack twice: " + KitchenTestHooks.harvestStacks(player));
			KitchenTestHooks.harvestSkill(player, 1); // 사신의 돌진 베기
			context.assertTrue(KitchenTestHooks.harvestCooldown(player, 1) > 0, "dash cooldown");
			KitchenTestHooks.harvestClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "harvestarea", tickLimit = 220)
	public void harvestNovaFetterAndInversion(TestContext context) {
		floor(context);
		PlayerEntity player = harvester(context);
		HuskEntity near = dummy(context, 3.5F, 3.0F);
		HuskEntity bound = dummy(context, 3.5F, 6.6F);
		KitchenTestHooks.harvestSkill(player, 2); // 스택이 모자라면 나가지 않는다.
		context.assertTrue(KitchenTestHooks.harvestCooldown(player, 2) == 0, "needs stacks");
		KitchenTestHooks.harvestSkill(player, 3); // 기근의 족쇄
		context.assertTrue(KitchenTestHooks.harvestCooldown(player, 3) > 0, "fetter cooldown");
		context.waitAndRun(HarvestConfig.FETTER_DELAY + 3, () -> {
			context.assertTrue(Stuns.isStunned(bound), "bound");
			context.assertTrue(bound.hasStatusEffect(StatusEffects.SLOWNESS), "slowed");
		});
		context.waitAndRun(16, () -> {
			KitchenTestHooks.harvestAddStacks(player, 6);
			context.assertTrue(KitchenTestHooks.harvestStacks(player) >= 6, "stacks: " + KitchenTestHooks.harvestStacks(player));
			int before = KitchenTestHooks.harvestStacks(player);
			float health = near.getHealth();
			KitchenTestHooks.harvestSkill(player, 2); // 영혼 수확 파동
			context.assertTrue(near.getHealth() < health - 4.0F, "wave: " + near.getHealth());
			context.assertTrue(KitchenTestHooks.harvestStacks(player) < before, "stacks spent: " + KitchenTestHooks.harvestStacks(player));
			context.assertTrue(KitchenTestHooks.harvestCooldown(player, 2) > 0, "wave cooldown");
		});
		context.waitAndRun(34, () -> {
			KitchenTestHooks.harvestSkill(player, 4); // 풍요의 역전
			context.assertTrue(KitchenTestHooks.harvestInverting(player), "inverting");
			context.assertTrue(player.hasStatusEffect(StatusEffects.SPEED), "swift");
			KitchenTestHooks.harvestClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "harvestfinale", tickLimit = 200)
	public void harvestFinaleReapsEverything(TestContext context) {
		floor(context);
		PlayerEntity player = harvester(context);
		HuskEntity target = dummy(context, 3.5F, 5.0F);
		KitchenTestHooks.harvestAddStacks(player, 5);
		KitchenTestHooks.harvestFinale(player);
		context.assertTrue(KitchenTestHooks.harvestFinaling(player), "charging");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.BANQUET_HARVESTER) > 0, "cooldown");
		context.assertTrue(HarvestItem.look(player.getMainHandStack()) == HarvestItem.REAPING, "reaping look");
		context.assertTrue(target.getHealth() == 300.0F, "charge first");
		context.waitAndRun(HarvestConfig.FINALE_CHARGE + HarvestConfig.FINALE_FALL + 4, () -> {
			context.assertTrue(target.getHealth() < 300.0F - HarvestConfig.FINALE_DAMAGE * 0.8F, "reaped: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.harvestStacks(player) == 0, "stacks spent: " + KitchenTestHooks.harvestStacks(player));
		});
		context.waitAndRun(HarvestConfig.FINALE_CHARGE + HarvestConfig.FINALE_FALL + 16, () -> {
			context.assertTrue(!KitchenTestHooks.harvestFinaling(player), "over");
			context.assertTrue(HarvestItem.look(player.getMainHandStack()) == HarvestItem.PLAIN, "plain again");
			KitchenTestHooks.harvestClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "harvestextras", tickLimit = 20)
	public void harvestHasEnchantsAndRecipe(TestContext context) {
		ItemStack scythe = new ItemStack(FryingPanMod.BANQUET_HARVESTER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.REAPING_EDGE, KitchenEnchants.SOUL_GRANARY,
				KitchenEnchants.FAMISHED_SCYTHE, KitchenEnchants.GRIM_HARVEST)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(scythe)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.HOURGLASS_RUIN)), "scythe only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		craft(context, FryingPanMod.BANQUET_HARVESTER, KitchenMaterials.CHROME_INGOT, Items.NETHERITE_INGOT, KitchenMaterials.CURSED_WHEAT,
				Items.AIR, KitchenMaterials.KITCHEN_CORE, Items.NETHERITE_INGOT,
				Items.AIR, KitchenMaterials.MAD_CHEF_CORE, Items.AIR);
		context.complete();
	}


	private static PlayerEntity twin(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.TWIN_CARVERS));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "twinstrike", tickLimit = 260)
	public void twinCarvingStacksAndBleeds(TestContext context) {
		floor(context);
		PlayerEntity player = twin(context);
		HuskEntity target = dummy(context, 3.5F, 3.0F);
		KitchenTestHooks.twinAttack(player);
		KitchenTestHooks.twinAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		context.waitAndRun(TwinConfig.HIT_DELAY + 2, () -> {
			context.assertTrue(target.getHealth() < 300.0F, "carved: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.twinStacks(player) >= 1, "stack gained: " + KitchenTestHooks.twinStacks(player));
			context.assertTrue(KitchenTestHooks.twinBleeding(target), "night blade bleeds");
		});
		context.waitAndRun(TwinConfig.HIT_DELAY + 2 + TwinConfig.BLEED_EVERY + 4, () -> {
			context.assertTrue(target.getHealth() < 300.0F - 6.0F, "bled: " + target.getHealth());
			KitchenTestHooks.twinClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "twinmark", tickLimit = 200)
	public void twinMarkCrossAndDash(TestContext context) {
		floor(context);
		PlayerEntity player = twin(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		KitchenTestHooks.twinSkill(player, 0); // 자정의 틈새 표식
		context.assertTrue(KitchenTestHooks.twinMarked(target), "marked");
		context.assertTrue(KitchenTestHooks.twinCooldown(player, 0) > 0, "mark cooldown");
		context.waitAndRun(10, () -> {
			context.assertTrue(KitchenTestHooks.twinCross(player), "cross slash");
			context.assertTrue(!KitchenTestHooks.twinCross(player), "cross cooldown");
		});
		context.waitAndRun(10 + 16, () -> {
			context.assertTrue(target.getHealth() < 300.0F - 6.0F, "crossed: " + target.getHealth());
			KitchenTestHooks.twinSkill(player, 1); // 여명의 그림자 순보
			context.assertTrue(KitchenTestHooks.twinCooldown(player, 1) > 0, "step cooldown");
			KitchenTestHooks.twinClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "twinarea", tickLimit = 220)
	public void twinWhirlRainAndTrance(TestContext context) {
		floor(context);
		PlayerEntity player = twin(context);
		HuskEntity target = dummy(context, 3.5F, 3.0F);
		KitchenTestHooks.twinSkill(player, 2); // 쌍날 칼날 폭풍
		context.assertTrue(KitchenTestHooks.twinCooldown(player, 2) > 0, "whirl cooldown");
		context.waitAndRun(TwinConfig.WHIRL_PULSES * TwinConfig.WHIRL_EVERY + 6, () -> {
			context.assertTrue(target.getHealth() < 300.0F - 6.0F, "whirled: " + target.getHealth());
			KitchenTestHooks.twinSkill(player, 3); // 새벽의 검우 강하
			context.assertTrue(KitchenTestHooks.twinCooldown(player, 3) > 0, "rain cooldown");
		});
		context.waitAndRun(TwinConfig.WHIRL_PULSES * TwinConfig.WHIRL_EVERY + 6 + 24, () -> {
			KitchenTestHooks.twinSkill(player, 4); // 무아의 연회 각성
			context.assertTrue(KitchenTestHooks.twinTrancing(player), "trancing");
			context.assertTrue(TwinItem.look(player.getMainHandStack()) == TwinItem.AWAKE, "awake look");
			KitchenTestHooks.twinClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "twinfinale", tickLimit = 200)
	public void twinFinaleCarvesAThousandNights(TestContext context) {
		floor(context);
		PlayerEntity player = twin(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		KitchenTestHooks.twinAddStacks(player, 5);
		KitchenTestHooks.twinFinale(player);
		context.assertTrue(KitchenTestHooks.twinFinaling(player), "charging");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.TWIN_CARVERS) > 0, "cooldown");
		context.assertTrue(TwinItem.look(player.getMainHandStack()) == TwinItem.FINALE, "finale look");
		context.waitAndRun(TwinConfig.FINALE_CHARGE + TwinConfig.FINALE_FALL + 4, () -> {
			context.assertTrue(target.getHealth() < 300.0F - TwinConfig.FINALE_DAMAGE * 0.8F, "carved: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.twinStacks(player) == 0, "stacks spent: " + KitchenTestHooks.twinStacks(player));
		});
		context.waitAndRun(TwinConfig.FINALE_CHARGE + TwinConfig.FINALE_FALL + 16, () -> {
			context.assertTrue(!KitchenTestHooks.twinFinaling(player), "over");
			context.assertTrue(TwinItem.look(player.getMainHandStack()) == TwinItem.PLAIN, "plain again");
			KitchenTestHooks.twinClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "twinextras", tickLimit = 20)
	public void twinHasEnchantsAndRecipe(TestContext context) {
		ItemStack knives = new ItemStack(FryingPanMod.TWIN_CARVERS);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.MIDNIGHT_EDGE, KitchenEnchants.DAWN_TEMPO,
				KitchenEnchants.CROSS_CARVING, KitchenEnchants.THOUSAND_NIGHTS)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(knives)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.BANQUET_HARVESTER)), "twin only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		craft(context, FryingPanMod.TWIN_CARVERS, KitchenMaterials.CHROME_INGOT, Items.ECHO_SHARD, KitchenMaterials.CHROME_INGOT,
				Items.NETHERITE_INGOT, KitchenMaterials.KITCHEN_CORE, Items.NETHERITE_INGOT,
				KitchenMaterials.CHROME_INGOT, KitchenMaterials.MAD_CHEF_CORE, KitchenMaterials.CHROME_INGOT);
		context.complete();
	}

	private static PlayerEntity revolve(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.REVOLVING_SCYTHE));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "revolvestrike", tickLimit = 260)
	public void revolveSweepBleedsAndLeeches(TestContext context) {
		floor(context);
		PlayerEntity player = revolve(context);
		HuskEntity target = dummy(context, 3.5F, 3.0F);
		player.setHealth(10.0F);
		KitchenTestHooks.revolveAttack(player);
		KitchenTestHooks.revolveAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		context.waitAndRun(RevolveConfig.HIT_DELAY + 2, () -> {
			context.assertTrue(target.getHealth() < 300.0F, "swept: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.revolveStacks(player) >= 1, "stack gained: " + KitchenTestHooks.revolveStacks(player));
			context.assertTrue(KitchenTestHooks.revolveBleeding(target), "the throat blade bleeds");
			context.assertTrue(player.getHealth() > 10.0F, "leeched: " + player.getHealth());
		});
		context.waitAndRun(RevolveConfig.HIT_DELAY + 2 + RevolveConfig.BLEED_EVERY + 4, () -> {
			context.assertTrue(target.getHealth() < 300.0F - 6.0F, "bled: " + target.getHealth());
			KitchenTestHooks.revolveClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "revolvethrow", tickLimit = 200)
	public void revolveThrowFliesOutAndReturns(TestContext context) {
		floor(context);
		PlayerEntity player = revolve(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		context.assertTrue(KitchenTestHooks.revolveCross(player), "thrown");
		context.assertTrue(!KitchenTestHooks.revolveCross(player), "throw cooldown");
		context.waitAndRun(RevolveConfig.THROW_OUT + RevolveConfig.THROW_BACK + 6, () -> {
			context.assertTrue(target.getHealth() < 300.0F - RevolveConfig.THROW_DAMAGE, "cut on the way: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.revolveBleeding(target), "bleeding");
			context.assertTrue(KitchenTestHooks.revolveStacks(player) >= 1, "caught for stacks: " + KitchenTestHooks.revolveStacks(player));
			KitchenTestHooks.revolveClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "revolvemark", tickLimit = 200)
	public void revolveMarkAndDash(TestContext context) {
		floor(context);
		PlayerEntity player = revolve(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		KitchenTestHooks.revolveSkill(player, 0); // 적월의 단절
		context.assertTrue(KitchenTestHooks.revolveMarked(target), "marked");
		context.assertTrue(KitchenTestHooks.revolveCooldown(player, 0) > 0, "mark cooldown");
		context.waitAndRun(14, () -> {
			KitchenTestHooks.revolveSkill(player, 1); // 월륜 질주
			context.assertTrue(KitchenTestHooks.revolveCooldown(player, 1) > 0, "dash cooldown");
			KitchenTestHooks.revolveClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "revolvearea", tickLimit = 240)
	public void revolveWhirlSlamAndTrance(TestContext context) {
		floor(context);
		PlayerEntity player = revolve(context);
		HuskEntity target = dummy(context, 3.5F, 3.0F);
		KitchenTestHooks.revolveSkill(player, 2); // 영혼의 소용돌이
		context.assertTrue(KitchenTestHooks.revolveCooldown(player, 2) > 0, "whirl cooldown");
		context.waitAndRun(RevolveConfig.WHIRL_PULSES * RevolveConfig.WHIRL_EVERY + 6, () -> {
			context.assertTrue(target.getHealth() < 300.0F - 6.0F, "whirled: " + target.getHealth());
			KitchenTestHooks.revolveSkill(player, 3); // 쌍날의 심판
			context.assertTrue(KitchenTestHooks.revolveCooldown(player, 3) > 0, "slam cooldown");
		});
		context.waitAndRun(RevolveConfig.WHIRL_PULSES * RevolveConfig.WHIRL_EVERY + 6 + 24, () -> {
			KitchenTestHooks.revolveSkill(player, 4); // 끝없는 윤회
			context.assertTrue(KitchenTestHooks.revolveTrancing(player), "trancing");
			context.assertTrue(RevolveItem.look(player.getMainHandStack()) == RevolveItem.AWAKE, "awake look");
			KitchenTestHooks.revolveClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "revolvefinale", tickLimit = 200)
	public void revolveFinaleEclipsesTheFeast(TestContext context) {
		floor(context);
		PlayerEntity player = revolve(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		KitchenTestHooks.revolveAddStacks(player, 5);
		player.setHealth(6.0F);
		KitchenTestHooks.revolveFinale(player);
		context.assertTrue(KitchenTestHooks.revolveFinaling(player), "charging");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.REVOLVING_SCYTHE) > 0, "cooldown");
		context.assertTrue(RevolveItem.look(player.getMainHandStack()) == RevolveItem.FINALE, "finale look");
		context.waitAndRun(RevolveConfig.FINALE_CHARGE + RevolveConfig.FINALE_FALL + 4, () -> {
			context.assertTrue(target.getHealth() < 300.0F - RevolveConfig.FINALE_DAMAGE * 0.8F, "eclipsed: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.revolveStacks(player) == 0, "stacks spent: " + KitchenTestHooks.revolveStacks(player));
			context.assertTrue(player.getHealth() > 6.0F, "healed: " + player.getHealth());
		});
		context.waitAndRun(RevolveConfig.FINALE_CHARGE + RevolveConfig.FINALE_FALL + 16, () -> {
			context.assertTrue(!KitchenTestHooks.revolveFinaling(player), "over");
			context.assertTrue(RevolveItem.look(player.getMainHandStack()) == RevolveItem.PLAIN, "plain again");
			KitchenTestHooks.revolveClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "revolveextras", tickLimit = 20)
	public void revolveHasEnchantsAndRecipe(TestContext context) {
		ItemStack scythe = new ItemStack(FryingPanMod.REVOLVING_SCYTHE);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.CRESCENT_EDGE, KitchenEnchants.CYCLE_TEMPO,
				KitchenEnchants.FAMISHED_RING, KitchenEnchants.BLOOD_MOON)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(scythe)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.TWIN_CARVERS)), "revolve only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		craft(context, FryingPanMod.REVOLVING_SCYTHE, Items.NETHERITE_INGOT, KitchenMaterials.CURSED_WHEAT, KitchenMaterials.CHROME_INGOT,
				Items.AIR, KitchenMaterials.MAD_CHEF_CORE, KitchenMaterials.CURSED_WHEAT,
				KitchenMaterials.CHROME_INGOT, Items.AIR, Items.NETHERITE_INGOT);
		context.complete();
	}

	private static PlayerEntity eclipse(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.ECLIPSE_CLEAVER));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "eclipsedraw", tickLimit = 260)
	public void eclipseDrawCutsScorchesAndBursts(TestContext context) {
		floor(context);
		PlayerEntity player = eclipse(context);
		HuskEntity target = dummy(context, 3.5F, 6.4F);
		KitchenTestHooks.eclipseAttack(player);
		KitchenTestHooks.eclipseAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the draw takes a moment");
		context.assertTrue(EclipseItem.look(player.getMainHandStack()) == EclipseItem.DRAWN, "blade drawn");
		float[] cut = new float[1];
		context.waitAndRun(EclipseConfig.HIT_DELAY + 2, () -> {
			cut[0] = target.getHealth();
			context.assertTrue(cut[0] < 300.0F, "long draw reaches: " + cut[0]);
			context.assertTrue(KitchenTestHooks.eclipseStacks(player) >= 1, "glory stack: " + KitchenTestHooks.eclipseStacks(player));
			context.assertTrue(KitchenTestHooks.eclipseScorched(target), "scorched");
		});
		context.waitAndRun(EclipseConfig.HIT_DELAY + EclipseConfig.RIFT_DELAY + 6, () -> {
			context.assertTrue(target.getHealth() < cut[0] - 2.0F, "rift burst on sheathing: " + target.getHealth());
		});
		context.waitAndRun(EclipseConfig.HIT_DELAY + EclipseConfig.DRAWN_TICKS + 10, () -> {
			context.assertTrue(EclipseItem.look(player.getMainHandStack()) == EclipseItem.SHEATHED, "sheathed again");
			KitchenTestHooks.eclipseClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "eclipsearc", tickLimit = 200)
	public void eclipseArcWavePushesAndBlinds(TestContext context) {
		floor(context);
		PlayerEntity player = eclipse(context);
		HuskEntity target = dummy(context, 3.5F, 4.4F);
		context.assertTrue(KitchenTestHooks.eclipseCross(player), "corona arc");
		context.assertTrue(!KitchenTestHooks.eclipseCross(player), "arc cooldown");
		context.waitAndRun(EclipseConfig.ARC_TICKS + 3, () -> {
			context.assertTrue(target.getHealth() < 300.0F - EclipseConfig.ARC_DAMAGE * 0.5F, "arc wave: " + target.getHealth());
			context.assertTrue(target.hasStatusEffect(StatusEffects.BLINDNESS), "blinded by the corona");
			KitchenTestHooks.eclipseClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "eclipseflash", tickLimit = 200)
	public void eclipseFlashEmpowersAndLeaps(TestContext context) {
		floor(context);
		PlayerEntity player = eclipse(context);
		HuskEntity target = dummy(context, 3.5F, 4.4F);
		KitchenTestHooks.eclipseSkill(player, 0); // 직시의 섬광
		context.assertTrue(KitchenTestHooks.eclipseCooldown(player, 0) > 0, "flash cooldown");
		context.assertTrue(target.hasStatusEffect(StatusEffects.BLINDNESS), "gaze blinded");
		context.assertTrue(target.getHealth() < 300.0F, "seared: " + target.getHealth());
		context.assertTrue(KitchenTestHooks.eclipseFlashing(player), "next draw empowered");
		context.assertTrue(KitchenTestHooks.eclipseLights(player) >= 0, "lights");
		context.waitAndRun(10, () -> {
			KitchenTestHooks.eclipseSkill(player, 1); // 백야를 가르는 도약 발도
			context.assertTrue(KitchenTestHooks.eclipseCooldown(player, 1) > 0, "leap cooldown");
			KitchenTestHooks.eclipseClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "eclipseveil", tickLimit = 260)
	public void eclipseVeilLidAndDescent(TestContext context) {
		floor(context);
		PlayerEntity player = eclipse(context);
		HuskEntity target = dummy(context, 3.5F, 3.0F);
		KitchenTestHooks.eclipseSkill(player, 2); // 코로나의 열기 장막
		context.assertTrue(KitchenTestHooks.eclipseCooldown(player, 2) > 0, "veil cooldown");
		context.waitAndRun(EclipseConfig.VEIL_EVERY * 2 + 2, () -> {
			context.assertTrue(target.getHealth() < 300.0F, "veil sears: " + target.getHealth());
			KitchenTestHooks.eclipseSkill(player, 3); // 검은 솥뚜껑의 낙하
			context.assertTrue(KitchenTestHooks.eclipseCooldown(player, 3) > 0, "lid cooldown");
		});
		float[] before = new float[1];
		context.waitAndRun(EclipseConfig.VEIL_EVERY * 2 + 3, () -> before[0] = target.getHealth());
		context.waitAndRun(EclipseConfig.VEIL_EVERY * 2 + 4 + EclipseConfig.LID_FALL, () -> {
			context.assertTrue(target.getHealth() < before[0] - EclipseConfig.LID_PIERCE, "lid crushed: " + target.getHealth());
			context.getWorld().setTimeOfDay(18000L);
			KitchenTestHooks.eclipseSkill(player, 4); // 개기일식 강림
			context.assertTrue(KitchenTestHooks.eclipsing(player), "eclipse descended");
			context.assertTrue(Math.floorMod(context.getWorld().getTimeOfDay(), 24000L) < 11800L, "forced morning: "
					+ context.getWorld().getTimeOfDay());
			context.assertTrue(EclipseItem.look(player.getMainHandStack()) == EclipseItem.BLAZING, "blazing look");
		});
		context.waitAndRun(EclipseConfig.VEIL_EVERY * 2 + 4 + EclipseConfig.LID_FALL + 12, () -> {
			context.assertTrue(KitchenTestHooks.eclipseLights(player) > 0, "caves lit: " + KitchenTestHooks.eclipseLights(player));
			context.assertTrue(player.hasStatusEffect(StatusEffects.NIGHT_VISION), "caster sees clearly");
			KitchenTestHooks.eclipseClear();
			context.assertTrue(KitchenTestHooks.eclipseLights(player) == 0, "lights removed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "eclipsefinale", tickLimit = 260)
	public void eclipseFinaleBurnsToWhiteAsh(TestContext context) {
		floor(context);
		PlayerEntity player = eclipse(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		KitchenTestHooks.eclipseAddStacks(player, 5);
		KitchenTestHooks.eclipseFinale(player);
		context.assertTrue(KitchenTestHooks.eclipseFinaling(player), "charging");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.ECLIPSE_CLEAVER) > 0, "cooldown");
		context.assertTrue(EclipseItem.look(player.getMainHandStack()) == EclipseItem.BLAZING, "blazing look");
		int blast = EclipseConfig.FINALE_CHARGE + EclipseConfig.FINALE_RIFTS * EclipseConfig.FINALE_CHAIN + 4;
		context.waitAndRun(blast + 3, () -> {
			context.assertTrue(target.getHealth() < 300.0F - EclipseConfig.FINALE_DAMAGE * 0.8F, "burned: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.eclipseStacks(player) == 0, "stacks spent: " + KitchenTestHooks.eclipseStacks(player));
			context.assertTrue(KitchenTestHooks.eclipsing(player), "the eclipse lingers");
		});
		context.waitAndRun(blast + 26, () -> {
			context.assertTrue(!KitchenTestHooks.eclipseFinaling(player), "over");
			KitchenTestHooks.eclipseClear();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "eclipseextras", tickLimit = 20)
	public void eclipseHasEnchantsAndRecipe(TestContext context) {
		ItemStack blade = new ItemStack(FryingPanMod.ECLIPSE_CLEAVER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.CORONA_EDGE, KitchenEnchants.LONG_ECLIPSE,
				KitchenEnchants.SEARING_GAZE, KitchenEnchants.WHITE_FEAST)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(blade)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.REVOLVING_SCYTHE)), "eclipse only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		craft(context, FryingPanMod.ECLIPSE_CLEAVER, Items.GOLD_BLOCK, Items.GLOWSTONE, KitchenMaterials.CHROME_INGOT,
				Items.OBSIDIAN, KitchenMaterials.KITCHEN_CORE, Items.GLOWSTONE,
				KitchenMaterials.MAD_CHEF_CORE, Items.NETHERITE_INGOT, Items.OBSIDIAN);
		context.complete();
	}

	private static PlayerEntity pressureCook(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.PRESSURE_COOKER));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pressurebash", tickLimit = 320)
	public void pressureBashScaldsWithPressure(TestContext context) {
		floor(context);
		PlayerEntity player = pressureCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		HuskEntity far = dummy(context, 3.5F, 7.0F);
		float[] dealt = new float[2];
		KitchenTestHooks.pressureAttack(player);
		KitchenTestHooks.pressureAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing takes a moment");
		context.waitAndRun(PressureConfig.HIT_DELAY + 1, () -> {
			dealt[0] = 300.0F - target.getHealth();
			context.assertTrue(dealt[0] > 0.0F, "bashed");
			context.assertTrue(far.getHealth() == 300.0F, "short reach");
			context.assertTrue(KitchenTestHooks.pressure(player) == 1, "pressure: " + KitchenTestHooks.pressure(player));
			context.assertTrue(!target.isOnFire(), "cold pot does not burn");
			KitchenTestHooks.pressureRaise(player, 5);
			target.setHealth(300.0F);
		});
		context.waitAndRun(20, () -> KitchenTestHooks.pressureAttack(player));
		context.waitAndRun(20 + PressureConfig.HIT_DELAY + 1, () -> {
			dealt[1] = 300.0F - target.getHealth();
			context.assertTrue(dealt[1] >= dealt[0] + 6 * PressureConfig.SCALD_PIERCE - 0.01F,
					"scalded: " + dealt[0] + " " + dealt[1]);
			context.assertTrue(target.isOnFire(), "red-hot pot burns");
			context.assertTrue(PressureCookerItem.look(player.getMainHandStack()) == PressureCookerItem.HOT, "glowing");
		});
		context.waitAndRun(30 + PressureConfig.HOLD_TICKS + PressureConfig.COOL_EVERY * 12, () -> {
			context.assertTrue(KitchenTestHooks.pressure(player) == 0, "cooled: " + KitchenTestHooks.pressure(player));
			context.assertTrue(PressureCookerItem.look(player.getMainHandStack()) == PressureCookerItem.COLD, "cold again");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pressurerelease", tickLimit = 90)
	public void pressureChargeThenVent(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = pressureCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		HuskEntity far = dummy(context, 3.5F, 11.0F);
		for (int tick = 0; tick <= 40; tick++) {
			int elapsed = tick;
			context.waitAndRun(tick, () -> {
				context.assertTrue(KitchenTestHooks.pressureCharge(world, player, elapsed), "keeps charging");
			});
		}
		context.waitAndRun(42, () -> {
			context.assertTrue(KitchenTestHooks.pressure(player) == 5, "charged: " + KitchenTestHooks.pressure(player));
			context.assertTrue(player.hasStatusEffect(StatusEffects.RESISTANCE), "braced");
			context.assertTrue(target.getHealth() == 300.0F, "nothing until released");
			KitchenTestHooks.pressureRelease(world, player, 42);
		});
		context.waitAndRun(44, () -> {
			float expected = PressureConfig.RELEASE_DAMAGE + PressureConfig.RELEASE_STEP * 5;
			context.assertTrue(300.0F - target.getHealth() >= expected * 0.8F,
					"vented: " + (300.0F - target.getHealth()));
			context.assertTrue(far.getHealth() == 300.0F, "short reach");
			context.assertTrue(KitchenTestHooks.pressure(player) == 0, "pressure spent");
			context.assertTrue(target.isOnFire(), "hot steam");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pressuretap", tickLimit = 40)
	public void pressureTapDoesNotVent(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = pressureCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		KitchenTestHooks.pressureRaise(player, 3);
		KitchenTestHooks.pressureRelease(world, player, 4);
		context.assertTrue(target.getHealth() == 300.0F && KitchenTestHooks.pressure(player) == 3, "a short press keeps the pressure");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pressureoverdrive", tickLimit = 60)
	public void pressureOverdriveLaunchesEveryoneNearby(TestContext context) {
		floor(context);
		PlayerEntity player = pressureCook(context);
		HuskEntity near = dummy(context, 3.5F, 3.4F);
		HuskEntity behind = dummy(context, 6.5F, 0.8F);
		HuskEntity far = dummy(context, 3.5F, 14.0F);
		KitchenTestHooks.pressureOverdrive(player);
		context.assertTrue(PressureOverdrive.isActive(player), "venting");
		context.assertTrue(KitchenTestHooks.pressure(player) == PressureConfig.MAX_PRESSURE, "full pressure");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.PRESSURE_COOKER) > 0, "cooldown");
		context.waitAndRun(PressureConfig.OVERDRIVE_DELAY - 3, () -> {
			context.assertTrue(near.getHealth() == 300.0F, "still building");
		});
		context.waitAndRun(PressureConfig.OVERDRIVE_DELAY + 3, () -> {
			context.assertTrue(!PressureOverdrive.isActive(player), "over");
			float expected = PressureConfig.OVERDRIVE_DAMAGE + PressureConfig.OVERDRIVE_STEP * PressureConfig.MAX_PRESSURE;
			for (HuskEntity target : List.of(near, behind)) {
				context.assertTrue(300.0F - target.getHealth() >= expected * 0.8F, "damage: " + (300.0F - target.getHealth()));
				context.assertTrue(target.getVelocity().y > 0.5, "launched: " + target.getVelocity());
				context.assertTrue(target.isOnFire(), "burning");
			}
			context.assertTrue(far.getHealth() == 300.0F, "out of reach");
			context.assertTrue(KitchenTestHooks.pressure(player) == 0, "pressure spent");
			context.assertTrue(player.hasStatusEffect(StatusEffects.SLOWNESS), "venting slows you");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pressurecancel", tickLimit = 60)
	public void pressureOverdriveStopsWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = pressureCook(context);
		ItemStack stack = player.getMainHandStack();
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		KitchenTestHooks.pressureOverdrive(player);
		context.waitAndRun(5, () -> player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY));
		context.waitAndRun(PressureConfig.OVERDRIVE_DELAY + 4, () -> {
			context.assertTrue(!PressureOverdrive.isActive(player), "stopped");
			context.assertTrue(target.getHealth() == 300.0F, "no burst: " + target.getHealth());
			context.assertTrue(PressureCookerItem.look(stack) == PressureCookerItem.COLD, "cooled");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "pressureextras", tickLimit = 20)
	public void pressureHasEnchantsAndRecipe(TestContext context) {
		ItemStack pot = new ItemStack(FryingPanMod.PRESSURE_COOKER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.HEAVY_LID, KitchenEnchants.HIGH_GAUGE,
				KitchenEnchants.STEAM_WHISTLE, KitchenEnchants.SAFETY_OVERRIDE)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(pot)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.ELECTRIC_CHAINSAW)), "pot only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(pot), "sharpness");
		craft(context, FryingPanMod.PRESSURE_COOKER, KitchenMaterials.CHROME_INGOT, KitchenMaterials.CHROME_INGOT,
				KitchenMaterials.CHROME_INGOT, KitchenMaterials.CHROME_INGOT, KitchenMaterials.KITCHEN_CORE,
				KitchenMaterials.CHROME_INGOT, Items.AIR, Items.IRON_INGOT, Items.AIR);
		context.complete();
	}

	private static PlayerEntity chainsawCook(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.ELECTRIC_CHAINSAW));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "chainsawslash", tickLimit = 160)
	public void chainsawSlashBleedsAndRevsUp(TestContext context) {
		floor(context);
		PlayerEntity player = chainsawCook(context);
		HuskEntity target = dummy(context, 3.5F, 3.4F);
		target.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20.0);
		HuskEntity far = dummy(context, 3.5F, 6.4F);
		float[] dealt = new float[2];
		KitchenTestHooks.chainsawAttack(player);
		KitchenTestHooks.chainsawAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the saw needs a moment");
		context.assertTrue(ElectricChainsawItem.look(player.getMainHandStack()) == ElectricChainsawItem.SPIN, "spinning");
		context.waitAndRun(ChainsawConfig.HIT_DELAY + 1, () -> {
			dealt[0] = 300.0F - target.getHealth();
			context.assertTrue(dealt[0] > 0.0F, "slashed");
			context.assertTrue(far.getHealth() == 300.0F, "short reach");
			context.assertTrue(KitchenTestHooks.chainsawStacks(player) == 1,
					"once: " + KitchenTestHooks.chainsawStacks(player));
			context.assertTrue(CleaverBleed.stacks(target) == 1, "bleeding: " + CleaverBleed.stacks(target));
			context.assertTrue(Tenderize.stacks(target) == 0, "armor holds while the motor is cold");
		});
		context.waitAndRun(20, () -> {
			KitchenTestHooks.chainsawRev(player, ChainsawConfig.MAX_STACKS);
			context.assertTrue(KitchenTestHooks.chainsawStacks(player) == ChainsawConfig.MAX_STACKS,
					"full rpm: " + KitchenTestHooks.chainsawStacks(player));
			context.assertTrue(ChainsawSkills.interval(0) == 14
					&& ChainsawSkills.interval(ChainsawConfig.MAX_STACKS) == 12, "faster");
			target.setHealth(300.0F);
			KitchenTestHooks.chainsawAttack(player);
		});
		context.waitAndRun(20 + ChainsawConfig.HIT_DELAY + 1, () -> {
			dealt[1] = 300.0F - target.getHealth();
			float extra = ChainsawConfig.STACK_PIERCE * ChainsawConfig.MAX_STACKS;
			context.assertTrue(dealt[1] >= dealt[0] + extra - 0.01F, "sharper: " + dealt[0] + " " + dealt[1]);
			context.assertTrue(CleaverBleed.stacks(target) >= 3, "hot bleed: " + CleaverBleed.stacks(target));
			context.assertTrue(Tenderize.stacks(target) == 1, "armor shredded: " + Tenderize.stacks(target));
			context.assertTrue(ElectricChainsawItem.look(player.getMainHandStack()) == ElectricChainsawItem.TURBO, "turbo");
		});
		context.waitAndRun(30 + ChainsawConfig.STACK_TICKS, () -> {
			context.assertTrue(KitchenTestHooks.chainsawStacks(player) == 0, "cooled off");
			context.assertTrue(ElectricChainsawItem.look(player.getMainHandStack()) == ElectricChainsawItem.IDLE, "stopped");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "chainsawgrind", tickLimit = 80)
	public void chainsawGrindPressesEnemiesAndRevsFast(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = chainsawCook(context);
		HuskEntity target = dummy(context, 3.5F, 2.8F);
		HuskEntity far = dummy(context, 3.5F, 5.2F);
		double[] push = new double[1];
		for (int tick = 0; tick < 30; tick++) {
			int elapsed = tick;
			context.waitAndRun(tick, () -> {
				context.assertTrue(KitchenTestHooks.chainsawGrind(world, player, elapsed), "keeps grinding");
				push[0] = Math.max(push[0], target.getVelocity().z);
			});
		}
		context.waitAndRun(31, () -> {
			context.assertTrue(300.0F - target.getHealth() >= 9 * ChainsawConfig.GRIND_DAMAGE * 0.8F,
					"ground down: " + (300.0F - target.getHealth()));
			context.assertTrue(far.getHealth() == 300.0F, "short reach");
			context.assertTrue(KitchenTestHooks.chainsawStacks(player) >= 3,
					"revving: " + KitchenTestHooks.chainsawStacks(player));
			context.assertTrue(CleaverBleed.stacks(target) >= 1, "bleeding");
			context.assertTrue(push[0] > 0.05, "pressed back: " + push[0]);
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "movement pressed");
			context.assertTrue(player.hasStatusEffect(StatusEffects.SLOWNESS), "heavy steps");
			context.assertTrue(ElectricChainsawItem.look(player.getMainHandStack()) == ElectricChainsawItem.TURBO, "turbo");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "chainsawreaper", tickLimit = 60)
	public void chainsawReaperDragsThenLaunches(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = chainsawCook(context);
		HuskEntity target = dummy(context, 3.5F, 2.6F);
		HuskEntity far = dummy(context, 3.5F, 18.0F);
		KitchenTestHooks.chainsawReaper(player);
		context.assertTrue(ChainsawReaper.isActive(player), "reaping");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.ELECTRIC_CHAINSAW) > 0, "cooldown");
		context.assertTrue(!KitchenTestHooks.chainsawGrind(world, player, 5), "no grinding while reaping");
		context.waitAndRun(ChainsawConfig.REV_TICKS - 2, () -> {
			context.assertTrue(target.getHealth() == 300.0F, "still revving");
			context.assertTrue(ElectricChainsawItem.look(player.getMainHandStack()) == ElectricChainsawItem.TURBO, "turbo");
		});
		int over = ChainsawConfig.REV_TICKS + ChainsawConfig.DASH_TICKS + ChainsawConfig.FINISH_DELAY;
		context.waitAndRun(over - 2, () -> {
			context.assertTrue(target.getHealth() < 300.0F, "cut on the way");
			context.assertTrue(CleaverBleed.stacks(target) >= 1, "bleeding: " + CleaverBleed.stacks(target));
		});
		context.waitAndRun(over + 3, () -> {
			context.assertTrue(!ChainsawReaper.isActive(player), "over");
			context.assertTrue(300.0F - target.getHealth() >= 35.0F, "damage: " + (300.0F - target.getHealth()));
			context.assertTrue(far.getHealth() == 300.0F, "out of reach");
			context.assertTrue(CleaverBleed.stacks(target) >= ChainsawConfig.FINISH_BLEED,
					"bleeding again: " + CleaverBleed.stacks(target));
			context.assertTrue(target.getVelocity().y > 0.5, "launched: " + target.getVelocity());
			context.assertTrue(KitchenTestHooks.chainsawStacks(player) >= 4,
					"motor stays hot: " + KitchenTestHooks.chainsawStacks(player));
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "chainsawcancel", tickLimit = 60)
	public void chainsawReaperStopsWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = chainsawCook(context);
		ItemStack stack = player.getMainHandStack();
		HuskEntity target = dummy(context, 3.5F, 2.6F);
		KitchenTestHooks.chainsawReaper(player);
		context.waitAndRun(ChainsawConfig.REV_TICKS + 4, () -> {
			context.assertTrue(target.getHealth() < 300.0F, "cutting");
			player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		});
		context.waitAndRun(ChainsawConfig.REV_TICKS + 7, () -> {
			context.assertTrue(!ChainsawReaper.isActive(player), "stopped");
			context.assertTrue(ElectricChainsawItem.look(stack) == ElectricChainsawItem.IDLE, "stopped spinning");
		});
		context.waitAndRun(ChainsawConfig.REV_TICKS + ChainsawConfig.DASH_TICKS + ChainsawConfig.FINISH_DELAY + 3, () -> {
			context.assertTrue(target.getVelocity().y < 0.5, "no finisher: " + target.getVelocity());
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "chainsawextras", tickLimit = 20)
	public void chainsawHasEnchantsAndRecipe(TestContext context) {
		ItemStack saw = new ItemStack(FryingPanMod.ELECTRIC_CHAINSAW);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.RAZOR_CHAIN, KitchenEnchants.OVERHEATED_MOTOR,
				KitchenEnchants.DEEP_LACERATION, KitchenEnchants.REAPER_MASTER)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(saw)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.PIZZA_WHEEL)), "chainsaw only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(saw), "sharpness");
		craft(context, FryingPanMod.ELECTRIC_CHAINSAW, Items.AIR, KitchenMaterials.CHROME_INGOT, KitchenMaterials.CHROME_INGOT,
				KitchenMaterials.CHROME_INGOT, KitchenMaterials.KITCHEN_CORE, Items.REDSTONE,
				Items.REDSTONE, Items.IRON_INGOT, Items.AIR);
		context.complete();
	}

	private static PlayerEntity ironCook(TestContext context, double z) {
		PlayerEntity player = player(context, 3.5, z, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.CAST_IRON_WOK));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ironwokscoop", tickLimit = 170)
	public void ironWokScoopGrowsWithHeat(TestContext context) {
		floor(context);
		PlayerEntity player = ironCook(context, 0.8);
		HuskEntity target = dummy(context, 3.5F, 3.2F);
		HuskEntity near = dummy(context, 3.5F, 5.4F); // 닿지 않지만 불꽃이 튀는 거리
		float[] dealt = new float[2];
		KitchenTestHooks.ironWokAttack(player);
		KitchenTestHooks.ironWokAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the scoop needs a moment");
		context.waitAndRun(IronWokConfig.HIT_DELAY + 1, () -> {
			dealt[0] = 300.0F - target.getHealth();
			context.assertTrue(dealt[0] > 5.0F, "scooped: " + dealt[0]);
			context.assertTrue(target.getVelocity().y > 0.3, "lifted: " + target.getVelocity());
			context.assertTrue(target.getVelocity().z > 0.0, "knocked back: " + target.getVelocity());
			context.assertTrue(KitchenTestHooks.ironWokHeat(player) == 1, "heat: " + KitchenTestHooks.ironWokHeat(player));
			context.assertTrue(near.getHealth() == 300.0F, "cold wok does not splash");
			context.assertTrue(!target.isOnFire(), "not hot yet");
			KitchenTestHooks.ironWokHeatUp(player, 100);
			context.assertTrue(KitchenTestHooks.ironWokHeat(player) == IronWokConfig.MAX_HEAT, "capped");
			context.assertTrue(IronWokItem.look(player.getMainHandStack()) == IronWokItem.COLD
					|| IronWokItem.look(player.getMainHandStack()) == IronWokItem.HOT, "look");
		});
		context.waitAndRun(30, () -> {
			target.setHealth(300.0F);
			KitchenTestHooks.ironWokAttack(player);
		});
		context.waitAndRun(30 + IronWokConfig.HIT_DELAY + 1, () -> {
			dealt[1] = 300.0F - target.getHealth();
			context.assertTrue(dealt[1] >= dealt[0] + IronWokConfig.HEAT_FLAME * IronWokConfig.MAX_HEAT - 0.5F,
					"hotter hits harder: " + dealt[0] + " " + dealt[1]);
			context.assertTrue(near.getHealth() < 300.0F, "flame splash");
			context.assertTrue(target.isOnFire(), "burning");
			context.assertTrue(target.getAttributeValue(EntityAttributes.ARMOR) < 1.9,
					"armor softened: " + target.getAttributeValue(EntityAttributes.ARMOR));
		});
		context.waitAndRun(40 + IronWokConfig.SEAR_TICKS, () -> {
			context.assertTrue(target.getAttributeValue(EntityAttributes.ARMOR) == 2.0, "armor back");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ironwokparry", tickLimit = 60)
	public void ironWokDeflectsAndShoves(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = ironCook(context, 1.5);
		HuskEntity front = dummy(context, 4.8F, 3.0F);
		HuskEntity back = dummy(context, 3.5F, 0.45F);
		ArrowEntity coming = flyingArrow(context, 3.6, -0.8);
		ArrowEntity behind = flyingArrow(context, 0.1, 0.8);
		context.assertTrue(KitchenTestHooks.ironWokParry(player), "parry");
		context.assertTrue(coming.getVelocity().z > 0.2, "bounced back: " + coming.getVelocity());
		context.assertTrue(coming.getOwner() == player, "now ours");
		context.assertTrue(behind.getVelocity().z > 0.7, "arrow from behind keeps flying");
		coming.discard();
		behind.discard();
		context.assertTrue(IronWokItem.look(player.getMainHandStack()) == IronWokItem.GUARD, "wok raised");
		context.assertTrue(player.hasStatusEffect(StatusEffects.RESISTANCE)
				&& player.hasStatusEffect(StatusEffects.SPEED), "rewarded");
		float health = player.getHealth();
		player.damage(world, world.getDamageSources().mobAttack(front), 8.0F);
		context.assertTrue(player.getHealth() == health, "blocked in front");
		context.assertTrue(KitchenTestHooks.ironWokHeat(player) == IronWokConfig.PARRY_HEAT,
				"once per parry: " + KitchenTestHooks.ironWokHeat(player));
		context.assertTrue(!KitchenTestHooks.ironWokParry(player), "cooldown");
		context.waitAndRun(IronWokConfig.PUSH_DELAY + 1, () -> {
			context.assertTrue(front.getHealth() < 300.0F, "shoved");
			context.assertTrue(front.getVelocity().z > 0.5, "pushed away: " + front.getVelocity());
			context.assertTrue(back.getHealth() == 300.0F, "only the front");
		});
		context.waitAndRun(IronWokConfig.PARRY_TICKS + 12, () -> {
			context.assertTrue(IronWokItem.look(player.getMainHandStack()) == IronWokItem.COLD, "lowered");
			player.timeUntilRegen = 0;
			float before = player.getHealth();
			int heat = KitchenTestHooks.ironWokHeat(player);
			player.damage(world, world.getDamageSources().mobAttack(front), 4.0F);
			context.assertTrue(player.getHealth() < before, "open again");
			context.assertTrue(KitchenTestHooks.ironWokHeat(player) == heat + 1, "being hit heats the wok");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ironwokcool", tickLimit = 260)
	public void ironWokCoolsDownSlowly(TestContext context) {
		floor(context);
		PlayerEntity player = ironCook(context, 1.5);
		KitchenTestHooks.ironWokHeatUp(player, 6);
		context.waitAndRun(IronWokConfig.COOL_DELAY - 10, () -> context.assertTrue(
				KitchenTestHooks.ironWokHeat(player) == 6, "still hot"));
		context.waitAndRun(IronWokConfig.COOL_DELAY + IronWokConfig.COOL_INTERVAL + 5, () -> {
			context.assertTrue(KitchenTestHooks.ironWokHeat(player) == 4,
					"cooling: " + KitchenTestHooks.ironWokHeat(player));
			context.assertTrue(IronWokItem.look(player.getMainHandStack()) == IronWokItem.COLD, "dark again");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ironwokblast", tickLimit = 60)
	public void ironWokBlastSpendsHeatForAWiderFire(TestContext context) {
		floor(context);
		PlayerEntity player = ironCook(context, 0.5);
		HuskEntity target = dummy(context, 3.5F, 3.5F);
		HuskEntity edge = dummy(context, 3.5F, 7.5F); // 축열이 있어야 닿는 거리
		KitchenTestHooks.ironWokHeatUp(player, IronWokConfig.MAX_HEAT);
		KitchenTestHooks.ironWokBlast(player);
		context.assertTrue(IronWokBlast.isActive(player), "casting");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.CAST_IRON_WOK) > 0, "cooldown");
		context.assertTrue(IronWokItem.look(player.getMainHandStack()) == IronWokItem.BLAZE, "ablaze");
		context.assertTrue(!KitchenTestHooks.ironWokParry(player), "busy");
		context.waitAndRun(IronWokConfig.BLAST_TICK - 4, () -> context.assertTrue(target.getHealth() == 300.0F,
				"still raising"));
		context.waitAndRun(IronWokConfig.BLAST_TICK + 2, () -> {
			context.assertTrue(300.0F - target.getHealth() >= 24.0F, "blast: " + (300.0F - target.getHealth()));
			context.assertTrue(edge.getHealth() < 300.0F, "wider with heat");
			context.assertTrue(target.isOnFire(), "burning");
			context.assertTrue(target.getVelocity().z > 0.5 && target.getVelocity().y > 0.3,
					"thrown: " + target.getVelocity());
			context.assertTrue(KitchenTestHooks.ironWokHeat(player) == 0, "heat spent");
		});
		context.waitAndRun(IronWokConfig.BLAST_END + 2, () -> {
			context.assertTrue(!IronWokBlast.isActive(player), "over");
			context.assertTrue(IronWokItem.look(player.getMainHandStack()) == IronWokItem.COLD, "cold");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ironwokcancel", tickLimit = 40)
	public void ironWokBlastStopsWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = ironCook(context, 0.5);
		ItemStack stack = player.getMainHandStack();
		HuskEntity target = dummy(context, 3.5F, 3.5F);
		KitchenTestHooks.ironWokBlast(player);
		context.waitAndRun(5, () -> player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY));
		context.waitAndRun(IronWokConfig.BLAST_TICK + 3, () -> {
			context.assertTrue(!IronWokBlast.isActive(player), "stopped");
			context.assertTrue(target.getHealth() == 300.0F, "no blast");
			context.assertTrue(IronWokItem.look(stack) == IronWokItem.COLD, "cold");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "ironwokextras", tickLimit = 20)
	public void ironWokHasEnchantsAndRecipe(TestContext context) {
		ItemStack wok = new ItemStack(FryingPanMod.CAST_IRON_WOK);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.SEASONED_IRON, KitchenEnchants.HEAT_RETENTION,
				KitchenEnchants.IRON_REBOUND, KitchenEnchants.FIRE_FEAST)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(wok)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.WOK_BURNER)), "wok only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(wok), "sharpness");
		PlayerEntity player = ironCook(context, 0.5);
		player.getMainHandStack().addEnchantment(enchantment(context, KitchenEnchants.HEAT_RETENTION), 2);
		KitchenTestHooks.ironWokHeatUp(player, 100);
		context.assertTrue(KitchenTestHooks.ironWokHeat(player) == IronWokConfig.MAX_HEAT
				+ 2 * IronWokConfig.RETENTION_HEAT, "deeper heat: " + KitchenTestHooks.ironWokHeat(player));
		craft(context, FryingPanMod.CAST_IRON_WOK, KitchenMaterials.CHROME_INGOT, Items.AIR,
				KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT, KitchenMaterials.KITCHEN_CORE, Items.IRON_INGOT,
				Items.AIR, Items.IRON_BLOCK, Items.AIR);
		context.complete();
	}

	private static PlayerEntity fridgeCook(TestContext context, double z) {
		PlayerEntity player = player(context, 3.5, z, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.REFRIGERATOR));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "fridgeswing", tickLimit = 80)
	public void fridgeDoorSmashHitsHarderWhenChilled(TestContext context) {
		floor(context);
		PlayerEntity player = fridgeCook(context, 0.8);
		HuskEntity target = dummy(context, 3.5F, 3.2F);
		HuskEntity far = dummy(context, 3.5F, 6.0F); // 문짝은 안 닿고 냉기 파동만 닿는다.
		double speed = target.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
		float[] dealt = new float[1];
		KitchenTestHooks.fridgeAttack(player);
		KitchenTestHooks.fridgeAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the swing needs a moment");
		context.assertTrue(FridgeItem.look(player.getMainHandStack()) == FridgeItem.AJAR, "door ajar");
		context.waitAndRun(FridgeConfig.HIT_DELAY + 1, () -> {
			dealt[0] = 300.0F - target.getHealth();
			context.assertTrue(dealt[0] > 9.0F && dealt[0] <= FridgeConfig.DAMAGE, "smash: " + dealt[0]);
			context.assertTrue(Math.abs(300.0F - far.getHealth() - FridgeConfig.WAVE_DAMAGE) < 0.01F,
					"cold wave: " + far.getHealth());
			context.assertTrue(target.getVelocity().z > 0.0, "knocked back: " + target.getVelocity());
			context.assertTrue(FridgeChill.stacks(target) == 1 && FridgeChill.stacks(far) == 1, "chilled");
			context.assertTrue(target.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) < speed * 0.93, "slowed");
		});
		context.waitAndRun(20, () -> {
			context.assertTrue(FridgeItem.look(player.getMainHandStack()) == FridgeItem.CLOSED, "closed again");
			KitchenTestHooks.fridgeChill(target, 3);
			target.setHealth(300.0F);
			KitchenTestHooks.fridgeAttack(player);
		});
		context.waitAndRun(20 + FridgeConfig.HIT_DELAY + 1, () -> {
			float combo = 300.0F - target.getHealth();
			float bonus = FridgeConfig.CHILL_DAMAGE * 4 + FridgeConfig.FROZEN_DAMAGE;
			context.assertTrue(combo >= dealt[0] + bonus - 0.01F, "combo: " + dealt[0] + " " + combo);
			context.assertTrue(FridgeChill.stacks(target) == 5, "stacks: " + FridgeChill.stacks(target));
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "fridgefreeze", tickLimit = 140)
	public void fullChillFreezesThenThaws(TestContext context) {
		floor(context);
		HuskEntity target = dummy(context, 3.5F, 3.2F);
		HuskEntity mild = dummy(context, 5.5F, 3.2F);
		double speed = mild.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
		KitchenTestHooks.fridgeChill(mild, 3);
		KitchenTestHooks.fridgeChill(target, FridgeConfig.MAX_CHILL);
		context.assertTrue(FridgeChill.isFrozen(target), "frozen");
		context.waitAndRun(25, () -> context.assertTrue(Stuns.isStunned(target), "cannot move"));
		context.waitAndRun(36, () -> {
			context.assertTrue(!FridgeChill.isFrozen(target), "thawed");
			context.assertTrue(FridgeChill.stacks(target) == FridgeConfig.CHILL_AFTER_FREEZE,
					"leftover: " + FridgeChill.stacks(target));
			KitchenTestHooks.fridgeChill(target, FridgeConfig.MAX_CHILL);
			context.assertTrue(!FridgeChill.isFrozen(target)
					&& FridgeChill.stacks(target) == FridgeConfig.MAX_CHILL - 1, "no chain freeze");
		});
		context.waitAndRun(100, () -> {
			KitchenTestHooks.fridgeChill(target, 1);
			context.assertTrue(FridgeChill.isFrozen(target), "freezes again later");
		});
		context.waitAndRun(FridgeConfig.CHILL_TICKS + 8, () -> {
			context.assertTrue(FridgeChill.stacks(mild) == 0, "melted");
			context.assertTrue(mild.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) == speed, "speed back");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "fridgeslowswing", tickLimit = 20)
	public void chillDelaysTheNextMobAttack(TestContext context) {
		floor(context);
		HuskEntity mob = dummy(context, 3.5F, 3.5F);
		class Probe extends MeleeAttackGoal {
			Probe(PathAwareEntity owner) {
				super(owner, 1.0, false);
			}

			int next() {
				resetCooldown();
				return getCooldown();
			}
		}
		Probe probe = new Probe(mob);
		int usual = probe.next();
		KitchenTestHooks.fridgeChill(mob, 4);
		int chilled = probe.next();
		int expected = usual + (int) Math.round(usual * FridgeConfig.CHILL_ATTACK_DELAY * 4);
		context.assertTrue(usual > 0 && chilled == expected, "attack delay: " + usual + " " + chilled);
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "fridgebreath", tickLimit = 60)
	public void fridgeBreathFreezesAConeNotTheTerrain(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = fridgeCook(context, 0.5);
		HuskEntity target = dummy(context, 3.5F, 4.5F);
		HuskEntity far = dummy(context, 3.5F, 7.4F);
		HuskEntity side = dummy(context, 6.8F, 2.0F);
		HuskEntity walled = dummy(context, 5.0F, 6.8F);
		for (int y = 2; y <= 4; y++) {
			context.setBlockState(4, y, 5, Blocks.STONE);
		}
		context.assertTrue(KitchenTestHooks.fridgeBreath(player), "breath");
		context.assertTrue(FridgeSkills.isBreathing(player), "breathing");
		context.assertTrue(FridgeItem.look(player.getMainHandStack()) == FridgeItem.HALF, "half open");
		context.assertTrue(!KitchenTestHooks.fridgeBreath(player), "busy");
		context.waitAndRun(6, () -> context.assertTrue(KitchenTestHooks.giantPins(world) > 0, "ice shards"));
		context.waitAndRun(FridgeConfig.BREATH_TICKS + 2, () -> {
			float all = FridgeConfig.BREATH_DAMAGE * 4;
			context.assertTrue(Math.abs(300.0F - target.getHealth() - all) < 0.01F, "four pulses: " + target.getHealth());
			context.assertTrue(far.getHealth() < 300.0F, "long reach");
			context.assertTrue(side.getHealth() == 300.0F, "only the cone");
			context.assertTrue(walled.getHealth() == 300.0F, "walls block");
			context.assertTrue(FridgeChill.stacks(target) == 4, "stacks: " + FridgeChill.stacks(target));
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "slowness");
			context.assertTrue(!FridgeSkills.isBreathing(player), "over");
			context.assertTrue(FridgeItem.look(player.getMainHandStack()) == FridgeItem.CLOSED, "closed");
			context.assertTrue(!KitchenTestHooks.fridgeBreath(player), "cooldown");
		});
		context.waitAndRun(FridgeConfig.BREATH_TICKS + 16, () -> {
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "shards gone");
			context.expectBlock(Blocks.STONE, 4, 3, 5);
			context.expectBlock(Blocks.STONE, 3, 1, 4);
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "fridgesnap", tickLimit = 80)
	public void coldSnapFreezesEveryoneAround(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = fridgeCook(context, 3.5);
		HuskEntity front = dummy(context, 3.5F, 6.5F);
		HuskEntity behind = dummy(context, 3.5F, 0.8F);
		HuskEntity side = dummy(context, 6.5F, 3.5F);
		KitchenTestHooks.fridgeSnap(player);
		context.assertTrue(ColdSnap.isActive(player), "casting");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.REFRIGERATOR) > 0, "cooldown");
		context.assertTrue(!KitchenTestHooks.fridgeBreath(player), "busy");
		context.waitAndRun(FridgeConfig.SNAP_OPEN_TICK + 1, () -> context.assertTrue(
				FridgeItem.look(player.getMainHandStack()) == FridgeItem.WIDE, "wide open"));
		context.waitAndRun(FridgeConfig.SNAP_TICK - 3, () -> context.assertTrue(front.getHealth() == 300.0F,
				"still charging"));
		context.waitAndRun(FridgeConfig.SNAP_TICK + 2, () -> {
			for (HuskEntity target : List.of(front, behind, side)) {
				context.assertTrue(300.0F - target.getHealth() >= 19.0F, "blast: " + target.getHealth());
				context.assertTrue(FridgeChill.isFrozen(target), "frozen");
				context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "slowness");
			}
			context.assertTrue(front.getVelocity().z > 0.4 && behind.getVelocity().z < -0.4
					&& side.getVelocity().x > 0.4, "pushed outward");
			context.assertTrue(player.hasStatusEffect(StatusEffects.RESISTANCE), "guarded");
			context.assertTrue(KitchenTestHooks.giantPins(world) > 0, "ice spikes");
		});
		context.waitAndRun(FridgeConfig.SNAP_TICK + FridgeConfig.SNAP_FREEZE_DELAY + 22, () -> context.assertTrue(
				Stuns.isStunned(front), "held in place"));
		context.waitAndRun(FridgeConfig.SNAP_END + 6, () -> {
			context.assertTrue(!ColdSnap.isActive(player), "over");
			context.assertTrue(FridgeItem.look(player.getMainHandStack()) == FridgeItem.CLOSED, "closed");
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "spikes removed");
			context.expectBlock(Blocks.STONE, 3, 1, 6);
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "fridgecancel", tickLimit = 40)
	public void coldSnapStopsWhenPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = fridgeCook(context, 0.5);
		ItemStack stack = player.getMainHandStack();
		HuskEntity target = dummy(context, 3.5F, 3.5F);
		KitchenTestHooks.fridgeSnap(player);
		context.waitAndRun(7, () -> player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY));
		context.waitAndRun(FridgeConfig.SNAP_TICK + 3, () -> {
			context.assertTrue(!ColdSnap.isActive(player), "stopped");
			context.assertTrue(target.getHealth() == 300.0F, "no blast");
			context.assertTrue(FridgeItem.look(stack) == FridgeItem.CLOSED, "closed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "fridgeextras", tickLimit = 40)
	public void fridgeHasEnchantsAndRecipe(TestContext context) {
		floor(context);
		ItemStack fridge = new ItemStack(FryingPanMod.REFRIGERATOR);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.DEEP_FREEZE, KitchenEnchants.COLD_CORE,
				KitchenEnchants.WIDE_DOOR, KitchenEnchants.ENERGY_SAVER)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(fridge)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.CAST_IRON_WOK)),
					"fridge only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(fridge), "sharpness");
		craft(context, FryingPanMod.REFRIGERATOR, KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT,
				KitchenMaterials.CHROME_INGOT, Items.SNOW_BLOCK, KitchenMaterials.KITCHEN_CORE, Items.SNOW_BLOCK,
				KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT, KitchenMaterials.CHROME_INGOT);
		PlayerEntity player = fridgeCook(context, 0.5);
		player.getMainHandStack().addEnchantment(enchantment(context, KitchenEnchants.COLD_CORE), 3);
		HuskEntity target = dummy(context, 3.5F, 4.0F);
		KitchenTestHooks.fridgeBreath(player);
		context.waitAndRun(FridgeConfig.BREATH_TICKS + 2, () -> {
			float all = (FridgeConfig.BREATH_DAMAGE + 3 * FridgeConfig.CORE_DAMAGE) * 4;
			context.assertTrue(Math.abs(300.0F - target.getHealth() - all) < 0.01F, "colder: " + target.getHealth());
			context.complete();
		});
	}

	private static PlayerEntity hexer(TestContext context, double x, double z, float yaw) {
		PlayerEntity player = player(context, x, z, yaw);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.HEX_DOLL));
		return player;
	}

	private static void turn(PlayerEntity player, float yaw) {
		player.setYaw(yaw);
		player.setHeadYaw(yaw);
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hexstrike", tickLimit = 60)
	public void hexCurseSpreadsThroughTheCrowd(TestContext context) {
		floor(context);
		PlayerEntity player = hexer(context, 3.5, 0.8, 0.0F);
		HuskEntity target = dummy(context, 3.5F, 4.0F);
		float[][] spots = { { 2.0F, 4.6F }, { 5.0F, 4.6F }, { 1.8F, 3.2F }, { 5.2F, 3.2F }, { 1.8F, 6.0F },
				{ 3.5F, 5.8F }, { 5.2F, 6.0F }, { 3.5F, 7.3F }, { 0.7F, 7.3F }, { 6.5F, 7.3F } };
		List<HuskEntity> crowd = new java.util.ArrayList<>();
		for (float[] spot : spots) {
			crowd.add(dummy(context, spot[0], spot[1]));
		}
		CowEntity cow = cow(context, 6.6F, 4.0F);
		float cowHealth = cow.getHealth();
		KitchenTestHooks.hexAttack(player);
		KitchenTestHooks.hexAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(target.getHealth() == 300.0F, "the curse needs a moment");
		context.waitAndRun(HexDollConfig.HIT_DELAY + 1, () -> {
			float dealt = 300.0F - target.getHealth();
			context.assertTrue(dealt > HexDollConfig.STRIKE_DAMAGE * 0.8F && dealt <= HexDollConfig.STRIKE_DAMAGE,
					"strike: " + dealt);
			context.assertTrue(HexSkills.bound(player) == target, "bound to the aimed one");
			context.assertTrue(HexSkills.stacks(player) == 1, "one stack: " + HexSkills.stacks(player));
			float share = HexDollConfig.STRIKE_DAMAGE * HexDollConfig.LINK_RATIO;
			List<HuskEntity> shared = crowd.stream().filter(husk -> husk.getHealth() < 300.0F).toList();
			context.assertTrue(shared.size() == HexDollConfig.LINKS, "spreads to the crowd: " + shared.size());
			context.assertTrue(shared.stream()
					.allMatch(husk -> Math.abs(300.0F - husk.getHealth() - share) < 0.01F), "each takes a share");
			context.assertTrue(cow.getHealth() == cowHealth, "livestock is left alone");
		});
		context.waitAndRun(30, () -> context.assertTrue(KitchenTestHooks.hexResonate(player), "resonates"));
		context.waitAndRun(30 + HexDollConfig.RESONANCE_DELAY + 1, () -> {
			float burst = (HexDollConfig.RESONANCE_DAMAGE + HexDollConfig.RESONANCE_PER_STACK)
					* HexDollConfig.RESONANCE_SPLASH;
			float share = HexDollConfig.STRIKE_DAMAGE * HexDollConfig.LINK_RATIO;
			long hit = crowd.stream()
					.filter(husk -> Math.abs(300.0F - husk.getHealth() - share - burst) < 0.01F).count();
			context.assertTrue(hit == HexDollConfig.LINKS, "resonance bursts the crowd: " + hit);
			context.assertTrue(cow.getHealth() == cowHealth, "livestock is still left alone");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hexpins", tickLimit = 120)
	public void hexPinsCurseEachBodyPart(TestContext context) {
		floor(context);
		PlayerEntity player = hexer(context, 3.5, 0.8, 0.0F);
		ItemStack doll = player.getMainHandStack();
		HuskEntity target = dummy(context, 3.5F, 4.0F);
		HuskEntity near = dummy(context, 5.2F, 4.4F);
		HuskEntity victim = dummy(context, 0.8F, 7.2F);
		double speed = target.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
		double power = target.getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
		KitchenTestHooks.hexSkill(player, HexSkills.EYE);
		context.assertTrue(HexSkills.pins(player) == 0, "the tack is still in the hand");
		context.waitAndRun(HexDollConfig.PIN_DELAY + 1, () -> {
			context.assertTrue(HexCurse.isBlinded(target) && HexCurse.isBlinded(near), "blinded, the neighbour too");
			context.assertTrue(target.hasStatusEffect(StatusEffects.BLINDNESS), "blindness");
			context.assertTrue(Stuns.isStunned(target), "staggered");
			context.assertTrue(HexSkills.pins(player) == 1 && HexDollItem.pins(doll) == 1, "pin shows on the doll");
			context.assertTrue(HexSkills.cooldown(player, HexSkills.EYE) > 0, "eye cooldown");
		});
		context.waitAndRun(20, () -> {
			ServerWorld world = context.getWorld();
			context.assertTrue(!victim.damage(world, world.getDamageSources().mobAttack(target), 4.0F), "blind miss");
			context.assertTrue(victim.damage(world, world.getDamageSources().mobAttack(target), 4.0F), "then a hit");
			KitchenTestHooks.hexSkill(player, HexSkills.LEGS);
		});
		context.waitAndRun(28, () -> {
			context.assertTrue(target.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) < speed * 0.2, "rooted");
			context.assertTrue(near.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) < speed, "neighbour slowed");
		});
		context.waitAndRun(34, () -> KitchenTestHooks.hexSkill(player, HexSkills.THROAT));
		context.waitAndRun(42, () -> {
			context.assertTrue(HexCurse.isChoked(target), "choked");
			context.assertTrue(target.getAttributeValue(EntityAttributes.ATTACK_DAMAGE) < power * 0.7, "weaker");
		});
		float[] health = new float[1];
		context.waitAndRun(48, () -> KitchenTestHooks.hexSkill(player, HexSkills.HEART));
		context.waitAndRun(56, () -> {
			context.assertTrue(HexCurse.amplify(target) > 1.0F, "takes more damage");
			context.assertTrue(HexSkills.pins(player) == 15, "four pins: " + HexSkills.pins(player));
			context.assertTrue(HexSkills.stacks(player) == 4, "four stacks: " + HexSkills.stacks(player));
			health[0] = target.getHealth();
		});
		context.waitAndRun(80, () -> {
			context.assertTrue(health[0] - target.getHealth() >= 2.4F, "heart bleeds: " + (health[0] - target.getHealth()));
			context.assertTrue(target.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) > speed * 0.2, "root wore off");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hexresonance", tickLimit = 60)
	public void hexResonanceSpendsStacksAndKeepsPins(TestContext context) {
		floor(context);
		PlayerEntity player = hexer(context, 3.5, 0.8, 0.0F);
		HuskEntity target = dummy(context, 3.5F, 4.0F);
		float[] health = new float[1];
		KitchenTestHooks.hexSkill(player, HexSkills.EYE);
		context.waitAndRun(12, () -> KitchenTestHooks.hexAttack(player));
		context.waitAndRun(22, () -> {
			context.assertTrue(HexSkills.stacks(player) == 2, "stacks: " + HexSkills.stacks(player));
			health[0] = target.getHealth();
			context.assertTrue(KitchenTestHooks.hexResonate(player), "resonates");
		});
		context.waitAndRun(22 + HexDollConfig.RESONANCE_DELAY + 1, () -> {
			float expected = HexDollConfig.RESONANCE_DAMAGE + 2 * HexDollConfig.RESONANCE_PER_STACK
					+ HexDollConfig.RESONANCE_PER_PIN;
			float dealt = health[0] - target.getHealth();
			context.assertTrue(Math.abs(dealt - expected) < 0.01F, "resonance: " + dealt);
			context.assertTrue(HexSkills.stacks(player) == 0 && HexSkills.pins(player) == 1, "stacks spent");
			context.assertTrue(target.hasStatusEffect(StatusEffects.WEAKNESS), "weakened");
			context.assertTrue(!target.hasStatusEffect(StatusEffects.WITHER), "too little to wither");
			context.assertTrue(!KitchenTestHooks.hexResonate(player), "on cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hextune", tickLimit = 60)
	public void hexTuningMovesTheBondOrPullsThePins(TestContext context) {
		floor(context);
		PlayerEntity player = hexer(context, 3.5, 0.8, 23.0F);
		HuskEntity first = dummy(context, 1.5F, 5.5F);
		HuskEntity second = dummy(context, 6.8F, 2.5F);
		KitchenTestHooks.hexSkill(player, HexSkills.LEGS);
		context.waitAndRun(12, () -> {
			context.assertTrue(HexSkills.bound(player) == first, "first bound");
			turn(player, -63.0F);
			KitchenTestHooks.hexSkill(player, HexSkills.TUNE);
			context.assertTrue(HexSkills.bound(player) == second, "moved to the second");
			context.assertTrue(HexCurse.remaining(first, HexSkills.LEGS) == 0
					&& HexCurse.remaining(second, HexSkills.LEGS) > 0, "curse moved");
			context.assertTrue(HexCurse.remaining(second, HexSkills.LEGS)
					> (HexDollConfig.ROOT_TICKS + HexDollConfig.SLOW_TICKS) * HexDollConfig.LINK_DURATION,
					"the full curse, not just the spread one");
			context.assertTrue(HexSkills.pins(player) == 4 && HexSkills.stacks(player) == 1, "pins and stacks kept");
		});
		PlayerEntity other = hexer(context, 3.5, 0.8, 23.0F);
		context.waitAndRun(16, () -> KitchenTestHooks.hexSkill(other, HexSkills.HEART));
		context.waitAndRun(30, () -> {
			int before = HexSkills.cooldown(other, HexSkills.HEART);
			KitchenTestHooks.hexSkill(other, HexSkills.TUNE);
			context.assertTrue(HexSkills.pins(other) == 0, "pulled out");
			context.assertTrue(HexSkills.stacks(other) == 1 + HexDollConfig.RETRIEVE_STACKS, "harvested");
			context.assertTrue(HexCurse.amplify(first) == 1.0F, "curse gone with the pin");
			context.assertTrue(HexSkills.cooldown(other, HexSkills.HEART)
					== before - HexDollConfig.RETRIEVE_REFUND, "cooldown refunded");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hexgaze", tickLimit = 80)
	public void hexGazeSwitchesOnlyAfterAWhile(TestContext context) {
		floor(context);
		PlayerEntity player = hexer(context, 3.5, 0.8, 23.0F);
		HuskEntity first = dummy(context, 1.5F, 5.5F);
		HuskEntity second = dummy(context, 6.8F, 2.5F);
		KitchenTestHooks.hexWatch(player);
		context.assertTrue(HexSkills.bound(player) == first, "bound at a glance");
		turn(player, -63.0F);
		KitchenTestHooks.hexWatch(player);
		context.assertTrue(HexSkills.bound(player) == first, "a glance does not switch");
		context.waitAndRun(HexDollConfig.SWITCH_TICKS + 2, () -> {
			KitchenTestHooks.hexWatch(player);
			context.assertTrue(HexSkills.bound(player) == second, "a long look switches");
			second.discard();
		});
		context.waitAndRun(HexDollConfig.SWITCH_TICKS + 6, () -> {
			context.assertTrue(HexSkills.bound(player) == null, "bond ends with the target");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hexfinish", tickLimit = 130)
	public void hexUnleashingDetonatesEveryCurse(TestContext context) {
		floor(context);
		PlayerEntity player = hexer(context, 3.5, 0.8, 0.0F);
		ItemStack doll = player.getMainHandStack();
		HuskEntity target = dummy(context, 3.5F, 4.0F);
		HuskEntity near = dummy(context, 5.6F, 5.0F);
		CowEntity cow = cow(context, 1.2F, 4.0F);
		float cowHealth = cow.getHealth();
		float[] health = new float[2];
		KitchenTestHooks.hexSkill(player, HexSkills.HEART);
		context.waitAndRun(12, () -> {
			health[0] = target.getHealth();
			health[1] = near.getHealth();
			KitchenTestHooks.hexFinish(player);
			context.assertTrue(HexFinisher.isActive(player), "ritual begins");
			context.assertTrue(HexDollItem.mood(doll) == HexDollItem.UNLEASHED, "doll awakens");
			context.assertTrue(player.hasStatusEffect(StatusEffects.RESISTANCE), "guarded");
			KitchenTestHooks.hexAttack(player); // 의식 중에는 다른 행동을 못 한다.
		});
		context.waitAndRun(12 + HexDollConfig.FINISH_WINDUP + 2, () -> context.assertTrue(
				HexSkills.pins(player) == 0 && HexSkills.stacks(player) == 0, "pins offered up"));
		// 기절은 띄운 대상이 내려앉은 뒤(길어도 1초 안)에 걸리므로 그 뒤에 확인한다.
		context.waitAndRun(12 + HexDollConfig.FINISH_BLAST + 27, () -> {
			float total = HexDollConfig.FINISH_PULSES * (HexDollConfig.PULSE_DAMAGE + HexDollConfig.PULSE_PER_PIN
					+ HexDollConfig.PULSE_PER_STACK) + HexDollConfig.BLAST_DAMAGE + HexDollConfig.BLAST_PER_PIN
					+ HexDollConfig.BLAST_PER_STACK;
			context.assertTrue(health[0] - target.getHealth() >= total - 0.1F, "target: " + (health[0] - target.getHealth()));
			context.assertTrue(health[1] - near.getHealth() >= total * HexDollConfig.PULSE_SPLASH - 0.1F,
					"splash: " + (health[1] - near.getHealth()));
			context.assertTrue(cow.getHealth() == cowHealth, "livestock is left alone");
			context.assertTrue(Stuns.isStunned(target) && Stuns.isStunned(near), "the whole crowd is stunned");
			context.assertTrue(!HexFinisher.isActive(player), "over");
			context.assertTrue(HexDollItem.mood(doll) == HexDollItem.CALM, "calm again");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hexbreak", tickLimit = 90)
	public void hexRitualBreaksWhenTheDollIsPutAway(TestContext context) {
		floor(context);
		PlayerEntity player = hexer(context, 3.5, 0.8, 0.0F);
		HuskEntity target = dummy(context, 3.5F, 4.0F);
		KitchenTestHooks.hexFinish(player);
		context.waitAndRun(5, () -> player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY));
		context.waitAndRun(HexDollConfig.FINISH_BLAST + 5, () -> {
			context.assertTrue(target.getHealth() == 300.0F, "nothing burst");
			context.assertTrue(!HexFinisher.isActive(player), "cancelled");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "hexcraft")
	public void cursedWheatAndTheLegendaryRecipe(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		context.setBlockState(3, 2, 3, Blocks.SOUL_CAMPFIRE);
		context.setBlockState(3, 3, 3,
				Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL, 3));
		BlockPos pos = context.getAbsolutePos(new BlockPos(3, 3, 3));
		ItemEntity hay = soak(world, pos, new ItemStack(Items.HAY_BLOCK, 2));
		context.assertTrue(!KitchenTestHooks.hexBrew(world, pos), "needs the eye too");
		ItemEntity eye = soak(world, pos, new ItemStack(Items.FERMENTED_SPIDER_EYE));
		context.assertTrue(KitchenTestHooks.hexBrew(world, pos), "brewed");
		context.assertTrue(hay.getStack().getCount() == 1 && eye.isRemoved(), "one of each used");
		context.assertTrue(world.getBlockState(pos).get(LeveledCauldronBlock.LEVEL) == 2, "water used");
		List<ItemEntity> wheat = world.getEntitiesByClass(ItemEntity.class, new Box(pos).expand(2.0),
				entity -> entity.getStack().isOf(KitchenMaterials.CURSED_WHEAT));
		context.assertTrue(wheat.size() == 1, "cursed wheat: " + wheat.size());
		wheat.forEach(ItemEntity::discard);
		hay.discard();
		context.assertTrue(HexRitual.isNight(18000L) && HexRitual.isNight(24000L + 13000L)
				&& !HexRitual.isNight(1000L), "only at night");
		craft(context, KitchenMaterials.BLACK_IRON_TACK, Items.NETHERITE_SCRAP, KitchenMaterials.CHROME_INGOT,
				Items.IRON_INGOT, Items.AIR, Items.AIR, Items.AIR, Items.AIR, Items.AIR, Items.AIR);
		craft(context, FryingPanMod.HEX_DOLL, KitchenMaterials.WITCH_THREAD, KitchenMaterials.MAD_CHEF_CORE,
				KitchenMaterials.WITCH_THREAD, KitchenMaterials.CURSED_WHEAT, KitchenMaterials.KITCHEN_CORE,
				KitchenMaterials.CURSED_WHEAT, KitchenMaterials.BLACK_IRON_TACK, KitchenMaterials.CURSED_WHEAT,
				KitchenMaterials.BLACK_IRON_TACK);
		ItemStack doll = new ItemStack(FryingPanMod.HEX_DOLL);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.DEEP_GRUDGE, KitchenEnchants.LONG_CURSE,
				KitchenEnchants.SOUL_LINK, KitchenEnchants.BLACK_RITUAL)) {
			context.assertTrue(enchantment(context, key).value().isAcceptableItem(doll), "enchantment: " + key);
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(doll), "sharpness");
		context.assertTrue(KitchenWeapons.isWeapon(doll), "kitchen weapon rules apply");
		context.complete();
	}

	private static ItemEntity soak(ServerWorld world, BlockPos pos, ItemStack stack) {
		ItemEntity item = new ItemEntity(world, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, stack, 0.0, 0.0,
				0.0);
		item.setNoGravity(true);
		world.spawnEntity(item);
		return item;
	}

	private static PlayerEntity knifeCook(TestContext context) {
		PlayerEntity player = player(context, 3.5, 0.8, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.KNIFE_BLOCK));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "knifethrow", tickLimit = 60)
	public void knifeThrowUsesAKnifeAndBuildsChain(TestContext context) {
		floor(context);
		PlayerEntity player = knifeCook(context);
		ItemStack stack = player.getMainHandStack();
		HuskEntity target = dummy(context, 3.5F, 5.8F);
		target.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20.0);
		KitchenTestHooks.knifeAttack(player);
		KitchenTestHooks.knifeAttack(player); // 간격이 안 지나 무시된다.
		context.assertTrue(KnifeSkills.knives(player) == KnifeConfig.SLOTS - 1, "one knife used");
		context.assertTrue(KnifeBlockItem.shownHandles(stack) == KnifeConfig.SLOTS - 1, "one handle gone");
		context.assertTrue(KnifeSkills.throwInterval(0) == 10 && KnifeSkills.throwInterval(KnifeConfig.CHAIN_MAX) == 6,
				"chain speeds up throws");
		context.waitAndRun(8, () -> {
			context.assertTrue(300.0F - target.getHealth() >= KnifeConfig.THROW_PIERCE, "pierced: " + target.getHealth());
			context.assertTrue(KnifeSkills.chain(player) == 1, "chain: " + KnifeSkills.chain(player));
			context.assertTrue(CleaverBleed.stacks(target) == 1, "bleeding");
		});
		context.waitAndRun(12, () -> KitchenTestHooks.knifeAttack(player));
		context.waitAndRun(14, () -> context.assertTrue(KnifeSkills.knives(player) == KnifeConfig.SLOTS - 2, "two used"));
		context.waitAndRun(20, () -> {
			context.assertTrue(KnifeSkills.chain(player) == 2, "chain: " + KnifeSkills.chain(player));
			context.assertTrue(KnifeSkills.knives(player) == KnifeConfig.SLOTS - 1, "one restocked");
		});
		context.waitAndRun(45, () -> {
			context.assertTrue(KnifeSkills.knives(player) == KnifeConfig.SLOTS, "full again");
			context.assertTrue(KnifeBlockItem.shownHandles(stack) == KnifeBlockItem.HANDLES, "all handles back");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "knifebash", tickLimit = 40)
	public void knifeBashHitsUpCloseAndRestocks(TestContext context) {
		floor(context);
		PlayerEntity player = knifeCook(context);
		HuskEntity target = dummy(context, 3.5F, 2.2F);
		player.setYaw(180.0F);
		player.setHeadYaw(180.0F);
		context.assertTrue(KitchenTestHooks.knifeFan(player), "fan into the air");
		context.assertTrue(KnifeSkills.knives(player) == KnifeConfig.SLOTS - KnifeConfig.FAN_KNIVES, "five used");
		context.assertTrue(target.getHealth() == 300.0F, "behind the cook");
		context.waitAndRun(8, () -> {
			player.setYaw(0.0F);
			player.setHeadYaw(0.0F);
			int before = KnifeSkills.knives(player);
			KitchenTestHooks.knifeAttack(player);
			context.assertTrue(target.getHealth() < 300.0F, "bashed at once");
			context.assertTrue(KnifeSkills.knives(player) == before + KnifeConfig.BASH_RESTOCK,
					"restocked: " + KnifeSkills.knives(player));
			context.assertTrue(KnifeSkills.chain(player) == 0, "no chain from a bash");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "knifefan", tickLimit = 40)
	public void knifeFanSpreadsAndCapsPerTarget(TestContext context) {
		floor(context);
		PlayerEntity player = knifeCook(context);
		HuskEntity front = dummy(context, 3.5F, 3.6F);
		HuskEntity left = dummy(context, 5.5F, 5.35F);
		HuskEntity right = dummy(context, 1.5F, 5.35F);
		context.assertTrue(KitchenTestHooks.knifeFan(player), "fan");
		context.assertTrue(!KitchenTestHooks.knifeFan(player), "cooldown");
		context.assertTrue(KnifeSkills.knives(player) == KnifeConfig.SLOTS - KnifeConfig.FAN_KNIVES, "five used");
		context.waitAndRun(10, () -> {
			context.assertTrue(front.getHealth() < 300.0F, "front");
			context.assertTrue(left.getHealth() < 300.0F && right.getHealth() < 300.0F, "both sides");
			context.assertTrue(KnifeSkills.chain(player) == KnifeConfig.FAN_PER_TARGET + 2,
					"two knives at most on one target: " + KnifeSkills.chain(player));
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "kniferain", tickLimit = 120)
	public void knifeRainPoursDownAndRoofsProtect(TestContext context) {
		floor(context);
		PlayerEntity player = knifeCook(context);
		HuskEntity target = dummy(context, 3.5F, 4.5F);
		HuskEntity roofed = dummy(context, 1.5F, 4.5F);
		context.setBlockState(1, 5, 4, Blocks.STONE);
		HuskEntity far = dummy(context, 7.5F, 0.5F);
		KitchenTestHooks.knifeRain(player);
		context.assertTrue(KitchenTestHooks.knifeRainCenter(player) != null, "raining");
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.KNIFE_BLOCK) > 0, "cooldown");
		context.waitAndRun(14, () -> {
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) >= KnifeConfig.RAIN_KNIVES,
					"knives in the sky: " + KitchenTestHooks.giantPins(context.getWorld()));
			context.assertTrue(target.getHealth() == 300.0F, "not falling yet");
		});
		context.waitAndRun(26, () -> {
			context.assertTrue(target.getHealth() < 300.0F, "first wave");
			context.assertTrue(target.hasStatusEffect(StatusEffects.SLOWNESS), "slowed");
		});
		context.waitAndRun(100, () -> {
			float dealt = 300.0F - target.getHealth();
			context.assertTrue(dealt >= KnifeConfig.RAIN_PIERCE * KnifeConfig.RAIN_HITS - 0.01F, "every wave: " + dealt);
			context.assertTrue(roofed.getHealth() == 300.0F, "under a roof");
			context.assertTrue(far.getHealth() == 300.0F, "out of range");
			context.assertTrue(KitchenTestHooks.knifeRainCenter(player) == null, "over");
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 0, "knives cleared");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "knifeextras", tickLimit = 20)
	public void knifeBlockHasEnchantsAndRecipe(TestContext context) {
		ItemStack block = new ItemStack(FryingPanMod.KNIFE_BLOCK);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.HONED_EDGE, KitchenEnchants.WIDE_SHEATH,
				KitchenEnchants.SWIFT_RESTOCK, KitchenEnchants.BLADE_STORM)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(block)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.PIZZA_CUTTER)), "block only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(block), "sharpness");
		PlayerEntity player = knifeCook(context);
		player.getMainHandStack().addEnchantment(enchantment(context, KitchenEnchants.WIDE_SHEATH), 2);
		context.assertTrue(KnifeSkills.knives(player) == KnifeConfig.SLOTS + 2 * KnifeConfig.EXTRA_SLOTS,
				"wide sheath: " + KnifeSkills.knives(player));
		craft(context, FryingPanMod.KNIFE_BLOCK, KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT,
				KitchenMaterials.CHROME_INGOT, Items.OAK_LOG, KitchenMaterials.KITCHEN_CORE, Items.SPRUCE_LOG,
				Items.OAK_LOG, Items.OAK_LOG, Items.OAK_LOG);
		context.complete();
	}

	private static PlayerEntity wokCook(TestContext context, double z) {
		PlayerEntity player = player(context, 3.5, z, 0.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.WOK_BURNER));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "woksmash", tickLimit = 60)
	public void wokSmashBurnsAndDetonatesMarks(TestContext context) {
		floor(context);
		PlayerEntity player = wokCook(context, 1.5);
		HuskEntity target = dummy(context, 3.5F, 3.5F);
		float[] dealt = new float[2];
		float[] before = new float[1];
		KitchenTestHooks.wokSmash(player);
		context.assertTrue(target.getHealth() == 300.0F, "the head needs a moment");
		context.assertTrue(ModelFlag.isSet(player.getMainHandStack()), "lit while swinging");
		context.waitAndRun(WokConfig.SMASH_DELAY + 1, () -> {
			dealt[0] = 300.0F - target.getHealth();
			context.assertTrue(dealt[0] >= 10.0F, "head and flame: " + dealt[0]);
			context.assertTrue(WokHeat.marks(target) == 1, "marked: " + WokHeat.marks(target));
			context.assertTrue(target.getVelocity().z > 0.0, "knocked back: " + target.getVelocity());
			context.assertTrue(target.isOnFire(), "burning");
		});
		context.waitAndRun(WokConfig.SMASH_DELAY + 3, () -> {
			KitchenTestHooks.wokSmash(player); // 간격이 안 지나 무시된다.
		});
		context.waitAndRun(20, () -> {
			context.assertTrue(WokHeat.marks(target) == 1, "too soon to swing again");
			context.assertTrue(!ModelFlag.isSet(player.getMainHandStack()), "flame out");
			before[0] = target.getHealth();
			KitchenTestHooks.wokSmash(player);
		});
		context.waitAndRun(20 + WokConfig.SMASH_DELAY + 1, () -> {
			dealt[1] = before[0] - target.getHealth();
			context.assertTrue(dealt[1] >= dealt[0] + WokConfig.SMASH_MARK_BONUS - 0.1F,
					"marked foes take more: " + dealt[0] + " / " + dealt[1]);
			context.assertTrue(WokHeat.marks(target) == 2, "two marks");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wokspray", tickLimit = 80)
	public void wokSprayStacksHeatUntilItBursts(TestContext context) {
		floor(context);
		PlayerEntity player = wokCook(context, 0.5);
		HuskEntity target = dummy(context, 3.5F, 4.5F);
		target.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20.0);
		HuskEntity beside = dummy(context, 6.2F, 4.5F); // 불기둥 밖, 폭발 안
		HuskEntity hidden = dummy(context, 3.5F, 7.3F);
		for (int x = 2; x <= 4; x++) {
			for (int y = 2; y <= 4; y++) {
				context.setBlockState(x, y, 6, Blocks.STONE);
			}
		}
		context.assertTrue(KitchenTestHooks.wokSpray(player, 0), "ignition");
		context.assertTrue(target.getHealth() == 300.0F, "not lit yet");
		context.assertTrue(KitchenTestHooks.wokSpray(player, WokConfig.IGNITE_TICKS), "firing");
		context.assertTrue(target.getHealth() < 300.0F && target.isOnFire(), "burned: " + target.getHealth());
		context.assertTrue(WokHeat.marks(target) == 1, "one mark");
		context.assertTrue(target.getAttributeValue(EntityAttributes.ARMOR) < 19.0, "armor softened");
		for (int i = 1; i < WokConfig.MAX_MARKS; i++) {
			int elapsed = WokConfig.IGNITE_TICKS + WokConfig.SPRAY_INTERVAL * i;
			context.waitAndRun(i * 2, () -> KitchenTestHooks.wokSpray(player, elapsed));
		}
		context.waitAndRun(WokConfig.MAX_MARKS * 2 + 2, () -> {
			context.assertTrue(WokHeat.marks(target) == 0, "burst: " + WokHeat.marks(target));
			context.assertTrue(target.getAttributeValue(EntityAttributes.ARMOR) == 20.0, "armor back");
			context.assertTrue(300.0F - beside.getHealth() >= 4.0F, "splash: " + beside.getHealth());
			context.assertTrue(hidden.getHealth() == 300.0F, "behind a wall: " + hidden.getHealth());
			KitchenTestHooks.wokSpray(player, WokConfig.IGNITE_TICKS);
			context.assertTrue(WokHeat.marks(target) == 0, "cooling off");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wokmark", tickLimit = 160)
	public void wokHeatMarkBurnsThenFades(TestContext context) {
		floor(context);
		PlayerEntity player = wokCook(context, 0.5);
		HuskEntity target = dummy(context, 3.5F, 4.5F);
		float[] after = new float[1];
		KitchenTestHooks.wokSpray(player, WokConfig.IGNITE_TICKS);
		target.extinguish(); // 불붙은 피해와 섞이지 않게
		after[0] = target.getHealth();
		context.waitAndRun(WokConfig.MARK_BURN_INTERVAL + 5, () -> context.assertTrue(
				target.getHealth() < after[0], "the mark burns: " + target.getHealth()));
		context.waitAndRun(WokConfig.MARK_TICKS + 5, () -> {
			context.assertTrue(WokHeat.marks(target) == 0, "faded");
			context.assertTrue(target.getAttributeValue(EntityAttributes.ARMOR) == 2.0,
					"armor back: " + target.getAttributeValue(EntityAttributes.ARMOR));
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wokstorm", tickLimit = 110)
	public void wokStormLiftsBurnsAndBlastsAway(TestContext context) {
		floor(context);
		PlayerEntity player = wokCook(context, 0.5);
		HuskEntity target = dummy(context, 3.5F, 5.5F);
		HuskEntity far = dummy(context, 0.5F, 0.5F);
		KitchenTestHooks.wokStorm(player);
		Vec3d center = KitchenTestHooks.wokStormCenter(player);
		context.assertTrue(center != null, "spinning");
		Vec3d expected = context.getAbsolute(new Vec3d(3.5, 2.0, 7.5));
		context.assertTrue(center.distanceTo(expected) < 0.2, "on the ground ahead: " + center);
		context.assertTrue(SkillCooldowns.remaining(player, FryingPanMod.WOK_BURNER) > 0, "cooldown");
		context.waitAndRun(4, () -> {
			context.assertTrue(target.getVelocity().y > 0.1, "lifted: " + target.getVelocity());
			context.assertTrue(target.getVelocity().horizontalLength() > 0.1, "spun: " + target.getVelocity());
			player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY); // 손에서 놓아도 계속 돈다.
		});
		context.waitAndRun(WokConfig.STORM_TICKS - 5, () -> {
			context.assertTrue(300.0F - target.getHealth() >= 18.0F, "burning: " + target.getHealth());
			context.assertTrue(KitchenTestHooks.wokStormCenter(player) != null, "still spinning");
		});
		context.waitAndRun(WokConfig.STORM_TICKS + 1, () -> {
			context.assertTrue(KitchenTestHooks.wokStormCenter(player) == null, "over");
			context.assertTrue(300.0F - target.getHealth() >= 30.0F, "blast: " + target.getHealth());
			context.assertTrue(target.getVelocity().z < -0.8, "thrown outward: " + target.getVelocity());
			context.assertTrue(far.getHealth() == 300.0F, "out of range");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "wokextras", tickLimit = 20)
	public void wokBurnerHasEnchantsAndRecipe(TestContext context) {
		ItemStack burner = new ItemStack(FryingPanMod.WOK_BURNER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.WOK_HEI, KitchenEnchants.BLUE_FLAME,
				KitchenEnchants.PRESSURE_VALVE, KitchenEnchants.STORM_MASTER)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(burner)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.KNIFE_BLOCK)), "burner only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.SHARPNESS).value().isAcceptableItem(burner), "sharpness");
		context.assertTrue(WokSkills.smashInterval(burner) == WokConfig.SMASH_INTERVAL, "interval");
		burner.addEnchantment(enchantment(context, KitchenEnchants.PRESSURE_VALVE), 3);
		context.assertTrue(WokSkills.smashInterval(burner) == WokConfig.SMASH_INTERVAL - 3, "pressure valve");
		craft(context, FryingPanMod.WOK_BURNER, KitchenMaterials.CHROME_INGOT, KitchenMaterials.EMBER_CRYSTAL,
				KitchenMaterials.CHROME_INGOT, Items.IRON_INGOT, KitchenMaterials.KITCHEN_CORE, Items.IRON_INGOT,
				Items.AIR, Items.BLAZE_ROD, Items.AIR);
		context.complete();
	}

	private static PlayerEntity microwave(TestContext context) {
		PlayerEntity player = player(context, 3.5, 1.2, 0.0F);
		player.setPitch(10.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.MICROWAVE_CANNON));
		return player;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "microwavepulse", tickLimit = 80)
	public void microwavePulseStacksAndOverheats(TestContext context) {
		floor(context);
		PlayerEntity player = microwave(context);
		HuskEntity target = husk(context, 3.5F, 5.0F);
		HuskEntity beside = husk(context, 5.5F, 5.0F);
		KitchenTestHooks.microwavePulse(player);
		KitchenTestHooks.microwavePulse(player); // 간격이 안 지나 무시된다.
		context.waitAndRun(6, () -> {
			float one = 300.0F - target.getHealth();
			context.assertTrue(one >= 5.5F && one <= 6.01F, "one pulse: " + one);
			context.assertTrue(Overheat.stacks(target) == 1, "stacks: " + Overheat.stacks(target));
			context.assertTrue(target.getAttributeValue(EntityAttributes.MOVEMENT_SPEED)
					< beside.getAttributeValue(EntityAttributes.MOVEMENT_SPEED), "slower");
			context.assertTrue(beside.getHealth() == 300.0F, "only the one in line");
		});
		for (int i = 1; i < 5; i++) {
			context.waitAndRun(i * 10 + 2, () -> KitchenTestHooks.microwavePulse(player));
		}
		context.waitAndRun(55, () -> {
			float all = 300.0F - target.getHealth();
			context.assertTrue(all >= 5.5F * 5 + 6.9F, "overheat burst: " + all);
			context.assertTrue(Overheat.stacks(target) == 0, "stacks reset");
			context.assertTrue(300.0F - beside.getHealth() >= 2.9F, "spark: " + (300.0F - beside.getHealth()));
			context.assertTrue(Overheat.stacks(beside) == 1, "spark stack");
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 0, "rings removed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "microwavebeam", tickLimit = 80)
	public void microwaveBeamPiercesButStopsAtWalls(TestContext context) {
		floor(context);
		for (int x = 2; x <= 4; x++) {
			for (int y = 2; y <= 4; y++) {
				context.setBlockState(x, y, 5, Blocks.STONE);
			}
		}
		PlayerEntity player = microwave(context);
		player.setPitch(8.0F);
		HuskEntity near = husk(context, 3.5F, 2.6F);
		HuskEntity far = husk(context, 3.5F, 3.9F);
		HuskEntity hidden = husk(context, 3.5F, 6.8F);
		context.assertTrue(KitchenTestHooks.microwaveBeam(player), "beam starts");
		context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) >= 1, "beam shown");
		for (int i = 1; i <= 24; i++) {
			context.waitAndRun(i, () -> KitchenTestHooks.microwaveBeam(player));
		}
		context.waitAndRun(27, () -> {
			context.assertTrue(300.0F - near.getHealth() >= 12.0F, "near: " + (300.0F - near.getHealth()));
			context.assertTrue(300.0F - far.getHealth() >= 12.0F, "pierced: " + (300.0F - far.getHealth()));
			context.assertTrue(hidden.getHealth() == 300.0F, "wall: " + hidden.getHealth());
		});
		context.waitAndRun(45, () -> {
			context.assertTrue(KitchenTestHooks.giantPins(context.getWorld()) == 0, "beam removed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "microwavefoil", tickLimit = 120)
	public void foilOrbExplodesAndStuns(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = microwave(context);
		HuskEntity target = husk(context, 3.5F, 5.0F);
		HuskEntity beside = husk(context, 5.8F, 4.0F);
		float health = player.getHealth();
		KitchenTestHooks.microwaveFoil(player);
		context.assertTrue(KitchenTestHooks.giantPins(world) == 1, "foil shown");
		KitchenTestHooks.microwavePulse(player); // 시전 중에는 못 쏜다.
		context.assertTrue(!KitchenTestHooks.microwaveBeam(player), "busy");
		context.waitAndRun(25, () -> context.assertTrue(target.getHealth() == 300.0F, "still beeping"));
		context.waitAndRun(48, () -> {
			context.assertTrue(300.0F - target.getHealth() >= 17.0F, "blast: " + (300.0F - target.getHealth()));
			context.assertTrue(300.0F - beside.getHealth() >= 17.0F, "wide: " + (300.0F - beside.getHealth()));
			context.assertTrue(Stuns.isStunned(target) && target.hasStatusEffect(StatusEffects.BLINDNESS)
					&& target.hasStatusEffect(StatusEffects.SLOWNESS), "stunned");
			context.assertTrue(player.getHealth() == health, "caster is safe");
		});
		context.waitAndRun(80, () -> {
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "orb removed");
			KitchenTestHooks.microwaveFoil(player);
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "microwaveextras", tickLimit = 40)
	public void microwaveHasEnchantsRecipeAndBoilsSauce(TestContext context) {
		floor(context);
		ItemStack cannon = new ItemStack(FryingPanMod.MICROWAVE_CANNON);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.MAGNETRON, KitchenEnchants.WAVEGUIDE,
				KitchenEnchants.HEAT_CONDUCTION, KitchenEnchants.QUICK_DEFROST)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(cannon)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.KITCHEN_SHEARS)), "cannon only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.LOOTING).value().isAcceptableItem(cannon), "looting");
		craft(context, FryingPanMod.MICROWAVE_CANNON, KitchenMaterials.CHROME_INGOT, KitchenMaterials.CHROME_INGOT,
				KitchenMaterials.CHROME_INGOT, Items.GLASS, KitchenMaterials.KITCHEN_CORE, KitchenMaterials.EMBER_CRYSTAL,
				KitchenMaterials.CHROME_INGOT, Items.REDSTONE_BLOCK, KitchenMaterials.CHROME_INGOT);
		PlayerEntity player = microwave(context);
		HuskEntity target = husk(context, 3.5F, 5.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.SAUCE_BOTTLES));
		target.damage(context.getWorld(), context.getWorld().getDamageSources().playerAttack(player), 1.0F);
		target.timeUntilRegen = 0;
		player.setStackInHand(Hand.MAIN_HAND, cannon);
		KitchenTestHooks.microwavePulse(player);
		context.waitAndRun(8, () -> {
			context.assertTrue(Overheat.stacks(target) == 3, "boil over: " + Overheat.stacks(target));
			context.complete();
		});
	}

	private static PlayerEntity toaster(TestContext context) {
		PlayerEntity player = player(context, 3.5, 1.2, 0.0F);
		player.setPitch(10.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.TOASTER_LAUNCHER));
		return player;
	}

	/** 햇빛에 타지 않는, 가만히 서 있는 튼튼한 적 */
	private static HuskEntity husk(TestContext context, float x, float z) {
		HuskEntity husk = context.spawnEntity(EntityType.HUSK, x, 2.0F, z);
		husk.setAiDisabled(true);
		husk.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(300.0);
		husk.setHealth(300.0F);
		return husk;
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "toasthoming", tickLimit = 60)
	public void toastHomesInAndBurns(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = toaster(context);
		HuskEntity aside = husk(context, 6.0F, 4.5F); // 조준선에서 벗어나 있다.
		KitchenTestHooks.toastShot(player);
		KitchenTestHooks.toastShot(player); // 간격이 안 지나 무시된다.
		context.assertTrue(KitchenTestHooks.giantPins(world) == 1, "one toast in flight");
		context.waitAndRun(30, () -> {
			context.assertTrue(300.0F - aside.getHealth() >= 7.0F, "homing hit: " + aside.getHealth());
			context.assertTrue(aside.isOnFire(), "burning");
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "toast removed");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "toastburst", tickLimit = 100)
	public void overheatedToastsSplitAndCoolDown(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = toaster(context);
		HuskEntity left = husk(context, 0.8F, 5.5F);
		HuskEntity right = husk(context, 6.2F, 5.5F);
		KitchenTestHooks.toastBurst(player);
		context.assertTrue(KitchenTestHooks.giantPins(world) == 2, "two toasts");
		context.assertTrue(ModelFlag.isSet(player.getMainHandStack()), "coils glow");
		KitchenTestHooks.toastBurst(player); // 재사용 대기
		context.assertTrue(KitchenTestHooks.giantPins(world) == 2, "cooldown");
		context.waitAndRun(70, () -> {
			context.assertTrue(300.0F - left.getHealth() >= 9.0F, "left hit: " + left.getHealth());
			context.assertTrue(300.0F - right.getHealth() >= 9.0F, "right hit: " + right.getHealth());
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "toasts removed");
			context.assertTrue(!ModelFlag.isSet(player.getMainHandStack()), "coils cool");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "toastrain", tickLimit = 140)
	public void toastShowerLocksOnEveryEnemy(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		PlayerEntity player = toaster(context);
		HuskEntity a = husk(context, 1.5F, 4.5F);
		HuskEntity b = husk(context, 3.5F, 5.5F);
		HuskEntity c = husk(context, 5.5F, 4.5F);
		CowEntity cow = tough(cow(context, 6.5F, 6.5F), 300.0F);
		KitchenTestHooks.toastRain(player);
		context.waitAndRun(100, () -> {
			for (HuskEntity husk : List.of(a, b, c)) {
				context.assertTrue(300.0F - husk.getHealth() >= 12.0F, "meteors reach: " + husk.getHealth());
			}
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "all toasts removed");
			context.assertTrue(cow.isAlive(), "cow survives");
			KitchenTestHooks.toastRain(player);
			context.assertTrue(KitchenTestHooks.giantPins(world) == 0, "shower cooldown");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "toastsandwich", tickLimit = 60)
	public void slowedTargetsBecomeASandwich(TestContext context) {
		floor(context);
		PlayerEntity player = toaster(context);
		HuskEntity husk = husk(context, 3.5F, 4.5F);
		husk.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 200, 0));
		KitchenTestHooks.toastShot(player);
		context.waitAndRun(20, () -> {
			context.assertTrue(300.0F - husk.getHealth() >= 16.0F, "toast and sandwich: " + (300.0F - husk.getHealth()));
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "toastextras", tickLimit = 40)
	public void toasterHasEnchantsFoodRecipeAndDrop(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		ItemStack toaster = new ItemStack(FryingPanMod.TOASTER_LAUNCHER);
		for (RegistryKey<Enchantment> key : List.of(KitchenEnchants.HOT_COIL, KitchenEnchants.GUIDANCE,
				KitchenEnchants.BIG_LOAF, KitchenEnchants.QUICK_POP)) {
			RegistryEntry<Enchantment> entry = enchantment(context, key);
			context.assertTrue(entry.value().isAcceptableItem(toaster)
					&& !entry.value().isAcceptableItem(new ItemStack(FryingPanMod.SAUCE_BOTTLES)), "toaster only: " + key.getValue());
			context.assertTrue(entry.isIn(EnchantmentTags.IN_ENCHANTING_TABLE), "table: " + key.getValue());
		}
		context.assertTrue(enchantment(context, Enchantments.LOOTING).value().isAcceptableItem(toaster), "looting");
		craft(context, FryingPanMod.TOASTER_LAUNCHER, KitchenMaterials.CHROME_INGOT, Items.AIR, KitchenMaterials.CHROME_INGOT,
				Items.DIAMOND, KitchenMaterials.KITCHEN_CORE, Items.DIAMOND, KitchenMaterials.CHROME_INGOT,
				Items.REDSTONE_BLOCK, KitchenMaterials.CHROME_INGOT);
		FoodComponent food = new ItemStack(KitchenFoods.CRISPY_GOLDEN_TOAST).get(DataComponentTypes.FOOD);
		context.assertTrue(food != null && food.nutrition() == 6, "golden toast hunger");
		PlayerEntity player = toaster(context);
		new ItemStack(KitchenFoods.CRISPY_GOLDEN_TOAST).finishUsing(world, player);
		StatusEffectInstance speed = player.getStatusEffect(StatusEffects.SPEED);
		context.assertTrue(speed != null && speed.getAmplifier() == 0 && speed.getDuration() == 400, "speed for 20s");
		DamageSource blast = new DamageSource(world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE)
				.getOrThrow(RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("toast"))), player);
		for (int i = 0; i < 40; i++) {
			LivingEntity chicken = context.spawnEntity(EntityType.CHICKEN, 3.5F, 2.0F, 4.0F);
			chicken.damage(world, blast, 100.0F);
		}
		context.waitAndRun(2, () -> {
			int count = count(context, KitchenFoods.CRISPY_GOLDEN_TOAST);
			context.assertTrue(count > 0 && count < 40, "toast drops sometimes: " + count);
			context.complete();
		});
	}

	@SuppressWarnings("removal")
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "foodraid", tickLimit = 400)
	public void foodRaidRunsFiveWavesAndPaysHelpers(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		ServerPlayerEntity cook = context.createMockCreativeServerPlayerInWorld();
		Vec3d pos = context.getAbsolute(new Vec3d(4.5, 2.0, 4.5));
		cook.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0.0F, 0.0F);
		BlockPos center = context.getAbsolutePos(new BlockPos(4, 2, 4));
		KitchenTestHooks.startRaid(world, center);
		context.assertTrue(KitchenTestHooks.raidMobs(world, center).isEmpty(), "short break before the first wave");
		List<Integer> sizes = new ArrayList<>();
		defend(context, cook, center, sizes, 0);
	}

	/** 웨이브가 나올 때마다 모두 쓰러뜨린다. 습격이 끝나면 보상을 확인한다. */
	@SuppressWarnings("removal")
	private static void defend(TestContext context, ServerPlayerEntity cook, BlockPos center, List<Integer> sizes,
			int step) {
		ServerWorld world = context.getWorld();
		context.waitAndRun(4, () -> {
			if (KitchenTestHooks.raidWave(world, center) < 0) {
				int coins = cook.getInventory().count(KitchenRewards.COIN);
				int cores = cook.getInventory().count(KitchenMaterials.KITCHEN_CORE);
				world.getServer().getPlayerManager().remove(cook);
				context.assertTrue(sizes.size() == 5 && sizes.get(0) == 5, "five waves: " + sizes);
				context.assertTrue(coins >= 14 && cores >= 1, "reward: " + coins + " / " + cores);
				context.complete();
				return;
			}
			context.assertTrue(step < 60, "raid stuck at wave " + KitchenTestHooks.raidWave(world, center) + " " + sizes);
			List<FoodMonsterEntity> mobs = KitchenTestHooks.raidMobs(world, center);
			if (mobs.isEmpty()) {
				KitchenTestHooks.hurryRaid(world, center);
			} else {
				int wave = KitchenTestHooks.raidWave(world, center);
				if (sizes.size() < wave) {
					sizes.add(mobs.size());
				}
				mobs.forEach(mob -> mob.damage(world, world.getDamageSources().genericKill(), 10000.0F));
			}
			defend(context, cook, center, sizes, step + 1);
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "foodmobs", tickLimit = 60)
	public void foodMonstersHaveTheirOwnTricks(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		FoodMonsterEntity chili = context.spawnEntity(FoodMonsters.type(FoodMonsters.Kind.CHILI), 2.5F, 2.0F, 2.5F);
		FoodMonsterEntity onion = context.spawnEntity(FoodMonsters.type(FoodMonsters.Kind.ONION), 5.5F, 2.0F, 2.5F);
		FoodMonsterEntity king = context.spawnEntity(FoodMonsters.type(FoodMonsters.Kind.PUMPKIN), 4.5F, 2.0F, 5.5F);
		chili.setAiDisabled(true);
		onion.setAiDisabled(true);
		king.setAiDisabled(true);
		context.assertTrue(king.getMaxHealth() == 280.0F && chili.getMaxHealth() == 14.0F, "health by kind");
		CowEntity cow = tough(cow(context, 2.5F, 4.0F), 100.0F);
		context.assertTrue(chili.tryAttack(world, cow) && cow.isOnFire(), "chili sets fire");
		cow.timeUntilRegen = 0;
		context.assertTrue(onion.tryAttack(world, cow) && cow.hasStatusEffect(StatusEffects.BLINDNESS), "onion stings eyes");
		king.damage(world, world.getDamageSources().genericKill(), 10000.0F);
		context.waitAndRun(2, () -> {
			context.assertTrue(count(context, Items.PUMPKIN) == 4, "pumpkins from the king");
			context.assertTrue(count(context, KitchenRewards.COIN) == 4, "coins from the king");
			chili.discard();
			onion.discard();
			context.complete();
		});
	}

	@SuppressWarnings("removal")
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "customers", tickLimit = 120)
	public void customersPayForTheirOrdersAndRaiseTheRank(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		ServerPlayerEntity cook = context.createMockCreativeServerPlayerInWorld();
		Vec3d pos = context.getAbsolute(new Vec3d(3.5, 2.0, 2.0));
		cook.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0.0F, 0.0F);
		cook.getInventory().clear();
		KitchenTestHooks.setServed(cook, 2);
		Vec3d spot = context.getAbsolute(new Vec3d(3.5, 2.0, 4.5));
		context.assertTrue(KitchenTestHooks.callCustomer(cook, spot), "bell calls a customer");
		context.assertTrue(KitchenTestHooks.callCustomer(cook, spot), "second ring only moves them");
		context.waitAndRun(2, () -> {
			List<CustomerEntity> guests = world.getEntitiesByClass(CustomerEntity.class,
					new Box(spot, spot).expand(2.0), guest -> true);
			context.assertTrue(guests.size() == 1, "one customer: " + guests.size());
			CustomerEntity guest = guests.get(0);
			List<ItemStack> order = guest.order();
			int coins = guest.coins();
			context.assertTrue(!order.isEmpty() && coins >= 2 && guest.hasCustomName(), "order shown: " + order);
			context.assertTrue(!guest.damage(world, world.getDamageSources().playerAttack(cook), 5.0F), "cannot be hurt");
			guest.interactMob(cook, Hand.MAIN_HAND);
			context.assertTrue(!guest.isLeaving(), "waits for the food");
			order.forEach(stack -> cook.getInventory().insertStack(stack.copy()));
			guest.interactMob(cook, Hand.MAIN_HAND);
			context.assertTrue(guest.isLeaving(), "served");
			context.assertTrue(cook.getInventory().count(KitchenRewards.COIN) == coins, "paid " + coins);
			order.forEach(stack -> context.assertTrue(cook.getInventory().count(stack.getItem()) == 0
					|| stack.isOf(Items.EMERALD), "food taken: " + stack));
			context.assertTrue(Orders.rank(cook).served() == 3 && Orders.rank(cook).level() == 1, "promoted");
			context.assertTrue(cook.getInventory().count(KitchenMaterials.CHROME_INGOT) == 6, "rank gift");
			context.assertTrue(!KitchenTestHooks.callCustomer(cook, spot), "wait before the next one");
		});
		context.waitAndRun(60, () -> {
			context.assertTrue(world.getEntitiesByClass(CustomerEntity.class, new Box(spot, spot).expand(2.0),
					guest -> true).isEmpty(), "customer went home");
			world.getServer().getPlayerManager().remove(cook);
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "contentrecipes")
	public void raidAndOrderItemsCraft(TestContext context) {
		Item o = Items.AIR;
		Item coin = KitchenRewards.COIN;
		craft(context, KitchenRewards.RAID_BASKET, o, Items.BREAD, o, Items.CARROT, Items.APPLE, Items.POTATO,
				Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT);
		craft(context, KitchenRewards.SERVICE_BELL, o, Items.IRON_INGOT, o, Items.GOLD_INGOT, Items.GOLD_INGOT,
				Items.GOLD_INGOT, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS);
		craft(context, KitchenMaterials.KITCHEN_CORE, coin, coin, coin, coin, o, coin, coin, coin, coin);
		craft(context, KitchenMaterials.CHROME_INGOT, coin, coin, coin, o, o, o, o, o, o);
		craft(context, KitchenMaterials.EMBER_CRYSTAL, coin, coin, coin, coin, o, o, o, o, o);
		craft(context, Items.DIAMOND, coin, coin, coin, coin, coin, coin, o, o, o);
		craft(context, KitchenFoods.SPICY_TOMATO_STEW, Items.BOWL, KitchenFoods.TOMATO, KitchenFoods.TOMATO,
				KitchenFoods.CHILI, KitchenFoods.ONION, o, o, o, o);
		craft(context, KitchenFoods.VEGGIE_MEDLEY, Items.BOWL, KitchenFoods.TOMATO, KitchenFoods.ONION,
				KitchenFoods.BROCCOLI, KitchenFoods.BROCCOLI, o, o, o, o);
		context.complete();
	}

	private static void cleave(PlayerEntity player, LivingEntity target, int step) {
		target.timeUntilRegen = 0;
		KitchenTestHooks.cleaverSwing(player, step);
		chargeAttack(player);
		player.attack(target);
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "materials")
	public void newOresDropMaterialsAndSmelt(TestContext context) {
		ServerWorld world = context.getWorld();
		PlayerEntity player = player(context, 1.5, 1.5, 0.0F);
		ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
		BlockPos at = context.getAbsolutePos(new BlockPos(3, 2, 3));
		for (var pair : List.of(Map.entry(KitchenMaterials.CHROME_ORE, KitchenMaterials.RAW_CHROME),
				Map.entry(KitchenMaterials.DEEPSLATE_CHROME_ORE, KitchenMaterials.RAW_CHROME),
				Map.entry(KitchenMaterials.EMBERSTONE_ORE, KitchenMaterials.EMBER_CRYSTAL))) {
			List<ItemStack> drops = Block.getDroppedStacks(pair.getKey().getDefaultState(), world, at, null, player, pickaxe);
			context.assertTrue(drops.size() == 1 && drops.get(0).isOf(pair.getValue()), "ore drop: " + drops);
			context.assertTrue(!pickaxe.isSuitableFor(Blocks.AIR.getDefaultState())
					&& pickaxe.isSuitableFor(pair.getKey().getDefaultState()), "iron pickaxe mines it");
			context.assertTrue(!new ItemStack(Items.STONE_PICKAXE).isSuitableFor(pair.getKey().getDefaultState()),
					"stone pickaxe is too weak");
		}
		SingleStackRecipeInput raw = new SingleStackRecipeInput(new ItemStack(KitchenMaterials.RAW_CHROME));
		for (var type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
			context.assertTrue(world.getRecipeManager().getFirstMatch(type, raw, world)
					.map(entry -> entry.value().craft(raw, world.getRegistryManager()))
					.orElse(ItemStack.EMPTY).isOf(KitchenMaterials.CHROME_INGOT), "smelting: " + type);
		}
		Item c = KitchenMaterials.CHROME_INGOT;
		Item e = KitchenMaterials.EMBER_CRYSTAL;
		Item k = KitchenMaterials.KITCHEN_CORE;
		Item n = Items.AIR;
		Item w = Items.WHITE_WOOL;
		craft(context, k, n, c, n, e, Items.DIAMOND, e, n, c, n);
		craft(context, KitchenMaterials.CHEF_HAT, w, w, w, c, n, c, n, n, n);
		craft(context, KitchenMaterials.CHEF_JACKET, c, n, c, w, k, w, c, c, c);
		craft(context, KitchenMaterials.CHEF_PANTS, c, c, c, c, n, c, w, n, w);
		craft(context, KitchenMaterials.CHEF_BOOTS, c, n, c, Items.LEATHER, n, Items.LEATHER, n, n, n);
		craft(context, KitchenMaterials.SUSPICIOUS_RECIPE, n, e, n, e, k, e, n, Items.PAPER, n);
		SmithingRecipeInput smithing = new SmithingRecipeInput(new ItemStack(KitchenMaterials.MAD_CHEF_CORE),
				new ItemStack(KitchenMaterials.CHEF_HAT), new ItemStack(e));
		context.assertTrue(world.getRecipeManager().getFirstMatch(RecipeType.SMITHING, smithing, world)
				.map(entry -> entry.value().craft(smithing, world.getRegistryManager()))
				.orElse(ItemStack.EMPTY).isOf(KitchenMaterials.MASTER_CHEF_HAT), "master hat");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "armor", tickLimit = 40)
	public void chefArmorIsEnchantableAndGivesSetBonus(TestContext context) {
		PlayerEntity player = player(context, 3.5, 3.5, 0.0F);
		List<Item> set = List.of(KitchenMaterials.MASTER_CHEF_HAT, KitchenMaterials.CHEF_JACKET,
				KitchenMaterials.CHEF_PANTS, KitchenMaterials.CHEF_BOOTS);
		List<EquipmentSlot> slots = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
		for (int i = 0; i < 4; i++) {
			context.assertTrue(!KitchenMaterials.fullSet(player), "not a full set yet");
			ItemStack piece = new ItemStack(set.get(i));
			context.assertTrue(enchantment(context, Enchantments.PROTECTION).value().isAcceptableItem(piece),
					"protection fits " + set.get(i));
			context.assertTrue(enchantment(context, Enchantments.UNBREAKING).value().isAcceptableItem(piece), "unbreaking");
			player.equipStack(slots.get(i), piece);
		}
		context.assertTrue(KitchenMaterials.fullSet(player), "full set");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "worldgen")
	public void oresAndStructuresAreRegisteredForWorldGeneration(TestContext context) {
		var registries = context.getWorld().getRegistryManager();
		var biomes = registries.getOrThrow(RegistryKeys.BIOME);
		for (var pair : List.of(Map.entry(BiomeKeys.PLAINS, KitchenMaterials.CHROME_FEATURE),
				Map.entry(BiomeKeys.NETHER_WASTES, KitchenMaterials.EMBER_FEATURE))) {
			boolean added = biomes.getOrThrow(pair.getKey()).value().getGenerationSettings().getFeatures().stream()
					.anyMatch(list -> list.stream().anyMatch(entry -> entry.matchesKey(pair.getValue())));
			context.assertTrue(added, "ore in biome " + pair.getKey().getValue());
		}
		var structures = registries.getOrThrow(RegistryKeys.STRUCTURE);
		for (String name : List.of("abandoned_kitchen", "infernal_furnace", "mad_chef_restaurant")) {
			var structure = structures.get(FryingPanMod.id(name));
			context.assertTrue(structure != null && structure.getValidBiomes().size() > 0, "structure biomes: " + name);
		}
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "templates", tickLimit = 40)
	public void structureTemplatesPlaceChestsAndBoss(TestContext context) {
		ServerWorld world = context.getWorld();
		int height = 60;
		for (var entry : List.of(Map.entry("abandoned_kitchen", 1), Map.entry("infernal_furnace", 2),
				Map.entry("mad_chef_restaurant", 3))) {
			var template = world.getStructureTemplateManager().getTemplate(FryingPanMod.id(entry.getKey()));
			context.assertTrue(template.isPresent(), "template: " + entry.getKey());
			BlockPos origin = context.getAbsolutePos(new BlockPos(0, height, 0));
			Vec3i size = template.get().getSize();
			template.get().place(world, origin, origin, new StructurePlacementData(), world.getRandom(), 2);
			int chests = 0;
			for (BlockPos pos : BlockPos.iterate(origin, origin.add(size.getX() - 1, size.getY() - 1, size.getZ() - 1))) {
				if (world.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
					context.assertTrue(chest.getLootTable() != null, "chest has loot");
					chest.generateLoot(null);
					context.assertTrue(!chest.isEmpty(), "loot generated: " + entry.getKey());
					chest.clear();
					chests++;
				}
				world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
			}
			context.assertTrue(chests == entry.getValue(), entry.getKey() + " chests: " + chests);
			var box = new Box(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + size.getX(),
					origin.getY() + size.getY(), origin.getZ() + size.getZ());
			List<MadChefEntity> bosses = world.getEntitiesByClass(MadChefEntity.class, box, boss -> true);
			int expected = entry.getKey().equals("mad_chef_restaurant") ? 1 : 0;
			context.assertTrue(bosses.size() == expected, entry.getKey() + " bosses: " + bosses.size());
			bosses.forEach(Entity::discard);
			height += 20;
		}
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "boss", tickLimit = 100)
	public void bossEnragesAttacksAndDropsItsCore(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		MadChefEntity boss = context.spawnEntity(KitchenBoss.MAD_CHEF, new BlockPos(3, 2, 3));
		context.assertTrue(boss.getMaxHealth() == 1000.0F, "boss health: " + boss.getMaxHealth());
		CowEntity cow = tough(cow(context, 3.5F, 5.5F), 200.0F);
		boss.setHealth(500.0F);
		boss.setTarget(cow);
		context.waitAndRun(5, () -> {
			context.assertTrue(boss.isEnraged() && boss.phase() == 2, "second phase under 60%: " + boss.phase());
			context.assertTrue(boss.getMainHandStack().isOf(FryingPanMod.CHINESE_CLEAVER), "holds a cleaver");
			for (MadChefEntity.Attack attack : MadChefEntity.Attack.values()) {
				boss.cast(world, attack);
			}
		});
		context.waitAndRun(40, () -> {
			var near = boss.getBoundingBox().expand(12.0);
			var apprentices = world.getEntitiesByClass(ZombieEntity.class, near, zombie -> zombie.hasCustomName());
			context.assertTrue(apprentices.size() == 3, "apprentices: " + apprentices.size());
			apprentices.forEach(Entity::discard);
			boss.timeUntilRegen = 0;
			boss.damage(world, world.getDamageSources().genericKill(), 10000.0F);
			context.assertTrue(!boss.isAlive(), "boss dies");
			context.assertTrue(!world.getEntitiesByClass(ItemEntity.class, near,
					item -> item.getStack().isOf(KitchenMaterials.MAD_CHEF_CORE)).isEmpty(), "drops its core");
			world.getEntitiesByClass(ItemEntity.class, near, item -> true).forEach(Entity::discard);
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "boss_burst", tickLimit = 40)
	public void bossResistsBurstAndControl(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		MadChefEntity boss = context.spawnEntity(KitchenBoss.MAD_CHEF, new BlockPos(2, 2, 3));
		float before = boss.getHealth();
		for (int i = 0; i < 5; i++) {
			boss.timeUntilRegen = 0;
			boss.damage(world, world.getDamageSources().magic(), 100.0F);
		}
		float lost = before - boss.getHealth();
		context.assertTrue(lost > 70.0F && lost < 85.0F, "500 burst damage is limited: " + lost);
		boss.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 3));
		context.assertTrue(!boss.hasStatusEffect(StatusEffects.SLOWNESS), "cannot be slowed");
		Vec3d start = boss.getPos();
		boss.setVelocity(2.0, 0.95, 0.0);
		context.waitAndRun(2, () -> {
			double flat = boss.getX() - start.x;
			double lift = boss.getY() - start.y;
			context.assertTrue(flat < 1.0 && lift < 1.1, "hardly pushed: " + flat + " / " + lift);
			boss.discard();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "boss_phase", tickLimit = 120)
	public void bossPhasesCannotBeSkipped(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		MadChefEntity boss = context.spawnEntity(KitchenBoss.MAD_CHEF, new BlockPos(3, 2, 3));
		boss.setHealth(620.0F);
		boss.damage(world, world.getDamageSources().magic(), 100.0F);
		context.assertTrue(Math.abs(boss.getHealth() - 600.0F) < 0.1F, "stops at the gate: " + boss.getHealth());
		context.waitAndRun(5, () -> {
			context.assertTrue(boss.phase() == 2, "phase: " + boss.phase());
			boss.timeUntilRegen = 0;
			boss.damage(world, world.getDamageSources().magic(), 100.0F);
			context.assertTrue(Math.abs(boss.getHealth() - 600.0F) < 0.1F, "shielded: " + boss.getHealth());
		});
		context.waitAndRun(80, () -> {
			boss.timeUntilRegen = 0;
			// 상대가 없는 보스는 조금씩 회복하므로 때리기 직전의 체력과 비교한다.
			float before = boss.getHealth();
			boss.damage(world, world.getDamageSources().magic(), 10.0F);
			context.assertTrue(before - boss.getHealth() > 9.0F, "shield ends: " + before + " -> " + boss.getHealth());
			world.getEntitiesByClass(ZombieEntity.class, boss.getBoundingBox().expand(12.0),
					zombie -> zombie.hasCustomName()).forEach(Entity::discard);
			boss.discard();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "boss_leap", tickLimit = 60)
	public void bossLeapsToDistantTarget(TestContext context) {
		floor(context);
		context.setBlockState(6, 2, 6, Blocks.STONE);
		context.setBlockState(6, 3, 6, Blocks.STONE);
		ServerWorld world = context.getWorld();
		MadChefEntity boss = context.spawnEntity(KitchenBoss.MAD_CHEF, new BlockPos(1, 2, 1));
		CowEntity cow = context.spawnEntity(EntityType.COW, 6.5F, 4.0F, 6.5F);
		cow.setAiDisabled(true);
		tough(cow, 200.0F);
		context.waitAndRun(2, () -> {
			boss.setTarget(cow);
			boss.cast(world, MadChefEntity.Attack.LEAP);
		});
		context.waitAndRun(24, () -> {
			double flat = Math.hypot(boss.getX() - cow.getX(), boss.getZ() - cow.getZ());
			context.assertTrue(boss.getY() >= cow.getY() - 0.4 && flat < 1.5,
					"leapt onto the pillar: " + (boss.getY() - cow.getY()) + " / " + flat);
			boss.discard();
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "boss_old")
	public void bossFromOldSaveIsUpgraded(TestContext context) {
		floor(context);
		ServerWorld world = context.getWorld();
		MadChefEntity old = context.spawnEntity(KitchenBoss.MAD_CHEF, new BlockPos(3, 2, 3));
		old.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(400.0);
		old.setHealth(300.0F);
		NbtCompound saved = old.writeNbt(new NbtCompound());
		saved.remove("Phase");
		saved.putBoolean("Enraged", false);
		old.discard();
		MadChefEntity loaded = KitchenBoss.MAD_CHEF.create(world, SpawnReason.LOAD);
		loaded.readNbt(saved);
		context.assertTrue(loaded.getMaxHealth() == 1000.0F, "new max health: " + loaded.getMaxHealth());
		context.assertTrue(Math.abs(loaded.getHealth() - 750.0F) < 0.1F, "keeps the ratio: " + loaded.getHealth());
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "synergy", tickLimit = 60)
	public void oiledTargetsBurstWhenTorched(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 2.0, 0.0F);
		CowEntity main = tough(cow(context, 3.5F, 3.8F), 200.0F);
		CowEntity side = tough(cow(context, 5.2F, 3.8F), 200.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.FRYING_PAN));
		chargeAttack(player);
		player.attack(main);
		context.assertTrue(Synergy.marked(main, Synergy.Mark.OIL), "pan hit leaves oil");
		context.waitAndRun(15, () -> {
			float before = side.getHealth();
			main.timeUntilRegen = 0;
			player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.CULINARY_TORCH));
			chargeAttack(player);
			player.attack(main);
			context.waitAndRun(3, () -> {
				context.assertTrue(!Synergy.marked(main, Synergy.Mark.OIL), "oil used up");
				context.assertTrue(before - side.getHealth() >= 9.9F, "grease fire reaches beside: " + (before - side.getHealth()));
				context.complete();
			});
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "synergy2", tickLimit = 40)
	public void wetTargetsShortCircuit(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 3.5, 2.0, 0.0F);
		CowEntity cow = tough(cow(context, 3.5F, 3.8F), 200.0F);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.SAUCE_BOTTLES));
		cow.damage(context.getWorld(), context.getWorld().getDamageSources().playerAttack(player), 1.0F);
		context.assertTrue(Synergy.marked(cow, Synergy.Mark.WET), "sauce wets");
		cow.timeUntilRegen = 0;
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(FryingPanMod.INDUCTION));
		float before = cow.getHealth();
		cow.damage(context.getWorld(), context.getWorld().getDamageSources().playerAttack(player), 1.0F);
		context.waitAndRun(3, () -> {
			context.assertTrue(before - cow.getHealth() >= 8.9F, "short circuit damage: " + (before - cow.getHealth()));
			context.assertTrue(!Synergy.marked(cow, Synergy.Mark.WET), "wet used up");
			context.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "summon")
	public void suspiciousRecipeSummonsTheBoss(TestContext context) {
		floor(context);
		PlayerEntity player = player(context, 1.5, 1.5, 0.0F);
		ItemStack recipe = new ItemStack(KitchenMaterials.SUSPICIOUS_RECIPE, 2);
		player.setStackInHand(Hand.MAIN_HAND, recipe);
		BlockPos ground = context.getAbsolutePos(new BlockPos(4, 1, 4));
		recipe.useOnBlock(new ItemUsageContext(player, Hand.MAIN_HAND,
				new BlockHitResult(Vec3d.ofCenter(ground), Direction.UP, ground, false)));
		List<MadChefEntity> bosses = context.getWorld().getEntitiesByClass(MadChefEntity.class,
				new Box(ground).expand(2.0, 4.0, 2.0), boss -> true);
		context.assertTrue(bosses.size() == 1, "summoned: " + bosses.size());
		context.assertTrue(recipe.getCount() == 1, "one recipe used: " + recipe.getCount());
		bosses.forEach(Entity::discard);
		context.complete();
	}

	private static void craft(TestContext context, Item expected, Item... grid) {
		ServerWorld world = context.getWorld();
		CraftingRecipeInput input = CraftingRecipeInput.create(3, 3,
				Arrays.stream(grid).map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
		ItemStack result = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world)
				.map(entry -> entry.value().craft(input, world.getRegistryManager()))
				.orElse(ItemStack.EMPTY);
		context.assertTrue(result.isOf(expected), "recipe should give " + expected);
	}

	private static RegistryEntry<Enchantment> enchantment(TestContext context, RegistryKey<Enchantment> key) {
		return context.getWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(key);
	}

	private static PlayerEntity player(TestContext context, double x, double z, float yaw) {
		PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
		Vec3d pos = context.getAbsolute(new Vec3d(x, 2.0, z));
		player.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0.0F);
		player.setHeadYaw(yaw);
		return player;
	}

	private static int items(TestContext context, Item item) {
		return context.getWorld().getEntitiesByType(EntityType.ITEM,
				entity -> entity.getStack().isOf(item)
						&& entity.squaredDistanceTo(context.getAbsolute(new Vec3d(3.5, 2.0, 4.0))) < 25.0).size();
	}

	private static CowEntity tough(CowEntity cow, float health) {
		cow.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(health);
		cow.setHealth(health);
		return cow;
	}

	private static CowEntity cow(TestContext context, float x, float z) {
		CowEntity cow = context.spawnEntity(EntityType.COW, x, 2.0F, z);
		cow.setAiDisabled(true);
		return cow;
	}

	private static void floor(TestContext context) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				context.setBlockState(x, 1, z, Blocks.STONE);
			}
		}
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void weaponAttachments(TestContext context) {
		ItemStack pan = new ItemStack(FryingPanMod.FRYING_PAN);
		context.assertTrue(!kr.fryingpan.Attachments.any(pan), "starts empty");
		context.assertTrue(kr.fryingpan.Attachments.attach(pan, "egg"), "attach egg");
		context.assertTrue("egg".equals(kr.fryingpan.Attachments.get(pan, kr.fryingpan.Attachments.SEASONING)), "egg in the seasoning slot");
		context.assertTrue(!kr.fryingpan.Attachments.attach(pan, "salt"), "one per slot");
		context.assertTrue(kr.fryingpan.Attachments.attach(pan, "scope") && kr.fryingpan.Attachments.attach(pan, "suppressor")
				&& kr.fryingpan.Attachments.attach(pan, "grip_light"), "the other three slots take one each");
		context.assertTrue(!kr.fryingpan.Attachments.attach(pan, "reddot"), "optic slot is taken");
		context.assertTrue(!kr.fryingpan.Attachments.attach(new ItemStack(FryingPanMod.FRYING_PAN), "forge_lens"), "dedicated parts refuse other weapons");
		context.assertTrue(!kr.fryingpan.Attachments.attach(new ItemStack(FryingPanMod.PURGATORY_CLEAVER), "monocle"), "silverware part refuses the cleaver");
		context.assertTrue(kr.fryingpan.Attachments.attach(new ItemStack(FryingPanMod.PURGATORY_CLEAVER), "forge_lens"), "cleaver takes its own part");
		context.assertTrue(kr.fryingpan.Attachments.attach(new ItemStack(FryingPanMod.GLUTTONY_SILVERWARE), "monocle"), "silverware takes its own part");
		context.assertTrue("frying_pan__att".equals(pan.get(net.minecraft.component.DataComponentTypes.ITEM_MODEL).getPath()), "composite model set");
		var strings = pan.get(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA).strings();
		context.assertTrue(strings.equals(List.of("scope", "suppressor", "grip_light", "egg")), "model strings: " + strings);
		// 무기가 자기 모습으로 custom_model_data 를 덮어써도 부착물 문자열은 다시 붙는다.
		pan.remove(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA);
		kr.fryingpan.Attachments.keep(pan);
		context.assertTrue(pan.get(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA).strings().size() == 4, "strings restored");
		ItemStack set = new ItemStack(FryingPanMod.GLUTTONY_SILVERWARE);
		kr.fryingpan.Attachments.attach(set, "polish");
		SilverwareItem.setLook(set, SilverwareItem.STARVED);
		kr.fryingpan.Attachments.keep(set);
		context.assertTrue(SilverwareItem.look(set) == SilverwareItem.STARVED && "polish".equals(kr.fryingpan.Attachments.get(set, 1))
				&& set.get(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA).strings().get(1).equals("polish"), "look and parts coexist");
		// 2.7.0 저장 형식(한 개)도 읽는다.
		ItemStack old = new ItemStack(FryingPanMod.FRYING_PAN);
		old.apply(net.minecraft.component.DataComponentTypes.CUSTOM_DATA, net.minecraft.component.type.NbtComponent.DEFAULT,
				data -> data.apply(nbt -> nbt.putString("fp_attach", "chili")));
		old.set(net.minecraft.component.DataComponentTypes.ITEM_MODEL, FryingPanMod.id("frying_pan__chili"));
		kr.fryingpan.Attachments.keep(old);
		context.assertTrue("chili".equals(kr.fryingpan.Attachments.get(old, 3)) && "frying_pan__att".equals(old.get(
				net.minecraft.component.DataComponentTypes.ITEM_MODEL).getPath()), "old single attachment migrated");
		context.assertTrue("scope".equals(kr.fryingpan.Attachments.detach(pan, 0)), "detach by slot");
		context.assertTrue("egg".equals(kr.fryingpan.Attachments.detachAny(pan)), "detach from the back");
		kr.fryingpan.Attachments.detachAny(pan);
		kr.fryingpan.Attachments.detachAny(pan);
		context.assertTrue(!kr.fryingpan.Attachments.any(pan) && pan.get(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA) == null
				&& "frying_pan".equals(pan.get(net.minecraft.component.DataComponentTypes.ITEM_MODEL).getPath()), "everything off again");
		context.assertTrue(!kr.fryingpan.Attachments.attach(new ItemStack(net.minecraft.item.Items.STICK), "egg"), "non-weapon refused");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "attacheffects", tickLimit = 40)
	public void attachmentEffectsAndDedicatedParts(TestContext context) {
		floor(context);
		ServerPlayerEntity player = context.createMockCreativeServerPlayerInWorld();
		Vec3d at = context.getAbsolute(new Vec3d(1.5, 2.0, 0.5));
		player.refreshPositionAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
		ServerWorld world = context.getWorld();
		HuskEntity target = dummy(context, 1.5F, 7.5F);
		net.minecraft.entity.damage.DamageSource hit = world.getDamageSources().playerAttack(player);
		java.util.function.BiFunction<String, ItemStack, Float> with = (id, weapon) -> {
			player.setStackInHand(Hand.MAIN_HAND, weapon);
			kr.fryingpan.Attachments.attach(weapon, id);
			return kr.fryingpan.Attachments.modifyDamage(target, hit, 10.0F);
		};
		context.assertTrue(Math.abs(with.apply("egg", new ItemStack(FryingPanMod.FRYING_PAN)) - 11.0F) < 0.01F, "egg +10%");
		context.assertTrue(Math.abs(with.apply("grip_weight", new ItemStack(FryingPanMod.FRYING_PAN)) - 11.0F) < 0.01F, "weighted grip +10%");
		context.assertTrue(Math.abs(with.apply("suppressor", new ItemStack(FryingPanMod.FRYING_PAN)) - 13.5F) < 0.01F, "sneak attack +35%");
		context.assertTrue(Math.abs(with.apply("scope", new ItemStack(FryingPanMod.FRYING_PAN)) - 12.0F) < 0.01F, "far shot +20%: " + player.distanceTo(target));
		context.assertTrue(Math.abs(with.apply("reddot", new ItemStack(FryingPanMod.FRYING_PAN)) - 10.5F) < 0.01F
				&& target.hasStatusEffect(StatusEffects.GLOWING), "red dot marks");
		with.apply("flash", new ItemStack(FryingPanMod.FRYING_PAN));
		context.assertTrue(target.hasStatusEffect(StatusEffects.BLINDNESS), "flash blinds");
		with.apply("forge_lens", new ItemStack(FryingPanMod.PURGATORY_CLEAVER));
		context.assertTrue(KitchenTestHooks.purgatoryHeat(player) >= 3, "lens heats the blade");
		with.apply("whetstone", new ItemStack(FryingPanMod.PURGATORY_CLEAVER));
		context.assertTrue(KitchenTestHooks.purgatoryScorch(target) >= 1, "whetstone burns");
		with.apply("monocle", new ItemStack(FryingPanMod.GLUTTONY_SILVERWARE));
		context.assertTrue(KitchenTestHooks.gluttonyStacks(player) >= 1, "monocle feeds");
		with.apply("polish", new ItemStack(FryingPanMod.GLUTTONY_SILVERWARE));
		context.assertTrue(KitchenTestHooks.gluttonyBleed(target) >= 1, "polish bleeds");
		with.apply("napkin", new ItemStack(FryingPanMod.GLUTTONY_SILVERWARE));
		context.assertTrue(player.hasStatusEffect(StatusEffects.ABSORPTION) && player.getAbsorptionAmount() >= 4.0F, "napkin absorbs");
		// 들고 있는 동안만 켜지는 효과
		ItemStack pan = new ItemStack(FryingPanMod.FRYING_PAN);
		kr.fryingpan.Attachments.attach(pan, "grip_light");
		kr.fryingpan.Attachments.attach(pan, "nightscope");
		player.setStackInHand(Hand.MAIN_HAND, pan);
		kr.fryingpan.Attachments.refreshPassives(player);
		context.assertTrue(player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).hasModifier(FryingPanMod.id("attach_speed")), "light grip speeds up");
		context.assertTrue(player.hasStatusEffect(StatusEffects.NIGHT_VISION), "night scope sees in the dark");
		player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		kr.fryingpan.Attachments.refreshPassives(player);
		context.assertTrue(!player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).hasModifier(FryingPanMod.id("attach_speed"))
				&& !player.hasStatusEffect(StatusEffects.NIGHT_VISION), "put away: effects off");
		KitchenTestHooks.purgatoryClear();
		KitchenTestHooks.gluttonyClear();
		context.complete();
	}

}
