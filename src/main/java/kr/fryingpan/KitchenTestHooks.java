package kr.fryingpan;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;

/** 자동 테스트에서 공격을 직접 실행하기 위한 통로 */
public final class KitchenTestHooks {
	public static void special(net.minecraft.server.network.ServerPlayerEntity player) {
		SpecialAttack.tryStart(player);
	}

	public static void roll(PlayerEntity player) {
		GiantRoll.tryStart(player);
	}

	public static void press(PlayerEntity player) {
		PinPress.tryStart(player);
	}

	public static void bomb(PlayerEntity player) {
		TorchBomb.tryStart(player);
	}

	public static void turbo(PlayerEntity player) {
		MixerSkills.tryTurbo(player);
	}

	public static boolean spinning(net.minecraft.item.ItemStack stack) {
		return ModelFlag.isSet(stack);
	}

	public static void grab(PlayerEntity player) {
		TongsSkills.tryGrab(player);
	}

	public static void slam(PlayerEntity player) {
		TongsSkills.slam(player);
	}

	public static void struggle(net.minecraft.entity.LivingEntity held) {
		TongsSkills.struggle(held);
	}

	public static void punch(PlayerEntity player, int step) {
		GloveCombo.punch(player, step);
	}

	public static void rush(PlayerEntity player) {
		GloveRush.tryStart(player);
	}

	public static float dodgeChance(PlayerEntity player) {
		return GloveGuard.dodgeChance(player);
	}

	public static int caught(PlayerEntity player) {
		return GloveGuard.caughtCount(player);
	}

	public static void forgetDodge(PlayerEntity player) {
		GloveGuard.forgetDodge(player);
	}

	public static void cleaverSwing(PlayerEntity player, int step) {
		CleaverSkills.swing(player, step);
	}

	public static void cleaverStorm(PlayerEntity player) {
		CleaverStorm.tryStart(player);
	}

	public static void readyAttack(PlayerEntity player) {
		AttackPace.reset(player);
	}

	public static void overdrive(PlayerEntity player) {
		InductionSkills.tryOverdrive(player);
	}

	public static void ketchup(PlayerEntity player) {
		SauceSkills.ketchup(player);
	}

	public static void flood(PlayerEntity player) {
		SauceSkills.tryFlood(player);
	}

	public static void startRaid(ServerWorld world, net.minecraft.util.math.BlockPos center) {
		Raids.begin(world, center, 1.5, 2.5);
	}

	public static java.util.List<FoodMonsterEntity> raidMobs(ServerWorld world, net.minecraft.util.math.BlockPos center) {
		return Raids.mobs(world, center);
	}

	public static int raidWave(ServerWorld world, net.minecraft.util.math.BlockPos center) {
		return Raids.wave(world, center);
	}

	public static void hurryRaid(ServerWorld world, net.minecraft.util.math.BlockPos center) {
		Raids.hurry(world, center);
	}

	public static boolean callCustomer(net.minecraft.server.network.ServerPlayerEntity player,
			net.minecraft.util.math.Vec3d at) {
		return Orders.call(player, at);
	}

	public static void setServed(net.minecraft.server.network.ServerPlayerEntity player, int served) {
		Orders.setRank(player, new KitchenRank(served, 0L));
	}

	public static void toastShot(PlayerEntity player) {
		ToastSkills.shoot(player);
	}

	public static void toastBurst(PlayerEntity player) {
		ToastSkills.burst((net.minecraft.server.world.ServerWorld) player.getWorld(), player, player.getMainHandStack(),
				ToastConfig.CHARGE_TICKS);
	}

	public static void toastRain(PlayerEntity player) {
		ToastSkills.tryRain(player);
	}

	public static void snip(PlayerEntity player) {
		ShearSkills.snip(player);
	}

	public static boolean parry(PlayerEntity player) {
		return ShearSkills.startParry(player);
	}

	public static void finale(PlayerEntity player) {
		ShearFinale.tryStart(player);
	}

