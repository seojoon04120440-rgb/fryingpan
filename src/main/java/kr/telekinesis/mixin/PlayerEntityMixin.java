package kr.telekinesis.mixin;

import kr.telekinesis.power.MasteryData;
import kr.telekinesis.power.MasteryHolder;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 플레이어 NBT 에 염력 숙련도를 저장한다. */
@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin implements MasteryHolder {
	@Unique
	private static final String TELEKINESIS_KEY = "TelekinesisMastery";

	@Unique
	private final MasteryData telekinesis$mastery = new MasteryData();

	@Override
	public MasteryData telekinesis$getMastery() {
		return telekinesis$mastery;
	}

	@Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
	private void telekinesis$write(NbtCompound nbt, CallbackInfo ci) {
		NbtCompound tag = new NbtCompound();
		telekinesis$mastery.writeNbt(tag);
		nbt.put(TELEKINESIS_KEY, tag);
	}

	@Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
	private void telekinesis$read(NbtCompound nbt, CallbackInfo ci) {
		if (nbt.contains(TELEKINESIS_KEY)) {
			telekinesis$mastery.readNbt(nbt.getCompound(TELEKINESIS_KEY));
		}
	}
}
