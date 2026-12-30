package dev.killfx;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.killfx.render.Painter;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class KillFxClient implements ClientModInitializer {
    public static final String MOD_ID = "killfx";

    private final SceneManager scenes = new SceneManager();
    private final SceneDirector director = new SceneDirector();
    private final KillDetector detector = new KillDetector(this::onKill);
    private Painter painter;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitializeClient() {
        painter = new Painter();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            detector.tick(mc);
            director.tick(mc);
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player == Minecraft.getInstance().player && entity instanceof Player target) {
                detector.recordHit(target.getUUID());
            }
            return InteractionResult.PASS;
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) detector.onGameMessage(Minecraft.getInstance(), message);
        });
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> director.renderWorld(context, painter));
        HudElementRegistry.addLast(id("overlay"), director::renderHud);
        registerCommands();
    }

    private void onKill(String victim, Vec3 pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) director.start(mc, scenes.next(), victim, pos);
    }

    private void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
            ClientCommandManager.literal("killfx")
                .then(ClientCommandManager.literal("test")
                    .executes(c -> {
                        onKill("Манекен", null);
                        return 1;
                    })
                    .then(ClientCommandManager.argument("scene", StringArgumentType.word())
                        .suggests((c, builder) -> {
                            for (Scene s : Scene.values()) builder.suggest(s.id);
                            return builder.buildFuture();
                        })
                        .executes(c -> {
                            String name = StringArgumentType.getString(c, "scene");
                            for (Scene s : Scene.values()) {
                                if (s.id.equalsIgnoreCase(name)) {
                                    director.start(Minecraft.getInstance(), s, "Манекен", null);
                                    return 1;
                                }
                            }
                            c.getSource().sendError(Component.literal("Нет сцены: " + name));
                            return 0;
                        })))
                .then(ClientCommandManager.literal("stop").executes(c -> {
                    director.stop(Minecraft.getInstance());
                    return 1;
                }))
                .then(ClientCommandManager.literal("world").executes(c -> {
                    director.worldEnabled = !director.worldEnabled;
                    c.getSource().sendFeedback(Component.literal("Преображение мира: " + (director.worldEnabled ? "вкл" : "выкл")));
                    return 1;
                }))
                .then(ClientCommandManager.literal("status").executes(c -> {
                    c.getSource().sendFeedback(Component.literal("Пройдено в цикле: " + scenes.status()));
                    return 1;
                }))));
    }
}
