package com.example.cardboundarcade;

/**
 * The machine models are drawn X_SCALE as wide as a full block, centred, so two machines placed side by side
 * keep a visible gap. Every renderer position written in model pixels (items on the shelves, text on the screens)
 * goes through {@link #x(float)} so it still lands on the right spot of the slimmer model.
 * Change X_SCALE together with the models (see docs/CHANGES_v13_fit.md).
 */
public final class ModelFit {
    private ModelFit() { }

    public static final float X_SCALE = 0.8f;

    /** Model pixel x (0..16, unscaled model) to block units (0..1) of the slimmer model. */
    public static float x(float px) { return (8f + (px - 8f) * X_SCALE) / 16f; }
}
