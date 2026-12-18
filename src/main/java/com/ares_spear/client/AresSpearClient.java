package com.ares_spear.client;

import com.ares_spear.AresSpearMod;
import com.ares_spear.HeirState;
import com.ares_spear.ModBlocks;
import com.ares_spear.ModItems;
import com.ares_spear.ModPackets;
import com.ares_spear.ModSounds;
import com.ares_spear.client.anim.AresAnimator;
import com.ares_spear.client.render.AltarRenderer;
import com.ares_spear.client.render.SpearItemRenderer;
import com.ares_spear.client.render.SpearMesh;
import com.ares_spear.client.render.VfxRenderer;
import com.ares_spear.item.SpearOfAresItem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class AresSpearClient implements ClientModInitializer {
    public static KeyBinding roarKey;
    public static KeyBinding slamKey;
    public static KeyBinding thrustKey;

    @Override
    public void onInitializeClient() {
        roarKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.ares_spear.roar", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.ares_spear"));
        slamKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.ares_spear.slam", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.ares_spear"));
        thrustKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.ares_spear.thrust", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.ares_spear"));

        // rendering
        ModelLoadingPlugin.register(ctx -> ctx.addModels(SpearItemRenderer.ICON_MODEL));
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.SPEAR_OF_ARES, new SpearItemRenderer());
        BlockEntityRendererFactories.register(ModBlocks.ARES_ALTAR_ENTITY, AltarRenderer::new);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(VfxRenderer::render);
        HudRenderCallback.EVENT.register(ClientHeirHud::render);
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return AresSpearMod.id("meshes");
            }

            @Override
            public void reload(ResourceManager manager) {
                SpearMesh.reload(manager);
            }
        });

        AresAnimator.init();
        SpearOfAresItem.clientTooltip = ClientTooltip::append;

        // network
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.SYNC_STATE, (client, handler, buf, sender) -> {
            var copy = PacketByteBufs.copy(buf);
            client.execute(() -> ClientHeirState.read(copy));
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.PLAY_ANIM, (client, handler, buf, sender) -> {
            int id = buf.readVarInt();
            String anim = buf.readString();
            client.execute(() -> {
                if (client.world == null) return;
                Entity e = client.world.getEntityById(id);
                if (e instanceof AbstractClientPlayerEntity p) AresAnimator.play(p, anim);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.VFX, (client, handler, buf, sender) -> {
            int type = buf.readByte();
            Vec3d pos = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            float a = buf.readFloat(), b = buf.readFloat(), c = buf.readFloat();
            client.execute(() -> VfxRenderer.spawn(type, pos, a, b, c));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientHeirState.reset();
            VfxRenderer.clear();
        });

        ClientTickEvents.END_CLIENT_TICK.register(AresSpearClient::tick);
    }

    private static void tick(MinecraftClient mc) {
        ClientHeirState.tick();
        CameraShake.tick();
        VfxRenderer.tick();
        AresAnimator.tick(mc);
        if (mc.player == null || mc.currentScreen != null) {
            drain(roarKey);
            drain(slamKey);
            drain(thrustKey);
            return;
        }
        boolean holding = mc.player.getMainHandStack().isOf(ModItems.SPEAR_OF_ARES);
        while (roarKey.wasPressed()) {
            if (holding) {
                if (ClientHeirState.roarCd > 0) cooldownMessage(mc, ClientHeirState.roarCd);
                else ClientPlayNetworking.send(ModPackets.ROAR, PacketByteBufs.empty());
            }
        }
        while (slamKey.wasPressed()) {
            if (holding) {
                if (ClientHeirState.slamCd > 0) cooldownMessage(mc, ClientHeirState.slamCd);
                else ClientPlayNetworking.send(ModPackets.SLAM_TRIGGER, PacketByteBufs.empty());
            }
        }
        while (thrustKey.wasPressed()) {
            if (holding) localThrust(mc);
        }
    }

    private static void drain(KeyBinding k) {
        while (k.wasPressed()) {
            // swallow presses made inside screens
        }
    }

    private static void cooldownMessage(MinecraftClient mc, int ticks) {
        mc.player.sendMessage(Text.translatable("message.ares_spear.cooldown", String.format("%.1f", ticks / 20f))
                .formatted(Formatting.DARK_GRAY), true);
    }

    /**
     * Extended Thrust with zero wait: the motion, sound and slash trail start on this client at once,
     * the server resolves the hits.
     */
    public static boolean localThrust(MinecraftClient mc) {
        if (mc.player == null || mc.player.isSpectator()) return false;
        if (ClientHeirState.localThrustCd > 0 || ClientHeirState.slamming) return true;
        ClientHeirState.localThrustCd = HeirState.THRUST_COOLDOWN;
        ClientPlayNetworking.send(ModPackets.THRUST, PacketByteBufs.empty());
        AresAnimator.play(mc.player, "spear_thrust");
        mc.player.playSound(ModSounds.SPEAR_THRUST, SoundCategory.PLAYERS, 1.0f, 0.95f + mc.player.getRandom().nextFloat() * 0.1f);
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = mc.player.getRotationVec(1f);
        Vec3d start = eye.add(0, -0.25, 0).add(look.multiply(0.6));
        Vec3d end = eye.add(look.multiply(6.5));
        HitResult hr = mc.player.raycast(6.5, 1f, false);
        if (hr.getType() == HitResult.Type.BLOCK) end = hr.getPos();
        VfxRenderer.spawn(ModPackets.FX_THRUST_TRAIL, start, (float) end.x, (float) end.y, (float) end.z);
        CameraShake.add(0.35f, 4);
        mc.player.resetLastAttackedTicks();
        return true;
    }
}
