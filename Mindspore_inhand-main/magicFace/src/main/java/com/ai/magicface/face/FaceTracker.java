package com.ai.magicface.face;

import android.graphics.Rect;
import android.util.Log;

import androidx.annotation.NonNull;

import com.ai.magicface.sticker.model.FaceResult;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tracks faces across consecutive frames for stable AR sticker rendering.
 *
 * Uses two strategies:
 * 1. Primary: ML Kit built-in trackingId (persistent across frames)
 * 2. Fallback: IoU (Intersection-over-Union) matching when trackingId is lost
 *
 * Applies EMA (Exponential Moving Average) smoothing for jitter-free rendering.
 */
public class FaceTracker {

    private static final String TAG = "FaceTracker";

    // Smoothing factors (lower = more smoothing, higher = more responsive)
    private static final float SMOOTHING_POSITION = 0.55f;
    private static final float SMOOTHING_SIZE = 0.45f;
    private static final float SMOOTHING_ROTATION = 0.40f;

    // Tracking lifecycle constants
    private static final int MAX_MISS_COUNT = 5;
    private static final float IOU_MATCH_THRESHOLD = 0.3f;
    private static final float IOU_REACTIVATE_THRESHOLD = 0.5f;

    // Active tracked faces (keyed by trackId)
    private final Map<Integer, TrackedFace> trackedFaces = new LinkedHashMap<>();
    private int nextTrackId = 0;

    /**
     * Update tracking with newly detected faces. Returns smoothed FaceResult list.
     */
    @NonNull
    public List<FaceResult> updateTracking(@NonNull List<FaceResult> detectedFaces) {
        // Increment miss counter for all existing tracks
        for (TrackedFace track : trackedFaces.values()) {
            track.consecutiveMissCount++;
        }

        // Match detected faces to existing tracks
        List<FaceResult> unmatched = new ArrayList<>();

        for (FaceResult face : detectedFaces) {
            int matchedTrackId = matchFace(face);

            if (matchedTrackId >= 0) {
                // Update existing track
                TrackedFace track = trackedFaces.get(matchedTrackId);
                track.previous = track.current;
                track.current = face;
                track.consecutiveMissCount = 0;

                // Apply EMA smoothing
                applySmoothing(track);
            } else {
                unmatched.add(face);
            }
        }

        // Create new tracks for unmatched faces
        for (FaceResult face : unmatched) {
            TrackedFace track = new TrackedFace();
            track.trackId = nextTrackId++;
            track.current = face;
            track.previous = face;
            track.consecutiveMissCount = 0;

            // Init smoothed values from raw values
            face.smoothedCenterX = face.boundingBox.centerX();
            face.smoothedCenterY = face.boundingBox.centerY();
            face.smoothedWidth = face.boundingBox.width();
            face.smoothedHeight = face.boundingBox.height();
            face.smoothedAngleZ = face.headEulerAngleZ;

            trackedFaces.put(track.trackId, track);
        }

        // Remove stale tracks
        pruneLostTracks();

        // Build result list from active tracks
        List<FaceResult> results = new ArrayList<>();
        for (TrackedFace track : trackedFaces.values()) {
            if (track.consecutiveMissCount == 0) {
                results.add(track.current);
            }
        }

        if (!results.isEmpty()) {
            Log.d(TAG, "Tracking " + results.size() + " face(s), total tracks: " + trackedFaces.size());
        }

        return results;
    }

    /**
     * Match a detected face to an existing track.
     * First tries ML Kit trackingId, then falls back to IoU matching.
     *
     * @return matched trackId, or -1 if no match
     */
    private int matchFace(@NonNull FaceResult face) {
        // Strategy 1: ML Kit trackingId
        if (face.trackingId >= 0 && trackedFaces.containsKey(face.trackingId)) {
            return face.trackingId;
        }

        // Strategy 2: IoU matching
        int bestMatch = -1;
        float bestIoU = IOU_MATCH_THRESHOLD;

        for (TrackedFace track : trackedFaces.values()) {
            if (track.consecutiveMissCount > MAX_MISS_COUNT) {
                continue;
            }

            Rect currentBox = track.current.boundingBox;
            float iou = calculateIoU(currentBox, face.boundingBox);

            if (iou > bestIoU) {
                bestIoU = iou;
                bestMatch = track.trackId;
            }
        }

        return bestMatch;
    }

    /**
     * Apply Exponential Moving Average smoothing to a tracked face.
     */
    private void applySmoothing(@NonNull TrackedFace track) {
        FaceResult current = track.current;
        FaceResult previous = track.previous;

        if (previous == null) return;

        // Position smoothing
        current.smoothedCenterX = lerp(previous.smoothedCenterX,
                current.boundingBox.centerX(), SMOOTHING_POSITION);
        current.smoothedCenterY = lerp(previous.smoothedCenterY,
                current.boundingBox.centerY(), SMOOTHING_POSITION);

        // Size smoothing
        current.smoothedWidth = lerp(previous.smoothedWidth,
                current.boundingBox.width(), SMOOTHING_SIZE);
        current.smoothedHeight = lerp(previous.smoothedHeight,
                current.boundingBox.height(), SMOOTHING_SIZE);

        // Rotation smoothing
        current.smoothedAngleZ = lerp(previous.smoothedAngleZ,
                current.headEulerAngleZ, SMOOTHING_ROTATION);
    }

    /**
     * Remove tracks that have been missing for too long.
     */
    private void pruneLostTracks() {
        Iterator<Map.Entry<Integer, TrackedFace>> iter = trackedFaces.entrySet().iterator();
        while (iter.hasNext()) {
            Map.Entry<Integer, TrackedFace> entry = iter.next();
            if (entry.getValue().consecutiveMissCount > MAX_MISS_COUNT) {
                Log.d(TAG, "Removing stale track: " + entry.getKey());
                iter.remove();
            }
        }
    }

    /**
     * Calculate Intersection over Union between two rectangles.
     */
    private float calculateIoU(@NonNull Rect a, @NonNull Rect b) {
        int intersectLeft = Math.max(a.left, b.left);
        int intersectTop = Math.max(a.top, b.top);
        int intersectRight = Math.min(a.right, b.right);
        int intersectBottom = Math.min(a.bottom, b.bottom);

        if (intersectLeft >= intersectRight || intersectTop >= intersectBottom) {
            return 0f;
        }

        float intersectArea = (intersectRight - intersectLeft) * (intersectBottom - intersectTop);
        float areaA = a.width() * a.height();
        float areaB = b.width() * b.height();
        float unionArea = areaA + areaB - intersectArea;

        return intersectArea / unionArea;
    }

    private float lerp(float from, float to, float alpha) {
        return from + alpha * (to - from);
    }

    // ── Inner class ───────────────────────────────────────────────

    private static class TrackedFace {
        int trackId;
        FaceResult current;
        FaceResult previous;
        int consecutiveMissCount;
    }
}
