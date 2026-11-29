package meteordevelopment.meteorclient.utils.render.postprocess;

import meteordevelopment.meteorclient.renderer.GL;
import meteordevelopment.meteorclient.renderer.PostProcessRenderer;
import meteordevelopment.meteorclient.renderer.Shader;
import meteordevelopment.meteorclient.utils.misc.IrisCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;

import static meteordevelopment.meteorclient.MeteorClient.mc;
import static org.lwjgl.glfw.GLFW.glfwGetTime;
import static org.lwjgl.opengl.GL32C.*;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11C;

import java.nio.IntBuffer;
import java.util.LinkedHashMap;

public abstract class PostProcessShader {
    private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(4);

    public OutlineBufferSource vertexConsumerProvider;
    public RenderTarget framebuffer;
    protected Shader shader;
    private boolean captured;

    public void init(String frag) {
        // The delegate is never used by this pipeline: OutlineBufferSource writes the normal copy
        // of the entity next to the outline copy, and only the outline copy ends up in our target.
        // Pointing it at the game's shared buffer source leaks that normal copy into a buffer whose
        // flush point we do not control. Iris is the worst case: while the level renders it swaps
        // RenderBuffers#bufferSource for its own deferred source, so the captured vanilla buffer is
        // not flushed after the entity pass and is instead drained much later (e.g. while the first
        // person hand is drawn), which renders entity ghosts at the hand's transform.
        vertexConsumerProvider = new OutlineBufferSource(new DiscardingBufferSource());
        framebuffer = new TextureTarget(targetWidth(), targetHeight(), false, Minecraft.ON_OSX);
        shader = new Shader("post-process/base.vert", "post-process/" + frag + ".frag");
    }

    protected abstract boolean shouldDraw();
    public abstract boolean shouldDraw(Entity entity);

    protected void preDraw() {}
    protected void postDraw() {}

    protected abstract void setUniforms();

    /**
     * Iris renders a shadow map by replaying the level render. Writing our post-process geometry
     * into that pass corrupts the shadow map, so it is skipped. The regular shader pipeline is
     * fine to write into, which lets Chams/ESP keep working while a shader pack is active.
     */
    protected boolean canRender() {
        return !IrisCompat.isRenderingShadowPass();
    }

    /**
     * The render target the game actually renders into this frame. Resolution scaling mods replace
     * the main target with a smaller one, so it must not be assumed to match the window size.
     */
    private static int targetWidth() {
        RenderTarget main = mc.getMainRenderTarget();
        return main != null ? main.width : mc.getWindow().getWidth();
    }

    private static int targetHeight() {
        RenderTarget main = mc.getMainRenderTarget();
        return main != null ? main.height : mc.getWindow().getHeight();
    }

    /**
     * Keeps the offscreen framebuffer in lockstep with the target the level is rendered into.
     */
    private void syncFramebuffer() {
        if (framebuffer == null) return;

        int width = targetWidth();
        int height = targetHeight();
        if (framebuffer.width != width || framebuffer.height != height) {
            framebuffer.resize(width, height, Minecraft.ON_OSX);
        }
    }

    private void bindMainTarget() {
        mc.getMainRenderTarget().bindWrite(true);
    }

    public void beginRender() {
        captured = false;

        if (!canRender() || !shouldDraw()) return;

        syncFramebuffer();
        framebuffer.clear(Minecraft.ON_OSX);
        bindMainTarget();
    }

    /**
     * Flushes this pass' geometry into {@link #framebuffer} without drawing anything on screen.
     *
     * <p>The screen-space quad must not be drawn here: Iris renders the level into its own targets
     * and only composites them into the main target at the very end of the level render, so a quad
     * drawn during the level is overwritten by its final pass. {@link #drawEffect()} draws it once
     * the frame is complete.
     */
    public void captureSilhouette(Runnable draw) {
        if (!canRender() || !shouldDraw()) return;

        syncFramebuffer();

        // The game may be rendering into one of Iris' targets at this point, so restore whatever
        // was bound instead of assuming the main target.
        int previousFramebuffer = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        VIEWPORT.clear();
        GL11C.glGetIntegerv(GL_VIEWPORT, VIEWPORT);
        int viewportX = VIEWPORT.get(0);
        int viewportY = VIEWPORT.get(1);
        int viewportWidth = VIEWPORT.get(2);
        int viewportHeight = VIEWPORT.get(3);

        preDraw();
        draw.run();
        postDraw();

        GlStateManager._glBindFramebuffer(GL_FRAMEBUFFER, previousFramebuffer);
        GlStateManager._viewport(viewportX, viewportY, viewportWidth, viewportHeight);

        captured = true;
    }

    /**
     * Draws the screen-space effect over the finished frame. Must run after the level has been
     * composited into the main render target, otherwise Iris' final pass replaces it.
     */
    public void drawEffect() {
        if (!captured) return;
        captured = false;

        if (!canRender() || !shouldDraw()) return;

        bindMainTarget();

        GL.bindTexture(framebuffer.getColorTextureId(), 0);

        shader.bind();

        shader.set("u_Size", framebuffer.width, framebuffer.height);
        shader.set("u_Texture", 0);
        shader.set("u_Time", glfwGetTime());
        setUniforms();

        PostProcessRenderer.render();
    }

    /**
     * Captures the pass and draws it immediately. Only valid when the frame is already complete;
     * use {@link #captureSilhouette(Runnable)} plus {@link #drawEffect()} otherwise.
     */
    public void endRender(Runnable draw) {
        captureSilhouette(draw);
        drawEffect();
    }

    public void onResized(int width, int height) {
        if (framebuffer == null) return;
        syncFramebuffer();
    }

    /**
     * Sink for the normal copy that {@link OutlineBufferSource} writes for every non-outline
     * render type. Discarding it keeps the post-process pass self-contained: nothing is left in a
     * buffer that another part of the frame (or Iris) may flush with a different transform.
     */
    private static final class DiscardingBufferSource extends MultiBufferSource.BufferSource {
        private static final VertexConsumer DISCARD = new VertexConsumer() {
            @Override
            public VertexConsumer addVertex(float x, float y, float z) {
                return this;
            }

            @Override
            public VertexConsumer setColor(int red, int green, int blue, int alpha) {
                return this;
            }

            @Override
            public VertexConsumer setUv(float u, float v) {
                return this;
            }

            @Override
            public VertexConsumer setUv1(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setUv2(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setNormal(float x, float y, float z) {
                return this;
            }
        };

        private DiscardingBufferSource() {
            super(new ByteBufferBuilder(1536), new LinkedHashMap<>());
        }

        @Override
        public VertexConsumer getBuffer(RenderType renderType) {
            return DISCARD;
        }
    }
}
