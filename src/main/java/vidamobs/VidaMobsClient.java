package vidamobs;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class VidaMobsClient implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("vidamobs");

    @Override
    public void onInitializeClient() {
        LOG.info("[VidaMobs] Mod cargado (el dibujado va por mixin en LivingEntityRenderer)");
    }
}