	public static void microwavePulse(PlayerEntity player) {
		MicrowaveSkills.pulse(player);
	}

	/** 우클릭을 한 틱 누른 것 */
	public static boolean microwaveBeam(PlayerEntity player) {
		return MicrowaveSkills.beam((net.minecraft.server.world.ServerWorld) player.getWorld(), player,
				player.getMainHandStack());
	}

	public static void microwaveFoil(PlayerEntity player) {
		MicrowaveFinale.tryStart(player);
	}

	public static void hammerSwing(PlayerEntity player, int step) {
		HammerSkills.swing(player, step);
	}

	public static void hammerRush(PlayerEntity player) {
		HammerSkills.tryRush(player);
	}

	public static int giantPins(ServerWorld world) {
		return world.getEntitiesByType(EntityType.ITEM_DISPLAY,
				pin -> pin.getCommandTags().contains(GiantPins.TAG) && !pin.getCommandTags().contains(Phantoms.TAG)).size();
	}

	private KitchenTestHooks() {
	}

	public static void graterAttack(PlayerEntity player) {
		GraterSkills.attack(player);
	}

	public static void graterDeflect(PlayerEntity player) {
		GraterSkills.deflectScan((net.minecraft.server.world.ServerWorld) player.getWorld(), player);
	}

	public static void hookAttack(PlayerEntity player) {
		MeatHookSkills.attack(player);
	}

	public static boolean hookThrow(PlayerEntity player) {
		return MeatHookSkills.throwHook(player);
	}

	public static void hookFinale(PlayerEntity player) {
		MeatHookFinale.tryStart(player);
	}

	public static boolean hookReeling(PlayerEntity player) {
		return MeatHookSkills.isReeling(player);
	}

	public static boolean hookFallSafe(PlayerEntity player) {
		return MeatHookSkills.isFallSafe(player);
	}

	public static void wokSmash(PlayerEntity player) {
		WokSkills.smash(player);
	}

	public static boolean wokSpray(PlayerEntity player, int elapsed) {
		return WokSkills.spray((ServerWorld) player.getWorld(), player, player.getMainHandStack(), elapsed);
	}

	public static void wokStorm(PlayerEntity player) {
		WokStorm.tryStart(player);
	}

	public static Vec3d wokStormCenter(PlayerEntity player) {
		return WokStorm.center(player);
	}

	public static void wheelAttack(PlayerEntity player) {
		WheelSkills.attack(player);
	}

	public static boolean wheelDash(PlayerEntity player) {
		return WheelSkills.dash(player);
	}

	public static int wheelStacks(PlayerEntity player) {
		return WheelSkills.stacks(player);
	}

	public static String ladleZones() {
		return LadleSkills.zones();
	}

	public static void ladleClear() {
		LadleSkills.clearZones();
	}

	public static void ladleAttack(PlayerEntity player) {
		LadleSkills.attack(player);
	}

	public static boolean ladleSplash(ServerWorld world, PlayerEntity player) {
		return LadleSkills.splash(world, player);
	}

	public static int ladleBroth(PlayerEntity player) {
		return LadleSkills.broth(player);
	}

	public static void ladleFill(PlayerEntity player, int amount) {
		LadleSkills.fill(player, player.getMainHandStack(), amount);
	}

	public static int ladleScalds(net.minecraft.entity.LivingEntity target) {
		return LadleSkills.scalds(target);
	}

	public static void espressoAttack(PlayerEntity player) {
		EspressoSkills.attack(player);
	}

	public static boolean espressoWand(PlayerEntity player, int elapsed) {
		return EspressoSkills.wand((ServerWorld) player.getWorld(), player, player.getMainHandStack(), elapsed);
	}

	public static int espressoCaffeine(PlayerEntity player) {
		return EspressoSkills.caffeine(player);
	}

	public static void espressoSet(PlayerEntity player, int value) {
		EspressoSkills.setCaffeine(player, player.getMainHandStack(), value);
	}

