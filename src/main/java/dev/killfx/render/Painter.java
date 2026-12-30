package dev.killfx.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.killfx.KillFxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Три слоя геометрии POSITION_COLOR: мир (с глубиной), герой (поверх блоков), свечение (аддитивно). */
public final class Painter {
    public final Layer solid = new Layer("solid", BlendFunction.TRANSLUCENT, DepthTestFunction.LEQUAL_DEPTH_TEST, true);
    public final Layer hero = new Layer("hero", BlendFunction.TRANSLUCENT, DepthTestFunction.NO_DEPTH_TEST, false);
    public final Layer glow = new Layer("glow", BlendFunction.LIGHTNING, DepthTestFunction.LEQUAL_DEPTH_TEST, false);
    private Matrix4fc matrix;

    public void begin(Matrix4fc pose) {
        matrix = pose;
    }

    public void end(Minecraft mc) {
        solid.draw(mc);
        hero.draw(mc);
        glow.draw(mc);
    }

    /** Координаты относительно камеры, цвета ARGB. */
    public void quad(Layer l, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int ca, int cb, int cc, int cd) {
        l.vertex(matrix, a, ca);
        l.vertex(matrix, b, cb);
        l.vertex(matrix, c, cc);
        l.vertex(matrix, d, cd);
    }

    public void quad(Layer l, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int argb) {
        quad(l, a, b, c, d, argb, argb, argb, argb);
    }

    public void box(Layer l, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int alpha) {
        Vector3f a = new Vector3f(x0, y0, z0), b = new Vector3f(x1, y0, z0), c = new Vector3f(x1, y0, z1), d = new Vector3f(x0, y0, z1);
        Vector3f e = new Vector3f(x0, y1, z0), f = new Vector3f(x1, y1, z0), g = new Vector3f(x1, y1, z1), h = new Vector3f(x0, y1, z1);
        quad(l, a, b, f, e, argb(rgb, alpha, 0.8f));
        quad(l, c, d, h, g, argb(rgb, alpha, 0.8f));
        quad(l, b, c, g, f, argb(rgb, alpha, 0.55f));
        quad(l, d, a, e, h, argb(rgb, alpha, 0.55f));
        quad(l, e, f, g, h, argb(rgb, alpha, 1f));
    }

    /** Лента от a к b, всегда развёрнутая к камере: лучи, молнии, разломы. */
    public void ribbon(Vector3f a, Vector3f b, float width, int argbA, int argbB) {
        Vector3f side = new Vector3f(b).sub(a).cross(new Vector3f(a).add(b));
        if (side.lengthSquared() < 1e-6f) return;
        side.normalize(width / 2);
        quad(glow, new Vector3f(a).add(side), new Vector3f(a).sub(side), new Vector3f(b).sub(side), new Vector3f(b).add(side),
            argbA, argbA, argbB, argbB);
    }

    public void billboard(Vector3f p, float size, int argb) {
        Vector3f right = new Vector3f(p).cross(0, 1, 0);
        if (right.lengthSquared() < 1e-6f) right.set(1, 0, 0);
        right.normalize(size);
        Vector3f up = new Vector3f(right).cross(p).normalize(size);
        quad(glow, new Vector3f(p).add(right), new Vector3f(p).add(up), new Vector3f(p).sub(right), new Vector3f(p).sub(up), argb);
    }

