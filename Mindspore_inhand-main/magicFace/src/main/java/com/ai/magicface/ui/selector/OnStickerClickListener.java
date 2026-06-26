package com.ai.magicface.ui.selector;

import androidx.annotation.NonNull;

import com.ai.magicface.sticker.model.Sticker;

/**
 * Callback interface for sticker selection events.
 */
public interface OnStickerClickListener {

    /**
     * Called when a sticker is clicked in the selector.
     *
     * @param sticker  The clicked sticker
     * @param position The adapter position
     */
    void onStickerClick(@NonNull Sticker sticker, int position);
}
