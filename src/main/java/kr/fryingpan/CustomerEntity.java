package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/** 음식을 주문하러 온 손님. 다치지 않고, 주문한 음식을 가져다주면 사례하고 돌아간다. */
public class CustomerEntity extends PathAwareEntity {
	public static final int PERSONAS = 3;
	public static final int VIP = 2;
	private static final int PATIENCE = 20 * 60 * 20;
	private static final int FAREWELL = 40;
	private static final TrackedData<Integer> PERSONA =
			DataTracker.registerData(CustomerEntity.class, TrackedDataHandlerRegistry.INTEGER);

	private final List<ItemStack> order = new ArrayList<>();
	private UUID caller;
	private int coins;
	private int patience = PATIENCE;
	private int leaving;

	public CustomerEntity(EntityType<? extends CustomerEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(PERSONA, 0);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(0, new SwimGoal(this));
		this.goalSelector.add(1, new LookAtEntityGoal(this, PlayerEntity.class, 10.0F, 1.0F));
	}

	public int persona() {
		return this.dataTracker.get(PERSONA);
	}

	public List<ItemStack> order() {
		return this.order.stream().map(ItemStack::copy).toList();
	}

	public int coins() {
		return this.coins;
	}

	public boolean isLeaving() {
		return this.leaving > 0;
	}

	UUID caller() {
		return this.caller;
	}

	void take(UUID caller, int persona, List<ItemStack> wanted, int coins) {
		this.caller = caller;
		this.coins = coins;
		this.order.clear();
		this.order.addAll(wanted);
		this.dataTracker.set(PERSONA, persona);
		this.setPersistent();
		this.setCustomName(Text.translatable("customer.fryingpan." + persona).append(": ").append(list())
				.formatted(persona == VIP ? Formatting.GOLD : Formatting.WHITE));
		this.setCustomNameVisible(true);
	}

	private MutableText list() {
		MutableText text = Text.empty();
		for (int i = 0; i < this.order.size(); i++) {
			ItemStack wanted = this.order.get(i);
			if (i > 0) {
				text.append(", ");
			}
			text.append(wanted.getItem().getName()).append(" ×" + wanted.getCount());
		}
		return text;
	}

	@Override
	public ActionResult interactMob(PlayerEntity player, Hand hand) {
		if (hand != Hand.MAIN_HAND || this.leaving > 0 || this.order.isEmpty()) {
			return ActionResult.PASS;
		}
		if (!(player instanceof ServerPlayerEntity cook)) {
			return ActionResult.SUCCESS;
		}
		if (cook.isSneaking()) {
			// 만들기 어려운 주문은 돌려보낼 수 있다.
			cook.sendMessage(Text.translatable("order.fryingpan.dismissed").formatted(Formatting.GRAY), true);
			Orders.delay(cook, Orders.DISMISS_WAIT);
			leave(SoundEvents.ENTITY_VILLAGER_NO);
			return ActionResult.SUCCESS;
		}
		for (ItemStack wanted : this.order) {
			int have = count(cook, wanted.getItem());
			if (have < wanted.getCount()) {
				cook.sendMessage(Text.translatable("order.fryingpan.missing", wanted.getItem().getName(),
						wanted.getCount() - have).formatted(Formatting.YELLOW), false);
				this.playSound(SoundEvents.ENTITY_VILLAGER_AMBIENT, 1.0F, 1.0F);
				return ActionResult.SUCCESS;
			}
		}
		this.order.forEach(wanted -> remove(cook, wanted.getItem(), wanted.getCount()));
		Orders.reward(cook, this.coins);
		if (this.getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.HEART, this.getX(), this.getBodyY(1.0), this.getZ(), 8, 0.4, 0.3, 0.4, 0.0);
		}
		leave(SoundEvents.ENTITY_VILLAGER_CELEBRATE);
		return ActionResult.SUCCESS;
	}

	private static int count(PlayerEntity player, Item item) {
		int found = 0;
		for (int i = 0; i < player.getInventory().size(); i++) {
			ItemStack stack = player.getInventory().getStack(i);
			if (stack.isOf(item)) {
				found += stack.getCount();
			}
		}
		return found;
	}

	private static void remove(PlayerEntity player, Item item, int amount) {
		for (int i = 0; i < player.getInventory().size() && amount > 0; i++) {
			ItemStack stack = player.getInventory().getStack(i);
			if (stack.isOf(item)) {
				int taken = Math.min(amount, stack.getCount());
				stack.decrement(taken);
				amount -= taken;
			}
		}
		player.getInventory().markDirty();
	}

	private void leave(net.minecraft.sound.SoundEvent sound) {
		this.leaving = FAREWELL;
		this.order.clear();
		this.setCustomName(Text.translatable("customer.fryingpan.bye"));
		this.playSound(sound, 1.0F, 1.0F);
	}

	@Override
	protected void mobTick(ServerWorld world) {
		super.mobTick(world);
		if ((this.leaving > 0 && --this.leaving == 0) || --this.patience <= 0 || this.caller == null) {
			world.spawnParticles(ParticleTypes.POOF, this.getX(), this.getBodyY(0.5), this.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
			this.discard();
		}
	}

	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		// 명령어로 지우는 경우만 통한다.
		return source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.damage(world, source, amount);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return false;
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		if (this.caller != null) {
			nbt.putUuid("Caller", this.caller);
		}
		NbtList list = new NbtList();
		for (ItemStack wanted : this.order) {
			NbtCompound entry = new NbtCompound();
			entry.putString("Item", Registries.ITEM.getId(wanted.getItem()).toString());
			entry.putInt("Count", wanted.getCount());
			list.add(entry);
		}
		nbt.put("Order", list);
		nbt.putInt("Coins", this.coins);
		nbt.putInt("Patience", this.patience);
		nbt.putInt("Persona", persona());
		nbt.putInt("Leaving", this.leaving);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		this.caller = nbt.containsUuid("Caller") ? nbt.getUuid("Caller") : null;
		this.order.clear();
		NbtList list = nbt.getList("Order", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < list.size(); i++) {
			NbtCompound entry = list.getCompound(i);
			Identifier id = Identifier.tryParse(entry.getString("Item"));
			if (id != null && Registries.ITEM.containsId(id)) {
				this.order.add(new ItemStack(Registries.ITEM.get(id), entry.getInt("Count")));
			}
		}
		this.coins = nbt.getInt("Coins");
		this.patience = nbt.getInt("Patience");
		this.leaving = nbt.getInt("Leaving");
		this.dataTracker.set(PERSONA, Math.floorMod(nbt.getInt("Persona"), PERSONAS));
	}
}
