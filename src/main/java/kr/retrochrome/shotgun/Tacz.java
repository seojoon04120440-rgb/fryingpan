package kr.retrochrome.shotgun;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.resource.pojo.data.gun.InaccuracyType;
import com.tacz.guns.sound.SoundManager;
import kr.retrochrome.RetroConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** TaCZ 를 부르는 곳은 여기뿐이다. TaCZ 가 없으면 이 클래스는 아예 읽히지 않는다. */
final class Tacz {
   /** 탄도, 산탄, 피해, 소리의 기준이 되는 쇼티 샷건. */
   private static final ResourceLocation GUN = ResourceLocation.fromNamespaceAndPath("tacz", "db_short");
   private static final float SOUND_RANGE = 64.0F;

   private Tacz() {
   }

   static ItemStack gun() {
      return GunItemBuilder.create().setId(GUN).setAmmoCount(Shotgun.SHELLS).setFireMode(FireMode.SEMI).build();
   }

   /** 다음 발까지의 틱. */
   static int interval() {
      return TimelessAPI.getCommonGunIndex(GUN).map(index -> Math.max(1, Math.round(1200.0F / Math.max(1, index.getGunData().getRoundsPerMinute())))).orElse(8);
   }

   static boolean shoot(ServerPlayer player) {
      CommonGunIndex index = TimelessAPI.getCommonGunIndex(GUN).orElse(null);
      if (index == null) {
         return false;
      }
      ItemStack gun = gun();
      GunData data = index.getGunData();
      BulletData bullet = index.getBulletData();
      IGunOperator operator = IGunOperator.fromLivingEntity(player);
      // 탄환은 쏜 사람이 "들고 있는 총"의 계산값을 읽는다. 맨손이라 쇼티 샷건의 값을 잠깐 넣었다가 되돌린다.
      AttachmentCacheProperty before = operator.getCacheProperty();
      AttachmentCacheProperty mine = new AttachmentCacheProperty();
      mine.eval(gun, data);
      operator.updateCacheProperty(mine);
      try {
         int pellets = Math.max(1, bullet.getBulletAmount());
         float speed = Math.max(0.1F, bullet.getSpeed() / 20.0F);
         float spread = Math.max(0.0F, data.getInaccuracy(InaccuracyType.getInaccuracyType(player)));
         for (int i = 0; i < pellets; i++) {
            EntityKineticBullet pellet = new EntityKineticBullet(player.level(), player, gun, data.getAmmoId(), GUN, false, data, bullet);
            pellet.applyShotgunDamageSpread(pellets);
            pellet.setShotDamageMultiplier(RetroConfig.get(RetroConfig.SHOTGUN_DAMAGE).floatValue());
            pellet.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, speed, spread);
            player.level().addFreshEntity(pellet);
         }
      } finally {
         operator.updateCacheProperty(before);
      }
      SoundManager.sendSoundToNearby(
         player, (int)SOUND_RANGE, GUN, ((IGun)gun.getItem()).getGunDisplayId(gun), SoundManager.SHOOT_3P_SOUND, 0.8F, 0.9F + player.getRandom().nextFloat() * 0.125F
      );
      return true;
   }

   private static IItemHandler bag(ServerPlayer player) {
      return player.getCapability(Capabilities.ItemHandler.ENTITY, null);
   }

   static boolean stocked(ServerPlayer player) {
      IItemHandler bag = bag(player);
      ItemStack gun = gun();
      for (int i = 0; bag != null && i < bag.getSlots(); i++) {
         ItemStack stack = bag.getStackInSlot(i);
         if (stack.getItem() instanceof IAmmo ammo && ammo.isAmmoOfGun(gun, stack)
            || stack.getItem() instanceof IAmmoBox box && box.isAmmoBoxOfGun(gun, stack) && (box.isCreative(stack) || box.isAllTypeCreative(stack) || box.getAmmoCount(stack) > 0)) {
            return true;
         }
      }
      return false;
   }

   /** 낱개 탄약과 탄약상자에서 꺼낸다. 꺼낸 개수를 돌려준다. */
   static int take(ServerPlayer player, int count) {
      IItemHandler bag = bag(player);
      ItemStack gun = gun();
      return bag == null ? 0 : ((AbstractGunItem)gun.getItem()).findAndExtractInventoryAmmo(bag, gun, count);
   }
}
