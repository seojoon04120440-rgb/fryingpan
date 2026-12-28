package kr.retrochrome.client.jaw;

import com.chromeware.client.cyberware.PonderUi;
import kr.retrochrome.PaintParts;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.jaw.Hologram;
import kr.retrochrome.jaw.Jaw;
import kr.retrochrome.Retro;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/** 꾸미기 화면 안의 도트 그림판. 원작 색 편집기가 있던 자리에 들어간다. */
public final class HologramEditor {
   private static final int CELL = 7;
   private static final int GRID_X = 5;
   private static final int GRID_Y = 27;
   private static final int WIDTH = 165;
   private static final int HEIGHT = 92;
   private static final String[] MOODS = {"idle", "eat", "fight", "hurt", "hungry"};
   private static final String[] TOOLS = {"face", "clear", "reset"};
   private static Hologram drawing;
   private static int mood;
   private static boolean painting;
   private static boolean brush;
   private static int lastX;
   private static int lastY;

   private HologramEditor() {
   }

   public static boolean ours(String implant, String part) {
      return PaintParts.JAW.equals(implant) && PaintParts.HOLOGRAM.equals(part);
   }

   static int mood() {
      return Minecraft.getInstance().screen == null ? Hologram.IDLE : mood;
   }

   static Hologram shown(Player player) {
      return drawing != null ? drawing : player == null ? Hologram.DEFAULT : player.getData(Jaw.HOLOGRAM);
   }

   private static Hologram now() {
      return shown(Minecraft.getInstance().player);
   }

   public static boolean changed() {
      return !now().equals(Hologram.DEFAULT);
   }

   private static void send(Hologram next) {
      Player player = Minecraft.getInstance().player;
      if (player != null) {
         // 서버 답이 오기 전에도 화면에 바로 보이게 한다.
         player.setData(Jaw.HOLOGRAM, next);
         PacketDistributor.sendToServer(new Jaw.Draw(next));
      }
      drawing = null;
   }

   public static void reset() {
      send(Hologram.DEFAULT);
   }

   public static void draw(GuiGraphics g, PonderUi ui, double mx, double my, int x, int y) {
      Font font = Minecraft.getInstance().font;
      ui.panel(g, x, y, WIDTH, HEIGHT);
      for (int i = 0; i < MOODS.length; i++) {
         int bx = moodX(x, i);
         boolean on = i == mood;
         boolean hover = inside(mx, my, bx, y + 5, 29, 14);
         g.fill(bx, y + 5, bx + 29, y + 19, ui.alpha(on ? 0x60F5E6C8 : hover ? 0x38FFFFFF : 0x20FFFFFF));
         Component name = Component.translatable("screen.retrochrome.mood." + MOODS[i]);
         ui.text(g, font, name, bx + (29 - font.width(name)) / 2, y + 8, on || hover ? -1 : PonderUi.TEXT);
      }
      Hologram art = now();
      Player player = Minecraft.getInstance().player;
      int color = player == null ? -1 : ImplantPaint.colors(player, Retro.HOLO_MANDIBLES)[ImplantPaint.LIGHTS];
      int gx = x + GRID_X;
      int gy = y + GRID_Y;
      g.fill(gx - 1, gy - 1, gx + Hologram.WIDTH * CELL + 1, gy + Hologram.HEIGHT * CELL + 1, ui.alpha(0xFF0B0D10));
      for (int cy = 0; cy < Hologram.HEIGHT; cy++) {
         for (int cx = 0; cx < Hologram.WIDTH; cx++) {
            int px = gx + cx * CELL;
            int py = gy + cy * CELL;
            boolean hover = inside(mx, my, px, py, CELL, CELL);
            int shade = art.lit(mood, cx, cy) ? color : (cx + cy) % 2 == 0 ? 0xFF181C21 : 0xFF14171B;
            g.fill(px, py, px + CELL - 1, py + CELL - 1, ui.alpha(shade));
            if (hover) {
               g.renderOutline(px - 1, py - 1, CELL + 1, CELL + 1, ui.alpha(-1));
            }
         }
      }
      for (int i = 0; i < TOOLS.length; i++) {
         int by = toolY(y, i);
         boolean hover = inside(mx, my, x + 122, by, 39, 15);
         g.fill(x + 122, by, x + 161, by + 15, ui.alpha(hover ? 0x48FFFFFF : 0x24FFFFFF));
         Component name = Component.translatable("screen.retrochrome.tool." + TOOLS[i]);
         ui.text(g, font, name, x + 122 + (39 - font.width(name)) / 2, by + 4, hover ? -1 : PonderUi.TEXT);
      }
   }

   private static int moodX(int x, int i) {
      return x + 5 + i * 31;
   }

   private static int toolY(int y, int i) {
      return y + GRID_Y + i * 20;
   }

   private static boolean inside(double mx, double my, int x, int y, int w, int h) {
      return mx >= x && my >= y && mx < x + w && my < y + h;
   }

   public static boolean click(PonderUi ui, double mx, double my, int x, int y) {
      for (int i = 0; i < MOODS.length; i++) {
         if (inside(mx, my, moodX(x, i), y + 5, 29, 14)) {
            ui.press("mood:" + i);
            mood = i;
            return true;
         }
      }
      for (int i = 0; i < TOOLS.length; i++) {
         if (inside(mx, my, x + 122, toolY(y, i), 39, 15)) {
            ui.press("tool:" + i);
            send(i == 0 ? now().next(mood) : i == 1 ? now().clear(mood) : now().reset(mood));
            return true;
         }
      }
      int cx = cell(mx - x - GRID_X);
      int cy = cell(my - y - GRID_Y);
      if (cx >= 0 && cy >= 0 && cx < Hologram.WIDTH && cy < Hologram.HEIGHT) {
         // 처음 누른 칸을 뒤집고, 끄는 동안은 같은 붓으로 칠한다.
         painting = true;
         brush = !now().lit(mood, cx, cy);
         lastX = cx;
         lastY = cy;
         drawing = now().paint(mood, cx, cy, brush);
         return true;
      }
      return false;
   }

   private static int cell(double at) {
      return (int)Math.floor(at / CELL);
   }

   public static boolean drag(double mx, double my, int x, int y) {
      if (!painting) {
         return false;
      }
      int cx = cell(mx - x - GRID_X);
      int cy = cell(my - y - GRID_Y);
      int steps = Math.max(1, Math.max(Math.abs(cx - lastX), Math.abs(cy - lastY)));
      for (int i = 0; i <= steps; i++) {
         int px = Math.round(lastX + (cx - lastX) * i / (float)steps);
         int py = Math.round(lastY + (cy - lastY) * i / (float)steps);
         if (px >= 0 && py >= 0 && px < Hologram.WIDTH && py < Hologram.HEIGHT) {
            drawing = now().paint(mood, px, py, brush);
         }
      }
      lastX = cx;
      lastY = cy;
      return true;
   }

   public static boolean release() {
      if (!painting) {
         return false;
      }
      painting = false;
      send(now());
      return true;
   }
}
