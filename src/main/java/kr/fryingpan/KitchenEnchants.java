package kr.fryingpan;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;

/** 전용 인챈트. 정의 파일은 data/fryingpan/enchantment/ 에 있다. */
public final class KitchenEnchants {
	// 프라이팬
	public static final RegistryKey<Enchantment> WEIGHT = key("weight");
	public static final RegistryKey<Enchantment> RIPOSTE = key("riposte");
	public static final RegistryKey<Enchantment> SIZZLE = key("sizzle");
	// 밀대
	public static final RegistryKey<Enchantment> GIANT = key("giant");
	public static final RegistryKey<Enchantment> LONG_ROLL = key("long_roll");
	public static final RegistryKey<Enchantment> STICKY = key("sticky_dough");

	// 주방 토치
	public static final RegistryKey<Enchantment> HIGH_HEAT = key("high_heat");
	public static final RegistryKey<Enchantment> LONG_NOZZLE = key("long_nozzle");
	public static final RegistryKey<Enchantment> BIG_BLAST = key("big_blast");
	public static final RegistryKey<Enchantment> QUICK_RELOAD = key("quick_reload");

	// 핸드믹서
	public static final RegistryKey<Enchantment> BEATER_EDGE = key("beater_edge");
	public static final RegistryKey<Enchantment> STRONG_SUCTION = key("strong_suction");
	public static final RegistryKey<Enchantment> HIGH_VOLTAGE = key("high_voltage");
	public static final RegistryKey<Enchantment> COOLING_FAN = key("cooling_fan");

	// 주방 집게
	public static final RegistryKey<Enchantment> FIRM_GRIP = key("firm_grip");
	public static final RegistryKey<Enchantment> LONG_TONGS = key("long_tongs");
	public static final RegistryKey<Enchantment> WELL_DONE = key("well_done");
	public static final RegistryKey<Enchantment> POWER_THROW = key("power_throw");

	// 고무장갑
	public static final RegistryKey<Enchantment> COMBO_BURST = key("combo_burst");
	public static final RegistryKey<Enchantment> WEAVING = key("weaving");
	public static final RegistryKey<Enchantment> RETURN_THROW = key("return_throw");
	public static final RegistryKey<Enchantment> RUSH_MASTER = key("rush_master");

	// 중식도
	public static final RegistryKey<Enchantment> DEEP_CUT = key("deep_cut");
	public static final RegistryKey<Enchantment> BUTCHER = key("butcher");
	public static final RegistryKey<Enchantment> QUICK_DRAW = key("quick_draw");
	public static final RegistryKey<Enchantment> THOUSAND_BLADES = key("thousand_blades");

	// 고무장갑 추가
	public static final RegistryKey<Enchantment> SHOCKWAVE = key("shockwave");
	public static final RegistryKey<Enchantment> TASTY_HIT = key("tasty_hit");

	// 인덕션
	public static final RegistryKey<Enchantment> OVERCLOCK = key("overclock");
	public static final RegistryKey<Enchantment> WIDE_COIL = key("wide_coil");
	public static final RegistryKey<Enchantment> RESIDUAL_FIELD = key("residual_field");
	public static final RegistryKey<Enchantment> FAST_CHARGE = key("fast_charge");

	// 케첩 & 머스타드
	public static final RegistryKey<Enchantment> THICK_SAUCE = key("thick_sauce");
	public static final RegistryKey<Enchantment> SWEET_BURST = key("sweet_burst");
	public static final RegistryKey<Enchantment> STICKY_SAUCE = key("sticky_sauce");
	public static final RegistryKey<Enchantment> SQUEEZE_MASTER = key("squeeze_master");

	// 육망치
	public static final RegistryKey<Enchantment> HEAVY_HEAD = key("heavy_head");
	public static final RegistryKey<Enchantment> TENDER_MASTER = key("tender_master");
	public static final RegistryKey<Enchantment> EARTHQUAKE = key("earthquake");
	public static final RegistryKey<Enchantment> MINCE_GOD = key("mince_god");

