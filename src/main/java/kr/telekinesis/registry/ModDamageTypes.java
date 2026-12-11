package kr.telekinesis.registry;

import kr.telekinesis.TelekinesisMod;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** data/telekinesis/damage_type/telekinetic_impact.json 과 짝. */
public final class ModDamageTypes {
	public static final RegistryKey<DamageType> TELEKINETIC_IMPACT =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, TelekinesisMod.id("telekinetic_impact"));

	private ModDamageTypes() {
	}

	public static DamageSource impact(World world, @Nullable Entity projectile, @Nullable Entity attacker) {
		return new DamageSource(
				world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(TELEKINETIC_IMPACT),
				projectile, attacker);
	}
}
