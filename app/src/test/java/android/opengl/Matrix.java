package android.opengl;

/** Real column-major math in place of the android.jar stub, so MeasureRenderer's projection runs in JVM tests. */
public class Matrix {
    public static void multiplyMM(float[] result, int resultOffset, float[] lhs, int lhsOffset, float[] rhs, int rhsOffset) {
        for (int c = 0; c < 4; c++) {
            for (int r = 0; r < 4; r++) {
                float sum = 0f;
                for (int k = 0; k < 4; k++) sum += lhs[lhsOffset + k * 4 + r] * rhs[rhsOffset + c * 4 + k];
                result[resultOffset + c * 4 + r] = sum;
            }
        }
    }

    public static void multiplyMV(float[] resultVec, int resultVecOffset, float[] lhsMat, int lhsMatOffset, float[] rhsVec, int rhsVecOffset) {
        for (int r = 0; r < 4; r++) {
            float sum = 0f;
            for (int k = 0; k < 4; k++) sum += lhsMat[lhsMatOffset + k * 4 + r] * rhsVec[rhsVecOffset + k];
            resultVec[resultVecOffset + r] = sum;
        }
    }
}
