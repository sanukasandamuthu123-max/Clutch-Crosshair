```java
package com.example.clutchcrosshair;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * ClutchCrosshairMod
 *
 * A lightweight, single-file Fabric client-side mod that combines:
 * 1. A custom pixel-grid crosshair (editable right in the pattern array below).
 * 2. Dynamic color indicators for combat spacing:
 *      - Blue  : Target is in attack reach AND player is ready for a critical hit (falling).
 *      - Red   : Target is in attack reach (normal hit).
 *      - Green : Looking at a block face within placement reach (clutch cue).
 *      - White : Default (nothing in direct range).
 *
 * Note: Uses Minecraft's standard crosshairTarget raycast (respects solid blocks
 * and server-safe line-of-sight rules).
 */
public class ClutchCrosshairMod implements ClientModInitializer {

    // 9x9 custom pixel crosshair bitmap (1 = draw pixel, 0 = empty).
    // Currently shaped as a crisp capital "M" style / winged clutch reticle.
    // Edit these 0s and 1s to draw any letter or symbol you want!
    private static final int[][] CROSSHAIR_PATTERN = {
        {1, 0, 0, 0, 0, 0, 0, 0, 1},
        {1, 1, 0, 0, 0, 0, 0, 1, 1},
        {1, 0, 1, 0, 0, 0, 1, 0, 1},
        {1, 0, 0, 1, 0, 1, 0, 0, 1},
        {1, 0, 0, 0, 1, 0, 0, 0, 1},
        {1, 0, 0, 0, 0, 0, 0, 0, 1},
        {1, 0, 0, 0, 0, 0, 0, 0, 1},
        {0, 0, 0, 0, 0, 0, 0, 0, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0}
    };

    // Pixel size on screen (1 = crisp tiny pixels, 2 = bold/larger reticle)
    private static final int PIXEL_SCALE = 1;

    // Colors in ARGB format (0xAARRGGBB)
    private static final int COLOR_DEFAULT = 0xFFFFFFFF; // White
    private static final int COLOR_HIT     = 0xFFFF3B30; // Red   (Entity in attack range)
    private static final int COLOR_CRIT    = 0xFF00B4FF; // Blue  (Critical hit ready)
    private static final int COLOR_BLOCK   = 0xFF34C759; // Green (Block in placement range)
    private static final int COLOR_SHADOW  = 0x88000000; // Subtle dark outline/shadow

    @Override
    public void onInitializeClient() {
        // Register our HUD renderer callback
        HudRenderCallback.EVENT.register(this::renderClutchCrosshair);
    }

    /**
     * Renders the custom pixel crosshair and updates its color based on
     * what the player is currently targeting within vanilla reach.
     */
    private void renderClutchCrosshair(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();

        // Do not render when no world is loaded, player is missing, or HUD is hidden (F1)
        if (client == null || client.player == null || client.options.hudHidden) {
            return;
        }

        // Only show during active gameplay (not inside menus/inventory screens)
        if (client.currentScreen != null) {
            return;
        }

        int activeColor = resolveCrosshairColor(client);

        int screenWidth = context.getScaledWindowWidth();
        int screenHeight = context.getScaledWindowHeight();

        int patternHeight = CROSSHAIR_PATTERN.length;
        int patternWidth = CROSSHAIR_PATTERN[0].length;

        int totalWidth = patternWidth * PIXEL_SCALE;
        int totalHeight = patternHeight * PIXEL_SCALE;

        int startX = (screenWidth - totalWidth) / 2;
        int startY = (screenHeight - totalHeight) / 2;

        // Draw subtle shadow first for visibility against bright skies/snow
        drawPattern(context, startX + 1, startY + 1, COLOR_SHADOW);
        // Draw main colored crosshair on top
        drawPattern(context, startX, startY, activeColor);
    }

    /**
     * Draws the 2D bitmap pattern at the specified top-left screen coordinate.
     */
    private void drawPattern(DrawContext context, int startX, int startY, int color) {
        for (int row = 0; row < CROSSHAIR_PATTERN.length; row++) {
            for (int col = 0; col < CROSSHAIR_PATTERN[row].length; col++) {
                if (CROSSHAIR_PATTERN[row][col] == 1) {
                    int x1 = startX + (col * PIXEL_SCALE);
                    int y1 = startY + (row * PIXEL_SCALE);
                    context.fill(x1, y1, x1 + PIXEL_SCALE, y1 + PIXEL_SCALE, color);
                }
            }
        }
    }

    /**
     * Determines the crosshair color using Minecraft's active crosshairTarget raycast.
     */
    private int resolveCrosshairColor(MinecraftClient client) {
        HitResult hitResult = client.crosshairTarget;
        if (hitResult == null) {
            return COLOR_DEFAULT;
        }

        try {
            // 1. Entity in attack reach (3.0 blocks in Survival)
            if (hitResult.getType() == HitResult.Type.ENTITY && hitResult instanceof EntityHitResult entityHit) {
                Entity target = entityHit.getEntity();
                if (target instanceof LivingEntity && target.isAlive()) {
                    boolean isFalling = client.player.fallDistance > 0.0F
                            && !client.player.isOnGround()
                            && !client.player.isClimbing()
                            && !client.player.isTouchingWater()
                            && !client.player.isSprinting();
                    return isFalling ? COLOR_CRIT : COLOR_HIT;
                }
            }

            // 2. Block face in placement reach (4.5 blocks in Survival)
            if (hitResult.getType() == HitResult.Type.BLOCK && hitResult instanceof BlockHitResult) {
                return COLOR_BLOCK;
            }
        } catch (Exception ignored) {
            // Fallback safely if player/entity state changes mid-tick
        }

        return COLOR_DEFAULT;
    }
}
```
