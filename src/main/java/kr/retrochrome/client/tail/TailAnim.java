package kr.retrochrome.client.tail;

import com.chromeware.cyberware.ImplantDisplay;
import java.util.Map;
import java.util.WeakHashMap;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.client.strider.StrideAnim;
import kr.retrochrome.tail.Tail;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 꼬리 마디의 움직임. 끝으로 갈수록 몸의 움직임을 늦게 따라간다. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class TailAnim {
   static final int SEGMENTS = 8;
   /** 마디 이음매 9곳 + 침 끝. */
   static final int JOINTS = SEGMENTS + 2;
   private static final float STING = 7.5F;
   private static final int MEMORY = 14;
   /** 몸 뒤에서 위로, 머리 위에서 앞으로 말리는 각도. */
   private static final float[] REST = {-14.0F, 4.0F, 26.0F, 50.0F, 74.0F, 96.0F, 118.0F, 142.0F, 192.0F};
   private static final float[] GALLOP = {-66.0F, -36.0F, -2.0F, 32.0F, 62.0F, 88.0F, 112.0F, 138.0F, 190.0F};
   private static final Map<Player, TailAnim> ALL = new WeakHashMap<>();

   private final float[] yaw = new float[MEMORY];
   private float rise;
   private float riseO;
   private float speed;
   private float speedO;
   private long seen;
   private int age = 100;
   private boolean heavy;
   private Vec3 target;
   private Vec3 targetO;

   public static boolean wears(LivingEntity entity) {
      return entity instanceof Player player && Retro.SCORPION_TAIL.installed(player) && !ImplantDisplay.hidden(player, Retro.SCORPION_TAIL.id);
   }

   public static TailAnim of(Player player) {
      return ALL.get(player);
   }

   public static void forget() {
      ALL.clear();
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      if (event.getEntity() instanceof AbstractClientPlayer player && player.level().isClientSide()) {
         if (Retro.SCORPION_TAIL.installed(player)) {
            ALL.computeIfAbsent(player, TailAnim::new).update(player);
         } else {
            ALL.remove(player);
         }
      }
   }

   private TailAnim(Player player) {
      java.util.Arrays.fill(this.yaw, player.yBodyRot);
   }

   private void update(AbstractClientPlayer player) {
      System.arraycopy(this.yaw, 0, this.yaw, 1, MEMORY - 1);
      this.yaw[0] = this.yaw[1] + Mth.wrapDegrees(player.yBodyRot - this.yaw[1]);
      this.riseO = this.rise;
      this.speedO = this.speed;
      Vec3 moved = new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo);
      this.rise += ((float)Mth.clamp(moved.y, -0.8, 0.8) - this.rise) * 0.35F;
      this.speed += ((float)Math.min(0.6, moved.horizontalDistance()) - this.speed) * 0.3F;
      Tail.Strike strike = player.hasData(Tail.STRIKE) ? player.getData(Tail.STRIKE) : Tail.Strike.NONE;
      this.age++;
      if (strike.time() != this.seen) {
         this.seen = strike.time();
         if (Math.abs(player.level().getGameTime() - strike.time()) < 20L) {
            this.age = 0;
            this.heavy = strike.heavy();
            this.target = null;
         }
      }
      this.targetO = this.target;
      if (this.age < 20 && player.level().getEntity(strike.target()) instanceof Entity entity) {
         this.target = entity.position().add(0.0, entity.getBbHeight() * 0.62, 0.0);
      }
      if (this.targetO == null) {
         this.targetO = this.target;
      }
   }

   Vec3 target(float tick) {
      return this.target == null ? null : this.targetO.lerp(this.target, tick);
   }

   /** 0 = 말려 있음, 1 = 상대에게 닿음. */
   float reach(float tick) {
      if (this.target == null) {
         return 0.0F;
      }
      float at = this.age + tick;
      float hit = this.heavy ? Tail.HEAVY_TICKS : Tail.LIGHT_TICKS;
      float hold = hit + (this.heavy ? 2.0F : 1.2F);
      float back = hold + (this.heavy ? 6.0F : 4.5F);
      if (at < hit) {
         float t = Mth.clamp((at - hit + 1.6F) / 1.6F, 0.0F, 1.0F);
         return t * t;
      }
      return at < hold ? 1.0F : smooth(1.0F - Mth.clamp((at - hold) / (back - hold), 0.0F, 1.0F));
   }

   private float windup(float tick) {
      float at = this.age + tick;
      return this.heavy && at < Tail.HEAVY_TICKS ? smooth(Mth.clamp(at / 3.0F, 0.0F, 1.0F)) : 0.0F;
   }

   private static float smooth(float value) {
      return value * value * (3.0F - 2.0F * value);
   }

   /** 모델 좌표에서의 마디 위치. goal 은 모델 좌표로 바꾼 상대 위치. */
   Vector3f[] line(AbstractClientPlayer player, ModelPart body, float tick, Vector3f goal) {
      float crawl = StrideAnim.weight(player, tick);
      float walk = Mth.lerp(tick, this.speedO, this.speed);
      float lift = Mth.lerp(tick, this.riseO, this.rise);
      float wind = this.windup(tick);
      float time = player.tickCount + tick;
      Matrix4f frame = new Matrix4f().translation(body.x, body.y, body.z).rotateZYX(body.zRot, body.yRot, body.xRot);
      Vector3f[] line = new Vector3f[JOINTS];
      Vector3f at = new Vector3f(0.0F, 11.3F, 2.2F);
      line[0] = frame.transformPosition(at, new Vector3f());
      for (int i = 0; i <= SEGMENTS; i++) {
         float far = i / (float)SEGMENTS;
         float angle = Mth.lerp(crawl, REST[i], GALLOP[i]);
         angle *= 1.0F - 0.22F * Math.min(1.0F, walk * 2.0F) * (1.0F - crawl) * far;
         angle += -lift * 45.0F * far + Mth.sin(time * 0.07F - i * 0.55F) * 4.0F * far;
         angle += Mth.sin(time * 0.55F - i * 0.8F) * 7.0F * far * Math.min(1.0F, walk * 2.0F);
         angle -= wind * 34.0F * far;
         float delay = Math.min(MEMORY - 2, i * 1.2F);
         float turn = Mth.wrapDegrees(this.yawAt(0.0F, tick) - this.yawAt(delay, tick));
         float side = -Mth.clamp(turn, -75.0F, 75.0F) * 0.8F + Mth.sin(time * 0.045F - i * 0.4F) * 9.0F * far;
         float a = angle * Mth.DEG_TO_RAD;
         float s = side * Mth.DEG_TO_RAD;
         Vector3f way = new Vector3f(Mth.sin(s), -Mth.sin(a) * Mth.cos(s), Mth.cos(a) * Mth.cos(s));
         at.fma(i == SEGMENTS ? STING : 4.5F - 0.1F * i, way);
         line[i + 1] = frame.transformPosition(at, new Vector3f());
      }
      float reach = this.reach(tick);
      if (goal != null && reach > 0.0F) {
         Vector3f over = frame.transformPosition(new Vector3f(-7.0F, Mth.lerp(crawl, -11.0F, 3.0F), Mth.lerp(crawl, -1.0F, 15.0F)));
         return reach(line, new Vector3f(line[4]).add(-4.0F, -5.0F, 0.0F), over, goal, new Vector3f(0.0F, 1.0F, 0.0F), reach);
      }
      return line;
   }

   /** 움직임 없이 말려 있는 모습. */
   static Vector3f[] still(Vector3f base) {
      Vector3f[] line = new Vector3f[JOINTS];
      line[0] = base;
      for (int i = 0; i <= SEGMENTS; i++) {
         float a = REST[i] * Mth.DEG_TO_RAD;
         line[i + 1] = new Vector3f(line[i]).fma(i == SEGMENTS ? STING : 4.5F - 0.1F * i, new Vector3f(0.0F, -Mth.sin(a), Mth.cos(a)));
      }
      return line;
   }

   private float yawAt(float ago, float tick) {
      float index = Mth.clamp(ago + 1.0F - tick, 0.0F, MEMORY - 1.001F);
      int low = (int)index;
      return Mth.lerp(index - low, this.yaw[low], this.yaw[low + 1]);
   }

   /** 말린 꼬리(rest)를 first, over 를 지나 goal 까지 뻗은 곡선으로 옮긴다. down 은 침이 내리꽂히는 쪽. */
   static Vector3f[] reach(Vector3f[] rest, Vector3f first, Vector3f over, Vector3f goal, Vector3f down, float amount) {
      Vector3f last = new Vector3f(goal).sub(over).normalize().fma(0.35F, down).normalize();
      Vector3f base = new Vector3f(goal).fma(-STING + 1.5F, last);
      Vector3f[] line = new Vector3f[JOINTS];
      for (int i = 0; i <= SEGMENTS; i++) {
         float t = i / (float)SEGMENTS;
         float r = 1.0F - t;
         Vector3f point = new Vector3f(rest[0]).mul(r * r * r).fma(3.0F * r * r * t, first).fma(3.0F * r * t * t, over).fma(t * t * t, base);
         line[i] = new Vector3f(rest[i]).lerp(point, amount);
      }
      Vector3f way = new Vector3f(rest[JOINTS - 1]).sub(rest[SEGMENTS]).normalize().lerp(last, amount);
      line[JOINTS - 1] = new Vector3f(line[SEGMENTS]).fma(STING, way.normalize());
      return line;
   }
}