	// 토스터기 유탄발사기
	public static final RegistryKey<Enchantment> HOT_COIL = key("hot_coil");
	public static final RegistryKey<Enchantment> GUIDANCE = key("guidance");
	public static final RegistryKey<Enchantment> BIG_LOAF = key("big_loaf");
	public static final RegistryKey<Enchantment> QUICK_POP = key("quick_pop");

	// 주방 가위
	public static final RegistryKey<Enchantment> RAZOR_EDGE = key("razor_edge");
	public static final RegistryKey<Enchantment> CLEAN_FINISH = key("clean_finish");
	public static final RegistryKey<Enchantment> QUICK_SNIP = key("quick_snip");
	public static final RegistryKey<Enchantment> GRAND_CUT = key("grand_cut");

	// 전자레인지 캐논
	public static final RegistryKey<Enchantment> MAGNETRON = key("magnetron");
	public static final RegistryKey<Enchantment> WAVEGUIDE = key("waveguide");
	public static final RegistryKey<Enchantment> HEAT_CONDUCTION = key("heat_conduction");
	public static final RegistryKey<Enchantment> QUICK_DEFROST = key("quick_defrost");

	// 치즈 그레이터
	public static final RegistryKey<Enchantment> FINE_BLADES = key("fine_blades");
	public static final RegistryKey<Enchantment> SPIKED_GUARD = key("spiked_guard");
	public static final RegistryKey<Enchantment> BULLDOZER = key("bulldozer");
	public static final RegistryKey<Enchantment> AGED_CHEESE = key("aged_cheese");
	public static final RegistryKey<Enchantment> RIP_MASTER = key("rip_master");
	public static final RegistryKey<Enchantment> LONG_CHAIN = key("long_chain");
	public static final RegistryKey<Enchantment> FAST_WINCH = key("fast_winch");
	public static final RegistryKey<Enchantment> SLAUGHTERHOUSE = key("slaughterhouse");

	// 피자 커터 톱날창
	public static final RegistryKey<Enchantment> SHARP_TEETH = key("sharp_teeth");
	public static final RegistryKey<Enchantment> HIGH_TORQUE_MOTOR = key("high_torque_motor");
	public static final RegistryKey<Enchantment> LONG_SHAFT = key("long_shaft");
	public static final RegistryKey<Enchantment> MEGA_CUTTER = key("mega_cutter");

	// 원목 나이프 블록
	public static final RegistryKey<Enchantment> HONED_EDGE = key("honed_edge");
	public static final RegistryKey<Enchantment> WIDE_SHEATH = key("wide_sheath");
	public static final RegistryKey<Enchantment> SWIFT_RESTOCK = key("swift_restock");
	public static final RegistryKey<Enchantment> BLADE_STORM = key("blade_storm");

	// 업소용 중화 화구 캐논
	public static final RegistryKey<Enchantment> WOK_HEI = key("wok_hei");
	public static final RegistryKey<Enchantment> BLUE_FLAME = key("blue_flame");
	public static final RegistryKey<Enchantment> PRESSURE_VALVE = key("pressure_valve");
	public static final RegistryKey<Enchantment> STORM_MASTER = key("storm_master");

	// 피자 커터 휠
	public static final RegistryKey<Enchantment> WHEEL_HONE = key("wheel_hone");
	public static final RegistryKey<Enchantment> BALL_BEARING = key("ball_bearing");
	public static final RegistryKey<Enchantment> QUICK_STEP = key("quick_step");
	public static final RegistryKey<Enchantment> SHRED_MASTER = key("shred_master");

	// 무쇠 웍
	public static final RegistryKey<Enchantment> SEASONED_IRON = key("seasoned_iron");
	public static final RegistryKey<Enchantment> HEAT_RETENTION = key("heat_retention");
	public static final RegistryKey<Enchantment> IRON_REBOUND = key("iron_rebound");
	public static final RegistryKey<Enchantment> FIRE_FEAST = key("fire_feast");

