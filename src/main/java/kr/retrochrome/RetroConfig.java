package kr.retrochrome;

import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** 모든 수치. 월드마다 serverconfig/retrochrome-server.toml 에서 바꿀 수 있고 접속자에게 동기화된다. */
public final class RetroConfig {
   public static final ModConfigSpec SPEC;
   private static final Map<Retro, ModConfigSpec.IntValue> CAPACITY = new EnumMap<>(Retro.class);
   public static final ModConfigSpec.IntValue BOOST_SLOWDOWN;
   public static final ModConfigSpec.DoubleValue RELAY_DURATION;
   public static final ModConfigSpec.IntValue ACCELERATOR_SLOWDOWN;
   public static final ModConfigSpec.DoubleValue ACCELERATOR_SECONDS;
   public static final ModConfigSpec.DoubleValue ACCELERATOR_COOLDOWN;
   public static final ModConfigSpec.DoubleValue DASH_SPEED;
   public static final ModConfigSpec.DoubleValue DASH_IMMUNITY;
   public static final ModConfigSpec.DoubleValue DASH_COOLDOWN;
   public static final ModConfigSpec.DoubleValue POISON_HEAL;
   public static final ModConfigSpec.DoubleValue LUNG_HUNGER;
   public static final ModConfigSpec.IntValue LUNG_BREATH;
   public static final ModConfigSpec.DoubleValue HEAT_DAMAGE;
   public static final ModConfigSpec.DoubleValue INDUCTOR_ARMOR;
   public static final ModConfigSpec.DoubleValue INDUCTOR_SECONDS;
   public static final ModConfigSpec.DoubleValue NOX_NOISE;
   public static final ModConfigSpec.DoubleValue NOX_DECK;
   public static final ModConfigSpec.DoubleValue NOX_DAMAGE;
   public static final ModConfigSpec.DoubleValue NOX_LIMIT;
   public static final ModConfigSpec.DoubleValue NANO_DAMAGE;
   public static final ModConfigSpec.DoubleValue NANO_GREAT_DAMAGE;
   public static final ModConfigSpec.DoubleValue NANO_REACH;
   public static final ModConfigSpec.DoubleValue NANO_CHARGE;
   public static final ModConfigSpec.DoubleValue NANO_GUARD;
   public static final ModConfigSpec.DoubleValue NANO_GUARD_COST;
   public static final ModConfigSpec.DoubleValue NANO_REGROWTH;
   public static final ModConfigSpec.DoubleValue NANO_DASH_SPEED;
   public static final ModConfigSpec.DoubleValue NANO_DASH_COOLDOWN;
   public static final ModConfigSpec.DoubleValue SHOTGUN_LOAD;
   public static final ModConfigSpec.DoubleValue SHOTGUN_DAMAGE;
   public static final ModConfigSpec.DoubleValue JAW_RANGE;
   public static final ModConfigSpec.DoubleValue JAW_DAMAGE;
   public static final ModConfigSpec.DoubleValue JAW_COOLDOWN;
   public static final ModConfigSpec.DoubleValue JAW_CRUSH_SECONDS;
   public static final ModConfigSpec.DoubleValue JAW_STAGGER_SECONDS;
   public static final ModConfigSpec.DoubleValue JAW_EAT_SECONDS;
   public static final ModConfigSpec.DoubleValue TAIL_RANGE;
   public static final ModConfigSpec.DoubleValue STAB_DAMAGE;
   public static final ModConfigSpec.DoubleValue STING_DAMAGE;
   public static final ModConfigSpec.DoubleValue TAIL_COOLDOWN;
   public static final ModConfigSpec.DoubleValue VENOM_SECONDS;
   public static final ModConfigSpec.DoubleValue VENOM_DAMAGE;
   public static final ModConfigSpec.DoubleValue GALLOP_WARMUP;
   public static final ModConfigSpec.DoubleValue GALLOP_START;
   public static final ModConfigSpec.DoubleValue GALLOP_MAX;
   public static final ModConfigSpec.DoubleValue WALL_SECONDS;
   public static final ModConfigSpec.DoubleValue WALL_SPEED;
   public static final ModConfigSpec.DoubleValue LEAP_SPEED;
   public static final ModConfigSpec.DoubleValue POUNCE_RANGE;
   public static final ModConfigSpec.DoubleValue POUNCE_SPEED;
   public static final ModConfigSpec.DoubleValue POUNCE_COOLDOWN;
   public static final ModConfigSpec.DoubleValue POUNCE_DAMAGE;
   public static final ModConfigSpec.DoubleValue SLASH_DAMAGE;
   public static final ModConfigSpec.DoubleValue BLADE_BONUS;
   public static final ModConfigSpec.DoubleValue TOPPLE_LIMIT;

