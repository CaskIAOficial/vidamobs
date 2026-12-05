package vidamobs;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class VidaMobsClient implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("vidamobs");

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(VidaMobsRender::tick);
        WorldRenderEvents.LAST.register(ctx -> VidaMobsRender.dibujarTodo(
            ctx.matrixStack(), ctx.camera().getPosition(),
            ctx.tickCounter().getGameTimeDeltaPartialTick(false)));
        LOG.info("[VidaMobs] Mod cargado (vida al recibir daño, al mirar o al golpear; 10 s)");
    }
}
