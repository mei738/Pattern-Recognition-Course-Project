package com.ai.magicface.sticker.model;

/**
 * Determines which facial landmark/bounding-box to use as the anchor point for sticker placement.
 */
public enum StickerType {

    /** Full face mask — covers the face bounding box region */
    FACE_MASK,

    /** Eye-level overlay (glasses, eye effects) — anchored between eyes */
    EYE_OVERLAY,

    /** Forehead / hat — anchored above the face at forehead level */
    FOREHEAD,

    /** Nose-level overlay — anchored at nose base */
    NOSE,

    /** Mouth-level overlay — anchored between mouth corners */
    MOUTH,

    /** Hat / crown — anchored at top of face with upward offset */
    HAT,

    /** Cheek overlay — anchored at cheek level */
    CHEEK
}
