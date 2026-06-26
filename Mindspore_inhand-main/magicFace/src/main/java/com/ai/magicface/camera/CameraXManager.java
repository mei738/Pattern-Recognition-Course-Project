package com.ai.magicface.camera;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.Size;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.lifecycle.LifecycleOwner;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * CameraX lifecycle manager.
 * Manages Preview + ImageAnalysis + ImageCapture use cases.
 */
public class CameraXManager {

    private static final String TAG = "CameraXManager";

    private ProcessCameraProvider cameraProvider;
    private Preview preview;
    private ImageCapture imageCapture;
    private ImageAnalysis imageAnalysis;
    private Camera camera;
    private int currentLensFacing = CameraSelector.LENS_FACING_FRONT;
    private final ExecutorService cameraExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    /**
     * Start camera preview with face detection analysis.
     * Uses a background thread to obtain the camera provider, then binds on the main thread.
     */
    public void startCamera(@NonNull LifecycleOwner lifecycleOwner,
                            @NonNull PreviewView previewView,
                            @NonNull ImageAnalysis.Analyzer analyzer) {

        Context context = previewView.getContext().getApplicationContext();

        cameraExecutor.execute(() -> {
            try {
                ListenableFuture<ProcessCameraProvider> future =
                        ProcessCameraProvider.getInstance(context);
                cameraProvider = future.get(); // block on background thread

                // Bind use cases on the main thread
                mainHandler.post(() -> bindUseCases(lifecycleOwner, previewView, analyzer));

            } catch (Exception e) {
                Log.e(TAG, "Failed to get camera provider", e);
                mainHandler.post(() ->
                        Toast.makeText(context, "相机初始化失败: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
            }
        });
    }

    private void bindUseCases(@NonNull LifecycleOwner lifecycleOwner,
                              @NonNull PreviewView previewView,
                              @NonNull ImageAnalysis.Analyzer analyzer) {
        if (cameraProvider == null) {
            return;
        }

        // Unbind all before rebinding
        cameraProvider.unbindAll();

        // 1. Preview
        preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        // 2. ImageCapture (for take photo)
        imageCapture = new ImageCapture.Builder()
                .setTargetResolution(new Size(1920, 1080))
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .build();

        // 3. ImageAnalysis (for face detection — higher res = better landmarks)
        imageAnalysis = new ImageAnalysis.Builder()
                .setTargetResolution(new Size(640, 480))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();
        imageAnalysis.setAnalyzer(cameraExecutor, analyzer);

        // CameraSelector — default front-facing for selfie AR
        CameraSelector cameraSelector = new CameraSelector.Builder()
                .requireLensFacing(currentLensFacing)
                .build();

        // Bind use cases to lifecycle
        try {
            camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageCapture,
                    imageAnalysis);
            Log.d(TAG, "Camera bound successfully: lensFacing=" + currentLensFacing);
        } catch (Exception e) {
            Log.e(TAG, "Failed to bind camera use cases", e);
            Toast.makeText(previewView.getContext(),
                    "相机绑定失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Take a photo and save it to the specified file.
     */
    public void takePhotoToFile(@NonNull File photoFile,
                                @NonNull ImageCapture.OnImageSavedCallback callback) {
        if (imageCapture == null) {
            Log.w(TAG, "ImageCapture not initialized");
            return;
        }

        ImageCapture.OutputFileOptions outputOptions =
                new ImageCapture.OutputFileOptions.Builder(photoFile).build();

        imageCapture.takePicture(outputOptions, cameraExecutor, callback);
    }

    /**
     * Toggle between front and rear camera.
     */
    public void toggleCamera(@NonNull LifecycleOwner lifecycleOwner,
                             @NonNull PreviewView previewView,
                             @NonNull ImageAnalysis.Analyzer analyzer) {
        currentLensFacing = (currentLensFacing == CameraSelector.LENS_FACING_FRONT)
                ? CameraSelector.LENS_FACING_BACK
                : CameraSelector.LENS_FACING_FRONT;

        bindUseCases(lifecycleOwner, previewView, analyzer);
    }

    /**
     * Check if current camera is front-facing.
     */
    public boolean isFrontCamera() {
        return currentLensFacing == CameraSelector.LENS_FACING_FRONT;
    }

    /**
     * Release camera resources.
     */
    public void release() {
        cameraExecutor.shutdown();
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
            cameraProvider = null;
        }
        camera = null;
        preview = null;
        imageCapture = null;
        imageAnalysis = null;
    }
}
