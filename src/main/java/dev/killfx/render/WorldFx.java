package dev.killfx.render;

import dev.killfx.Scene;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Random;

/** Преображение мира (только картинка на вашем клиенте, блоки не меняются) и 3D-фигуры. */
public final class WorldFx {
    private final Particles particles = new Particles();
    private final Random random = new Random();
    private Scene scene;
    private Vec3 anchor, victim;
    private float yaw;
    private long seed, lastNanos;
    private float spawnDebt;

    public void begin(Scene scene, Vec3 anchor, float yaw, Vec3 victim) {
        this.scene = scene;
        this.anchor = anchor;
        this.yaw = yaw;
        this.victim = victim;
        seed = random.nextLong();
        lastNanos = System.nanoTime();
        spawnDebt = 0;
        particles.clear();
        particles.burst(local(victim).add(0, 1, 0), 220, 10, scene.accent, 0.18f);
    }

    public void climax() {
        particles.burst(local(victim).add(0, 1, 0), 250, 14, scene.accent, 0.22f);
        particles.burst(ahead(20, 12), 250, 16, scene.accent, 0.35f);
    }

    private Vector3f local(Vec3 world) {
        return new Vector3f((float) (world.x - anchor.x), (float) (world.y - anchor.y), (float) (world.z - anchor.z));
    }

    /** Точка перед игроком (куда он смотрел в момент убийства), относительно anchor. */
    private Vector3f ahead(float distance, float height) {
        return new Vector3f((float) -Math.sin(yaw) * distance, height, (float) Math.cos(yaw) * distance);
    }

