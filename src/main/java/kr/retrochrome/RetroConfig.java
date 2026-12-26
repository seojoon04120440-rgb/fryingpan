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
