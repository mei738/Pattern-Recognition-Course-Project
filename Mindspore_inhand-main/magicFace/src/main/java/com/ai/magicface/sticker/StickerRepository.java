package com.ai.magicface.sticker;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ai.magicface.sticker.model.Sticker;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Loads and caches sticker assets from assets/stickers/ directory.
 */
public class StickerRepository {

    private final List<Sticker> stickers;
    private final Context context;

    public StickerRepository(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.stickers = Sticker.createDefaultSet();
    }

    /**
     * Get all available stickers. Bitmaps are loaded lazily on first access.
     */
    @NonNull
    public List<Sticker> getStickers() {
        return Collections.unmodifiableList(stickers);
    }

    /**
     * Preload all sticker bitmaps into memory.
     * Call from a background thread on app startup.
     */
    public void preloadAll() {
        for (Sticker sticker : stickers) {
            loadBitmap(sticker);
        }
    }

    /**
     * Load a single sticker bitmap on demand.
     */
    public void loadBitmap(@NonNull Sticker sticker) {
        if (sticker.getBitmap() != null && !sticker.getBitmap().isRecycled()) {
            return; // Already loaded
        }

        Bitmap bitmap = loadFromAssets(sticker.assetPath);
        if (bitmap != null) {
            sticker.setBitmap(bitmap);
        }
    }

    /**
     * Load a bitmap from assets, scaled to a max dimension of 300px for memory efficiency.
     */
    @Nullable
    private Bitmap loadFromAssets(@NonNull String assetPath) {
        try (InputStream is = context.getAssets().open(assetPath)) {
            // First decode just bounds to get dimensions
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(is, null, options);

            // Calculate sample size to cap at ~300px max dimension
            int maxDim = 300;
            int sampleSize = 1;
            int width = options.outWidth;
            int height = options.outHeight;

            while (width / sampleSize > maxDim || height / sampleSize > maxDim) {
                sampleSize *= 2;
            }

            // Now load at the calculated sample size
            InputStream is2 = context.getAssets().open(assetPath);
            BitmapFactory.Options loadOptions = new BitmapFactory.Options();
            loadOptions.inSampleSize = sampleSize;
            loadOptions.inPreferredConfig = Bitmap.Config.RGB_565; // Memory efficient

            Bitmap bitmap = BitmapFactory.decodeStream(is2, null, loadOptions);
            is2.close();
            return bitmap;
        } catch (IOException e) {
            // Sticker asset not found — this is expected during development when
            // not all PNG assets are in place. Will fall back to placeholder.
            return null;
        }
    }

    /**
     * Generate a placeholder colored circle bitmap for stickers without real assets.
     */
    @NonNull
    public static Bitmap createPlaceholderBitmap(int color, int size) {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 4, paint);

        // Draw a border
        paint.setStyle(android.graphics.Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 4, paint);

        return bitmap;
    }

    /**
     * Get a sticker by index.
     */
    @Nullable
    public Sticker getSticker(int index) {
        if (index >= 0 && index < stickers.size()) {
            return stickers.get(index);
        }
        return null;
    }

    /**
     * Get sticker count.
     */
    public int getCount() {
        return stickers.size();
    }
}
