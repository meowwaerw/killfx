package dev.killfx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.function.BiConsumer;

/**
 * Клиентское определение убийства, работает и на чужих серверах без мода.
 * 1) пакет урона (getLastDamageSource) + удар ЛКМ; 2) здоровье жертвы стало 0;
 * 3) запасной путь: ванильное сообщение о смерти (убийство вне зоны прорисовки).
 */
public final class KillDetector {
    private static final int CREDIT_TICKS = 200; // 10 c на падение/огонь после вашего удара

    private final Map<UUID, Long> myHits = new HashMap<>();
    private final Set<UUID> dead = new HashSet<>();
    private final Map<String, Long> recent = new HashMap<>();
    private final BiConsumer<String, Vec3> onKill;
    private long tick;

    public KillDetector(BiConsumer<String, Vec3> onKill) {
        this.onKill = onKill;
    }

    public void recordHit(UUID victim) {
        myHits.put(victim, tick);
    }

    public void tick(Minecraft mc) {
        tick++;
        if (mc.level == null || mc.player == null) {
            myHits.clear();
            dead.clear();
            recent.clear();
            return;
        }
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p == mc.player) continue;
            UUID id = p.getUUID();
            DamageSource source = p.getLastDamageSource();
            if (source != null) {
                if (source.getEntity() == mc.player) myHits.put(id, tick);
                else if (source.getEntity() instanceof Player) myHits.remove(id); // добил другой игрок
            }
            if (p.isDeadOrDying()) {
                if (dead.add(id)) {
                    Long hit = myHits.remove(id);
                    if (hit != null && tick - hit <= CREDIT_TICKS) fire(p.getName().getString(), p.position());
                }
            } else {
                dead.remove(id);
            }
        }
    }

    public void onGameMessage(Minecraft mc, Component message) {
        if (mc.player == null || mc.level == null || mc.getConnection() == null) return;
        if (!(message.getContents() instanceof TranslatableContents t) || !t.getKey().startsWith("death.")) return;
        Object[] args = t.getArgs();
        if (args.length < 2 || !(args[0] instanceof Component victim) || !(args[1] instanceof Component killer)) return;
        String me = mc.player.getDisplayName().getString();
        String name = victim.getString();
        if (!killer.getString().equals(me) || name.equals(me)) return;
        if (mc.getConnection().getPlayerInfo(name) == null) return; // жертва должна быть игроком
        Vec3 pos = null;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p.getName().getString().equals(name)) pos = p.position();
        }
        fire(name, pos);
    }

    private void fire(String victim, Vec3 pos) {
        Long last = recent.get(victim);
        if (last != null && tick - last < 100) return; // одно убийство = одна сцена
        recent.put(victim, tick);
        onKill.accept(victim, pos);
    }
}
