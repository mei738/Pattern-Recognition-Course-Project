package com.ai.magicface.ui.selector;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.ai.magicface.R;
import com.ai.magicface.sticker.model.Sticker;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for the horizontal sticker selection bar.
 */
public class StickerAdapter extends RecyclerView.Adapter<StickerViewHolder> {

    private final List<Sticker> stickers = new ArrayList<>();
    private int selectedPosition = 0;
    private OnStickerClickListener clickListener;

    public StickerAdapter(@NonNull OnStickerClickListener listener) {
        this.clickListener = listener;
    }

    public void setStickers(@NonNull List<Sticker> stickers) {
        this.stickers.clear();
        this.stickers.addAll(stickers);
        notifyDataSetChanged();
    }

    public void setSelectedPosition(int position) {
        int oldPosition = selectedPosition;
        selectedPosition = position;
        notifyItemChanged(oldPosition);
        notifyItemChanged(selectedPosition);
    }

    @NonNull
    public Sticker getSelectedSticker() {
        if (stickers.isEmpty() || selectedPosition < 0 || selectedPosition >= stickers.size()) {
            // Return a default/empty sticker — should not happen if stickers are loaded
            return null;
        }
        return stickers.get(selectedPosition);
    }

    @NonNull
    @Override
    public StickerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_sticker, parent, false);
        return new StickerViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StickerViewHolder holder, int position) {
        Sticker sticker = stickers.get(position);
        boolean isSelected = (position == selectedPosition);
        holder.bind(sticker, isSelected);

        holder.itemView.setOnClickListener(v -> {
            int oldPos = selectedPosition;
            selectedPosition = position;
            notifyItemChanged(oldPos);
            notifyItemChanged(selectedPosition);

            if (clickListener != null) {
                clickListener.onStickerClick(sticker, position);
            }
        });
    }

    @Override
    public int getItemCount() {
        return stickers.size();
    }
}