	public static void espressoOverdose(PlayerEntity player) {
		EspressoOverdose.tryStart(player);
	}

	public static void espressoClear() {
		EspressoSkills.clear();
		EspressoOverdose.clear();
	}

	public static void ladleGeyser(PlayerEntity player) {
		LadleGeyser.tryStart(player);
	}

	public static void pressureAttack(PlayerEntity player) {
		PressureSkills.attack(player);
	}

	public static boolean pressureCharge(ServerWorld world, PlayerEntity player, int elapsed) {
		return PressureSkills.charge(world, player, player.getMainHandStack(), elapsed);
	}

	public static void pressureRelease(ServerWorld world, PlayerEntity player, int elapsed) {
		PressureSkills.chargeEnd(world, player, player.getMainHandStack(), elapsed);
	}

	public static int pressure(PlayerEntity player) {
		return PressureSkills.pressure(player);
	}

	public static void pressureRaise(PlayerEntity player, int amount) {
		PressureSkills.raise(player, player.getMainHandStack(), amount);
	}

	public static void pressureOverdrive(PlayerEntity player) {
		PressureOverdrive.tryStart(player);
	}

	public static void chainsawAttack(PlayerEntity player) {
		ChainsawSkills.attack(player);
	}

	public static boolean chainsawGrind(ServerWorld world, PlayerEntity player, int elapsed) {
		return ChainsawSkills.grind(world, player, player.getMainHandStack(), elapsed);
	}

	public static int chainsawStacks(PlayerEntity player) {
		return ChainsawSkills.stacks(player);
	}

	public static void chainsawRev(PlayerEntity player, int amount) {
		ChainsawSkills.accelerate(player, player.getMainHandStack(), amount);
	}

	public static void chainsawReaper(PlayerEntity player) {
		ChainsawReaper.tryStart(player);
	}

	public static void wheelShred(PlayerEntity player) {
		WheelShredder.tryStart(player);
	}

	public static void ironWokAttack(PlayerEntity player) {
		IronWokSkills.attack(player);
	}

	public static boolean ironWokParry(PlayerEntity player) {
		return IronWokSkills.parry(player);
	}

	public static void ironWokBlast(PlayerEntity player) {
		IronWokBlast.tryStart(player);
	}

	public static int ironWokHeat(PlayerEntity player) {
		return IronWokSkills.heat(player);
	}

	public static void ironWokHeatUp(PlayerEntity player, int amount) {
		IronWokSkills.heatUp(player, player.getMainHandStack(), amount);
	}

	public static void fridgeAttack(PlayerEntity player) {
		FridgeSkills.attack(player);
	}

	public static boolean fridgeBreath(PlayerEntity player) {
		return FridgeSkills.breath(player);
	}

	public static void fridgeSnap(PlayerEntity player) {
		ColdSnap.tryStart(player);
	}

	public static void fridgeChill(LivingEntity target, int stacks) {
		FridgeChill.add((ServerWorld) target.getWorld(), target, stacks, 0);
	}

	public static void hexAttack(PlayerEntity player) {
		HexSkills.attack(player);
	}

	public static boolean hexResonate(PlayerEntity player) {
		return HexSkills.resonate(player);
	}

	public static void hexSkill(PlayerEntity player, int skill) {
		HexSkills.skill(player, skill);
	}

	public static void hexFinish(PlayerEntity player) {
		HexFinisher.tryStart(player);
	}

	public static void hexWatch(PlayerEntity player) {
		HexSkills.watchNow(player);
	}

	public static boolean hexBrew(ServerWorld world, BlockPos pos) {
		return HexRitual.brew(world, pos);
	}

	public static void knifeAttack(PlayerEntity player) {
		KnifeSkills.attack(player);
	}

	public static boolean knifeFan(PlayerEntity player) {
		return KnifeSkills.fan(player);
	}

