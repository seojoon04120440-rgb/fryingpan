package kr.retrochrome.client;

import com.chromeware.client.cyberware.ImplantTint;
import com.chromeware.cyberware.ImplantColors;
import com.chromeware.cyberware.PlayerData;
import com.google.common.collect.MapMaker;
import java.util.List;
import java.util.Map;
import kr.retrochrome.PaintParts;
import kr.retrochrome.Retro;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** 부품 색. 따로 칠하지 않은 부품은 사용자가 팔과 블레이드에 칠한 색을 따라간다. */
public final class ImplantPaint {
   public static final int SHELLS = 0;
   public static final int FRAME = 1;
   public static final int BLADES = 2;
   public static final int PLATES = 3;
   public static final int LIGHTS = 4;
   /** 칠한 색은 바꿀 때마다 새 객체가 되므로, 같은 객체면 다시 계산하지 않는다. */
   private static final Map<ImplantColors, int[][]> BASE = new MapMaker().weakKeys().makeMap();
   private static final String[] NAMES = {"shells", "frame", "blades", "top_plates", "lights"};
   private static final int[] LEGS = {0xD3A052, 0x3B4249, 0xC6D0D3, 0xD3A052, 0x48DCE6};
   private static final int[] SHOTGUN = {0xD3A052, 0x2B3036, 0x66717A, 0xC8372D, 0x48DCE6};
   private static final int[] NANO = {0x2C3137, 0x14171A, 0x23282D, 0xA3B1BA, 0x3CC6E8};
   private static final int[] JAW = {0xD3A052, 0x3B4249, 0xC6D0D3, 0xD3A052, 0x48DCE6};
   private static final int[] TAIL = {0xD3A052, 0x3B4249, 0xC6D0D3, 0x919EA3, 0x9BE83A};
   private static final List<List<String>> FOLLOW = List.of(
      List.of("cyber_right_arm:forearm", "cyber_left_arm:forearm", "cyber_right_arm:shoulder", "cyber_left_arm:shoulder", "mantis_blades:blades"),
      List.of("cyber_right_arm:elbow", "cyber_left_arm:elbow", "cyber_right_arm:upper_arm", "cyber_left_arm:upper_arm", "mantis_blades:struts"),
      List.of("mantis_blades:blades"),
      List.of("mantis_blades:blade_spines", "cyber_right_arm:shoulder", "cyber_left_arm:shoulder"),
      List.of()
   );

   private ImplantPaint() {
   }

   public static int[] colors(Player player, Retro implant) {
      return colors(player.getData(PlayerData.IMPLANT_COLORS), implant);
   }

   public static int[] colors(ImplantColors colors, Retro implant) {
      int[] base = BASE.computeIfAbsent(colors, key -> new int[Retro.values().length][])[implant.ordinal()];
      if (base == null) {
         base = new int[NAMES.length];
         for (int i = 0; i < NAMES.length; i++) {
            Integer own = colors.get(implant.id, NAMES[i]);
            base[i] = own != null ? own : fallback(colors, implant.id, i);
         }
         BASE.get(colors)[implant.ordinal()] = base;
      }
      int[] result = new int[NAMES.length];
      for (int i = 0; i < NAMES.length; i++) {
         result[i] = 0xFF000000 | ImplantTint.highlight(implant.id, NAMES[i], base[i]);
      }
      return result;
   }

   /** 꾸미기 화면의 "원래" 색. */
   public static int original(String implant, String part) {
      Player player = Minecraft.getInstance().player;
      ImplantColors colors = player == null ? ImplantColors.EMPTY : player.getData(PlayerData.IMPLANT_COLORS);
      return fallback(colors, implant, part.equals(PaintParts.HOLOGRAM) ? LIGHTS : Math.max(0, List.of(NAMES).indexOf(part)));
   }

   private static int fallback(ImplantColors colors, String implant, int part) {
      // 샷건의 총열과 탄피는 칼날 색을 따라가면 어색해서 제 색을 쓴다.
      // 나노는 늘 검은 알갱이로 시작한다.
      List<String> follow = implant.equals(PaintParts.NANO) || implant.equals(PaintParts.SHOTGUN) && (part == BLADES || part == PLATES) ? List.of() : FOLLOW.get(part);
      for (String key : follow) {
         Integer color = colors.colors().get(key);
         if (color != null) {
            return color;
         }
      }
      return (implant.equals(PaintParts.TAIL) ? TAIL : implant.equals(PaintParts.JAW) ? JAW : implant.equals(PaintParts.SHOTGUN) ? SHOTGUN : implant.equals(PaintParts.NANO) ? NANO : LEGS)[part];
   }
}
