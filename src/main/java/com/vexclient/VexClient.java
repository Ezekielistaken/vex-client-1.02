package com.vexclient;

import com.vexclient.feature.Feature;
import com.vexclient.feature.Features;
import com.vexclient.gui.VexMenuScreen;
import com.vexclient.hud.VexHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class VexClient implements ClientModInitializer {
    public static final String MOD_ID = "vexclient";

    private boolean shiftWasDown;
    private boolean sprintForced;
    private boolean walkForced;
    private boolean fullbrightActive;
    private double savedGamma = 1.0;
    private final boolean[] keyDown = new boolean[GLFW.GLFW_KEY_LAST + 1];

    @Override
    public void onInitializeClient() {
        Features.load();
        VexHud.register();
        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
    }

    private void onTick(MinecraftClient client) {
        if (client.getWindow() == null) {
            return;
        }
        long handle = client.getWindow().getHandle();

        // ---- Right Shift toggles the menu ----
        boolean shift = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        if (shift && !shiftWasDown) {
            if (client.currentScreen instanceof VexMenuScreen menu) {
                if (!menu.isBinding()) {
                    menu.close();
                }
            } else if (client.currentScreen == null && client.player != null && client.world != null) {
                client.setScreen(new VexMenuScreen());
            }
        }
        shiftWasDown = shift;

        ClientPlayerEntity player = client.player;
        if (player == null) {
            return;
        }

        // ---- per-module hotkeys ----
        for (Feature f : Features.ALL) {
            if (!f.implemented || f.key < 0 || f.key > GLFW.GLFW_KEY_LAST) {
                continue;
            }
            boolean down = GLFW.glfwGetKey(handle, f.key) == GLFW.GLFW_PRESS;
            if (down && !keyDown[f.key] && client.currentScreen == null) {
                f.toggle();
                Features.save();
                player.sendMessage(Text.literal("VEX: " + f.name + (f.enabled ? " enabled" : " disabled")), true);
            }
            keyDown[f.key] = down;
        }

        boolean free = client.currentScreen == null;
        // Fly / Speed only run in single-player or on servers you listed in the config.
        net.minecraft.client.network.ServerInfo server = client.getCurrentServerEntry();
        boolean singleplayer = client.isInSingleplayer()
                || (server != null && Features.isAllowedServer(server.address));

        // ---- Fullbright ----
        if (Features.FULLBRIGHT.enabled) {
            if (!fullbrightActive) {
                savedGamma = client.options.getGamma().getValue();
                fullbrightActive = true;
            }
            client.options.getGamma().setValue(16.0);
        } else if (fullbrightActive) {
            client.options.getGamma().setValue(savedGamma);
            fullbrightActive = false;
        }

        // ---- Auto Sprint ----
        boolean wantSprint = Features.AUTO_SPRINT.enabled && free
                && client.options.forwardKey.isPressed() && !player.isSneaking();
        if (wantSprint) {
            client.options.sprintKey.setPressed(true);
            sprintForced = true;
        } else if (sprintForced) {
            client.options.sprintKey.setPressed(false);
            sprintForced = false;
        }

        // ---- Auto Walk ----
        if (Features.AUTO_WALK.enabled && free) {
            client.options.forwardKey.setPressed(true);
            walkForced = true;
        } else if (walkForced) {
            client.options.forwardKey.setPressed(false);
            walkForced = false;
        }

        // ---- Fly / Speed (single-player worlds only) ----
        if (singleplayer && free) {
            if (Features.FLY.enabled) {
                double spd = Features.FLY.get("Speed").v;
                double[] dir = moveDir(client, player.getYaw());
                double vy = 0.0;
                if (client.options.jumpKey.isPressed()) {
                    vy += spd;
                }
                if (client.options.sneakKey.isPressed()) {
                    vy -= spd;
                }
                player.setVelocity(dir[0] * spd, vy, dir[1] * spd);
                player.fallDistance = 0;
            } else if (Features.SPEED.enabled) {
                double[] dir = moveDir(client, player.getYaw());
                if (dir[0] != 0.0 || dir[1] != 0.0) {
                    double target = 0.2873 * Features.SPEED.get("Multiplier").v;
                    Vec3d v = player.getVelocity();
                    player.setVelocity(dir[0] * target, v.y, dir[1] * target);
                }
            }
        }
    }

    /** Horizontal unit direction (x, z) from the movement keys and yaw. */
    private static double[] moveDir(MinecraftClient c, float yawDeg) {
        double f = (c.options.forwardKey.isPressed() ? 1 : 0) - (c.options.backKey.isPressed() ? 1 : 0);
        double s = (c.options.rightKey.isPressed() ? 1 : 0) - (c.options.leftKey.isPressed() ? 1 : 0);
        if (f == 0 && s == 0) {
            return new double[]{0.0, 0.0};
        }
        double len = Math.sqrt(f * f + s * s);
        f /= len;
        s /= len;
        double r = Math.toRadians(yawDeg);
        return new double[]{-Math.sin(r) * f - Math.cos(r) * s, Math.cos(r) * f - Math.sin(r) * s};
    }
}