    /** Горизонтальное кольцо; tilt наклоняет его вокруг оси X. */
    public void ring(Vector3f c, float r0, float r1, float tilt, int inner, int outer) {
        int n = 48;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
            quad(glow, point(c, r0, a, tilt), point(c, r0, b, tilt), point(c, r1, b, tilt), point(c, r1, a, tilt), inner, inner, outer, outer);
        }
    }

    private static Vector3f point(Vector3f c, float r, double a, float tilt) {
        float z = (float) Math.sin(a) * r;
        return new Vector3f(c.x + (float) Math.cos(a) * r, c.y + z * (float) Math.sin(tilt), c.z + z * (float) Math.cos(tilt));
    }

    /** yaw в радианах: модель смотрит в +Z, поворот как у Minecraft. */
    public void model(Layer layer, ObjModel model, Vector3f pos, float scale, float yaw, int alpha) {
        if (alpha <= 2) return;
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        Vector3f light = new Vector3f(0.4f, 0.8f, 0.45f).normalize();
        for (ObjModel.Face f : model.faces) {
            Vector3f a = turn(f.a(), cos, sin).mul(scale).add(pos);
            Vector3f b = turn(f.b(), cos, sin).mul(scale).add(pos);
            Vector3f c = turn(f.c(), cos, sin).mul(scale).add(pos);
            float shade = f.emissive() ? 1f : 0.35f + 0.65f * Math.abs(turn(f.normal(), cos, sin).dot(light));
            quad(layer, a, b, c, c, argb(f.rgb(), alpha, shade));
            if (f.emissive()) quad(glow, a, b, c, c, argb(f.rgb(), alpha / 3, 1f));
        }
    }

    private static Vector3f turn(Vector3f v, float cos, float sin) {
        return new Vector3f(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos);
    }

    public static int argb(int rgb, int alpha, float shade) {
        int r = Math.min(255, (int) (((rgb >> 16) & 255) * shade));
        int g = Math.min(255, (int) (((rgb >> 8) & 255) * shade));
        int b = Math.min(255, (int) ((rgb & 255) * shade));
        return (Math.max(0, Math.min(255, alpha)) << 24) | (r << 16) | (g << 8) | b;
    }

    /** Буферы и отрисовка по схеме из документации Fabric для 1.21.11. */
    public static final class Layer {
        private static final Vector4f COLOR = new Vector4f(1, 1, 1, 1);
        private static final Vector3f OFFSET = new Vector3f();
        private static final Matrix4f TEXTURE = new Matrix4f();

        private final RenderPipeline pipeline;
        private final ByteBufferBuilder allocator = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
        private BufferBuilder buffer;
        private MappableRingBuffer ring;

        private Layer(String name, BlendFunction blend, DepthTestFunction depth, boolean depthWrite) {
            pipeline = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(KillFxClient.id("pipeline/" + name))
                .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
                .withBlend(blend)
                .withDepthTestFunction(depth)
                .withDepthWrite(depthWrite)
                .withCull(false)
                .build());
        }

        private void vertex(Matrix4fc m, Vector3f p, int argb) {
            if (buffer == null) buffer = new BufferBuilder(allocator, pipeline.getVertexFormatMode(), pipeline.getVertexFormat());
            buffer.addVertex(m, p.x, p.y, p.z).setColor((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, argb >>> 24);
        }

        private void draw(Minecraft mc) {
            if (buffer == null) return;
            MeshData mesh = buffer.buildOrThrow();
            buffer = null;
            MeshData.DrawState state = mesh.drawState();
            int bytes = state.vertexCount() * state.format().getVertexSize();
            if (ring == null || ring.size() < bytes) {
                if (ring != null) ring.close();
                ring = new MappableRingBuffer(() -> "killfx layer", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, bytes * 2);
            }
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            try (GpuBuffer.MappedView view = encoder.mapBuffer(ring.currentBuffer().slice(0, mesh.vertexBuffer().remaining()), false, true)) {
                MemoryUtil.memCopy(mesh.vertexBuffer(), view.data());
            }
            mesh.sortQuads(allocator, RenderSystem.getProjectionType().vertexSorting());
            GpuBuffer indices = pipeline.getVertexFormat().uploadImmediateIndexBuffer(mesh.indexBuffer());
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrix(), COLOR, OFFSET, TEXTURE);
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "killfx",
                    mc.getMainRenderTarget().getColorTextureView(), OptionalInt.empty(),
                    mc.getMainRenderTarget().getDepthTextureView(), OptionalDouble.empty())) {
                pass.setPipeline(pipeline);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setVertexBuffer(0, ring.currentBuffer());
                pass.setIndexBuffer(indices, state.indexType());
                pass.drawIndexed(0, 0, state.indexCount(), 1);
            }
            mesh.close();
            ring.rotate();
        }
    }
}