	public static void knifeRain(PlayerEntity player) {
		KnifeRain.tryStart(player);
	}

	public static Vec3d knifeRainCenter(PlayerEntity player) {
		return KnifeRain.center(player);
	}

	public static void knifeRefresh(PlayerEntity player) {
		KnifeSkills.refresh(player);
	}

	public static void pizzaAttack(PlayerEntity player) {
		PizzaSkills.attack(player);
	}

	public static boolean pizzaDash(PlayerEntity player) {
		return PizzaSkills.dash(player);
	}

	public static void pizzaCharge(PlayerEntity player, int amount) {
		PizzaSkills.charge(player, amount);
	}

	public static void pizzaWalk(PlayerEntity player) {
		PizzaSkills.walk(player);
	}

	public static void pizzaFinale(PlayerEntity player) {
		PizzaBoomerang.tryStart(player);
	}

	public static Vec3d pizzaBlade(PlayerEntity player) {
		return PizzaBoomerang.bladePos(player);
	}

	public static void graterBlizzard(PlayerEntity player) {
		GraterBlizzard.tryStart(player);
	}

	public static String waffleZones() {
		return WaffleSkills.zones();
	}

	public static void waffleClear() {
		WaffleSkills.clearZones();
	}

	public static void waffleAttack(PlayerEntity player) {
		WaffleSkills.attack(player);
	}

	public static boolean waffleSplash(ServerWorld world, PlayerEntity player) {
		return WaffleSkills.splash(world, player);
	}

	public static int waffleBatter(PlayerEntity player) {
		return WaffleSkills.batter(player);
	}

	public static void waffleFill(PlayerEntity player, int amount) {
		WaffleSkills.fill(player, player.getMainHandStack(), amount);
	}

	public static int waffleGrids(net.minecraft.entity.LivingEntity target) {
		return WaffleSkills.grids(target);
	}

	public static void wafflePress(PlayerEntity player) {
		WafflePress.tryStart(player);
	}

	public static void carverAttack(PlayerEntity player) {
		CarverSkills.attack(player);
	}

	public static boolean carverHone(ServerWorld world, PlayerEntity player) {
		return CarverSkills.hone(world, player);
	}

	public static void carverFlurry(PlayerEntity player) {
		CarverFlurry.tryStart(player);
	}

	public static int carverEdge(PlayerEntity player) {
		return CarverSkills.edge(player);
	}

	public static int carverCrits(PlayerEntity player) {
		return CarverSkills.crits(player);
	}

	public static int carverBleeds(net.minecraft.entity.LivingEntity target) {
		return CarverSkills.bleeds(target);
	}

	public static void carverClear() {
		CarverSkills.clearZones();
	}

	public static void breadAttack(PlayerEntity player) {
		BreadSkills.attack(player);
	}

	public static boolean breadSaw(ServerWorld world, PlayerEntity player) {
		return BreadSkills.saw(world, player);
	}

	public static void breadSlice(PlayerEntity player) {
		BreadSlice.tryStart(player);
	}

	public static int breadCrust(net.minecraft.entity.LivingEntity target) {
		return BreadSkills.crust(target);
	}

	public static int breadBleeds(net.minecraft.entity.LivingEntity target) {
		return BreadSkills.bleeds(target);
	}

	public static int breadCrits(PlayerEntity player) {
		return BreadSkills.crits(player);
	}

	public static void breadClear() {
		BreadSkills.clearZones();
	}

	public static void skewerAttack(PlayerEntity player) {
		SkewerSkills.attack(player);
	}

	public static boolean skewerLunge(ServerWorld world, PlayerEntity player) {
		return SkewerSkills.lunge(world, player);
	}

	public static void skewerInferno(PlayerEntity player) {
		SkewerInferno.tryStart(player);
	}

	public static int skewerHeat(PlayerEntity player) {
		return SkewerSkills.heat(player);
	}

	public static void skewerFill(PlayerEntity player, int amount) {
		SkewerSkills.addHeat(player, amount);
	}