    public void render(Painter p, Vec3 camera, float t, boolean transform, boolean paused) {
        long now = System.nanoTime();
        float dt = paused ? 0 : Math.min(0.05f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        float fade = Math.min(clamp(t / 0.8f), clamp((10f - t) / 1.5f));
        Vector3f o = local(camera).negate(); // anchor относительно камеры
        float face = yaw + (float) Math.PI;  // фигуры смотрят на игрока

        if (transform) {
            sky(p, fade);
            circle(p, o, t, fade);
        }
        epicenter(p, new Vector3f(o).add(local(victim)), t, fade);

        switch (scene) {
            case TITAN -> {
                if (transform) {
                    city(p, o, t, fade);
                    rift(p, o, t, fade);
                }
                float rise = ease((t - 0.8f) / 3.5f);
                Vector3f pos = new Vector3f(o).add(ahead(30, -24 * (1 - rise)));
                p.model(p.hero, ObjModel.get("titan"), pos, 1.15f + 0.02f * (float) Math.sin(t * 2), face, (int) (255 * fade * clamp(t - 0.8f)));
                emit(dt, 180, 30, 0, 6, 1.5f, 0xFF6A10, 0.28f);
            }
            case KING -> {
                if (transform) scatter(p, o, "pillar", 14, 14, 15, ease(t / 2.5f), fade, t);
                Vector3f pos = new Vector3f(o).add(ahead(17, -12 * (1 - ease((t - 1f) / 2.5f))));
                p.model(p.hero, ObjModel.get("king"), pos, 1.2f, face, (int) (255 * fade * clamp(t - 1f)));
                p.model(p.hero, ObjModel.get("crown"), new Vector3f(pos).add(0, 14.5f + 8 * (1 - ease(t / 4)), 0), 1.6f, t * 0.9f, (int) (255 * fade));
                p.model(p.solid, ObjModel.get("crown"), new Vector3f(o).add(local(victim)).add(0, 1.2f + 6 * (1 - ease(t / 2)), 0), 0.35f, -t * 2, (int) (255 * fade));
                emit(dt, 120, 18, 14, -2.5f, 0.5f, 0xFFD55A, 0.14f);
            }
            case REAPER -> {
                if (transform) {
                    scatter(p, o, "tombstone", 36, 6, 30, ease(t / 2f), fade, t);
                    rift(p, o, t, fade);
                }
                Vector3f pos = new Vector3f(o).add(ahead(14 - 4 * ease((t - 5) / 2), 0.8f + 0.5f * (float) Math.sin(t * 1.7f)));
                p.model(p.hero, ObjModel.get("reaper"), pos, 1.15f, face + 0.12f * (float) Math.sin(t), (int) (250 * fade * clamp((t - 1.2f) / 1.5f)));
                emit(dt, 90, 22, 0, 2.5f, 0.1f, 0x8CFFD8, 0.16f);
            }
            case SINGULARITY -> blackHole(p, o, t, dt, fade, transform);
            case SERAPH -> {
                Vector3f gate = new Vector3f(o).add(ahead(30, 17));
                p.model(p.solid, ObjModel.get("portal"), gate, 1.4f * ease(t / 1.5f) + 0.01f, face, (int) (255 * fade));
                Vector3f pos = new Vector3f(o).add(ahead(30 - 15 * ease((t - 1.5f) / 4), 14 - 12 * ease((t - 1.5f) / 4)));
                p.model(p.hero, ObjModel.get("seraph"), pos, 1.1f, face, (int) (255 * fade * clamp(t - 1.5f)));
                Random r = new Random(seed);
                for (int i = 0; i < 16; i++) {
                    float a = r.nextFloat() * 6.283f, d = 8 + r.nextFloat() * 30;
                    Vector3f foot = new Vector3f(o).add((float) Math.cos(a) * d, 0, (float) Math.sin(a) * d);
                    float pulse = 0.5f + 0.5f * (float) Math.sin(t * 3 + i);
                    p.ribbon(foot, new Vector3f(foot).add(0, 60, 0), 0.4f + 1.4f * pulse, Painter.argb(scene.accent, (int) (120 * fade), 1), 0);
                }
                emit(dt, 80, 20, 16, -1.5f, 0.2f, 0xFFFFFF, 0.2f);
            }
        }
        particles.updateAndDraw(p, o, dt);
    }

    /** Частиц в секунду в круге radius: стартовая высота, вертикальная скорость, разброс. */
    private void emit(float dt, float rate, float radius, float height, float vy, float spread, int rgb, float size) {
        spawnDebt += dt * rate;
        while (spawnDebt >= 1) {
            spawnDebt--;
            float a = random.nextFloat() * 6.283f, d = (float) Math.sqrt(random.nextFloat()) * radius;
            particles.add(new Vector3f((float) Math.cos(a) * d, height * random.nextFloat(), (float) Math.sin(a) * d),
                new Vector3f((random.nextFloat() - 0.5f) * spread, vy * (0.5f + random.nextFloat()), (random.nextFloat() - 0.5f) * spread),
                1.5f + random.nextFloat() * 2, size, 0, rgb);
        }
    }

    /** Купол вокруг камеры заменяет небо и дальний ландшафт. */
    private void sky(Painter p, float fade) {
        int seg = 32, rings = 10;
        for (int i = 0; i < seg; i++) {
            for (int j = 0; j < rings; j++) {
                float e0 = -0.35f + j * (1.92f / rings), e1 = -0.35f + (j + 1) * (1.92f / rings);
                double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
                int c0 = skyColor(e0, fade), c1 = skyColor(e1, fade);
                p.quad(p.solid, dome(a0, e0, 90), dome(a1, e0, 90), dome(a1, e1, 90), dome(a0, e1, 90), c0, c0, c1, c1);
            }
        }
        if (scene == Scene.SINGULARITY || scene == Scene.REAPER) {
            Random r = new Random(seed);
            for (int i = 0; i < 220; i++) {
                p.billboard(dome(r.nextDouble() * 6.283, 0.05f + r.nextFloat() * 1.4f, 85), 0.12f + r.nextFloat() * 0.18f,
                    Painter.argb(0xDDEEFF, (int) (220 * fade), 1));
            }
        }
    }

    private int skyColor(float elevation, float fade) {
        float k = clamp(elevation / 0.9f);
        int rgb = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            float a = (scene.skyHorizon >> shift) & 255, b = (scene.skyTop >> shift) & 255;
            rgb |= (int) (a + (b - a) * k) << shift;
        }
        return Painter.argb(rgb, (int) (238 * fade), 1);
    }

    private static Vector3f dome(double azimuth, float elevation, float radius) {
        float flat = (float) Math.cos(elevation) * radius;
        return new Vector3f((float) Math.cos(azimuth) * flat, (float) Math.sin(elevation) * radius, (float) Math.sin(azimuth) * flat);
    }

