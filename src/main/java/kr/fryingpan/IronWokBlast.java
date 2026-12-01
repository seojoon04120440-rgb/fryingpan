package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** F: 화염 볶음 폭발. 웍을 치켜들었다가 내리치며, 쌓인 축열만큼 넓고 세게 터뜨린다. */
public final class IronWokBlast {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
		Vec3d center;
		double radius;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private IronWokBlast() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(IronWokBlast::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CASTS.values().forEach(cast -> IronWokItem.setLook(cast.stack, IronWokItem.COLD));
			CASTS.clear();
		});
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !IronWokSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player)) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.CAST_IRON_WOK);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.iron_wok_blast_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.CAST_IRON_WOK, IronWokConfig.BLAST_COOLDOWN
				- IronWokConfig.FEAST_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.FIRE_FEAST));
		IronWokSkills.cancel(player);
		player.stopUsingItem();
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		CASTS.put(player.getUuid(), cast);
		IronWokSkills.heatUp(player, stack, 0);
		IronWokSkills.refresh(player);
		IronWokSkills.send(player, IronWokAnim.BLAST);
		player.sendMessage(Text.translatable("message.fryingpan.iron_wok_blast").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_FIRECHARGE_USE, 1.3F, 0.6F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_FIRE_AMBIENT, 2.0F, 0.8F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 터지기 전에 바꿔 들거나 죽거나 기절하면 멈춘다.
			boolean held = !owner.isRemoved() && owner.getWorld() == cast.world && IronWokSkills.usable(owner)
					&& owner.getMainHandStack() == cast.stack;
			if ((cast.center == null && !held) || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				IronWokItem.setLook(cast.stack, IronWokItem.COLD);
				IronWokSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		if (age < IronWokConfig.BLAST_TICK) { // 치켜든 웍 위로 불길이 모인다.
			Vec3d top = owner.getPos().add(0.0, 2.7, 0.0);
			world.spawnParticles(ParticleTypes.FLAME, top.x, top.y, top.z, 4 + age / 2, 0.35, 0.2, 0.35, 0.03);
			world.spawnParticles(IronWokSkills.EMBER, top.x, top.y - 0.3, top.z, 4, 0.6, 0.4, 0.6, 0.0);
			if (age % 5 == 0) {
				ShearSkills.play(world, top, SoundEvents.ITEM_FIRECHARGE_USE, 0.6F, 0.8F + age * 0.05F);
			}
		} else if (age == IronWokConfig.BLAST_TICK) {
			explode(cast);
		} else if (cast.center != null) {
			wave(cast, age - IronWokConfig.BLAST_TICK);
		}
		return age < IronWokConfig.BLAST_END;
	}

	private static void explode(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		int heat = IronWokSkills.spend(owner);
		int feast = KitchenEnchants.level(stack, KitchenEnchants.FIRE_FEAST);
		cast.radius = IronWokConfig.BLAST_RADIUS + IronWokConfig.HEAT_RADIUS * heat;
		cast.center = owner.getPos().add(Vec3d.fromPolar(0.0F, owner.getYaw()).multiply(IronWokConfig.BLAST_AHEAD));
		float impact = IronWokConfig.BLAST_DAMAGE + IronWokConfig.BLAST_HEAT_DAMAGE * heat
				+ IronWokConfig.FEAST_DAMAGE * feast;
		float fire = IronWokConfig.BLAST_FLAME + IronWokConfig.BLAST_HEAT_FLAME * heat;
		Box box = new Box(cast.center, cast.center).expand(cast.radius + 2.0, 3.0, cast.radius + 2.0);
		for (LivingEntity target : Targets.find(world, owner, box, true)) {
			double distance = Math.hypot(target.getX() - cast.center.x, target.getZ() - cast.center.z);
			if (distance > cast.radius + target.getWidth() / 2.0 || !ShearSkills.mayHit(owner, target)) {
				continue;
			}
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, owner, stack, target, impact)) {
				continue;
			}
			if (target.isAlive()) {
				IronWokSkills.flame(world, owner, stack, target, fire);
			}
			if (target.isAlive()) {
				target.setOnFireFor(IronWokConfig.BLAST_BURN_SECONDS);
				Vec3d away = target.getPos().subtract(owner.getPos());
				Strikes.knockback(world, owner, stack, target, IronWokConfig.BLAST_KNOCKBACK, away.x, away.z);
				IronWokSkills.lift(target, IronWokConfig.BLAST_LIFT);
			}
		}
		Vec3d at = cast.center.add(0.0, 0.5, 0.0);
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 80 + 8 * heat, 0.8, 0.5, 0.8, 0.25);
		world.spawnParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 20 + 3 * heat, 1.2, 0.4, 1.2, 0.0);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.5, at.z, 40, 1.0, 0.8, 1.0, 0.8);
		ShearSkills.play(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.4F, 0.9F);
		ShearSkills.play(world, at, SoundEvents.BLOCK_ANVIL_LAND, 1.0F, 0.6F);
		ShearSkills.play(world, at, SoundEvents.ENTITY_BLAZE_SHOOT, 1.3F, 0.7F);
		HitFeel.shake(owner, 1.6F);
	}

	/** 바깥으로 번지는 불꽃 고리와 치솟는 불기둥 */
	private static void wave(Cast cast, int step) {
		ServerWorld world = cast.world;
		double reach = cast.radius * Math.min(1.0, step / 6.0);
		int points = 28;
		for (int i = 0; i < points; i++) {
			double angle = i * Math.PI * 2.0 / points + step * 0.11;
			double x = cast.center.x + Math.cos(angle) * reach;
			double z = cast.center.z + Math.sin(angle) * reach;
			world.spawnParticles(i % 2 == 0 ? IronWokSkills.EMBER : IronWokSkills.RED, x, cast.center.y + 0.3, z,
					2, 0.15, 0.2, 0.15, 0.0);
			if (i % 3 == step % 3) {
				world.spawnParticles(ParticleTypes.FLAME, x, cast.center.y + 0.2, z, 0, 0.0, 1.0, 0.0,
						0.15 + 0.1 * world.random.nextDouble());
			}
		}
	}
}