	public static boolean skewerWeakened(net.minecraft.entity.LivingEntity target) {
		return SkewerSkills.weakened(target);
	}

	public static void skewerClear() {
		SkewerSkills.clearZones();
	}

	public static String basketZones() {
		return BasketSkills.zones();
	}

	public static void basketClear() {
		BasketSkills.clearZones();
	}

	public static void basketAttack(PlayerEntity player) {
		BasketSkills.attack(player);
	}

	public static boolean basketSplash(ServerWorld world, PlayerEntity player) {
		return BasketSkills.splash(world, player);
	}

	public static int basketBatter(PlayerEntity player) {
		return BasketSkills.batter(player);
	}

	public static void basketFill(PlayerEntity player, int amount) {
		BasketSkills.fill(player, player.getMainHandStack(), amount);
	}

	public static int basketGrids(net.minecraft.entity.LivingEntity target) {
		return BasketSkills.grids(target);
	}

	public static void basketHaul(PlayerEntity player) {
		BasketHaul.tryStart(player);
	}

	public static void noodleAttack(PlayerEntity player) {
		NoodleSkills.attack(player);
	}

	public static boolean noodleExtruder(PlayerEntity player, int elapsed) {
		return NoodleSkills.extruder((ServerWorld) player.getWorld(), player, player.getMainHandStack(), elapsed);
	}

	public static int noodleFlour(PlayerEntity player) {
		return NoodleSkills.flour(player);
	}

	public static void noodleSet(PlayerEntity player, int value) {
		NoodleSkills.setFlour(player, player.getMainHandStack(), value);
	}

	public static void noodleFeast(PlayerEntity player) {
		NoodleFeast.tryStart(player);
	}

	public static void noodleClear() {
		NoodleSkills.clear();
		NoodleFeast.clear();
	}

	public static void purgatoryAttack(PlayerEntity player) {
		PurgatorySkills.attack(player);
	}

	public static boolean purgatoryGuard(PlayerEntity player) {
		return PurgatorySkills.guard((ServerWorld) player.getWorld(), player);
	}

	public static void purgatorySkill(PlayerEntity player, int index) {
		PurgatorySkills.skill(player, index);
	}

	public static int purgatoryCooldown(PlayerEntity player, int index) {
		return PurgatorySkills.cooldownLeft(player, index);
	}

	public static void purgatoryJudgment(PlayerEntity player) {
		PurgatoryJudgment.tryStart(player);
	}

	public static boolean purgatoryJudging(PlayerEntity player) {
		return PurgatoryJudgment.isActive(player);
	}

	public static int purgatoryHeat(PlayerEntity player) {
		return PurgatorySkills.heat(player);
	}

	public static void purgatoryHeatAdd(PlayerEntity player, int amount) {
		PurgatorySkills.addHeat(player, amount);
	}

	public static int purgatoryScorch(net.minecraft.entity.LivingEntity target) {
		return PurgatorySkills.scorches(target);
	}

	public static boolean purgatoryShredded(net.minecraft.entity.LivingEntity target) {
		return PurgatorySkills.isShredded(target);
	}

	public static void purgatoryClear() {
		PurgatorySkills.clearZones();
	}

	public static void gluttonyAttack(PlayerEntity player) {
		GluttonySkills.attack(player);
	}

	public static boolean gluttonyFork(PlayerEntity player) {
		return GluttonySkills.fork((ServerWorld) player.getWorld(), player);
	}

	public static void gluttonySkill(PlayerEntity player, int index) {
		GluttonySkills.skill(player, index);
	}

	public static int gluttonyCooldown(PlayerEntity player, int index) {
		return GluttonySkills.cooldownLeft(player, index);
	}

	public static void gluttonyFeast(PlayerEntity player) {
		GluttonyFeast.tryStart(player);
	}

	public static boolean gluttonyFeasting(PlayerEntity player) {
		return GluttonyFeast.isActive(player);
	}