    private void circle(Painter p, Vector3f o, float t, float fade) {
        Vector3f c = new Vector3f(o).add(0, 0.06f, 0);
        int col = Painter.argb(scene.accent, (int) (170 * fade), 1);
        p.ring(c, 3.8f, 4.1f, 0, col, col);
        p.ring(c, 7.0f, 7.15f, 0, col, col);
        p.ring(c, t * 9 % 30, t * 9 % 30 + 0.8f, 0, 0, col);
        for (int i = 0; i < 12; i++) {
            float a = t * 0.4f + i * 0.5236f;
            p.ribbon(new Vector3f(c).add((float) Math.cos(a) * 4, 0.05f, (float) Math.sin(a) * 4),
                new Vector3f(c).add((float) Math.cos(a + 0.5f) * 14, 0.05f, (float) Math.sin(a + 0.5f) * 14), 0.18f, col, 0);
        }
    }

    /** Взрыв, луч и портал на месте гибели жертвы. */
    private void epicenter(Painter p, Vector3f v, float t, float fade) {
        float beam = clamp((4f - t) / 1.5f);
        if (beam > 0) {
            Vector3f top = new Vector3f(v).add(0, 70, 0);
            p.ribbon(v, top, 2.6f * beam, Painter.argb(scene.accent, (int) (200 * beam), 1), 0);
            p.ribbon(v, top, 0.7f * beam, Painter.argb(0xFFFFFF, (int) (255 * beam), 1), 0);
        }
        for (float start : new float[]{0f, 0.25f, 5f}) {
            float age = t - start;
            if (age > 0 && age < 1.4f) {
                int col = Painter.argb(scene.accent, (int) (230 * (1 - age / 1.4f)), 1);
                p.ring(new Vector3f(v).add(0, 0.3f, 0), age * 16, age * 16 + 1.5f, 0, 0, col);
            }
        }
        for (int i = 0; i < 3; i++) {
            float r = 1f + i * 0.5f;
            p.ring(new Vector3f(v).add(0, 0.1f + i * 0.04f, 0), r, r + 0.15f, 0.12f * (float) Math.sin(t * 4 + i),
                Painter.argb(scene.accent, (int) (200 * fade), 1), Painter.argb(0xFFFFFF, (int) (80 * fade), 1));
        }
    }

