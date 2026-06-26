package com.ai.magicface.sticker;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Rect;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ai.magicface.sticker.model.FaceResult;
import com.ai.magicface.sticker.model.Sticker;
import com.ai.magicface.sticker.model.StickerType;
import com.google.mlkit.vision.face.FaceLandmark;

/**
 * Renders a sticker bitmap onto a Canvas at the correct position on a detected face.
 * Computes the Matrix transformation based on sticker type and face landmarks/pose.
 */
public class StickerRenderer {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    /**
     * Render a sticker onto the canvas at the correct position on the given face.
     */
    public void renderSticker(@NonNull Canvas canvas,
                              @NonNull FaceResult face,
                              @NonNull Sticker sticker) {
        Bitmap bitmap = sticker.getBitmap();
        if (bitmap == null || bitmap.isRecycled()) {
            return;
        }
        Matrix matrix = computeStickerMatrix(face, sticker, bitmap);
        canvas.drawBitmap(bitmap, matrix, paint);
    }

    /**
     * Render a sticker using a custom bitmap (for photo capture compositing).
     */
    public void renderStickerWithBitmap(@NonNull Canvas canvas,
                                        @NonNull FaceResult face,
                                        @NonNull Sticker sticker,
                                        @NonNull Bitmap bitmap) {
        if (bitmap.isRecycled()) return;
        Matrix matrix = computeStickerMatrix(face, sticker, bitmap);
        canvas.drawBitmap(bitmap, matrix, paint);
    }

    /**
     * Compute the transformation Matrix for a sticker on a face.
     * Translation → rotation around anchor → scaling.
     */
    @NonNull
    private Matrix computeStickerMatrix(@NonNull FaceResult face,
                                        @NonNull Sticker sticker,
                                        @NonNull Bitmap bitmap) {
        Matrix matrix = new Matrix();

        float stickerW = bitmap.getWidth();
        float stickerH = bitmap.getHeight();

        // 1. Get anchor point on face (uses raw landmarks for precision, not smoothed box)
        PointF anchorPoint = getAnchorPoint(face, sticker);
        if (anchorPoint == null) {
            anchorPoint = new PointF(face.smoothedCenterX, face.smoothedCenterY);
        }

        // 2. Calculate sticker size based on smoothed face width
        float baseWidth = face.smoothedWidth * sticker.scaleX;
        float aspectRatio = stickerW / stickerH;
        float baseHeight = baseWidth / aspectRatio * sticker.scaleY;

        // 3. Build matrix: translate to anchor → rotate → scale around sticker anchor
        float rotationDegrees = -face.smoothedAngleZ;
        float scaleX = baseWidth / stickerW;
        float scaleY = baseHeight / stickerH;

        // Anchor offset within the sticker (normalized 0..1)
        float px = stickerW * sticker.anchorX * scaleX;
        float py = stickerH * sticker.anchorY * scaleY - sticker.offsetYPx;

        matrix.postTranslate(anchorPoint.x, anchorPoint.y);
        matrix.postRotate(rotationDegrees, anchorPoint.x, anchorPoint.y);
        matrix.postScale(scaleX, scaleY, anchorPoint.x, anchorPoint.y);
        matrix.postTranslate(-px, -py);

        return matrix;
    }

    /**
     * Get the anchor point on the face for a given sticker type.
     * Uses facial landmarks for precise positioning.
     */
    @Nullable
    private PointF getAnchorPoint(@NonNull FaceResult face,
                                  @NonNull Sticker sticker) {
        PointF leftEye = face.getLandmark(FaceLandmark.LEFT_EYE);
        PointF rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE);
        PointF noseBase = face.getLandmark(FaceLandmark.NOSE_BASE);
        PointF mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT);
        PointF mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT);
        PointF leftEar = face.getLandmark(FaceLandmark.LEFT_EAR);
        PointF rightEar = face.getLandmark(FaceLandmark.RIGHT_EAR);

        switch (sticker.type) {
            case EYE_OVERLAY: {
                if (leftEye != null && rightEye != null) {
                    // Center between eyes, slightly below eye line
                    float eyeDist = Math.abs(rightEye.x - leftEye.x);
                    return new PointF(
                            (leftEye.x + rightEye.x) / 2f,
                            (leftEye.y + rightEye.y) / 2f + eyeDist * 0.06f);
                }
                break;
            }
            case NOSE: {
                if (noseBase != null) {
                    return new PointF(noseBase.x, noseBase.y);
                }
                break;
            }
            case MOUTH: {
                if (mouthLeft != null && mouthRight != null) {
                    return new PointF(
                            (mouthLeft.x + mouthRight.x) / 2f,
                            (mouthLeft.y + mouthRight.y) / 2f);
                }
                break;
            }
            case HAT:
            case FOREHEAD: {
                // Estimate crown position from eye-to-nose distance
                if (leftEye != null && rightEye != null && noseBase != null) {
                    float eyeCenterX = (leftEye.x + rightEye.x) / 2f;
                    float eyeCenterY = (leftEye.y + rightEye.y) / 2f;
                    float eyeNoseDist = Math.abs(noseBase.y - eyeCenterY);
                    // Crown is roughly 1.3x eye-nose distance above eye line (was 1.8x, too high)
                    return new PointF(eyeCenterX, eyeCenterY - eyeNoseDist * 1.3f);
                }
                // Fallback: top-center of bounding box
                Rect box = face.getSmoothedRect();
                return new PointF(box.centerX(), box.top);
            }
            case FACE_MASK: {
                if (leftEye != null && rightEye != null && noseBase != null) {
                    float eyeCenterX = (leftEye.x + rightEye.x) / 2f;
                    float eyeCenterY = (leftEye.y + rightEye.y) / 2f;
                    float eyeNoseDist = Math.abs(noseBase.y - eyeCenterY);
                    // Face center is roughly at nose level
                    return new PointF(eyeCenterX, eyeCenterY + eyeNoseDist * 0.8f);
                }
                Rect box = face.getSmoothedRect();
                return new PointF(box.centerX(), box.centerY());
            }
            case CHEEK:
            default: {
                Rect box = face.getSmoothedRect();
                return new PointF(box.centerX(), box.centerY());
            }
        }

        // Ultimate fallback
        Rect box = face.getSmoothedRect();
        if (box != null) {
            return new PointF(box.centerX(), box.centerY());
        }
        return null;
    }
}
