package dev.legitassist;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.ChatScreen;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

public final class LegitAssistClient implements ClientModInitializer {
    public static KeyMapping openGuiKey;
    public static KeyMapping toggleAimKey;
    public static KeyMapping toggleTriggerKey;
    public static KeyMapping toggleEspKey;
    public static KeyMapping hideKey;

    /** Vanilla damage tilt is the hurt camera shake: set it to zero and give it back afterwards. */
    private static void noHurtCam(Minecraft client) {
        var tilt = client.options.damageTiltStrength();
        if (Setting.NO_HURT.on()) {
            if (tilt.get() > 0) {
                LegitAssistConfig.hurtBefore = tilt.get();
                tilt.set(0.0);
                LegitAssistConfig.save();
            }
        } else if (LegitAssistConfig.hurtBefore >= 0) {
            tilt.set(LegitAssistConfig.hurtBefore);
            LegitAssistConfig.hurtBefore = -1;
            LegitAssistConfig.save();
        }
    }

    @Override
    public void onInitializeClient() {
        openGuiKey = new KeyMapping(
                "key.legitassist.menu",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_INSERT,
                KeyMapping.Category.MISC
        );
        toggleAimKey = new KeyMapping(
                "key.legitassist.toggle_aim",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_R,
                KeyMapping.Category.MISC
        );

        toggleTriggerKey = new KeyMapping(
                "key.legitassist.toggle_trigger", InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC);
        toggleEspKey = new KeyMapping(
                "key.legitassist.toggle_esp", InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC);

        hideKey = new KeyMapping(
                "key.legitassist.hide", InputConstants.Type.KEYBOARD,
                InputConstants.KEY_END, KeyMapping.Category.MISC);

        LegitAssistConfig.load();

        // Panels can also be moved while the chat is open.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenEvents.afterExtract(screen).register((current, graphics, mouseX, mouseY, tickProgress) ->
                    Hud.move(mouseX, mouseY, graphics));
            ScreenMouseEvents.afterMouseClick(screen).register((current, event, consumed) ->
                    event.button() == InputConstants.MOUSE_BUTTON_LEFT && Hud.press(event.x(), event.y()) || consumed);
            ScreenMouseEvents.afterMouseRelease(screen).register((current, event, consumed) -> {
                Hud.release();
                return consumed;
            });
        });
        WorldEsp.init();

        // The unlock phrase is handled here and never reaches the server.
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            if (!message.trim().equals(LegitAssistConfig.unlock)) return true;
            LegitAssistConfig.hidden = false;
            LegitAssistConfig.save();
            return false;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            CleanShot.tick();
            noHurtCam(client);
            Freecam.tick(client);
            while (hideKey.consumeClick()) {
                LegitAssistConfig.hidden = true;
                LegitAssistConfig.save();
            }
            if (LegitAssistConfig.hidden) {
                for (KeyMapping key : new KeyMapping[]{openGuiKey, toggleAimKey, toggleTriggerKey, toggleEspKey}) {
                    while (key.consumeClick()) { }
                }
                return;
            }
            Setting filterKey = Setting.ITEM_FILTER_KEY;
            boolean filterDown = client.player != null && client.gui.screen() == null && !filterKey.bind.isEmpty()
                    && Binds.down(filterKey.bind);
            if (filterDown && !filterKey.held) WorldEsp.toggleFilter(client);
            filterKey.held = filterDown;
            for (Setting s : Setting.ALL) {
                if (!s.toggle || s.bind.isEmpty()) continue;
                boolean down = client.gui.screen() == null && Binds.down(s.bind);
                if (down && !s.held) {
                    s.toggle();
                    LegitAssistConfig.save();
                }
                s.held = down;
            }
            while (openGuiKey.consumeClick()) {
                client.gui.setScreen(new LegitAssistScreen());
            }
            while (toggleTriggerKey.consumeClick()) {
                Setting.TRIGGER.toggle();
                LegitAssistConfig.save();
            }
            while (toggleEspKey.consumeClick()) {
                Setting.ESP.toggle();
                LegitAssistConfig.save();
            }
            while (toggleAimKey.consumeClick()) {
                Setting.AIM.toggle();
                LegitAssistConfig.save();
                if (client.player != null) {
                    client.player.sendOverlayMessage(
                            Component.literal("Аим: " +
                                    (Setting.AIM.on() ? "вкл" : "выкл"))
                    );
                }
            }
        });
        ClientTickEvents.START_CLIENT_TICK.register(AutoTotem::tick);
        ClientTickEvents.START_CLIENT_TICK.register(TriggerBot::tick);
        ClientTickEvents.START_CLIENT_TICK.register(FastUse::tick);
        ClientTickEvents.START_CLIENT_TICK.register(AutoFish::tick);
        ClientTickEvents.START_CLIENT_TICK.register(MaceHelper::tick);
        // No item use from the detached camera.
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (!Freecam.active()) return;
            client.options.keyUse.setDown(false);
            while (client.options.keyUse.consumeClick()) { }
        });

        // Runs every frame, so aim movement is smooth and ESP follows the camera.
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath("legitassist", "overlay"),
                (graphics, deltaTracker) -> {
                    Minecraft client = Minecraft.getInstance();
                    CleanShot.frame();
                    Freecam.frame(client);
                    AimAssist.frame(client, deltaTracker.getGameTimeDeltaPartialTick(true));
                    AimAssist.drawFov(client, graphics);
                    Esp.render(client, graphics, deltaTracker.getGameTimeDeltaPartialTick(true));
                    // While the menu is open, the screen draws the HUD itself.
                    if (!(client.gui.screen() instanceof LegitAssistScreen)) Hud.render(client, graphics);
                });
    }
}
