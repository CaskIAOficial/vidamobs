package vidamobs;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VidaMobsRender {
    private static final Logger LOG = LoggerFactory.getLogger("vidamobs");
    private static final long TICKS_VISIBLE = 200L; // 10 segundos
    private static final double RANGO_MIRADA = 10.0D;
    private static final double RANGO_DIBUJO_SQR = 10.0D * 10.0D;

    private static final Map<Integer, Float> ultimaVida = new HashMap<>();
    private static final Map<Integer, Long> ultimoDano = new HashMap<>();
    private static int mirado = -1;
    private static boolean errorAvisado = false;

    private VidaMobsRender() {}

    /** Cada tick de cliente: detecta daño, fuego y a qué mob mira el jugador. */
    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            ultimaVida.clear();
            ultimoDano.clear();
            mirado = -1;
            return;
        }
        long ahora = mc.level.getGameTime();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity le) || e == mc.player) continue;
            int id = le.getId();
            float vida = le.getHealth();
            Float antes = ultimaVida.put(id, vida);
            boolean dano = (antes != null && vida < antes) || le.hurtTime > 0 || le.isOnFire();
            if (dano) ultimoDano.put(id, ahora);
        }
        // limpiar entradas viejas
        Iterator<Map.Entry<Integer, Long>> it = ultimoDano.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Long> en = it.next();
            if (ahora - en.getValue() > TICKS_VISIBLE + 100 || mc.level.getEntity(en.getKey()) == null) {
                it.remove();
                ultimaVida.remove(en.getKey());
            }
        }
        mirado = buscarMirado(mc);
    }

    private static int buscarMirado(Minecraft mc) {
        Player p = mc.player;
        Vec3 ojo = p.getEyePosition(1.0F);
        Vec3 dir = p.getViewVector(1.0F);
        Vec3 fin = ojo.add(dir.scale(RANGO_MIRADA));
        HitResult bloque = mc.level.clip(new ClipContext(ojo, fin, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double maxSqr = RANGO_MIRADA * RANGO_MIRADA;
        if (bloque.getType() != HitResult.Type.MISS) maxSqr = bloque.getLocation().distanceToSqr(ojo);
        AABB caja = p.getBoundingBox().expandTowards(dir.scale(RANGO_MIRADA)).inflate(1.0D);
        EntityHitResult r = ProjectileUtil.getEntityHitResult(p, ojo, fin, caja,
            e -> e instanceof LivingEntity && !e.isSpectator() && e != p, maxSqr);
        return r == null ? -1 : r.getEntity().getId();
    }

    private static boolean debeMostrar(Minecraft mc, LivingEntity e) {
        // Solo mobs a 10 bloques o menos del jugador (distancia 3D).
        if (e.distanceToSqr(mc.player) > RANGO_DIBUJO_SQR) return false;
        if (e.getId() == mirado) return true;
        Long t = ultimoDano.get(e.getId());
        return t != null && mc.level.getGameTime() - t <= TICKS_VISIBLE;
    }

    /** Se llama al final del renderizado del mundo, por encima de fuego y particulas. */
    public static void dibujarTodo(PoseStack poseStack, Vec3 camara, float parcial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        try {
            MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof LivingEntity le) || e == mc.player || e instanceof ArmorStand) continue;
                if (le.isInvisibleTo(mc.player) || le.isDeadOrDying()) continue;
                if (!debeMostrar(mc, le)) continue;
                double x = Mth.lerp(parcial, le.xo, le.getX());
                double y = Mth.lerp(parcial, le.yo, le.getY());
                double z = Mth.lerp(parcial, le.zo, le.getZ());
                double dx = x - camara.x, dy = y - camara.y, dz = z - camara.z;
                                dibujar(mc, le, poseStack, buffer, dx, dy, dz);
            }
            buffer.endBatch();
        } catch (Throwable t) {
            if (!errorAvisado) {
                errorAvisado = true;
                LOG.error("[VidaMobs] Error al dibujar la vida", t);
            }
        }
    }

    private static void dibujar(Minecraft mc, LivingEntity entity, PoseStack poseStack,
                                MultiBufferSource buffer, double dx, double dy, double dz) {
        int actual = (int) Math.ceil(entity.getHealth());
        int maxima = (int) Math.ceil(entity.getMaxHealth());
        String texto = actual + "|" + maxima;

        float porcentaje = maxima > 0 ? (float) actual / (float) maxima : 0f;
        int color = porcentaje > 0.5f ? 0xFF55FF55 : (porcentaje > 0.25f ? 0xFFFFFF55 : 0xFFFF5555);

        float altura = entity.getBbHeight() + 0.5F + (entity.hasCustomName() ? 0.3F : 0.0F);

        poseStack.pushPose();
        poseStack.translate(dx, dy + altura, dz);
        poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(0.025F, -0.025F, 0.025F);

        Matrix4f matriz = poseStack.last().pose();
        Font fuente = mc.font;
        float x = -fuente.width(texto) / 2.0F;
        int fondo = (int) (mc.options.getBackgroundOpacity(0.25F) * 255.0F) << 24;
        int luz = 0xF000F0;

        // SEE_THROUGH ignora la profundidad: se ve siempre, por encima de fuego, particulas y bloques.
        fuente.drawInBatch(texto, x, 0.0F, color, false, matriz, buffer,
            Font.DisplayMode.SEE_THROUGH, fondo, luz);
        fuente.drawInBatch(texto, x, 0.0F, color, false, matriz, buffer,
            Font.DisplayMode.NORMAL, 0, luz);

        poseStack.popPose();
    }
}