	public static int gluttonyStacks(PlayerEntity player) {
		return GluttonySkills.stacks(player);
	}

	public static void gluttonyStacksAdd(PlayerEntity player, int amount) {
		GluttonySkills.addStacks(player, amount);
	}

	public static int gluttonyReady(PlayerEntity player) {
		return GluttonySkills.ready(player);
	}

	public static int gluttonyBleed(net.minecraft.entity.LivingEntity target) {
		return GluttonySkills.bleeds(target);
	}

	public static boolean gluttonyAegis(PlayerEntity player) {
		return GluttonySkills.aegisOn(player);
	}

	public static void gluttonyClear() {
		GluttonySkills.clear();
	}

	public static void hourglassAttack(PlayerEntity player) {
		HourglassSkills.attack(player);
	}

	public static boolean hourglassSlow(PlayerEntity player) {
		return HourglassSkills.slow((ServerWorld) player.getWorld(), player);
	}

	public static void hourglassSkill(PlayerEntity player, int index) {
		HourglassSkills.skill(player, index);
	}

	public static int hourglassCooldown(PlayerEntity player, int index) {
		return HourglassSkills.cooldownLeft(player, index);
	}

	public static void hourglassEpoch(PlayerEntity player) {
		HourglassFinale.tryStart(player);
	}

	public static boolean hourglassEpoching(PlayerEntity player) {
		return HourglassFinale.isActive(player);
	}

	public static int hourglassCracks(net.minecraft.entity.LivingEntity target) {
		return HourglassSkills.cracks(target);
	}

	public static void hourglassCracksAdd(PlayerEntity player, net.minecraft.entity.LivingEntity target, int amount) {
		HourglassSkills.addCrack((ServerWorld) player.getWorld(), player.getMainHandStack(), target, amount);
	}

	public static boolean hourglassHasted(PlayerEntity player) {
		return HourglassSkills.hasted(player);
	}

	public static int hourglassHistory(PlayerEntity player) {
		return HourglassSkills.historyTicks(player);
	}

	public static void hourglassClear() {
		HourglassSkills.clear();
	}

	public static void harvestAttack(PlayerEntity player) {
		HarvestSkills.attack(player);
	}

	public static boolean harvestSpin(PlayerEntity player) {
		return HarvestSkills.spin((ServerWorld) player.getWorld(), player);
	}

	public static void harvestSkill(PlayerEntity player, int index) {
		HarvestSkills.skill(player, index);
	}

	public static int harvestCooldown(PlayerEntity player, int index) {
		return HarvestSkills.cooldownLeft(player, index);
	}

	public static void harvestFinale(PlayerEntity player) {
		HarvestFinale.tryStart(player);
	}

	public static boolean harvestFinaling(PlayerEntity player) {
		return HarvestFinale.isActive(player);
	}

	public static int harvestStacks(PlayerEntity player) {
		return HarvestSkills.stacks(player);
	}

	public static void harvestAddStacks(PlayerEntity player, int amount) {
		HarvestSkills.addStacks(player, player.getMainHandStack(), amount);
	}

	public static boolean harvestMarked(net.minecraft.entity.LivingEntity target) {
		return HarvestSkills.marked(target);
	}

	public static boolean harvestBleeding(net.minecraft.entity.LivingEntity target) {
		return HarvestSkills.bleeding(target);
	}

	public static boolean harvestInverting(PlayerEntity player) {
		return HarvestSkills.inverting(player);
	}

	public static void harvestClear() {
		HarvestSkills.clear();
	}

	public static void twinAttack(PlayerEntity player) {
		TwinSkills.attack(player);
	}

	public static boolean twinCross(PlayerEntity player) {
		return TwinSkills.cross((ServerWorld) player.getWorld(), player);
	}

	public static void twinSkill(PlayerEntity player, int index) {
		TwinSkills.skill(player, index);
	}

