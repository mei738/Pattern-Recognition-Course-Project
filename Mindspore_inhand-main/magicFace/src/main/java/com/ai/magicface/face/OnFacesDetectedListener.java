package com.ai.magicface.face;

import androidx.annotation.NonNull;

import com.ai.magicface.sticker.model.FaceResult;

import java.util.List;

/**
 * Callback interface for face detection results.
 */
public interface OnFacesDetectedListener {

    /**
     * Called when faces are detected in a camera frame.
     *
     * @param faces List of detected faces (may be empty)
     */
    void onFacesDetected(@NonNull List<FaceResult> faces);

    /**
     * Called once with image/view dimensions for coordinate mapping.
     * The implementing Activity should set up the CoordinateMapper on the overlay view.
     *
     * @param imageWidth      Camera sensor image width
     * @param imageHeight     Camera sensor image height
     * @param viewWidth       PreviewView width
     * @param viewHeight      PreviewView height
     * @param rotationDegrees Image rotation from sensor
     * @param isFrontFacing   Whether front camera is active
     */
    void onCoordinateInfoReady(int imageWidth, int imageHeight,
                               int viewWidth, int viewHeight,
                               int rotationDegrees, boolean isFrontFacing);
}
