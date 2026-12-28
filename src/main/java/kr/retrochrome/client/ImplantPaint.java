package kr.retrochrome.client;

import com.chromeware.client.cyberware.ImplantTint;
import com.chromeware.cyberware.ImplantColors;
import com.chromeware.cyberware.PlayerData;
import java.util.List;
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
   private static final String[] NAMES = {"shells", "frame", "blades", "top_plates", "lights"};
   private static final int[] LEGS = {0xD3A052, 0x3B4249, 0xC6D0D3, 0xD3A052, 0x48DCE6};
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
      int[] result = new int[NAMES.length];
      for (int i = 0; i < NAMES.length; i++) {
         Integer own = colors.get(implant.id, NAMES[i]);
         result[i] = 0xFF000000 | ImplantTint.highlight(implant.id, NAMES[i], own != null ? own : fallback(colors, implant.id, i));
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
      for (String key : FOLLOW.get(part)) {
         Integer color = colors.colors().get(key);
         if (color != null) {
            return color;
         }
      }
      return (implant.equals(PaintParts.TAIL) ? TAIL : implant.equals(PaintParts.JAW) ? JAW : LEGS)[part];
   }
}
