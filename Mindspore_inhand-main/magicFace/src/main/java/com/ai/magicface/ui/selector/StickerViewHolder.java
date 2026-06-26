package com.ai.magicface.ui.selector;

import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.ai.magicface.R;
import com.ai.magicface.sticker.model.Sticker;

/**
 * ViewHolder for sticker items in the RecyclerView.
 */
public class StickerViewHolder extends RecyclerView.ViewHolder {

    private final ImageView ivSticker;
    private final TextView tvStickerName;
    private final View vSelection;

    public StickerViewHolder(@NonNull View itemView) {
        super(itemView);
        ivSticker = itemView.findViewById(R.id.ivSticker);
        tvStickerName = itemView.findViewById(R.id.tvStickerName);
        vSelection = itemView.findViewById(R.id.vSelection);
    }

    public void bind(@NonNull Sticker sticker, boolean isSelected) {
        // Set thumbnail
        if (sticker.getBitmap() != null) {
            ivSticker.setImageBitmap(sticker.getBitmap());
        }

        // Set name
        tvStickerName.setText(sticker.name);

        // Show/hide selection border
        vSelection.setVisibility(isSelected ? View.VISIBLE : View.GONE);
    }
}
