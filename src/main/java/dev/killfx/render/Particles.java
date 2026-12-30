package dev.killfx.render;

import org.joml.Vector3f;

import java.util.*;

/** Свои частицы: позиции относительно точки сцены, отрисовка аддитивными билбордами. */
final class Particles {
    private static final class P {
        final Vector3f pos, vel;
        final float max, size, gravity;
        final int rgb;
        float life;

        P(Vector3f pos, Vector3f vel, float life, float size, float gravity, int rgb) {
            this.pos = pos;
            this.vel = vel;
            this.max = this.life = life;
            this.size = size;
            this.gravity = gravity;
            this.rgb = rgb;
        }
    }

    private final List<P> list = new ArrayList<>();
    private final Random random = new Random();

    void clear() {
        list.clear();
    }

    void add(Vector3f pos, Vector3f vel, float life, float size, float gravity, int rgb) {
        if (list.size() < 1500) list.add(new P(pos, vel, life, size, gravity, rgb));
    }

    void burst(Vector3f center, int count, float speed, int rgb, float size) {
        for (int i = 0; i < count; i++) {
            Vector3f dir = new Vector3f((float) random.nextGaussian(), Math.abs((float) random.nextGaussian()), (float) random.nextGaussian())
                .normalize(speed * (0.3f + random.nextFloat()));
            add(new Vector3f(center), dir, 1f + random.nextFloat() * 1.5f, size, 6f, i % 4 == 0 ? 0xFFFFFF : rgb);
        }
    }

    void updateAndDraw(Painter painter, Vector3f origin, float dt) {
        for (Iterator<P> it = list.iterator(); it.hasNext(); ) {
            P p = it.next();
            p.life -= dt;
            if (p.life <= 0) {
                it.remove();
                continue;
            }
            p.vel.y -= p.gravity * dt;
            p.pos.add(p.vel.x * dt, p.vel.y * dt, p.vel.z * dt);
            float k = p.life / p.max;
            painter.billboard(new Vector3f(origin).add(p.pos), p.size * (0.4f + 0.6f * k), Painter.argb(p.rgb, (int) (230 * k), 1f));
        }
    }
}
