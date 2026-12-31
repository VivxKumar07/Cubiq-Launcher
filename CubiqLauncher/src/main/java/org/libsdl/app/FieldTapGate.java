package org.libsdl.app;

/** A single pointer down can activate one reported editor, even if bounds arrive later. */
public final class FieldTapGate {
    private long downAt = -1;
    private float x, y;

    public synchronized void record(float x, float y, long now) {
        this.x = x;
        this.y = y;
        downAt = now;
    }

    public synchronized void clear() {
        downAt = -1;
    }

    public synchronized boolean consume(int left, int top, int width, int height, long now) {
        if (downAt < 0 || now < downAt || now - downAt > 400 ||
                width <= 1 || height <= 1 || x < left || y < top ||
                x - left >= width || y - top >= height) return false;
        clear();
        return true;
    }
}
