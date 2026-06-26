package com.ai.magicface.sticker.model;

import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Data model representing an AR sticker.
 */
public class Sticker {

    @NonNull
    public final String id;

    @NonNull
    public final String name;

    @NonNull
    public final String assetPath;

    @NonNull
    public final StickerType type;

    /** Anchor point X as fraction of the reference region (0 = left, 1 = right) */
    public final float anchorX;

    /** Anchor point Y as fraction of the reference region (0 = top, 1 = bottom) */
    public final float anchorY;

    /** Scale multiplier relative to face region size */
    public final float scaleX;

    public final float scaleY;

    /** Vertical offset in pixels (positive = down) relative to calculated position */
    public final float offsetYPx;

    /** Cached bitmap — loaded on demand */
    @Nullable
    private Bitmap cachedBitmap;

    public Sticker(@NonNull String id,
                   @NonNull String name,
                   @NonNull String assetPath,
                   @NonNull StickerType type,
                   float anchorX,
                   float anchorY,
                   float scaleX,
                   float scaleY,
                   float offsetYPx) {
        this.id = id;
        this.name = name;
        this.assetPath = assetPath;
        this.type = type;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.scaleX = scaleX;
        this.scaleY = scaleY;
        this.offsetYPx = offsetYPx;
    }

    @Nullable
    public Bitmap getBitmap() {
        return cachedBitmap;
    }

    public void setBitmap(@Nullable Bitmap bitmap) {
        this.cachedBitmap = bitmap;
    }

    // ── Default Sticker Set ──────────────────────────────────────

    /**
     * Create the default set of built-in stickers.
     * These reference PNG assets in assets/stickers/.
     */
    @NonNull
    public static java.util.List<Sticker> createDefaultSet() {
        java.util.List<Sticker> stickers = new java.util.ArrayList<>();

        // 1. Cat ears — HAT type, enlarged 1.1x
        stickers.add(new Sticker("cat_ears", "猫耳朵",
                "stickers/cat_ears.png", StickerType.HAT,
                0.5f, 0.85f, 1.7f, 1.7f, 100f));

        // 2. Glasses — EYE_OVERLAY, moved further down
        stickers.add(new Sticker("glasses", "墨镜",
                "stickers/glasses.png", StickerType.EYE_OVERLAY,
                0.5f, 0.6f, 1.68f, 1.14f, 80f));

        // 3. Mask — FACE_MASK, moved up
        stickers.add(new Sticker("mask", "面具",
                "stickers/mask.png", StickerType.FACE_MASK,
                0.5f, 0.5f, 1.25f, 1.35f, 10f));

        // 4. Beard — MOUTH, sits around the mouth/chin area (pushed down)
        stickers.add(new Sticker("beard", "胡子",
                "stickers/beard.png", StickerType.MOUTH,
                0.5f, 0.15f, 1.1f, 0.9f, 25f));

        return stickers;
    }
}
