package dev.killfx;

import dev.killfx.mixin.GameRendererAccessor;
import dev.killfx.render.Painter;
import dev.killfx.render.WorldFx;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Таймлайн сцены (200 тиков = 10 c): звук, шейдеры, HUD и 3D. Тайминги совпадают с музыкой. */
public final class SceneDirector {
    private static final int DURATION = 200;

    private final WorldFx world = new WorldFx();
    private final List<SoundInstance> sounds = new ArrayList<>();
    private Scene scene;
    private String victim = "";
    private int ticks;
    boolean worldEnabled = true;

    void start(Minecraft mc, Scene next, String victimName, Vec3 victimPos) {
        if (mc.player == null) return;
        stop(mc);
        scene = next;
        ticks = 0;
        victim = victimName;
        Vec3 anchor = mc.player.position();
        float yaw = (float) Math.toRadians(mc.player.getYRot());
        Vec3 epicenter = victimPos != null ? victimPos : anchor.add(-Math.sin(yaw) * 5, 0, Math.cos(yaw) * 5);
        world.begin(scene, anchor, yaw, epicenter);
        mc.getMusicManager().stopPlaying();
        play(mc, "music." + scene.id, 0.9f);
        play(mc, "impact", 1.0f);
        applyPost(mc);
    }

    void tick(Minecraft mc) {
        if (scene == null) return;
        if (mc.level == null || mc.player == null) {
            stop(mc);
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        if (ticks == 30) play(mc, "sfx." + scene.id, 1.0f);
        if (ticks == 100) {
            play(mc, "impact", 1.0f);
            world.climax();
        }
        if (ticks >= DURATION) {
            clearPost(mc);
            scene = null;
            return;
        }
        applyPost(mc);
    }

    void stop(Minecraft mc) {
        for (SoundInstance s : sounds) mc.getSoundManager().stop(s);
        sounds.clear();
        clearPost(mc);
        scene = null;
    }

    private void play(Minecraft mc, String name, float volume) {
        SoundInstance s = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(KillFxClient.id(name)), 1.0f, volume);
        sounds.add(s);
        mc.getSoundManager().play(s);
    }

    private void applyPost(Minecraft mc) {
        boolean hole = scene == Scene.SINGULARITY;
        boolean flash = ticks < (hole ? 50 : 14) || (ticks >= 100 && ticks < (hole ? 130 : 108));
        String phase = ticks >= 165 ? "soft" : flash ? "flash" : "main";
        Identifier want = KillFxClient.id(scene.id + "_" + phase);
        if (!want.equals(mc.gameRenderer.currentPostEffect())) {
            ((GameRendererAccessor) mc.gameRenderer).killfx$setPostEffect(want);
        }
    }

    private void clearPost(Minecraft mc) {
        Identifier current = mc.gameRenderer.currentPostEffect();
        if (current != null && current.getNamespace().equals(KillFxClient.MOD_ID)) mc.gameRenderer.clearPostEffect();
    }

    void renderWorld(WorldRenderContext context, Painter painter) {
        if (scene == null) return;
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.isPaused() ? 0 : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        painter.begin(context.matrices().last().pose());
        world.render(painter, context.worldState().cameraRenderState.pos, (ticks + partial) / 20f, worldEnabled, mc.isPaused());
        painter.end(mc);
    }

    void renderHud(GuiGraphics g, DeltaTracker delta) {
        if (scene == null) return;
        Minecraft mc = Minecraft.getInstance();
        float t = (ticks + delta.getGameTimeDeltaPartialTick(false)) / 20f;
        int w = g.guiWidth(), h = g.guiHeight();

        int bar = (int) (h * 0.07f * Math.min(clamp(t * 3), clamp(10 - t)));
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);

        float flash = Math.max(pulse(t, 0f), pulse(t, 5f));
        if (flash > 0) g.fill(0, 0, w, h, ((int) (flash * 190) << 24) | (t < 1 ? 0xFFFFFF : scene.accent));

        float alpha = Math.min(clamp((t - 1.5f) * 2), clamp((6.5f - t) * 2));
        if (alpha > 0.05f) {
            int a = (int) (alpha * 255) << 24;
            float scale = 3.2f - 0.7f * clamp(t - 1.5f);
            g.pose().pushMatrix();
            g.pose().translate(w / 2f, h * 0.17f);
            g.pose().scale(scale, scale);
            g.drawCenteredString(mc.font, scene.title, 0, 0, a | scene.accent);
            g.pose().popMatrix();
            g.drawCenteredString(mc.font, "Повержен: " + victim, w / 2, (int) (h * 0.17f) + 32, a | 0xFFFFFF);
        }
    }

    private static float pulse(float t, float at) {
        return t >= at ? clamp(1 - (t - at) / 0.5f) : 0;
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }
}
