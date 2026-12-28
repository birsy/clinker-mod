package birsy.clinker.client.render.world.cloud;

import birsy.clinker.client.render.ClinkerFramebuffers;
import birsy.clinker.client.render.ClinkerShaders;
import birsy.clinker.client.render.world.OthershoreStormRenderHelper;
import birsy.clinker.common.world.level.weather.ClientOthershoreWeatherSystem;
import birsy.clinker.common.world.level.weather.OthershoreWeatherSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.framebuffer.AdvancedFbo;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import foundry.veil.impl.client.render.shader.VeilVanillaShaders;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.GlStateBackup;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL11C;

import java.util.List;

public class OthershoreCloudRenderer {
    final List<CloudRendererHolder> cloudRenderers;

    VertexBuffer billboardVbo;
    boolean initialized = false;
    int lastRenderRadius = 0;

    double windOffset, prevWindOffset;

    public OthershoreCloudRenderer() {
        this.cloudRenderers = List.of(
                new CloudRendererHolder(new StormFrontCloudRenderer()),
                //new CloudRendererHolder(new BetterChunkedCloudLayerRenderer())
                new CloudRendererHolder(new ChunkedUpperLayerCloudRenderer())
        );
    }

    void initialize() {
        // create the billboard vbo
        if (billboardVbo != null) billboardVbo.close();
        billboardVbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
        billboardVbo.bind();
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder bufferBuilder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bufferBuilder.addVertex(0, 0, 0).setUv(-1, -1);
        bufferBuilder.addVertex(0, 0, 0).setUv( 1, -1);
        bufferBuilder.addVertex(0, 0, 0).setUv( 1,  1);
        bufferBuilder.addVertex(0, 0, 0).setUv(-1,  1);
        MeshData meshData = bufferBuilder.buildOrThrow();
        billboardVbo.upload(meshData);
        VertexBuffer.unbind();

        // initialize the renderers
        this.lastRenderRadius = getRenderRadius();
        for (CloudRendererHolder holder : cloudRenderers)
            holder.renderer.initialize(this.lastRenderRadius);
        this.initialized = true;
    }

    void rebuild(int renderRadius) {
        for (CloudRendererHolder holder : cloudRenderers)
            holder.renderer.rebuild(renderRadius);
    }

    public void free() {
        for (CloudRendererHolder holder : cloudRenderers)
            holder.renderer.free();
        if (this.billboardVbo != null) this.billboardVbo.close();
    }

    public void render(ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY, double camZ, Matrix4f projectionMatrix, Vector3fc skyColor) {
        Minecraft.getInstance().getProfiler().push("clinker.draw_clouds");
        if (!initialized) initialize();
        int renderRadius = getRenderRadius();
        if (renderRadius != lastRenderRadius) {
            lastRenderRadius = renderRadius;
            rebuild(renderRadius);
        }

        GlStateBackup backup = new GlStateBackup();
        RenderSystem.backupGlState(backup);

        AdvancedFbo mainFbo = AdvancedFbo.getMainFramebuffer();
        AdvancedFbo cloudFbo = VeilRenderSystem.renderer().getFramebufferManager().getFramebuffer(ClinkerFramebuffers.CLOUDS);
        cloudFbo.bind(true);
        RenderSystem.clearStencil(0x00);
        cloudFbo.clear(skyColor.x(), skyColor.y(), skyColor.z(), 0.0F, GL11C.GL_COLOR_BUFFER_BIT | GL11C.GL_DEPTH_BUFFER_BIT | GL11C.GL_STENCIL_BUFFER_BIT);

        // copy depth from main framebuffer
        ShaderProgram depthBlitShader = VeilRenderSystem.setShader(ClinkerShaders.VEIL_BLIT_DEPTH);
        depthBlitShader.bind();
        depthBlitShader.setDefaultUniforms(VertexFormat.Mode.TRIANGLE_STRIP);
        depthBlitShader.setTexture("DiffuseDepthSampler", GL11C.GL_TEXTURE_2D, mainFbo.getDepthTextureAttachment().getId());
        depthBlitShader.bindSamplers(0);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        VeilRenderSystem.drawScreenQuad();
        ShaderProgram.unbind();

        CloudHoleTracker tracker = CloudHoleTracker.getInstance();
        if (tracker != null) {
            tracker.updateFrame(partialTick);
            tracker.bind();
        }

        // cloud drawing process
        cloudFbo.bind(true);

        Frustum cameraFrustum = Minecraft.getInstance().levelRenderer.getFrustum();
        for (CloudRendererHolder holder : cloudRenderers)
            holder.shouldRender = cameraFrustum.isVisible(holder.renderer.getRenderBounds(this, camX, camY, camZ, partialTick));

        for (CloudRendererHolder holder : cloudRenderers)
            if (holder.shouldRender) holder.renderer.preRender(this, level, ticks, partialTick, poseStack, camX, camY, camZ, projectionMatrix, skyColor);

        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE
        );

