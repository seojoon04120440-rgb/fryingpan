package kr.retrochrome;

import java.util.List;

/** 원작 "꾸미기" 화면에서 색을 바꿀 수 있는 부품. 이름은 원작이 저장할 때 쓰는 것과 같다. */
public final class PaintParts {
   public static final String LEGS = "mantid_striders";
   public static final String TAIL = "scorpion_tail";
   public static final String JAW = "holo_mandibles";
   /** 색이 아니라 그림판이 열리는 부품. */
   public static final String HOLOGRAM = "hologram";
   public static final List<String> IMPLANTS = List.of(LEGS, TAIL, JAW);

   private PaintParts() {
   }

   /** 우리 임플란트가 아니면 null. */
   public static List<String> of(String implant) {
      return switch (implant) {
         case LEGS -> List.of("shells", "frame", "blades", "lights");
         case TAIL -> List.of("shells", "top_plates", "frame", "blades", "lights");
         case JAW -> List.of("shells", "frame", "blades", "lights", HOLOGRAM);
         default -> null;
      };
   }

   public static boolean valid(String key) {
      int split = key.indexOf(':');
      List<String> parts = split <= 0 ? null : of(key.substring(0, split));
      return parts != null && parts.contains(key.substring(split + 1)) && !key.endsWith(":" + HOLOGRAM);
   }
}
