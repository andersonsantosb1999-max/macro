package com.macro;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

public class MacroMod implements ClientModInitializer {
    public static Data data;
    public static Engine engine;

    @Override
    public void onInitializeClient() {
        data = Data.load();
        engine = new Engine(data);

        KeyBinding menu = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("Menu / salvar gravação", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "Macro Gravador"));
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("Ligar/desligar macro", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, "Macro Gravador"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.wasPressed()) {
                if (engine.isRecording()) engine.stopRecording();
                else client.setScreen(new MacroScreen());
            }
            while (toggle.wasPressed()) engine.toggle();
            engine.tick(client);
        });

        ClientSendMessageEvents.COMMAND.register(command -> engine.recordText("COMMAND", command));
        ClientSendMessageEvents.CHAT.register(message -> engine.recordText("CHAT", message));

        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && hand == Hand.MAIN_HAND) engine.recordEntity(entity, false);
            return ActionResult.PASS;
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient) engine.recordEntity(entity, true);
            return ActionResult.PASS;
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient && hand == Hand.MAIN_HAND) engine.recordBlock(hit);
            return ActionResult.PASS;
        });

        // Dentro de baús/lojas os atalhos normais não disparam, então tratamos aqui
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof HandledScreen<?>)) return;
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, key, scancode, mods) -> {
                if (toggle.matchesKey(key, scancode) && engine.isPlaying()) {
                    engine.toggle();
                    return false;
                }
                if (key == GLFW.GLFW_KEY_ESCAPE || client.options.inventoryKey.matchesKey(key, scancode)) {
                    if (engine.isPlaying()) engine.stop("você fechou a tela");
                    engine.recordClose();
                }
                return true;
            });
        });
    }
}
