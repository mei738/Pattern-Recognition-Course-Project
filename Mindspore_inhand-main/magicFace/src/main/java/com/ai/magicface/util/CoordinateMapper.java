package com.ai.magicface.util;

import android.graphics.Matrix;
import android.util.Log;
import android.util.Size;

import androidx.annotation.NonNull;

/**
 * Utility to transform camera sensor coordinates to view (screen) coordinates.
 * Handles rotation and front-camera mirroring.
 */
public class CoordinateMapper {

    private static final String TAG = "CoordinateMapper";

    /**
     * Create a matrix that maps from camera sensor coordinates to preview view coordinates.
     *
     * @param imageWidth      Width of the camera sensor image (from InputImage)
     * @param imageHeight     Height of the camera sensor image
     * @param viewWidth       Width of the PreviewView / ArOverlayView
     * @param viewHeight      Height of the PreviewView / ArOverlayView
     * @param rotationDegrees Rotation applied to the image (0, 90, 180, 270)
     * @param isFrontFacing   Whether this is the front camera
     * @return Matrix mapping sensor coords → view coords
     */
    @NonNull
    public static Matrix createSensorToViewMatrix(int imageWidth, int imageHeight,
                                                   int viewWidth, int viewHeight,
                                                   int rotationDegrees,
                                                   boolean isFrontFacing) {
        Matrix matrix = new Matrix();

        // ML Kit already rotates coordinates to display orientation internally
        // when we pass rotationDegrees to InputImage.fromMediaImage().
        // The returned face bounding boxes are in the rotated (display) space.
        // We only need to map from the image's display-oriented rect to the view rect,
        // plus a horizontal mirror for front camera.

        // Step 1: Map from image rect to view rect (center-crop like PreviewView)
        android.graphics.RectF srcRect = new android.graphics.RectF(0, 0, imageWidth, imageHeight);
        android.graphics.RectF dstRect = new android.graphics.RectF(0, 0, viewWidth, viewHeight);
        matrix.setRectToRect(srcRect, dstRect, Matrix.ScaleToFit.CENTER);

        // Step 2: For front camera, PreviewView does a horizontal flip (mirror)
        if (isFrontFacing) {
            matrix.postScale(-1f, 1f, viewWidth / 2f, viewHeight / 2f);
        }

        Log.d(TAG, String.format(
                "SensorToView: image=%dx%d view=%dx%d rotation=%d front=%b",
                imageWidth, imageHeight, viewWidth, viewHeight, rotationDegrees, isFrontFacing));

        return matrix;
    }

    /**
     * Map a point from sensor coordinates to view coordinates using the given matrix.
     */
    public static void mapPoint(@NonNull float[] points, @NonNull Matrix matrix) {
        matrix.mapPoints(points);
    }
}
