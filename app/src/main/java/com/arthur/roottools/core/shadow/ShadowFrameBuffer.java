package com.arthur.roottools.core.shadow;

import java.nio.ByteBuffer;

/** Buffer view used when the same retained Image is captured repeatedly. */
public final class ShadowFrameBuffer {
    private ShadowFrameBuffer() {}

    public static ByteBuffer readableView(ByteBuffer source) {
        ByteBuffer view = source.duplicate();
        view.rewind();
        return view;
    }
}