	public static int twinCooldown(PlayerEntity player, int index) {
		return TwinSkills.cooldownLeft(player, index);
	}

	public static void twinFinale(PlayerEntity player) {
		TwinFinale.tryStart(player);
	}

	public static boolean twinFinaling(PlayerEntity player) {
		return TwinFinale.isActive(player);
	}

	public static int twinStacks(PlayerEntity player) {
		return TwinSkills.stacks(player);
	}

	public static void twinAddStacks(PlayerEntity player, int amount) {
		TwinSkills.addStacks(player, player.getMainHandStack(), amount);
	}

	public static boolean twinMarked(net.minecraft.entity.LivingEntity target) {
		return TwinSkills.marked(target);
	}

	public static boolean twinBleeding(net.minecraft.entity.LivingEntity target) {
		return TwinSkills.bleeding(target);
	}

	public static boolean twinTrancing(PlayerEntity player) {
		return TwinSkills.trancing(player);
	}

	public static void twinClear() {
		TwinSkills.clear();
	}

	public static void revolveAttack(PlayerEntity player) {
		RevolveSkills.attack(player);
	}

	public static boolean revolveCross(PlayerEntity player) {
		return RevolveSkills.cross((ServerWorld) player.getWorld(), player);
	}

	public static void revolveSkill(PlayerEntity player, int index) {
		RevolveSkills.skill(player, index);
	}

	public static int revolveCooldown(PlayerEntity player, int index) {
		return RevolveSkills.cooldownLeft(player, index);
	}

	public static void revolveFinale(PlayerEntity player) {
		RevolveFinale.tryStart(player);
	}

	public static boolean revolveFinaling(PlayerEntity player) {
		return RevolveFinale.isActive(player);
	}

	public static int revolveStacks(PlayerEntity player) {
		return RevolveSkills.stacks(player);
	}

	public static void revolveAddStacks(PlayerEntity player, int amount) {
		RevolveSkills.addStacks(player, player.getMainHandStack(), amount);
	}

	public static boolean revolveMarked(net.minecraft.entity.LivingEntity target) {
		return RevolveSkills.marked(target);
	}

	public static boolean revolveBleeding(net.minecraft.entity.LivingEntity target) {
		return RevolveSkills.bleeding(target);
	}

	public static boolean revolveTrancing(PlayerEntity player) {
		return RevolveSkills.trancing(player);
	}

	public static void revolveClear() {
		RevolveSkills.clear();
	}

	public static void eclipseAttack(PlayerEntity player) {
		EclipseSkills.attack(player);
	}

	public static boolean eclipseCross(PlayerEntity player) {
		return EclipseSkills.arc((ServerWorld) player.getWorld(), player);
	}

	public static void eclipseSkill(PlayerEntity player, int index) {
		EclipseSkills.skill(player, index);
	}

	public static int eclipseCooldown(PlayerEntity player, int index) {
		return EclipseSkills.cooldownLeft(player, index);
	}

	public static void eclipseFinale(PlayerEntity player) {
		EclipseFinale.tryStart(player);
	}

	public static boolean eclipseFinaling(PlayerEntity player) {
		return EclipseFinale.isActive(player);
	}

	public static int eclipseStacks(PlayerEntity player) {
		return EclipseSkills.stacks(player);
	}

	public static void eclipseAddStacks(PlayerEntity player, int amount) {
		EclipseSkills.addStacks(player, player.getMainHandStack(), amount);
	}

	public static boolean eclipseFlashing(PlayerEntity player) {
		return EclipseSkills.flashing(player);
	}

	public static boolean eclipseScorched(net.minecraft.entity.LivingEntity target) {
		return EclipseSkills.scorched(target);
	}

	public static boolean eclipsing(PlayerEntity player) {
		return EclipseSkills.eclipsing(player);
	}

	public static int eclipseLights(PlayerEntity player) {
		return EclipseSkills.lights(player);
	}

	public static void eclipseClear() {
		EclipseSkills.clear();
	}

}