        GL11.glEnable(GL11C.GL_STENCIL_TEST);
        RenderSystem.stencilMask(1);
        RenderSystem.stencilFunc(GL11C.GL_ALWAYS, 1, 0xFF); // always pass stencil test
        RenderSystem.stencilOp(GL11C.GL_KEEP, GL11C.GL_KEEP, GL11C.GL_REPLACE);
        for (CloudRendererHolder holder : cloudRenderers)
            if (holder.shouldRender) holder.renderer.render(this, level, ticks, partialTick, poseStack, camX, camY, camZ, projectionMatrix, skyColor);

        RenderSystem.stencilOp(GL11C.GL_KEEP, GL11C.GL_KEEP, GL11C.GL_KEEP);
        for (CloudRendererHolder holder : cloudRenderers)
            if (holder.shouldRender) holder.renderer.postRender(this, level, ticks, partialTick, poseStack, camX, camY, camZ, projectionMatrix, skyColor);

        AdvancedFbo.unbind();

        RenderSystem.stencilMask(0xFF);
        GL11.glDisable(GL11C.GL_STENCIL_TEST);

        composite();

        RenderSystem.restoreGlState(backup);
        Minecraft.getInstance().getProfiler().pop();
    }

    void composite() {
        AdvancedFbo cloudCompositeFbo = VeilRenderSystem.renderer().getFramebufferManager().getFramebuffer(ClinkerFramebuffers.CLOUDS_COMPOSITE);
        cloudCompositeFbo.bind(true);

        ShaderProgram compositeShader = VeilRenderSystem.setShader(ClinkerShaders.CLOUD_COMPOSITE);
        compositeShader.bind();
        compositeShader.bindSamplers(0);
        compositeShader.setDefaultUniforms(VertexFormat.Mode.TRIANGLE_STRIP);
        VeilRenderSystem.drawScreenQuad();

        AdvancedFbo.unbind();
        ShaderProgram.unbind();
        // copy it into the main framebuffer
        AdvancedFbo mainFbo = AdvancedFbo.getMainFramebuffer();
        mainFbo.bind(true);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11C.GL_ALWAYS);

        ShaderProgram blitShader = VeilRenderSystem.setShader(ClinkerShaders.BLIT_DEPTH_COLOR);
        blitShader.bind();
        blitShader.setDefaultUniforms(VertexFormat.Mode.TRIANGLE_STRIP);
        blitShader.setTexture("DiffuseSampler", GL11C.GL_TEXTURE_2D, cloudCompositeFbo.getColorTextureAttachment(0).getId());
        blitShader.setTexture("DiffuseDepthSampler", GL11C.GL_TEXTURE_2D, cloudCompositeFbo.getDepthTextureAttachment().getId());
        blitShader.bindSamplers(0);
        VeilRenderSystem.drawScreenQuad();
        ShaderProgram.unbind();

        RenderSystem.depthFunc(GL11C.GL_LEQUAL);
    }

    public VertexBuffer getBillboardVbo() { return billboardVbo; }

    private static int getRenderRadius() {
        return Minecraft.getInstance().options.renderDistance().get() * 16 + 8;
    }

    public void tick() {
        windOffset = 0;
        prevWindOffset = windOffset;

        OthershoreWeatherSystem weatherSystem = ClientOthershoreWeatherSystem.get();
        if (weatherSystem == null) return;
        float stormIntensity = OthershoreStormRenderHelper.getStormIntensity(
                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().y(),
                weatherSystem,
                1.0F
        );
        windOffset += stormIntensity;
    }

    public double getWindOffset(float partialTicks) {
        return Mth.lerp(partialTicks, prevWindOffset, windOffset);
    }

    private static class CloudRendererHolder {
        final BillboardCloudRenderer renderer;
        boolean shouldRender = false;
        private CloudRendererHolder(BillboardCloudRenderer renderer) { this.renderer = renderer; }
    }
}
