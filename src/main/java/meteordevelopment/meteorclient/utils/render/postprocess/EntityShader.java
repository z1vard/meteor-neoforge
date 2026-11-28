package meteordevelopment.meteorclient.utils.render.postprocess;

import meteordevelopment.meteorclient.mixin.WorldRendererAccessor;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.OutlineBufferSource;

import static meteordevelopment.meteorclient.MeteorClient.mc;

import com.mojang.blaze3d.pipeline.RenderTarget;

public abstract class EntityShader extends PostProcessShader {
    private RenderTarget prevBuffer;

    @Override
    protected void preDraw() {
        LevelRenderer worldRenderer = mc.levelRenderer;
        WorldRendererAccessor wra = (WorldRendererAccessor) worldRenderer;
        prevBuffer = worldRenderer.entityTarget();
        wra.setEntityOutlinesFramebuffer(framebuffer);
    }

    @Override
    protected void postDraw() {
        if (prevBuffer == null) return;

        LevelRenderer worldRenderer = mc.levelRenderer;
        WorldRendererAccessor wra = (WorldRendererAccessor) worldRenderer;
        wra.setEntityOutlinesFramebuffer(prevBuffer);
        prevBuffer = null;
    }

    public void endRender() {
        endRender(() -> ((OutlineBufferSource) vertexConsumerProvider).endOutlineBatch());
    }
}
