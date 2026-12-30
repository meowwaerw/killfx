package dev.killfx;

import java.util.*;

/** Случайный порядок без повторов: пока не показаны все сцены, ни одна не повторится. */
public final class SceneManager {
    private final Set<Scene> used = new HashSet<>();
    private final Random random = new Random();
    private Scene last;

    public Scene next() {
        if (used.size() >= Scene.values().length) used.clear();
        List<Scene> pool = new ArrayList<>();
        for (Scene s : Scene.values()) if (!used.contains(s)) pool.add(s);
        if (pool.size() > 1) pool.remove(last); // без повтора на стыке двух циклов
        Scene chosen = pool.get(random.nextInt(pool.size()));
        used.add(chosen);
        last = chosen;
        return chosen;
    }

    public String status() {
        return used.size() + "/" + Scene.values().length + " " + used;
    }
}
