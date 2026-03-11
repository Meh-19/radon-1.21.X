package net.meh.radon;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.meh.radon.item.ModItems;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class Radon implements ModInitializer {
    public static final String MOD_ID = "radon";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /**
     * Soulbound cache: stores the TownScroll pulled from a dying player's
     * inventory so it can be restored on respawn without dropping into the world.
     */
    private static final Map<UUID, ItemStack> soulboundCache = new HashMap<>();

    @Override
    public void onInitialize() {
        ModItems.register();
        registerSoulboundProtection();
    }

    // ── Soulbound (TownScroll survives death) ─────────────────────────────

    private static void registerSoulboundProtection() {
        // Step 1: before death drops are processed, yank the TownScroll out of
        // inventory so it is never included in the death loot.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, damageSource, damageAmount) -> {
            if (entity instanceof ServerPlayerEntity player) {
                PlayerInventory inv = player.getInventory();
                for (int i = 0; i < inv.size(); i++) {
                    ItemStack stack = inv.getStack(i);
                    if (stack.isOf(ModItems.TOWN_SCROLL)) {
                        soulboundCache.put(player.getUuid(), stack.copy());
                        inv.setStack(i, ItemStack.EMPTY);
                        break;
                    }
                }
            }
            return true; // always allow the death to proceed
        });

        // Step 2: after the player respawns, hand the scroll back.
        ServerPlayerEvents.COPY_FROM.register((newPlayer, oldPlayer, alive) -> {
            if (alive) return; // dimension teleport — not a death
            ItemStack saved = soulboundCache.remove(oldPlayer.getUuid());
            if (saved != null && !saved.isEmpty()) {
                newPlayer.getInventory().insertStack(saved);
            }
        });
    }
}
