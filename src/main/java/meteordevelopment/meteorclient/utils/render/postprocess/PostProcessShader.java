package meteordevelopment.meteorclient.utils.render.postprocess;

import meteordevelopment.meteorclient.renderer.GL;
import meteordevelopment.meteorclient.renderer.PostProcessRenderer;
import meteordevelopment.meteorclient.renderer.Shader;
import meteordevelopment.meteorclient.utils.misc.IrisCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.world.entity.Entity;

import static meteordevelopment.meteorclient.MeteorClient.mc;
import static org.lwjgl.glfw.GLFW.glfwGetTime;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;

public abstract class PostProcessShader {
    public OutlineBufferSource vertexConsumerProvider;
    public RenderTarget framebuffer;
    protected Shader shader;

    public void init(String frag) {
        vertexConsumerProvider = new OutlineBufferSource(mc.renderBuffers().bufferSource());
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
        if (!canRender() || !shouldDraw()) return;

        syncFramebuffer();
        framebuffer.clear(Minecraft.ON_OSX);
        bindMainTarget();
    }

    public void endRender(Runnable draw) {
        if (!canRender() || !shouldDraw()) return;

        syncFramebuffer();

        preDraw();
        draw.run();
        postDraw();

        bindMainTarget();

        GL.bindTexture(framebuffer.getColorTextureId(), 0);

        shader.bind();

        shader.set("u_Size", framebuffer.width, framebuffer.height);
        shader.set("u_Texture", 0);
        shader.set("u_Time", glfwGetTime());
        setUniforms();

        PostProcessRenderer.render();
    }

    public void onResized(int width, int height) {
        if (framebuffer == null) return;
        syncFramebuffer();
    }
}
