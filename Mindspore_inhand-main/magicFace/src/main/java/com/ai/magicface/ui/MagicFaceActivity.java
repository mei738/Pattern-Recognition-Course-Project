package com.ai.magicface.ui;

import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.view.PreviewView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ai.magicface.R;
import com.ai.magicface.camera.CameraXManager;
import com.ai.magicface.face.FaceDetectionAnalyzer;
import com.ai.magicface.face.FaceTracker;
import com.ai.magicface.face.OnFacesDetectedListener;
import com.ai.magicface.sticker.StickerRenderer;
import com.ai.magicface.sticker.StickerRepository;
import com.ai.magicface.sticker.model.FaceResult;
import com.ai.magicface.sticker.model.Sticker;
import com.ai.magicface.ui.overlay.ArOverlayView;
import com.ai.magicface.ui.selector.OnStickerClickListener;
import com.ai.magicface.ui.selector.StickerAdapter;
import com.ai.magicface.util.CoordinateMapper;
import com.alibaba.android.arouter.facade.annotation.Route;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Main Activity for AI Magic Camera — real-time AR face stickers.
 */
@Route(path = "/magicface/MagicFaceActivity")
public class MagicFaceActivity extends AppCompatActivity
        implements OnFacesDetectedListener, OnStickerClickListener {

    private static final String TAG = "MagicFaceActivity";

    // Camera
    private CameraXManager cameraXManager;
    private PreviewView previewView;

    // Face Detection
    private FaceDetector faceDetector;
    private FaceDetectionAnalyzer faceAnalyzer;

    // Face Tracking
    private FaceTracker faceTracker;

    // AR Overlay
    private ArOverlayView arOverlayView;
    private StickerRenderer stickerRenderer;

    // Sticker system
    private StickerRepository stickerRepository;
    private Sticker selectedSticker;
    private StickerAdapter stickerAdapter;
    private List<FaceResult> latestTrackedFaces;

    // Coordinate mapping
    private Matrix coordinateTransform;
    private boolean isFrontCamera = true;
    private int sensorRotationDegrees = 0;

    // Background executor for photo compositing
    private final ExecutorService photoExecutor = Executors.newSingleThreadExecutor();

    // UI
    private ImageButton btnSwitchCamera;
    private ImageButton btnCapture;
    private RecyclerView rvStickers;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_magic_face);

        initStickerSystem();
        initViews();
        initFaceDetection();
        initTrackingAndOverlay();

        // Start camera after PreviewView is laid out
        previewView.post(() -> startCamera());
    }

    // ── Initialization ───────────────────────────────────────────────

    private void initStickerSystem() {
        stickerRepository = new StickerRepository(this);

        // Preload stickers on background thread
        Executors.newSingleThreadExecutor().execute(() -> {
            for (Sticker sticker : stickerRepository.getStickers()) {
                stickerRepository.loadBitmap(sticker);
                if (sticker.getBitmap() == null) {
                    // Create fallback placeholder if asset is missing
                    int color = getPlaceholderColor(sticker.id);
                    Bitmap placeholder = StickerRepository.createPlaceholderBitmap(color, 200);
                    sticker.setBitmap(placeholder);
                }
            }

            // Set initial sticker on UI thread
            runOnUiThread(() -> {
                if (!stickerRepository.getStickers().isEmpty()) {
                    selectedSticker = stickerRepository.getStickers().get(0);
                    stickerAdapter.setStickers(stickerRepository.getStickers());
                    stickerAdapter.setSelectedPosition(0);
                }
            });
        });
    }

    private int getPlaceholderColor(String stickerId) {
        switch (stickerId) {
            case "cat_ears": return 0xFFFF6B9D;
            case "dog_nose": return 0xFF8B4513;
            case "glasses":  return 0xFF333333;
            case "mask":     return 0xFFFFD700;
            case "beard":    return 0xFF4A3728;
            default:         return 0xFF42A5F5;
        }
    }

    private void initViews() {
        previewView = findViewById(R.id.previewView);
        arOverlayView = findViewById(R.id.arOverlayView);
        btnSwitchCamera = findViewById(R.id.btnSwitchCamera);
        btnCapture = findViewById(R.id.btnCapture);
        rvStickers = findViewById(R.id.rvStickers);

        btnSwitchCamera.setOnClickListener(v -> toggleCamera());
        btnCapture.setOnClickListener(v -> capturePhoto());

        // Setup sticker RecyclerView
        stickerAdapter = new StickerAdapter(this);
        rvStickers.setLayoutManager(
                new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvStickers.setAdapter(stickerAdapter);

        // Setup AR overlay
        stickerRenderer = new StickerRenderer();
        arOverlayView.setStickerRenderer(stickerRenderer);
    }

    private void initFaceDetection() {
        FaceDetectorOptions options = new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
                .setMinFaceSize(0.1f)
                .enableTracking()
                .build();

        faceDetector = FaceDetection.getClient(options);
        faceAnalyzer = new FaceDetectionAnalyzer(faceDetector, this);
    }

    private void initTrackingAndOverlay() {
        faceTracker = new FaceTracker();
        latestTrackedFaces = new java.util.ArrayList<>();
    }

    private void startCamera() {
        cameraXManager = new CameraXManager();
        cameraXManager.startCamera(this, previewView, faceAnalyzer);
    }

    // ── Camera Actions ───────────────────────────────────────────────

    private void toggleCamera() {
        if (cameraXManager != null) {
            isFrontCamera = !isFrontCamera;
            // Notify analyzer of the new camera facing direction
            faceAnalyzer.setFrontFacing(isFrontCamera);
            faceAnalyzer.resetCoordinateInfo();
            cameraXManager.toggleCamera(this, previewView, faceAnalyzer);
        }
    }

    private void capturePhoto() {
        if (cameraXManager == null) return;
        if (latestTrackedFaces == null || latestTrackedFaces.isEmpty()) {
            Toast.makeText(this, "未检测到人脸", Toast.LENGTH_SHORT).show();
            return;
        }

        Toast.makeText(this, "咔嚓！", Toast.LENGTH_SHORT).show();

        // Capture raw photo to temp file, then composite AR stickers and save to gallery
        File tempFile = new File(getCacheDir(), "temp_ar_capture.jpg");

        cameraXManager.takePhotoToFile(tempFile, new ImageCapture.OnImageSavedCallback() {
            @Override
            public void onImageSaved(@NonNull ImageCapture.OutputFileResults result) {
                photoExecutor.execute(() -> {
                    try {
                        Bitmap raw = BitmapFactory.decodeFile(tempFile.getAbsolutePath());
                        if (raw != null && selectedSticker != null && selectedSticker.getBitmap() != null) {
                            Bitmap composited = compositeStickersOnPhoto(raw, latestTrackedFaces);
                            raw.recycle();
                            saveToGallery(composited);
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Photo compositing failed", e);
                        runOnUiThread(() -> Toast.makeText(MagicFaceActivity.this,
                                R.string.photo_save_failed, Toast.LENGTH_SHORT).show());
                    } finally {
                        tempFile.delete();
                    }
                });
            }

            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                tempFile.delete();
                Log.e(TAG, "Photo capture failed", exception);
                runOnUiThread(() -> Toast.makeText(MagicFaceActivity.this,
                        R.string.photo_save_failed, Toast.LENGTH_SHORT).show());
            }
        });
    }

    // ── Sticker Selection ────────────────────────────────────────────

    @Override
    public void onStickerClick(@NonNull Sticker sticker, int position) {
        selectedSticker = sticker;
        Log.d(TAG, "Sticker selected: " + sticker.name);
    }

    // ── Face Detection Callback ──────────────────────────────────────

    @Override
    public void onFacesDetected(@NonNull List<FaceResult> faces) {
        // Run tracking + smoothing
        latestTrackedFaces = faceTracker.updateTracking(faces);

        // Update AR overlay on UI thread
        if (arOverlayView != null) {
            arOverlayView.post(() -> {
                arOverlayView.setFaceData(latestTrackedFaces, selectedSticker);
                arOverlayView.invalidate();
            });
        }
    }

    @Override
    public void onCoordinateInfoReady(int imageWidth, int imageHeight,
                                      int viewWidth, int viewHeight,
                                      int rotationDegrees, boolean frontFacing) {
        this.isFrontCamera = frontFacing;
        this.sensorRotationDegrees = rotationDegrees;

        // Get actual PreviewView dimensions (viewWidth/viewHeight from analyzer are 0)
        int actualViewWidth = previewView.getWidth();
        int actualViewHeight = previewView.getHeight();

        // If view isn't laid out yet, use reasonable defaults
        if (actualViewWidth <= 0) actualViewWidth = previewView.getLayoutParams().width;
        if (actualViewHeight <= 0) actualViewHeight = previewView.getLayoutParams().height;
        if (actualViewWidth <= 0) actualViewWidth = 1080;
        if (actualViewHeight <= 0) actualViewHeight = 1920;

        Log.d(TAG, String.format(
                "CoordInfo: image=%dx%d rotation=%d front=%b view=%dx%d",
                imageWidth, imageHeight, rotationDegrees, isFrontCamera,
                actualViewWidth, actualViewHeight));

        // Build coordinate transform and set on overlay
        if (arOverlayView != null) {
            coordinateTransform = CoordinateMapper.createSensorToViewMatrix(
                    imageWidth, imageHeight,
                    actualViewWidth, actualViewHeight,
                    rotationDegrees, isFrontCamera);
            arOverlayView.setCoordinateTransform(coordinateTransform);
            arOverlayView.setIsFrontCamera(isFrontCamera);
        }
    }

    // ── Photo Compositing (AR overlay on captured photo) ────────────

    /**
     * Composite AR stickers onto a captured photo bitmap.
     * Rotates the photo to match display orientation before compositing.
     */
    private Bitmap compositeStickersOnPhoto(@NonNull Bitmap photoBitmap,
                                            @NonNull List<FaceResult> faces) {
        if (selectedSticker == null || selectedSticker.getBitmap() == null) {
            return photoBitmap;
        }

        // Rotate photo to portrait orientation if needed
        Bitmap oriented;
        if (sensorRotationDegrees != 0 && sensorRotationDegrees != 360) {
            Matrix rotateMatrix = new Matrix();
            rotateMatrix.postRotate(sensorRotationDegrees);
            oriented = Bitmap.createBitmap(photoBitmap, 0, 0,
                    photoBitmap.getWidth(), photoBitmap.getHeight(),
                    rotateMatrix, true);
        } else {
            oriented = photoBitmap.copy(Bitmap.Config.ARGB_8888, true);
        }

        Canvas canvas = new Canvas(oriented);

        // Apply coordinate transform
        if (coordinateTransform != null) {
            canvas.concat(coordinateTransform);
        }

        // Draw sticker on each face
        for (FaceResult face : faces) {
            stickerRenderer.renderStickerWithBitmap(
                    canvas, face, selectedSticker, selectedSticker.getBitmap());
        }

        return oriented;
    }

    /**
     * Save AR-composited bitmap directly to system gallery via MediaStore.
     */
    private void saveToGallery(@NonNull Bitmap bitmap) {
        String fileName = "AR_Magic_" + System.currentTimeMillis() + ".jpg";

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ARMagic");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);
        }

        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) {
            Log.e(TAG, "Failed to create MediaStore entry");
            runOnUiThread(() -> Toast.makeText(this, R.string.photo_save_failed, Toast.LENGTH_SHORT).show());
            bitmap.recycle();
            return;
        }

        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, os);
            os.flush();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear();
                values.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(uri, values, null, null);
            }

            runOnUiThread(() -> Toast.makeText(MagicFaceActivity.this,
                    "已保存到相册", Toast.LENGTH_SHORT).show());
            Log.d(TAG, "AR photo saved to gallery: " + fileName);
        } catch (IOException e) {
            Log.e(TAG, "Failed to write to gallery", e);
            getContentResolver().delete(uri, null, null);
            runOnUiThread(() -> Toast.makeText(MagicFaceActivity.this,
                    R.string.photo_save_failed, Toast.LENGTH_SHORT).show());
        } finally {
            bitmap.recycle();
        }
    }

    // ── Lifecycle ────────────────────────────────────────────────────

    @Override
    protected void onDestroy() {
        super.onDestroy();
        photoExecutor.shutdown();
        if (cameraXManager != null) {
            cameraXManager.release();
        }
        if (faceDetector != null) {
            faceDetector.close();
        }
    }
}
