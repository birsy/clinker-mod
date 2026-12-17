package birsy.clinker.client.render.world.cloud;

import birsy.clinker.client.render.ClinkerShaders;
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
import org.joml.Matrix4f;
import org.joml.Vector2i;
import org.joml.Vector2ic;
import org.joml.Vector3fc;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class BetterChunkedCloudLayerRenderer extends BillboardCloudRenderer {
    public static final int CLOUD_SIZE = 5,
                            CLOUD_CHUNK_COUNT = 32,
                            CLOUD_CHUNK_SIZE = CLOUD_SIZE * CLOUD_CHUNK_COUNT;
    public static final int MAXIMUM_LOD = 32 - Integer.numberOfLeadingZeros(CLOUD_CHUNK_COUNT - 1);
    public static final int LOWER_CLOUD_HEIGHT = 270, UPPER_CLOUD_HEIGHT = 300;

    private CloudChunkVisibilityData visibilityData;
    private DynamicShaderBlock<CloudChunkVisibilityData> visibilityDataBuffer;
    private final VertexBuffer[] meshesByLOD = new VertexBuffer[MAXIMUM_LOD + 1];

    @Override
    void initialize(int renderRadiusInBlocks) {
        super.initialize(renderRadiusInBlocks);

        visibilityDataBuffer = ShaderBlock.dynamic(
                ShaderBlock.BufferBinding.SHADER_STORAGE, 1,
                CloudChunkVisibilityData::upload
        );

        Tesselator tesselator = Tesselator.getInstance();
        for (int lod = 0; lod < meshesByLOD.length; lod++) {
            VertexBuffer buffer = meshesByLOD[lod];
            if (buffer != null) buffer.close();

            buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            buffer.bind();
            BufferBuilder bufferBuilder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);

            for (int x = 0; x < CLOUD_CHUNK_COUNT; x++) {
                for (int z = 0; z < CLOUD_CHUNK_COUNT; z++) {
                    int cellLOD = Math.min(MAXIMUM_LOD, Integer.numberOfTrailingZeros(x | z));
                    if (cellLOD != lod) continue;
                    bufferBuilder.addVertex(x, 0, z).setUv(-1, -1);
                    bufferBuilder.addVertex(x, 0, z).setUv( 1, -1);
                    bufferBuilder.addVertex(x, 0, z).setUv( 1,  1);
                    bufferBuilder.addVertex(x, 0, z).setUv(-1,  1);
                }
            }

            MeshData meshData = bufferBuilder.buildOrThrow();
            buffer.upload(meshData);
            VertexBuffer.unbind();

            meshesByLOD[lod] = buffer;
        }
    }

    @Override
    void rebuild(int renderRadiusInBlocks) {
        visibilityData = new CloudChunkVisibilityData(CLOUD_CHUNK_SIZE / 2F, renderRadiusInBlocks * 3);
    }

    @Override
    AABB getRenderBounds(OthershoreCloudRenderer renderer, double camX, double camY, double camZ, float partialTick) {
        float renderRadius = visibilityData.renderRadius;
        return new AABB(
                camX - renderRadius, LOWER_CLOUD_HEIGHT - 16 * CLOUD_SIZE * 3, camZ - renderRadius,
                camX + renderRadius, UPPER_CLOUD_HEIGHT + 16 * CLOUD_SIZE * 3, camZ + renderRadius
        );
    }

    @Override
    void preRender(OthershoreCloudRenderer renderer, ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY, double camZ, Matrix4f projectionMatrix, Vector3fc skyColor) {
        // update visibility stuffs
        Frustum cameraFrustum = Minecraft.getInstance().levelRenderer.getFrustum();
        visibilityData.updateVisibility(cameraFrustum);
        if (visibilityData.size() > visibilityDataBuffer.getSize())
            visibilityDataBuffer.setSize(visibilityData.size());
        visibilityDataBuffer.set(visibilityData);
    }

    @Override
    void render(OthershoreCloudRenderer renderer, ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY, double camZ, Matrix4f projectionMatrix, Vector3fc skyColor) {
        int camChunkX = Math.floorDiv(Mth.floor(camX), CLOUD_CHUNK_SIZE),
            camChunkZ = Math.floorDiv(Mth.floor(camZ), CLOUD_CHUNK_SIZE);
        double camOffsetX = camX - camChunkX * CLOUD_CHUNK_SIZE, camOffsetY = camY,
               camOffsetZ = camZ - camChunkZ * CLOUD_CHUNK_SIZE;

        poseStack.pushPose();
        poseStack.translate(-camOffsetX, -camOffsetY, -camOffsetZ);
        Matrix4f pose = poseStack.last().pose();

        ShaderProgram cloudShader = VeilRenderSystem.setShader(ClinkerShaders.BETTER_CLOUD_BILLBOARD_LAYER);
        cloudShader.bind();
        cloudShader.setDefaultUniforms(VertexFormat.Mode.QUADS, pose, projectionMatrix);
        cloudShader.bindSamplers(0);
        cloudShader.getUniformSafe("CellSize").setInt(CLOUD_SIZE);
        cloudShader.getUniformSafe("ChunkCount").setInt(CLOUD_CHUNK_COUNT);
        cloudShader.getUniformSafe("ChunkSize").setInt(CLOUD_CHUNK_SIZE);
        cloudShader.getUniformSafe("CameraChunkOffset").setVector((float) camOffsetX, (float) camOffsetZ);
        cloudShader.getUniformSafe("CameraChunkPos").setVectorI(camChunkX, camChunkZ);
        cloudShader.getUniformSafe("SkyColor").setVector(skyColor.x(), skyColor.y(), skyColor.z(), 1.0F);
        cloudShader.getUniformSafe("TextureSize").setInt(ChunkedUpperLayerCloudRenderer.TEXTURE_SIZE);
        cloudShader.getUniformSafe("WindOffset").setFloat((float) (renderer.getWindOffset(partialTick) % ChunkedUpperLayerCloudRenderer.TEXTURE_SIZE));
        cloudShader.getUniformSafe("RenderRadius").setFloat(visibilityData.lodMaxDistances[MAXIMUM_LOD] * CLOUD_CHUNK_SIZE);

        cloudShader.getUniformSafe("LodMinRadius").setFloat(visibilityData.lodMaxDistances[0] * CLOUD_CHUNK_SIZE);
        cloudShader.getUniformSafe("LodMaxRadius").setFloat(visibilityData.lodMaxDistances[MAXIMUM_LOD] * CLOUD_CHUNK_SIZE);

        VeilRenderSystem.bind("CloudChunkData", visibilityDataBuffer);

        float lodRadius = 0;
        for (int lod = visibilityData.visibleStartLod; lod <= MAXIMUM_LOD; lod++) {
            int instanceCount = visibilityData.visibleLodInstanceCounts[lod];
            if (instanceCount == 0) continue;

            cloudShader.getUniformSafe("LOD").setInt(lod);
            cloudShader.getUniformSafe("LodStartRadius").setFloat(lodRadius);
            lodRadius = visibilityData.lodMaxDistances[lod] * CLOUD_CHUNK_SIZE;
            cloudShader.getUniformSafe("LodEndRadius").setFloat(lodRadius);

            VertexBuffer mesh = meshesByLOD[lod];
            mesh.bind();
            VeilRenderSystem.drawInstanced(mesh, instanceCount);
            VertexBuffer.unbind();
        }
        poseStack.popPose();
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

        void updateVisibility(Frustum frustum) {
            int camChunkX = Math.floorDiv(Mth.floor(frustum.camX), CLOUD_CHUNK_SIZE),
                camChunkZ = Math.floorDiv(Mth.floor(frustum.camZ), CLOUD_CHUNK_SIZE);
            double camOffsetX = frustum.camX - camChunkX * CLOUD_CHUNK_SIZE,
                   camOffsetZ = frustum.camZ - camChunkZ * CLOUD_CHUNK_SIZE;
            double frustumCamOffsetX = camChunkX * CLOUD_CHUNK_SIZE,
                   frustumCamOffsetZ = camChunkZ * CLOUD_CHUNK_SIZE;
            double chunkCamOffsetX = camOffsetX / CLOUD_CHUNK_SIZE,
                   chunkCamOffsetZ = camOffsetZ / CLOUD_CHUNK_SIZE;
            visibleChunkOffsets.clear();

            for (int i = 0; i < chunkOffsets.size(); i++) {
                Vector2ic offset = chunkOffsets.get(i);
                float hDist = Math.max((float) (Mth.length(offset.x(), offset.y()) / lodMaxDistances[MAXIMUM_LOD]) * 16.0F, 1.0F);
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

            int lod = 0;
            for (int i = 0; i < visibleChunkOffsets.size(); i++) {
                Vector2ic offset = visibleChunkOffsets.get(i);
                double dist = Math.sqrt(sqrDistanceToChunk(chunkCamOffsetX,chunkCamOffsetZ,offset));
                while (lod <= MAXIMUM_LOD && dist > lodMaxDistances[lod]) {
                    visibleLodInstanceCounts[lod++] = i;
                }
            }
            while (lod <= MAXIMUM_LOD) visibleLodInstanceCounts[lod++] = visibleChunkOffsets.size();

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
