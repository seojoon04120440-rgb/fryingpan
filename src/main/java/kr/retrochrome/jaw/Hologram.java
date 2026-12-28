package kr.retrochrome.jaw;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** 입가에 뜨는 16x8 도트 그림. 상태마다 하나씩, 그림 하나가 long 두 개다. */
public record Hologram(List<Long> bits) {
   public static final int WIDTH = 16;
   public static final int HEIGHT = 8;
   /** 평소, 식사, 전투, 다침, 허기. */
   public static final int IDLE = 0;
   public static final int EAT = 1;
   public static final int FIGHT = 2;
   public static final int HURT = 3;
   public static final int HUNGRY = 4;
   public static final int MOODS = 5;
   private static final int SIZE = MOODS * 2;
   private static final String SMILE = "................" + "................" + ".#............#." + ".##..........##." + "..##........##.." + "...##########..." + ".....######....." + "................";
   private static final String OPEN = "................" + "...##########..." + "..#..........#.." + "..#..........#.." + "..#..######..#.." + "...##########..." + "................" + "................";
   private static final String TEETH = "................" + ".##############." + ".#..#..##..#..#." + ".##.##.##.##.##." + ".#..#..##..#..#." + ".##############." + "................" + "................";
   private static final String FROWN = "................" + "................" + ".....######....." + "...##########..." + "..##........##.." + ".##..........##." + ".#............#." + "................";
   private static final String DROOL = "................" + "..##...##...##.." + ".#..#.#..#.#..#." + ".....#....#....." + "...........#...." + "...........#...." + "................" + "................";
   private static final String CAT = "................" + "..#....##....#.." + "..#....##....#.." + "..##..#..#..##.." + "...###....###..." + "................" + "................" + "................";
   private static final String FLAT = "................" + "................" + "................" + "..############.." + "..############.." + "................" + "................" + "................";
   private static final String HEART = "...###....###..." + "..#####..#####.." + "..############.." + "...##########..." + "....########...." + ".....######....." + "......####......" + ".......##.......";
   private static final String GRIN = "................" + "################" + "#..##..##..##..#" + "##..##.##.##..##" + ".##.##.##.##.##." + "..############.." + "................" + "................";
   private static final List<String> ORIGINAL = List.of(SMILE, OPEN, TEETH, FROWN, DROOL);
   /** 그림판의 "표정" 단추가 차례로 보여 주는 그림. */
   private static final List<String> FACES = List.of(SMILE, CAT, FLAT, GRIN, TEETH, HEART, OPEN, FROWN, DROOL);
   public static final Hologram DEFAULT = original();
   public static final Codec<Hologram> CODEC = Codec.LONG.listOf().xmap(Hologram::new, Hologram::bits);
   public static final StreamCodec<ByteBuf, Hologram> STREAM_CODEC = ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(SIZE)).map(Hologram::new, Hologram::bits);

   public Hologram {
      bits = bits.size() == SIZE ? List.copyOf(bits) : DEFAULT == null ? List.copyOf(bits) : DEFAULT.bits;
   }

   private static Hologram original() {
      List<Long> all = new ArrayList<>();
      for (String art : ORIGINAL) {
         all.addAll(parse(art));
      }
      return new Hologram(all);
   }

   private static List<Long> parse(String art) {
      long[] half = new long[2];
      for (int i = 0; i < WIDTH * HEIGHT; i++) {
         if (art.charAt(i) == '#') {
            half[i >> 6] |= 1L << (i & 63);
         }
      }
      return List.of(half[0], half[1]);
   }

   public boolean lit(int mood, int x, int y) {
      int i = y * WIDTH + x;
      return (this.bits.get(mood * 2 + (i >> 6)) >> (i & 63) & 1L) != 0L;
   }

   public Hologram paint(int mood, int x, int y, boolean on) {
      int i = y * WIDTH + x;
      long mask = 1L << (i & 63);
      int at = mood * 2 + (i >> 6);
      return this.with(at, on ? this.bits.get(at) | mask : this.bits.get(at) & ~mask);
   }

   private Hologram with(int at, long value) {
      List<Long> next = new ArrayList<>(this.bits);
      next.set(at, value);
      return new Hologram(next);
   }

   private Hologram replace(int mood, List<Long> art) {
      return this.with(mood * 2, art.get(0)).with(mood * 2 + 1, art.get(1));
   }

   public Hologram clear(int mood) {
      return this.replace(mood, List.of(0L, 0L));
   }

   public Hologram reset(int mood) {
      return this.replace(mood, DEFAULT.bits.subList(mood * 2, mood * 2 + 2));
   }

   /** 준비된 표정을 차례로 넘긴다. */
   public Hologram next(int mood) {
      int now = -1;
      for (int i = 0; i < FACES.size(); i++) {
         if (parse(FACES.get(i)).equals(this.bits.subList(mood * 2, mood * 2 + 2))) {
            now = i;
         }
      }
      return this.replace(mood, parse(FACES.get((now + 1) % FACES.size())));
   }
}
