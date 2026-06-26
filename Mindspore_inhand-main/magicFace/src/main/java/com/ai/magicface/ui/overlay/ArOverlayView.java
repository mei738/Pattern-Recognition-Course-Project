package com.ai.magicface.ui.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ai.magicface.sticker.StickerRenderer;
import com.ai.magicface.sticker.model.FaceResult;
import com.ai.magicface.sticker.model.Sticker;

import java.util.Collections;
import java.util.List;

/**
 * Custom View that draws AR stickers on top of detected faces.
 * Placed over the CameraX PreviewView in the layout.
 */
public class ArOverlayView extends View {

    private List<FaceResult> faceResults = Collections.emptyList();
    private Sticker selectedSticker;
    private StickerRenderer stickerRenderer;
    private Matrix coordinateTransform;
    private boolean isFrontCamera = true;
    private boolean hasValidTransform = false;

    public ArOverlayView(@NonNull Context context) {
        this(context, null);
    }

    public ArOverlayView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ArOverlayView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        // Transparent background — we only draw the stickers
        setBackground(null);
    }

    public void setStickerRenderer(@NonNull StickerRenderer renderer) {
        this.stickerRenderer = renderer;
    }

    /**
     * Set the face data to render. Call from the UI thread.
     */
    public void setFaceData(@NonNull List<FaceResult> faces, @Nullable Sticker sticker) {
        this.faceResults = faces;
        this.selectedSticker = sticker;
    }

    /**
     * Set the coordinate transform matrix (sensor → view coordinates).
     */
    public void setCoordinateTransform(@NonNull Matrix transform) {
        this.coordinateTransform = new Matrix(transform);
        this.hasValidTransform = true;
    }

    /**
     * Set whether front camera is active (for mirror handling).
     */
    public void setIsFrontCamera(boolean isFrontCamera) {
        this.isFrontCamera = isFrontCamera;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        if (stickerRenderer == null || selectedSticker == null) {
            return;
        }

        // Apply coordinate transform to map from sensor space to view space
        int saveCount = 0;
        if (hasValidTransform && coordinateTransform != null) {
            saveCount = canvas.save();
            canvas.concat(coordinateTransform);
        }

        // Draw sticker for each detected face
        for (FaceResult face : faceResults) {
            stickerRenderer.renderSticker(canvas, face, selectedSticker);
        }

        if (saveCount > 0) {
            canvas.restoreToCount(saveCount);
        }
    }
}