	public static final RegistryKey<Enchantment> DEEP_FREEZE = key("deep_freeze");
	public static final RegistryKey<Enchantment> COLD_CORE = key("cold_core");
	public static final RegistryKey<Enchantment> WIDE_DOOR = key("wide_door");
	public static final RegistryKey<Enchantment> ENERGY_SAVER = key("energy_saver");

	// 정육용 전동 전기톱
	public static final RegistryKey<Enchantment> RAZOR_CHAIN = key("razor_chain");
	public static final RegistryKey<Enchantment> OVERHEATED_MOTOR = key("overheated_motor");
	public static final RegistryKey<Enchantment> DEEP_LACERATION = key("deep_laceration");
	public static final RegistryKey<Enchantment> REAPER_MASTER = key("reaper_master");

	// 업소용 압력솥
	public static final RegistryKey<Enchantment> HEAVY_LID = key("heavy_lid");
	public static final RegistryKey<Enchantment> HIGH_GAUGE = key("high_gauge");
	public static final RegistryKey<Enchantment> STEAM_WHISTLE = key("steam_whistle");
	public static final RegistryKey<Enchantment> SAFETY_OVERRIDE = key("safety_override");

	// 사골 국자
	public static final RegistryKey<Enchantment> THICK_STOCK = key("thick_stock");
	public static final RegistryKey<Enchantment> DEEP_BOWL = key("deep_bowl");
	public static final RegistryKey<Enchantment> LONG_THROW = key("long_throw");
	public static final RegistryKey<Enchantment> BOILING_GEYSER = key("boiling_geyser");
	public static final RegistryKey<Enchantment> CRISP_GRID = key("crisp_grid");
	public static final RegistryKey<Enchantment> DEEP_POCKET = key("deep_pocket");
	public static final RegistryKey<Enchantment> SYRUP_FLING = key("syrup_fling");
	public static final RegistryKey<Enchantment> HEAVY_PRESS = key("heavy_press");
	// 튀김 바스켓
	public static final RegistryKey<Enchantment> CRISP_FRY = key("crisp_fry");
	public static final RegistryKey<Enchantment> BIG_BASKET = key("big_basket");
	public static final RegistryKey<Enchantment> OIL_SPLATTER = key("oil_splatter");
	public static final RegistryKey<Enchantment> DOUBLE_FRY = key("double_fry");

	// 셰프 카빙 나이프
	public static final RegistryKey<Enchantment> KEEN_GRAIN = key("keen_grain");
	public static final RegistryKey<Enchantment> FINE_HONE = key("fine_hone");
	public static final RegistryKey<Enchantment> BLEEDING_EDGE = key("bleeding_edge");
	public static final RegistryKey<Enchantment> MASTER_FINISH = key("master_finish");

	// 대형 바비큐 꼬챙이
	public static final RegistryKey<Enchantment> GRILL_MASTER = key("grill_master");
	public static final RegistryKey<Enchantment> LONG_SPIT = key("long_spit");
	public static final RegistryKey<Enchantment> SEAR_MASTER = key("sear_master");
	public static final RegistryKey<Enchantment> INFERNO_SPIT = key("inferno_spit");

	// 톱니 빵칼
	public static final RegistryKey<Enchantment> FINE_SERRATION = key("fine_serration");
	public static final RegistryKey<Enchantment> CRUST_BREAKER = key("crust_breaker");
	public static final RegistryKey<Enchantment> SAW_MASTER = key("saw_master");
	public static final RegistryKey<Enchantment> PERFECT_SLICE = key("perfect_slice");

