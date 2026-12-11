package kr.gravityvector.registry;

import kr.gravityvector.GravityVectorMod;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.World;

/** data/gravityvector/damage_type/gravity_burst.json 과 짝. */
public final class ModDamageTypes {
	public static final RegistryKey<DamageType> GRAVITY_BURST =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, GravityVectorMod.id("gravity_burst"));

	private ModDamageTypes() {
	}

	public static DamageSource burst(World world, Entity attacker) {
		return new DamageSource(world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(GRAVITY_BURST),
				attacker, attacker);
	}
}
