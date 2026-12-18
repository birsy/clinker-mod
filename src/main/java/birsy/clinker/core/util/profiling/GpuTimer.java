package birsy.clinker.core.util.profiling;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

public class GpuTimer {
    private static final int RING_SIZE = 4;
    private final int[] startQueries = new int[RING_SIZE];
    private final int[] endQueries = new int[RING_SIZE];
    private final boolean[] inFlight = new boolean[RING_SIZE];

    private boolean initialized = false;
    private int writeIndex = 0;

    private long total = 0, count = 0;

    public void timeStart() {
        if (!initialized) {
            GL15.glGenQueries(startQueries);
            GL15.glGenQueries(endQueries);
            initialized = true;
        }

        for (int i = 0; i < RING_SIZE; i++) {
            if (inFlight[i] && GL15.glGetQueryObjecti(endQueries[i], GL15.GL_QUERY_RESULT_AVAILABLE) == GL11.GL_TRUE) {
                long startNs = GL33.glGetQueryObjectui64(startQueries[i], GL15.GL_QUERY_RESULT);
                long endNs = GL33.glGetQueryObjectui64(endQueries[i], GL15.GL_QUERY_RESULT);
                long timeTaken = endNs - startNs;
                if (total >= Long.MAX_VALUE - timeTaken) reset();

                total += timeTaken;
                count++;

                inFlight[i] = false;
            }
        }

        if (!inFlight[writeIndex]) {
            GL33.glQueryCounter(startQueries[writeIndex], GL33.GL_TIMESTAMP);
        }
    }

    public void timeEnd() {
        if (!inFlight[writeIndex]) {
            GL33.glQueryCounter(endQueries[writeIndex], GL33.GL_TIMESTAMP);
            inFlight[writeIndex] = true;
            writeIndex = (writeIndex + 1) % RING_SIZE;
        }
    }

    public double getAverage() {
        if (count == 0) return 0.0;
        return total / (double) count;
    }

    public void reset() {
        total = 0;
        count = 0;
    }
}
