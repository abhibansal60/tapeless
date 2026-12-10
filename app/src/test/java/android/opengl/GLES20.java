package android.opengl;

/** No-ops for the GL calls on MeasureRenderer's frame path: the JVM has no GL context. */
public class GLES20 {
    public static void glClear(int mask) {}

    public static void glViewport(int x, int y, int width, int height) {}
}
