package vidamobs.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

    @Inject(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At("TAIL")
    )
    private void vidamobs$dibujarVida(LivingEntity entity, float yaw, float partialTick,
                                      PoseStack poseStack, MultiBufferSource buffer, int light,
                                      CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player || entity instanceof ArmorStand) return;
        if (entity.isInvisibleTo(mc.player) || entity.isDeadOrDying()) return;
        if (mc.getEntityRenderDispatcher().distanceToSqr(entity) > 4096.0D) return;

        int actual = (int) Math.ceil(entity.getHealth());
        int maxima = (int) Math.ceil(entity.getMaxHealth());
        String texto = actual + "|" + maxima;

        float porcentaje = maxima > 0 ? (float) actual / (float) maxima : 0f;
        int color = porcentaje > 0.5f ? 0x55FF55 : (porcentaje > 0.25f ? 0xFFFF55 : 0xFF5555);

        float altura = entity.getBbHeight() + 0.5F + (entity.hasCustomName() ? 0.3F : 0.0F);

        poseStack.pushPose();
        poseStack.translate(0.0F, altura, 0.0F);
        poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(-0.025F, -0.025F, 0.025F);

        Matrix4f matriz = poseStack.last().pose();
        Font fuente = mc.font;
        float x = -fuente.width(texto) / 2.0F;
        int fondo = (int) (mc.options.getBackgroundOpacity(0.25F) * 255.0F) << 24;

        fuente.drawInBatch(texto, x, 0.0F, color, false, matriz, buffer,
            Font.DisplayMode.SEE_THROUGH, fondo, light);
        fuente.drawInBatch(texto, x, 0.0F, color, false, matriz, buffer,
            Font.DisplayMode.NORMAL, 0, light);

        poseStack.popPose();
    }
}
