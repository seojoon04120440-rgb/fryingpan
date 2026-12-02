package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** F 특수공격: 가스통을 던져 터뜨리고, 잠시 뒤 새 가스통을 끼운다. 블록은 부수지 않는다. */
final class TorchBomb {
	private static final double GRAVITY = 0.05;
	private static final float SIZE = 0.7F;

	private static final class Bomb {
		PlayerEntity owner;
		ServerWorld world;
		DisplayEntity.ItemDisplayEntity can;
		ItemStack weapon;
		Vec3d pos;
		Vec3d velocity;
		int age;
	}

	private record Reload(PlayerEntity player, int readyAt) {
	}

	private static final List<Bomb> BOMBS = new ArrayList<>();
	private static final List<Reload> RELOADS = new ArrayList<>();

	private TorchBomb() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			BOMBS.removeIf(bomb -> !step(bomb));
			RELOADS.removeIf(reload -> {
				if (server.getTicks() < reload.readyAt()) {
					return false;
				}
				finishReload(reload.player());
				return true;
			});
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BOMBS.clear();
			RELOADS.clear();
		});
	}

	static void tryStart(PlayerEntity player) {
		ItemStack torch = player.getMainHandStack();
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()
				|| !torch.isOf(FryingPanMod.CULINARY_TORCH)) {
			return;
		}
		if (player.getItemCooldownManager().isCoolingDown(torch)) {
			player.sendMessage(Text.translatable("message.fryingpan.reloading").formatted(Formatting.RED), true);
			return;
		}
		int reload = TorchConfig.RELOAD_TICKS
				- TorchConfig.QUICK_RELOAD_TICKS * KitchenEnchants.level(torch, KitchenEnchants.QUICK_RELOAD);
		player.stopUsingItem();
		player.getItemCooldownManager().set(torch, reload);
		RELOADS.add(new Reload(player, world.getServer().getTicks() + reload));
		SkillCooldowns.start(player, FryingPanMod.CULINARY_TORCH, reload);

		Bomb bomb = new Bomb();
		bomb.owner = player;
		bomb.world = world;
		bomb.weapon = torch.copy();
		Vec3d look = player.getRotationVector();
		bomb.pos = player.getEyePos().add(0.0, -0.2, 0.0);
		bomb.velocity = look.multiply(TorchConfig.BOMB_THROW_SPEED).add(0.0, 0.12, 0.0);
		ItemStack model = new ItemStack(Items.IRON_INGOT);
		model.set(DataComponentTypes.ITEM_MODEL, FryingPanMod.id("gas_canister"));
		bomb.can = GiantPins.spawnProp(world, bomb.pos, player.getYaw(), model, SIZE);
		BOMBS.add(bomb);

		player.swingHand(Hand.MAIN_HAND, true);
		KitchenMotion.send(player, KitchenMotion.TORCH_THROW);
		world.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.PLAYERS, 0.8F, 1.6F);
	}

	private static void finishReload(PlayerEntity player) {
		if (player.isRemoved() || !(player.getWorld() instanceof ServerWorld world)) {
			return;
		}
		world.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, SoundCategory.PLAYERS, 0.8F, 1.5F);
		player.sendMessage(Text.translatable("message.fryingpan.reloaded").formatted(Formatting.GREEN), true);
	}

	/** 한 틱 날아간다. 터졌거나 사라지면 false */
	private static boolean step(Bomb bomb) {
		if (bomb.owner.isRemoved() || bomb.owner.getWorld() != bomb.world || bomb.can.isRemoved()) {
			GiantPins.remove(bomb.can);
			return false;
		}
		Vec3d from = bomb.pos;
		Vec3d to = from.add(bomb.velocity);
		HitResult wall = bomb.world.raycast(new RaycastContext(from, to,
				RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, bomb.owner));
		boolean hitWall = wall.getType() != HitResult.Type.MISS;
		if (hitWall) {
			to = wall.getPos().subtract(bomb.velocity.normalize().multiply(0.15));
		}
		Box path = new Box(from, to).expand(0.4);
		Vec3d end = to;
		boolean hitEntity = Targets.find(bomb.world, bomb.owner, path, false).stream().anyMatch(target -> {
			Box box = target.getBoundingBox().expand(0.3);
			return box.contains(end) || box.raycast(from, end).isPresent();
		});
		bomb.pos = to;
		bomb.age++;
		if (hitWall || hitEntity || bomb.age >= TorchConfig.BOMB_FUSE) {
			explode(bomb);
			GiantPins.remove(bomb.can);
			return false;
		}
		bomb.velocity = bomb.velocity.add(0.0, -GRAVITY, 0.0);
		bomb.can.setPosition(to.x, to.y, to.z);
		GiantPins.roll(bomb.can, bomb.age * 0.7F, SIZE, SIZE);
		bomb.world.spawnParticles(ParticleTypes.FLAME, to.x, to.y, to.z, 3, 0.08, 0.08, 0.08, 0.01);
		return true;
	}

	private static void explode(Bomb bomb) {
		ServerWorld world = bomb.world;
		Vec3d at = bomb.pos;
		int blast = KitchenEnchants.level(bomb.weapon, KitchenEnchants.BIG_BLAST);
		double radius = TorchConfig.BOMB_RADIUS + TorchConfig.BLAST_RADIUS * blast;
		world.playSound(null, at.x, at.y, at.z,
				SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 1.5F, 1.1F);
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.3, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 90, 0.3, 0.3, 0.3, 0.25);
		world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.3, at.z, 40, 0.2, 0.2, 0.2, 0.15);

		Box area = new Box(at, at).expand(radius);
		for (LivingEntity target : Targets.find(world, bomb.owner, area, false)) {
			Vec3d center = target.getBoundingBox().getCenter();
			if (center.distanceTo(at) > radius + target.getWidth() / 2.0 || behindWall(bomb, center)) {
				continue;
			}
			if (!(target instanceof PlayerEntity other) || bomb.owner.shouldDamagePlayer(other)) {
				target.setOnFireFor(TorchConfig.BOMB_BURN_SECONDS);
			}
			if (Strikes.hit(world, bomb.owner, bomb.weapon, target,
					TorchConfig.BOMB_DAMAGE + TorchConfig.BLAST_DAMAGE * blast)) {
				Strikes.knockback(world, bomb.owner, bomb.weapon, target, 0.9,
						target.getX() - at.x, target.getZ() - at.z);
			}
		}
		for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, area, ItemEntity::isAlive)) {
			if (item.getPos().distanceTo(at) <= radius && !behindWall(bomb, item.getPos().add(0.0, 0.2, 0.0))) {
				TorchFlame.cook(world, item);
			}
		}
	}

	private static boolean behindWall(Bomb bomb, Vec3d target) {
		return bomb.world.raycast(new RaycastContext(bomb.pos.add(0.0, 0.1, 0.0), target,
				RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, bomb.owner))
				.getType() != HitResult.Type.MISS;
	}
}
