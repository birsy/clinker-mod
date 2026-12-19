package birsy.clinker.client.render.world.cloud;

import birsy.clinker.client.render.ClinkerShaders;
import birsy.clinker.core.Clinker;
import birsy.clinker.core.util.profiling.GpuTimer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.shader.block.DynamicShaderBlock;
import foundry.veil.api.client.render.shader.block.ShaderBlock;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.joml.*;
import org.lwjgl.opengl.GL11C;

import java.lang.Math;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

public class BetterChunkedCloudLayerRenderer extends BillboardCloudRenderer {
    static final GpuTimer PROFILER = new GpuTimer();

    public static final int CLOUD_SIZE = 2, CLOUD_CHUNK_COUNT = 32,
                            CLOUD_CHUNK_SIZE = CLOUD_SIZE * CLOUD_CHUNK_COUNT;
    public static final int MAXIMUM_LOD = Mth.log2(CLOUD_CHUNK_COUNT);
    public static final int LOWER_CLOUD_HEIGHT = 270, UPPER_CLOUD_HEIGHT = 300;
    static final int BILLBOARD_RESOLUTION = 10;
    static final float BILLBOARD_INNER_RADIUS = 0.66666F;
    private CloudChunkVisibilityData visibilityData;
    private DynamicShaderBlock<CloudChunkVisibilityData> visibilityDataBuffer;
    private final VertexBuffer[]
            innerMeshesByLod = new VertexBuffer[MAXIMUM_LOD + 1],
            outerMeshesByLod = new VertexBuffer[MAXIMUM_LOD + 1];
    private VertexBuffer backingMesh;

    @Override
    void initialize(int renderRadiusInBlocks) {
        super.initialize(renderRadiusInBlocks);

        visibilityDataBuffer = ShaderBlock.dynamic(
                ShaderBlock.BufferBinding.SHADER_STORAGE, 1,
                CloudChunkVisibilityData::upload
        );

        Tesselator tesselator = Tesselator.getInstance();
        for (int lod = 0; lod < innerMeshesByLod.length; lod++) {
            int currentLod = lod;
            innerMeshesByLod[lod] = createMesh(backingMesh, () -> {
                BufferBuilder bufferBuilder = tesselator.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX);
                for (int x = 0; x < CLOUD_CHUNK_COUNT; x++) {
                    for (int z = 0; z < CLOUD_CHUNK_COUNT; z++) {
                        int cellLOD = Math.min(MAXIMUM_LOD, Integer.numberOfTrailingZeros(x | z));
                        if (cellLOD != currentLod) continue;
                        meshBillboardInner(bufferBuilder, x, 0, z, BILLBOARD_INNER_RADIUS);
                    }
                }
                return bufferBuilder.buildOrThrow();
            });
            outerMeshesByLod[lod] = createMesh(backingMesh, () -> {
                BufferBuilder bufferBuilder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
                for (int x = 0; x < CLOUD_CHUNK_COUNT; x++) {
                    for (int z = 0; z < CLOUD_CHUNK_COUNT; z++) {
                        int cellLOD = Math.min(MAXIMUM_LOD, Integer.numberOfTrailingZeros(x | z));
                        if (cellLOD != currentLod) continue;
                        meshBillboardOuter(bufferBuilder, x, 0, z);
                    }
                }
                return bufferBuilder.buildOrThrow();
            });
        }

