package com.ai.magicface.sticker.model;

import android.graphics.PointF;
import android.graphics.Rect;

import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceLandmark;

import java.util.HashMap;
import java.util.Map;

/**
 * Wraps ML Kit Face detection result with convenient accessors.
 */
public class FaceResult {

    public final int trackingId;
    public final Rect boundingBox;
    public final float headEulerAngleX;  // pitch
    public final float headEulerAngleY;  // yaw
    public final float headEulerAngleZ;  // roll
    public final float smilingProbability;
    public final float leftEyeOpenProbability;
    public final float rightEyeOpenProbability;
    public final Map<Integer, PointF> landmarks;
    public final long timestamp;

    // Smoothed values (set by FaceTracker)
    public float smoothedCenterX;
    public float smoothedCenterY;
    public float smoothedWidth;
    public float smoothedHeight;
    public float smoothedAngleZ;

    public FaceResult(int trackingId,
                      Rect boundingBox,
                      float headEulerAngleX,
                      float headEulerAngleY,
                      float headEulerAngleZ,
                      float smilingProbability,
                      float leftEyeOpenProbability,
                      float rightEyeOpenProbability,
                      Map<Integer, PointF> landmarks,
                      long timestamp) {
        this.trackingId = trackingId;
        this.boundingBox = boundingBox;
        this.headEulerAngleX = headEulerAngleX;
        this.headEulerAngleY = headEulerAngleY;
        this.headEulerAngleZ = headEulerAngleZ;
        this.smilingProbability = smilingProbability;
        this.leftEyeOpenProbability = leftEyeOpenProbability;
        this.rightEyeOpenProbability = rightEyeOpenProbability;
        this.landmarks = landmarks;
        this.timestamp = timestamp;

        // Init smoothed values with raw values
        this.smoothedCenterX = boundingBox.centerX();
        this.smoothedCenterY = boundingBox.centerY();
        this.smoothedWidth = boundingBox.width();
        this.smoothedHeight = boundingBox.height();
        this.smoothedAngleZ = headEulerAngleZ;
    }

    /**
     * Factory method to create FaceResult from ML Kit Face.
     */
    @androidx.annotation.NonNull
    public static FaceResult fromMlKitFace(@androidx.annotation.NonNull Face face) {
        Map<Integer, PointF> landmarkMap = new HashMap<>();

        // Extract all available landmarks
        for (int type : new int[]{
                FaceLandmark.LEFT_EYE,
                FaceLandmark.RIGHT_EYE,
                FaceLandmark.NOSE_BASE,
                FaceLandmark.LEFT_EAR,
                FaceLandmark.RIGHT_EAR,
                FaceLandmark.MOUTH_LEFT,
                FaceLandmark.MOUTH_RIGHT,
                FaceLandmark.MOUTH_BOTTOM
        }) {
            FaceLandmark landmark = face.getLandmark(type);
            if (landmark != null) {
                landmarkMap.put(type, landmark.getPosition());
            }
        }

        return new FaceResult(
                face.getTrackingId() != null ? face.getTrackingId() : -1,
                face.getBoundingBox(),
                face.getHeadEulerAngleX(),
                face.getHeadEulerAngleY(),
                face.getHeadEulerAngleZ(),
                face.getSmilingProbability() != null ? face.getSmilingProbability() : 0f,
                face.getLeftEyeOpenProbability() != null ? face.getLeftEyeOpenProbability() : 0f,
                face.getRightEyeOpenProbability() != null ? face.getRightEyeOpenProbability() : 0f,
                landmarkMap,
                System.currentTimeMillis()
        );
    }

    /**
     * Get a specific landmark point, or null if not available.
     */
    @androidx.annotation.Nullable
    public PointF getLandmark(int type) {
        return landmarks.get(type);
    }

    /**
     * Get smoothed bounding box used for rendering.
     */
    public Rect getSmoothedRect() {
        int left = Math.round(smoothedCenterX - smoothedWidth / 2f);
        int top = Math.round(smoothedCenterY - smoothedHeight / 2f);
        int right = Math.round(smoothedCenterX + smoothedWidth / 2f);
        int bottom = Math.round(smoothedCenterY + smoothedHeight / 2f);
        return new Rect(left, top, right, bottom);
    }
}