    /** Горящий мегаполис: небоскрёбы вырастают из-под земли. */
    private void city(Painter p, Vector3f o, float t, float fade) {
        Random r = new Random(seed);
        int alpha = (int) (255 * fade);
        for (int i = 0; i < 60; i++) {
            float a = i * 0.1047f + r.nextFloat() * 0.08f, d = 34 + r.nextFloat() * 42;
            float w = 2 + r.nextFloat() * 3, height = (10 + r.nextFloat() * 34) * ease((t - r.nextFloat()) / 2.5f);
            float x = o.x + (float) Math.cos(a) * d, z = o.z + (float) Math.sin(a) * d;
            p.box(p.solid, x - w, o.y - 1, z - w, x + w, o.y + height, z + w, 0x241820, alpha);
            boolean faceX = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)); // грань, смотрящая на игрока
            float nx = faceX ? -Math.signum((float) Math.cos(a)) : 0, nz = faceX ? 0 : -Math.signum((float) Math.sin(a));
            for (float y = 2; y < height - 1; y += 2.6f) {
                for (int k = -1; k <= 1; k++) {
                    if (r.nextFloat() > 0.45f) continue;
                    Vector3f c = new Vector3f(x + nx * (w + 0.6f) + Math.abs(nz) * k * w * 0.6f, o.y + y,
                        z + nz * (w + 0.6f) + Math.abs(nx) * k * w * 0.6f);
                    p.billboard(c, 0.45f, Painter.argb(r.nextBoolean() ? 0xFFB040 : 0xFF4A20, (int) (190 * fade), 1));
                }
            }
            for (int k = 0; k < 3; k++) { // пламя на крышах
                float flick = 0.6f + 0.4f * (float) Math.sin(t * 9 + i + k * 2);
                Vector3f base = new Vector3f(x + (k - 1) * w * 0.6f, o.y + height, z);
                p.ribbon(base, new Vector3f(base).add(0, 5 * flick, 0), 2.2f, Painter.argb(0xFF5500, (int) (170 * fade), 1), 0);
            }
        }
    }

    /** Разлом в небе. */
    private void rift(Painter p, Vector3f o, float t, float fade) {
        Random r = new Random(seed ^ 77);
        Vector3f center = new Vector3f(o).add(ahead(62, 44));
        Vector3f right = new Vector3f((float) Math.cos(yaw), 0, (float) Math.sin(yaw));
        float open = ease((t - 0.3f) / 2f);
        Vector3f prev = new Vector3f(center).add(new Vector3f(right).mul(-40 * open));
        for (int i = 1; i <= 14; i++) {
            float k = -1 + i / 7f;
            Vector3f next = new Vector3f(center).add(new Vector3f(right).mul(40 * k * open)).add(0, (r.nextFloat() - 0.5f) * 11, 0);
            float width = 0.6f + 6 * (1 - Math.abs(k)) * open;
            int glow = Painter.argb(scene.accent, (int) (210 * fade), 1);
            p.ribbon(prev, next, width, glow, glow);
            p.ribbon(prev, next, width * 0.25f, Painter.argb(0xFFFFFF, (int) (230 * fade), 1), Painter.argb(0xFFFFFF, (int) (230 * fade), 1));
            if (i % 3 == 0) p.ribbon(next, new Vector3f(next).add((r.nextFloat() - 0.5f) * 18, -10 - r.nextFloat() * 14, 0), 0.6f, glow, 0);
            prev = next;
        }
    }

    private void scatter(Painter p, Vector3f o, String name, int count, float minR, float maxR, float rise, float fade, float t) {
        Random r = new Random(seed);
        ObjModel model = ObjModel.get(name);
        for (int i = 0; i < count; i++) {
            float a = i * 6.283f / count, d = minR + r.nextFloat() * (maxR - minR);
            Vector3f pos = new Vector3f(o).add((float) Math.cos(a) * d, -10 * (1 - rise), (float) Math.sin(a) * d);
            p.model(p.solid, model, pos, 0.9f + r.nextFloat() * 0.4f, a + 1.5708f, (int) (255 * fade));
        }
    }

    private void blackHole(Painter p, Vector3f o, float t, float dt, float fade, boolean transform) {
        Vector3f c = new Vector3f(o).add(ahead(48, 24));
        float grow = ease(t / 3f) * (1 + 0.05f * (float) Math.sin(t * 8));
        float radius = 9 * grow + 0.1f;
        for (int i = 0; i < 24; i++) {
            for (int j = 0; j < 12; j++) {
                float e0 = -1.5708f + j * 0.2618f, e1 = e0 + 0.2618f;
                double a0 = i * 0.2618, a1 = a0 + 0.2618;
                p.quad(p.solid, dome(a0, e0, radius).add(c), dome(a1, e0, radius).add(c), dome(a1, e1, radius).add(c), dome(a0, e1, radius).add(c),
                    Painter.argb(0x000000, (int) (255 * fade), 1));
            }
        }
        int hot = Painter.argb(0xFFE0B0, (int) (235 * fade), 1), cold = Painter.argb(scene.accent, (int) (150 * fade), 1);
        p.ring(c, radius * 1.15f, radius * 1.6f, 0.22f, hot, cold);
        p.ring(c, radius * 1.6f, radius * 2.6f, 0.22f, cold, 0);
        ObjModel rock = ObjModel.get("rock");
        Random r = new Random(seed);
        for (int i = 0; transform && i < 30; i++) {
            float speed = 0.4f + r.nextFloat(), d = 8 + (30 - 2 * t) * r.nextFloat() + 6, a = r.nextFloat() * 6.283f + t * speed;
            Vector3f pos = new Vector3f(c).add((float) Math.cos(a) * d, (r.nextFloat() - 0.5f) * 12 + (float) Math.sin(a) * d * 0.2f, (float) Math.sin(a) * d);
            p.model(p.solid, rock, pos, 0.5f + r.nextFloat(), a * 2, (int) (255 * fade));
        }
        // материя, засасываемая в дыру
        Vector3f target = new Vector3f(ahead(48, 24));
        spawnDebt += dt * 130;
        while (spawnDebt >= 1) {
            spawnDebt--;
            Vector3f start = dome(random.nextDouble() * 6.283, random.nextFloat() - 0.5f, 30).add(target);
            particles.add(start, new Vector3f(target).sub(start).mul(0.6f), 1.4f, 0.3f, 0, scene.accent);
        }
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    private static float ease(float v) {
        float k = 1 - clamp(v);
        return 1 - k * k * k;
    }
}