   static {
      ModConfigSpec.Builder b = new ModConfigSpec.Builder();
      b.comment("Cyberware capacity used by each implant").push("capacity");
      for (Retro retro : Retro.values()) {
         CAPACITY.put(retro, b.defineInRange(retro.id, retro.defaultCapacity, 0, 500));
      }
      b.pop();
      b.push("kerenzikov_boost_system");
      BOOST_SLOWDOWN = b.comment("Percentage points added to Kerenzikov's time slowdown").defineInRange("slowdown_bonus", 15, 0, 99);
      b.pop().push("nanorelays");
      RELAY_DURATION = b.comment("Extra Sandevistan and Kerenzikov duration (0.25 = +25%)").defineInRange("duration_bonus", 0.25, 0.0, 10.0);
      b.pop().push("synaptic_accelerator");
      ACCELERATOR_SLOWDOWN = b.defineInRange("slowdown_percent", 50, 1, 99);
      ACCELERATOR_SECONDS = b.defineInRange("duration_seconds", 3.0, 0.1, 60.0);
      ACCELERATOR_COOLDOWN = b.defineInRange("cooldown_seconds", 40.0, 0.5, 3600.0);
      b.pop().push("maneuvering_system");
      DASH_SPEED = b.defineInRange("dash_speed", 0.95, 0.1, 4.0);
      DASH_IMMUNITY = b.comment("Attacks are dodged for this long after an air dodge").defineInRange("dodge_seconds", 0.3, 0.0, 5.0);
      DASH_COOLDOWN = b.defineInRange("cooldown_seconds", 0.75, 0.0, 60.0);
      b.pop().push("metabolic_editor");
      POISON_HEAL = b.comment("Health restored per second and poison level").defineInRange("heal_per_second", 1.0, 0.0, 20.0);
      b.pop().push("syn_lungs");
      LUNG_HUNGER = b.comment("Hunger drain removed (0.3 = -30%)").defineInRange("hunger_reduction", 0.3, 0.0, 1.0);
      LUNG_BREATH = b.comment("How many times longer you can hold your breath").defineInRange("breath_multiplier", 3, 1, 100);
      b.pop().push("heat_converter");
      HEAT_DAMAGE = b.comment("Extra damage while burning (0.2 = +20%)").defineInRange("damage_bonus", 0.2, 0.0, 10.0);
      b.pop().push("inductor");
      INDUCTOR_ARMOR = b.comment("Extra armor after absorbing a shock (0.5 = +50%)").defineInRange("armor_bonus", 0.5, 0.0, 10.0);
      INDUCTOR_SECONDS = b.defineInRange("duration_seconds", 10.0, 0.5, 600.0);
      b.pop().push("mantid_striders");
      GALLOP_WARMUP = b.comment("Seconds of sprinting before dropping to all fours").defineInRange("warmup_seconds", 1.0, 0.0, 30.0);
      GALLOP_START = b.comment("Extra speed when the gallop starts (0.5 = +50%)").defineInRange("start_speed_bonus", 0.5, 0.0, 10.0);
      GALLOP_MAX = b.comment("Extra speed after three seconds").defineInRange("max_speed_bonus", 1.5, 0.0, 10.0);
      WALL_SECONDS = b.comment("Longest wall run without touching the ground").defineInRange("wall_seconds", 2.5, 0.0, 60.0);
      WALL_SPEED = b.comment("Wall run speed in blocks per tick").defineInRange("wall_speed", 0.6, 0.05, 3.0);
      LEAP_SPEED = b.defineInRange("leap_speed", 1.2, 0.1, 5.0);
      POUNCE_RANGE = b.defineInRange("pounce_range", 9.0, 1.0, 64.0);
      POUNCE_SPEED = b.defineInRange("pounce_speed", 1.5, 0.1, 5.0);
      POUNCE_COOLDOWN = b.defineInRange("pounce_cooldown_seconds", 1.5, 0.0, 600.0);
      POUNCE_DAMAGE = b.defineInRange("pounce_damage", 9.0, 0.0, 1000.0);
      SLASH_DAMAGE = b.comment("Damage of each of the four slashes after a pounce").defineInRange("slash_damage", 3.0, 0.0, 1000.0);
      BLADE_BONUS = b.comment("Extra pounce damage with Mantis Blades installed; slashes deal x1.5").defineInRange("mantis_blades_bonus", 5.0, 0.0, 1000.0);
      TOPPLE_LIMIT = b.comment("Targets with more max health than this are not knocked down").defineInRange("topple_max_health", 120.0, 0.0, 100000.0);
      b.pop().push("scorpion_tail");
      TAIL_RANGE = b.defineInRange("range", 4.5, 1.0, 32.0);
      STAB_DAMAGE = b.defineInRange("stab_damage", 4.0, 0.0, 1000.0);
      STING_DAMAGE = b.comment("Damage of every third stab, which also injects venom").defineInRange("sting_damage", 7.0, 0.0, 1000.0);
      TAIL_COOLDOWN = b.comment("Shortest time between two stabs").defineInRange("cooldown_seconds", 0.4, 0.0, 600.0);
      VENOM_SECONDS = b.defineInRange("venom_seconds", 5.0, 0.0, 600.0);
      VENOM_DAMAGE = b.comment("Venom damage per second; works on undead too").defineInRange("venom_damage_per_second", 2.0, 0.0, 1000.0);
      b.pop().push("holo_mandibles");
      JAW_RANGE = b.defineInRange("bite_range", 3.0, 0.5, 16.0);
      JAW_DAMAGE = b.defineInRange("bite_damage", 5.0, 0.0, 1000.0);
      JAW_COOLDOWN = b.defineInRange("bite_cooldown_seconds", 4.0, 0.0, 600.0);
      JAW_CRUSH_SECONDS = b.comment("How long a bitten target loses half its armor").defineInRange("crush_seconds", 5.0, 0.0, 600.0);
      JAW_STAGGER_SECONDS = b.comment("How long a bitten target cannot move or strike; not for bosses").defineInRange("stagger_seconds", 1.0, 0.0, 60.0);
      JAW_EAT_SECONDS = b.comment("Shortest time between two automatic meals").defineInRange("eat_interval_seconds", 1.5, 0.8, 600.0);
      b.pop().push("arm_shotgun");
      SHOTGUN_LOAD = b.comment("Automatic reload time of one arm").defineInRange("reload_seconds", 1.8, 0.2, 60.0);
      SHOTGUN_DAMAGE = b.comment("Multiplier on the damage of TaCZ's short double barrel").defineInRange("damage_multiplier", 1.0, 0.0, 100.0);
      b.pop().push("nano_core");
      NANO_DAMAGE = b.comment("Damage of one blade slash").defineInRange("damage", 10.0, 0.0, 200.0);
      NANO_GREAT_DAMAGE = b.comment("Damage of a fully grown greatsword").defineInRange("great_damage", 32.0, 0.0, 200.0);
      NANO_REACH = b.comment("Reach of the blade in blocks").defineInRange("reach", 4.0, 0.0, 200.0);
      NANO_CHARGE = b.comment("Time for the greatsword to grow").defineInRange("charge_seconds", 0.9, 0.0, 200.0);
      NANO_GUARD = b.comment("Share of damage stopped by the plates").defineInRange("guard", 0.4, 0.0, 1.0);
      NANO_GUARD_COST = b.comment("Grains used per point of damage stopped (100 in total)").defineInRange("guard_cost", 5.0, 0.0, 200.0);
      NANO_REGROWTH = b.comment("Grains regrown per second").defineInRange("regrowth", 16.0, 0.0, 200.0);
      NANO_DASH_SPEED = b.comment("Dash speed in blocks per tick").defineInRange("dash_speed", 1.3, 0.0, 200.0);
      NANO_DASH_COOLDOWN = b.comment("Time to regain one dash").defineInRange("dash_cooldown_seconds", 2.0, 0.0, 200.0);
      b.pop().push("nox");
      NOX_NOISE = b.comment("Blackwall noise added by one bullet (devoured at 100)").defineInRange("noise_per_hit", 9.0, 0.0, 1000.0);
      NOX_DECK = b.comment("Noise multiplier for shooters with a working cyberdeck").defineInRange("cyberdeck_multiplier", 1.5, 0.0, 1000.0);
      NOX_DAMAGE = b.comment("Damage when devoured, plus 35% of the maximum health").defineInRange("devour_damage", 14.0, 0.0, 1000.0);
      NOX_LIMIT = b.comment("Most damage one devouring can deal").defineInRange("devour_limit", 60.0, 0.0, 1000.0);
      b.pop();
      SPEC = b.build();
   }

   private RetroConfig() {
   }

   public static int capacity(Retro retro) {
      return get(CAPACITY.get(retro));
   }

   /** 설정이 아직 안 읽힌 때(제목 화면 등)에는 기본값을 쓴다. */
   public static <T> T get(ModConfigSpec.ConfigValue<T> value) {
      return SPEC.isLoaded() ? value.get() : value.getDefault();
   }

   public static int ticks(ModConfigSpec.DoubleValue seconds) {
      return (int)Math.round(get(seconds) * 20.0);
   }
}
