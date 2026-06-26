package com.ai.magicface.face;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;

import com.ai.magicface.sticker.model.FaceResult;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetector;

import java.util.ArrayList;
import java.util.List;

/**
 * CameraX ImageAnalysis.Analyzer that runs ML Kit face detection on every frame.
 */
public class FaceDetectionAnalyzer implements ImageAnalysis.Analyzer {

    private static final String TAG = "FaceDetectionAnalyzer";

    // Only process every N frames to reduce CPU load and avoid pipeline backpressure.
    // With 320x240 resolution + no classification/contour, each detection is ~10ms,
    // so processing every frame (~30fps) is feasible, but skipping frames
    // keeps the camera pipeline smooth even on mid-range devices.
    private static final int FRAME_SKIP = 2;  // process every 3rd frame (accurate mode + 640x480)
    private int frameCount = 0;

    private final FaceDetector faceDetector;
    private final OnFacesDetectedListener listener;
    private boolean coordinateInfoSent = false;
    private boolean isFrontFacing = true;

    public FaceDetectionAnalyzer(@NonNull FaceDetector faceDetector,
                                 @NonNull OnFacesDetectedListener listener) {
        this.faceDetector = faceDetector;
        this.listener = listener;
    }

    /**
     * Set whether the current camera is front-facing (for mirror handling).
     */
    public void setFrontFacing(boolean frontFacing) {
        this.isFrontFacing = frontFacing;
    }

    /**
     * Reset coordinate info flag so it's re-sent on the next frame.
     * Call after camera toggle or view size change.
     */
    public void resetCoordinateInfo() {
        coordinateInfoSent = false;
    }

    @Override
    public void analyze(@NonNull ImageProxy image) {
        // Frame skipping: only process every FRAME_SKIP+1 frames
        if (++frameCount % (FRAME_SKIP + 1) != 0) {
            image.close();
            return;
        }

        int rotationDegrees = image.getImageInfo().getRotationDegrees();

        InputImage inputImage;
        try {
            @SuppressWarnings("ConstantConditions")
            InputImage img = InputImage.fromMediaImage(image.getImage(), rotationDegrees);
            inputImage = img;
        } catch (Exception e) {
            Log.e(TAG, "Failed to create InputImage", e);
            image.close();
            return;
        }

        // Send coordinate info once per binding (and after reset)
        if (!coordinateInfoSent) {
            coordinateInfoSent = true;
            // ImageProxy width/height are from the ImageAnalysis config (640x480)
            // ML Kit's InputImage dimensions are the sensor-level dimensions
            // PreviewView dimensions should be queried by the listener
            listener.onCoordinateInfoReady(
                    inputImage.getWidth(), inputImage.getHeight(),
                    0, 0,  // viewWidth/viewHeight — listener fills from PreviewView
                    rotationDegrees,
                    isFrontFacing
            );
        }

        try {
            List<Face> faces = Tasks.await(faceDetector.process(inputImage));
            List<FaceResult> results = new ArrayList<>();

            for (Face face : faces) {
                results.add(FaceResult.fromMlKitFace(face));
            }

            if (!results.isEmpty()) {
                Log.d(TAG, "Detected " + results.size() + " face(s)");
            }

            listener.onFacesDetected(results);
        } catch (Exception e) {
            Log.e(TAG, "Face detection failed", e);
        } finally {
            image.close();
        }
    }
}