        backingMesh = createMesh(backingMesh, () -> {
            BufferBuilder bufferBuilder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            int backingBufferSize = CLOUD_CHUNK_COUNT * 6, backingBufferRadius = backingBufferSize / 2;
            for (int x = -backingBufferRadius; x <= backingBufferRadius; x++) {
                float x0 = (x + 0.0F), x1 = (x + 1.0F);
                float u0 = x0 / backingBufferRadius, u1 = x1 / backingBufferRadius;
                for (int z = -backingBufferRadius; z <= backingBufferRadius; z++) {
                    float z0 = (z + 0.0F), z1 = (z + 1.0F);
                    float v0 = z0 / backingBufferRadius, v1 = z1 / backingBufferRadius;
                    bufferBuilder.addVertex(x0, 0, z0).setUv(u0, v0);
                    bufferBuilder.addVertex(x1, 0, z0).setUv(u1, v0);
                    bufferBuilder.addVertex(x1, 0, z1).setUv(u1, v1);
                    bufferBuilder.addVertex(x0, 0, z1).setUv(u0, v1);
                }
            }
            return bufferBuilder.buildOrThrow();
        });
    }

    VertexBuffer createMesh(VertexBuffer mesh, Supplier<MeshData> meshBuilder) {
        if (mesh != null) mesh.close();
        mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
        mesh.bind();
        mesh.upload(meshBuilder.get());
        VertexBuffer.unbind();
        return mesh;
    }
    void meshBillboardInner(VertexConsumer consumer, float x, float y, float z, float radius) {
        for (int i = 0; i < BILLBOARD_RESOLUTION; i++) {
            float a0 = 2 * Mth.PI * (i + 0) / BILLBOARD_RESOLUTION,
                  a1 = 2 * Mth.PI * (i + 1) / BILLBOARD_RESOLUTION;
            consumer.addVertex(x, 0, z).setUv(0, 0);
            consumer.addVertex(x, 0, z).setUv(radius * Mth.cos(a0), radius * Mth.sin(a0));
            consumer.addVertex(x, 0, z).setUv(radius * Mth.cos(a1), radius * Mth.sin(a1));
        }
    }
    void meshBillboardOuter(VertexConsumer consumer, float x, float y, float z) {
        consumer.addVertex(x, 0, z).setUv(-1, -1);
        consumer.addVertex(x, 0, z).setUv( 1, -1);
        consumer.addVertex(x, 0, z).setUv( 1,  1);
        consumer.addVertex(x, 0, z).setUv(-1,  1);
    }

    @Override
    void rebuild(int renderRadiusInBlocks) {
        visibilityData = new CloudChunkVisibilityData(CLOUD_CHUNK_SIZE / 2F, 1000);
    }

    @Override
    AABB getRenderBounds(OthershoreCloudRenderer renderer, double camX, double camY, double camZ, float partialTick) {
        float renderRadius = renderer.lastRenderRadius;
        return new AABB(
                camX - renderRadius, LOWER_CLOUD_HEIGHT - 16 * CLOUD_SIZE * 3, camZ - renderRadius,
                camX + renderRadius, UPPER_CLOUD_HEIGHT + 16 * CLOUD_SIZE * 3, camZ + renderRadius
        );
    }

    @Override
    void preRender(OthershoreCloudRenderer renderer, ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY, double camZ, Matrix4f projectionMatrix, Vector3fc skyColor) {
        // update visibility stuffs
        Frustum cameraFrustum = Minecraft.getInstance().levelRenderer.getFrustum();
        visibilityData.updateVisibility(cameraFrustum, renderer.lastRenderRadius);
        if (visibilityData.size() > visibilityDataBuffer.getSize())
            visibilityDataBuffer.setSize(visibilityData.size());
        visibilityDataBuffer.set(visibilityData);
    }

    private int frames = 0;
    @Override
    void render(OthershoreCloudRenderer renderer, ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY, double camZ, Matrix4f projectionMatrix, Vector3fc skyColor) {
        if (visibilityData.visibleChunkOffsets.isEmpty()) return;
        PROFILER.timeStart();

        int camChunkX = Math.floorDiv(Mth.floor(camX), CLOUD_CHUNK_SIZE),
            camChunkZ = Math.floorDiv(Mth.floor(camZ), CLOUD_CHUNK_SIZE);
        double camOffsetX = camX - camChunkX * CLOUD_CHUNK_SIZE, camOffsetY = camY,
               camOffsetZ = camZ - camChunkZ * CLOUD_CHUNK_SIZE;

        poseStack.pushPose();
        poseStack.translate(-camOffsetX, LOWER_CLOUD_HEIGHT - camOffsetY, -camOffsetZ);
        Matrix4f pose = poseStack.last().pose();

        VeilRenderSystem.bind("CloudChunkData", visibilityDataBuffer);
        float minLodRadius = visibilityData.lodMaxDistances[0] * CLOUD_CHUNK_SIZE;
        float maxLodRadius = visibilityData.lodMaxDistances[MAXIMUM_LOD] * CLOUD_CHUNK_SIZE;

        ShaderProgram innerShader = VeilRenderSystem.setShader(ClinkerShaders.BETTER_CLOUD_LAYER_BILLBOARD_INNER);
        innerShader.bind();
        innerShader.setDefaultUniforms(VertexFormat.Mode.TRIANGLES, pose, projectionMatrix);
        setCommonUniforms(innerShader, renderer, renderer.lastRenderRadius * 1.5F, skyColor, camChunkX, camChunkZ, camOffsetX, camOffsetZ, partialTick);
        innerShader.getUniformSafe("LodMinRadius").setFloat(minLodRadius);
        innerShader.getUniformSafe("LodMaxRadius").setFloat(maxLodRadius);
        drawLodLayers(innerShader, innerMeshesByLod);

        ShaderProgram outerShader = VeilRenderSystem.setShader(ClinkerShaders.BETTER_CLOUD_LAYER_BILLBOARD_OUTER);
        outerShader.bind();
        outerShader.setDefaultUniforms(VertexFormat.Mode.QUADS, pose, projectionMatrix);
        setCommonUniforms(outerShader, renderer, renderer.lastRenderRadius * 1.5F, skyColor, camChunkX, camChunkZ, camOffsetX, camOffsetZ, partialTick);
        outerShader.getUniformSafe("LodMinRadius").setFloat(minLodRadius);
        outerShader.getUniformSafe("LodMaxRadius").setFloat(maxLodRadius);
        drawLodLayers(outerShader, outerMeshesByLod);

        poseStack.popPose();

        PROFILER.timeEnd();
        frames++;
        if (frames % 5000 == 0) {
            Clinker.LOGGER.info("clouds performance stats:");
            Clinker.LOGGER.info(visibilityData.visibleChunkOffsets.size());
            Clinker.LOGGER.info(PROFILER.getAverage() / 1000000.0);
            PROFILER.reset();
        }
    }

    void drawLodLayers(ShaderProgram shader, VertexBuffer[] meshes) {
        float lodRadius = 0;
        for (int lod = visibilityData.visibleStartLod; lod <= MAXIMUM_LOD; lod++) {
            int instanceCount = visibilityData.visibleLodInstanceCounts[lod];
            if (instanceCount == 0) continue;

            shader.getUniformSafe("LOD").setInt(lod);
            shader.getUniformSafe("LodStartRadius").setFloat(lodRadius);
            lodRadius = visibilityData.lodMaxDistances[lod] * CLOUD_CHUNK_SIZE;
            shader.getUniformSafe("LodEndRadius").setFloat(lodRadius);

            VertexBuffer mesh = meshes[lod];
            mesh.bind();
            VeilRenderSystem.drawInstanced(mesh, instanceCount);
            VertexBuffer.unbind();
        }
    }

    @Override
    void postRender(OthershoreCloudRenderer renderer, ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY, double camZ, Matrix4f projectionMatrix, Vector3fc skyColor) {
        int camChunkX = Math.floorDiv(Mth.floor(camX), CLOUD_CHUNK_SIZE),
            camChunkZ = Math.floorDiv(Mth.floor(camZ), CLOUD_CHUNK_SIZE);
        double camOffsetX = camX - camChunkX * CLOUD_CHUNK_SIZE, camOffsetY = camY,
               camOffsetZ = camZ - camChunkZ * CLOUD_CHUNK_SIZE;

        poseStack.pushPose();
        poseStack.translate(-camOffsetX, LOWER_CLOUD_HEIGHT - camOffsetY, -camOffsetZ);
        Matrix4f pose = poseStack.last().pose();

        RenderSystem.stencilFunc(GL11C.GL_NOTEQUAL, 1, 0xFF);
        RenderSystem.disableCull();

        ShaderProgram backingShader = VeilRenderSystem.setShader(ClinkerShaders.BETTER_CLOUD_LAYER_BACKING);
        backingShader.bind();
        backingShader.setDefaultUniforms(VertexFormat.Mode.QUADS, pose, projectionMatrix);
        setCommonUniforms(backingShader, renderer, renderer.lastRenderRadius, skyColor, camChunkX, camChunkZ, camOffsetX, camOffsetZ, partialTick);
        backingMesh.bind();
        VeilRenderSystem.drawInstanced(backingMesh, 1);
        VertexBuffer.unbind();

        RenderSystem.enableCull();
        RenderSystem.stencilFunc(GL11C.GL_ALWAYS, 0, 0xFF);

        poseStack.popPose();
    }

    private void setCommonUniforms(ShaderProgram shader, OthershoreCloudRenderer renderer,
                                   float renderRadius, Vector3fc skyColor, int camChunkX, int camChunkZ, double camOffsetX, double camOffsetZ, float partialTick) {
        shader.bindSamplers(0);
        shader.getUniformSafe("CellSize").setInt(CLOUD_SIZE);
        shader.getUniformSafe("ChunkCount").setInt(CLOUD_CHUNK_COUNT);
        shader.getUniformSafe("ChunkSize").setInt(CLOUD_CHUNK_SIZE);
        shader.getUniformSafe("CameraChunkOffset").setVector((float) camOffsetX, (float) camOffsetZ);
        shader.getUniformSafe("CameraChunkPos").setVectorI(camChunkX, camChunkZ);
        shader.getUniformSafe("SkyColor").setVector(skyColor.x(), skyColor.y(), skyColor.z(), 1.0F);
        shader.getUniformSafe("TextureSize").setInt(ChunkedUpperLayerCloudRenderer.TEXTURE_SIZE);
        shader.getUniformSafe("WindOffset").setFloat((float) (renderer.getWindOffset(partialTick) % ChunkedUpperLayerCloudRenderer.TEXTURE_SIZE));
        shader.getUniformSafe("RenderRadius").setFloat(renderRadius);
    }

    private static final class CloudChunkVisibilityData {
        final int renderRadius;
        final List<Vector2ic> chunkOffsets = new ArrayList<>();
        final float[] lodMaxDistances = new float[MAXIMUM_LOD + 1];

        final List<Vector2ic> visibleChunkOffsets = new ArrayList<>();
        final int[] visibleLodInstanceCounts = new int[MAXIMUM_LOD + 1];
        int visibleStartLod = 0;

        private CloudChunkVisibilityData(float lod0DistanceInBlocks, float renderDistanceInBlocks) {
            int renderDistanceChunks = (int) Math.ceil(renderDistanceInBlocks / CLOUD_CHUNK_SIZE);
            renderRadius = renderDistanceChunks * CLOUD_CHUNK_SIZE;

            float first = lod0DistanceInBlocks / CLOUD_CHUNK_SIZE;
            for (int i = 0; i <= MAXIMUM_LOD; i++) {
                float fac = (float) i / MAXIMUM_LOD;
                // tuned this by eye to have the density stay about constant with the scaling factor in da shader
                lodMaxDistances[i] = Mth.lerp(fac * fac, first, renderDistanceChunks);
            }

            double sqrRad = (double) renderDistanceChunks * renderDistanceChunks;
            for (int x = -renderDistanceChunks; x <= renderDistanceChunks; x++) {
                for (int z = -renderDistanceChunks; z <= renderDistanceChunks; z++) {
                    double sqrDist = Mth.lengthSquared(x, z);
                    if (sqrDist > sqrRad) continue;
                    chunkOffsets.add(new Vector2i(x, z));
                }
            }
            chunkOffsets.sort(Comparator.comparingDouble(offset -> sqrDistanceToChunk(0,0,offset)));
        }

        void updateVisibility(Frustum frustum, int renderDistance) {
            int camChunkX = Math.floorDiv(Mth.floor(frustum.camX), CLOUD_CHUNK_SIZE),
                camChunkZ = Math.floorDiv(Mth.floor(frustum.camZ), CLOUD_CHUNK_SIZE);
            double camOffsetX = frustum.camX - camChunkX * CLOUD_CHUNK_SIZE,
                   camOffsetZ = frustum.camZ - camChunkZ * CLOUD_CHUNK_SIZE;
            double frustumCamOffsetX = camChunkX * CLOUD_CHUNK_SIZE,
                   frustumCamOffsetZ = camChunkZ * CLOUD_CHUNK_SIZE;
            double chunkCamOffsetX = camOffsetX / CLOUD_CHUNK_SIZE,
                   chunkCamOffsetZ = camOffsetZ / CLOUD_CHUNK_SIZE;
            visibleChunkOffsets.clear();

            double chunkRenderDistance = (double) renderDistance / CLOUD_CHUNK_SIZE;
            double compareDist = chunkRenderDistance + Mth.SQRT_OF_TWO*2;
            compareDist *= compareDist;
            for (int i = 0; i < chunkOffsets.size(); i++) {
                Vector2ic offset = chunkOffsets.get(i);
                float dist = (float) sqrDistanceToChunk(chunkCamOffsetX,chunkCamOffsetZ,offset);
                if (dist > compareDist) break;
                float hDist = Math.max((Mth.sqrt(dist) / lodMaxDistances[MAXIMUM_LOD]) * 16.0F, 1.0F);
                float radius = 3 * CLOUD_SIZE * hDist;
                if (frustum.cubeInFrustum(
                        (offset.x() + 0) * CLOUD_CHUNK_SIZE - radius + frustumCamOffsetX,
                        LOWER_CLOUD_HEIGHT - radius,
                        (offset.y() + 0) * CLOUD_CHUNK_SIZE - radius + frustumCamOffsetZ,
                        (offset.x() + 1) * CLOUD_CHUNK_SIZE + radius + frustumCamOffsetX,
                        UPPER_CLOUD_HEIGHT + radius,
                        (offset.y() + 1) * CLOUD_CHUNK_SIZE + radius + frustumCamOffsetZ
                )) visibleChunkOffsets.add(offset);
            }

            visibleChunkOffsets.sort(Comparator.comparingDouble(offset -> sqrDistanceToChunk(chunkCamOffsetX,chunkCamOffsetZ,offset)));

            int visibleCount = 0;
            int lod = 0;
            for (; visibleCount < visibleChunkOffsets.size(); visibleCount++) {
                Vector2ic offset = visibleChunkOffsets.get(visibleCount);
                double dist = Math.sqrt(sqrDistanceToChunk(chunkCamOffsetX,chunkCamOffsetZ,offset));
                while (lod <= MAXIMUM_LOD && dist > lodMaxDistances[lod])
                    visibleLodInstanceCounts[lod++] = visibleCount;
            }
            while (lod <= MAXIMUM_LOD) visibleLodInstanceCounts[lod++] = visibleCount + 1;

            visibleStartLod = 0;
            while (visibleStartLod <= MAXIMUM_LOD && visibleLodInstanceCounts[visibleStartLod] == 0) {
                visibleStartLod++;
            }
        }

        // distance to the nearest point on a chunk given the cell pos...
        private static double sqrDistanceToChunk(double xOffset, double yOffset, Vector2ic chunkPos) {
            // offset from center
            double oX = chunkPos.x() + 0.5 - xOffset, oZ = chunkPos.y() + 0.5 - yOffset;
            // offset from closest corner
            double cX = oX - Mth.clamp(oX, -0.6, 0.6), cZ = oZ - Mth.clamp(oZ, -0.6, 0.6);
            return cX * cX + cZ * cZ;
        }

        int size() { return visibleChunkOffsets.size() * Integer.BYTES; }
        void upload(ByteBuffer buffer) {
            for (Vector2ic offset : visibleChunkOffsets)
                buffer.putInt(((offset.x() & 0xFFFF) << 16) | (offset.y() & 0xFFFF));
        }
    }
}