	// 에스프레소 머신
	public static final RegistryKey<Enchantment> DOUBLE_SHOT = key("double_shot");
	public static final RegistryKey<Enchantment> BIG_BOILER = key("big_boiler");
	public static final RegistryKey<Enchantment> STEAM_PRESSURE = key("steam_pressure");
	public static final RegistryKey<Enchantment> BARISTA_MASTER = key("barista_master");
	public static final RegistryKey<Enchantment> THICK_NOODLE = key("thick_noodle");
	public static final RegistryKey<Enchantment> TEMPER_ART = key("temper_art");
	public static final RegistryKey<Enchantment> BLACK_FLAME = key("black_flame");
	public static final RegistryKey<Enchantment> STEEL_PARRY = key("steel_parry");
	public static final RegistryKey<Enchantment> FURNACE_LORD = key("furnace_lord");
	public static final RegistryKey<Enchantment> SILVER_EDGE = key("silver_edge");
	public static final RegistryKey<Enchantment> DEEP_HUNGER = key("deep_hunger");
	public static final RegistryKey<Enchantment> SWIFT_RECALL = key("swift_recall");
	public static final RegistryKey<Enchantment> BANQUET_HOST = key("banquet_host");
	public static final RegistryKey<Enchantment> TEMPORAL_EDGE = key("temporal_edge");
	public static final RegistryKey<Enchantment> DEEP_RIFT = key("deep_rift");
	public static final RegistryKey<Enchantment> SWIFT_SAND = key("swift_sand");
	public static final RegistryKey<Enchantment> EPOCH_LORD = key("epoch_lord");
	// 만찬의 수확자
	public static final RegistryKey<Enchantment> REAPING_EDGE = key("reaping_edge");
	public static final RegistryKey<Enchantment> SOUL_GRANARY = key("soul_granary");
	public static final RegistryKey<Enchantment> FAMISHED_SCYTHE = key("famished_scythe");
	public static final RegistryKey<Enchantment> GRIM_HARVEST = key("grim_harvest");
	public static final RegistryKey<Enchantment> MIDNIGHT_EDGE = key("midnight_edge");
	public static final RegistryKey<Enchantment> DAWN_TEMPO = key("dawn_tempo");
	public static final RegistryKey<Enchantment> CROSS_CARVING = key("cross_carving");
	public static final RegistryKey<Enchantment> THOUSAND_NIGHTS = key("thousand_nights");
	public static final RegistryKey<Enchantment> CRESCENT_EDGE = key("crescent_edge");
	public static final RegistryKey<Enchantment> CYCLE_TEMPO = key("cycle_tempo");
	public static final RegistryKey<Enchantment> FAMISHED_RING = key("famished_ring");
	public static final RegistryKey<Enchantment> BLOOD_MOON = key("blood_moon_feast");
	public static final RegistryKey<Enchantment> CORONA_EDGE = key("corona_edge");
	public static final RegistryKey<Enchantment> LONG_ECLIPSE = key("long_eclipse");
	public static final RegistryKey<Enchantment> SEARING_GAZE = key("searing_gaze");
	public static final RegistryKey<Enchantment> WHITE_FEAST = key("white_feast");
	public static final RegistryKey<Enchantment> BIG_DOUGH = key("big_dough");
	public static final RegistryKey<Enchantment> EXTRUDER_PRESSURE = key("extruder_pressure");
	public static final RegistryKey<Enchantment> PASTA_MASTER = key("pasta_master");

	// 심연의 저주인형
	public static final RegistryKey<Enchantment> DEEP_GRUDGE = key("deep_grudge");
	public static final RegistryKey<Enchantment> LONG_CURSE = key("long_curse");
	public static final RegistryKey<Enchantment> SOUL_LINK = key("soul_link");
	public static final RegistryKey<Enchantment> BLACK_RITUAL = key("black_ritual");

	private static RegistryKey<Enchantment> key(String name) {
		return RegistryKey.of(RegistryKeys.ENCHANTMENT, FryingPanMod.id(name));
	}

	public static int level(ItemStack stack, RegistryKey<Enchantment> key) {
		for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : stack.getEnchantments().getEnchantmentEntries()) {
			if (entry.getKey().matchesKey(key)) {
				return entry.getIntValue();
			}
		}
		return 0;
	}

	private KitchenEnchants() {
	}
}
