package dev.killfx.render;

import dev.killfx.KillFxClient;
import net.minecraft.client.Minecraft;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.util.*;

/** Загрузчик .obj + .mtl из assets (можно заменять своими из Blockbench/Blender, только v/f/usemtl). */
public final class ObjModel {
    public record Face(Vector3f a, Vector3f b, Vector3f c, Vector3f normal, int rgb, boolean emissive) {}

    private static final Map<String, ObjModel> CACHE = new HashMap<>();
    final List<Face> faces = new ArrayList<>();

    public static ObjModel get(String name) {
        return CACHE.computeIfAbsent(name, ObjModel::load);
    }

    private static ObjModel load(String name) {
        ObjModel model = new ObjModel();
        try {
            Map<String, Integer> colors = new HashMap<>();
            Set<String> glowing = new HashSet<>();
            String current = "";
            for (String[] p : lines("models/obj/palette.mtl")) {
                if (p[0].equals("newmtl")) current = p[1];
                if (p[0].equals("Kd") || p[0].equals("Ke")) {
                    int rgb = 0;
                    for (int i = 1; i <= 3; i++) rgb = (rgb << 8) | Math.round(Float.parseFloat(p[i]) * 255);
                    colors.put(current, rgb);
                    if (p[0].equals("Ke")) glowing.add(current);
                }
            }
            List<Vector3f> v = new ArrayList<>();
            current = "";
            for (String[] p : lines("models/obj/" + name + ".obj")) {
                if (p[0].equals("v")) v.add(new Vector3f(Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])));
                if (p[0].equals("usemtl")) current = p[1];
                if (p[0].equals("f")) {
                    int[] idx = new int[p.length - 1];
                    for (int i = 1; i < p.length; i++) {
                        int n = Integer.parseInt(p[i].split("/")[0]);
                        idx[i - 1] = n < 0 ? v.size() + n : n - 1;
                    }
                    for (int i = 1; i + 1 < idx.length; i++) {
                        Vector3f a = v.get(idx[0]), b = v.get(idx[i]), c = v.get(idx[i + 1]);
                        Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
                        if (normal.lengthSquared() > 1e-10f) normal.normalize();
                        model.faces.add(new Face(a, b, c, normal, colors.getOrDefault(current, 0xFFFFFF), glowing.contains(current)));
                    }
                }
            }
        } catch (Exception e) {
            LoggerFactory.getLogger("killfx").error("Не удалось загрузить модель {}", name, e);
        }
        return model;
    }

    private static List<String[]> lines(String path) throws Exception {
        List<String[]> out = new ArrayList<>();
        try (BufferedReader reader = Minecraft.getInstance().getResourceManager()
                .getResource(KillFxClient.id(path)).orElseThrow().openAsReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank() && !line.startsWith("#")) out.add(line.trim().split("\\s+"));
            }
        }
        return out;
    }
}
