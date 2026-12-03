package vidamobs;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class VidaMobsClient implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("vidamobs");
    private static final int LUZ_MAXIMA = 0xF000F0;

    private boolean avisado = false;
    private boolean errorAvisado = false;

    @Override
    public void onInitializeClient() {
        LOG.info("[VidaMobs] Mod cargado, registrando el dibujado de vida");
        WorldRenderEvents.AFTER_ENTITIES.register(this::dibujarTodos);
    }

    private void dibujarTodos(WorldRenderContext ctx) {
        try {
            Minecraft mc = Minecraft.getInstance();
            ClientLevel nivel = ctx.world();
            PoseStack poseStack = ctx.matrixStack();
            MultiBufferSource buffer = ctx.consumers();
            if (mc.player == null || nivel == null || poseStack == null || buffer == null) return;

            Camera camara = ctx.camera();
            Vec3 camPos = camara.getPosition();
            float parcial = camara.getPartialTickTime();

            for (Entity e : nivel.entitiesForRendering()) {
                if (!(e instanceof LivingEntity vivo)) continue;
                if (vivo == mc.player || vivo instanceof ArmorStand) continue;
                if (vivo.isInvisibleTo(mc.player) || vivo.isDeadOrDying()) continue;
                if (vivo.distanceToSqr(camPos) > 4096.0D) continue;

                if (!avisado) {
                    avisado = true;
                    LOG.info("[VidaMobs] Dibujando vida por primera vez (mob: {})", vivo.getType());
                }
                dibujarUno(mc, camara, camPos, parcial, poseStack, buffer, vivo);
            }

            if (buffer instanceof MultiBufferSource.BufferSource bs) {
                bs.endBatch();
            }
        } catch (Throwable t) {
            if (!errorAvisado) {
                errorAvisado = true;
                LOG.error("[VidaMobs] Error al dibujar la vida", t);
            }
        }
    }

    private void dibujarUno(Minecraft mc, Camera camara, Vec3 camPos, float parcial,
                            PoseStack poseStack, MultiBufferSource buffer, LivingEntity vivo) {
        int actual = (int) Math.ceil(vivo.getHealth());
        int maxima = (int) Math.ceil(vivo.getMaxHealth());
        String texto = actual + "|" + maxima;

        float porcentaje = maxima > 0 ? (float) actual / (float) maxima : 0f;
        int color = porcentaje > 0.5f ? 0x55FF55 : (porcentaje > 0.25f ? 0xFFFF55 : 0xFF5555);

        double x = Mth.lerp(parcial, vivo.xOld, vivo.getX()) - camPos.x;
        double y = Mth.lerp(parcial, vivo.yOld, vivo.getY()) - camPos.y;
        double z = Mth.lerp(parcial, vivo.zOld, vivo.getZ()) - camPos.z;
        float altura = vivo.getBbHeight() + 0.5F + (vivo.hasCustomName() ? 0.3F : 0.0F);

        poseStack.pushPose();
        poseStack.translate(x, y + altura, z);
        poseStack.mulPose(camara.rotation());
        poseStack.scale(-0.025F, -0.025F, 0.025F);

        Matrix4f matriz = poseStack.last().pose();
        Font fuente = mc.font;
        float tx = -fuente.width(texto) / 2.0F;
        int fondo = (int) (mc.options.getBackgroundOpacity(0.25F) * 255.0F) << 24;

        fuente.drawInBatch(texto, tx, 0.0F, color, false, matriz, buffer,
            Font.DisplayMode.SEE_THROUGH, fondo, LUZ_MAXIMA);
        fuente.drawInBatch(texto, tx, 0.0F, color, false, matriz, buffer,
            Font.DisplayMode.NORMAL, 0, LUZ_MAXIMA);

        poseStack.popPose();
    }
}
