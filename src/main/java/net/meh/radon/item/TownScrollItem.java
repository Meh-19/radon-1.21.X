package net.meh.radon.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.List;

/**
 * TownScroll — the soulbound anchor item for the town system.
 *
 * Stored data (via CUSTOM_DATA component):
 *   TownSet    : boolean — whether a town center has been placed
 *   TownCenterX/Y/Z : int — coordinates of the town center
 *   UseCount   : int — how many times the scroll has been used to relocate
 *   MaxUses    : int — maximum relocations allowed (default 2)
 *
 * Right-click       : set town center (first use), or show status (if set)
 * Sneak+right-click : pack up town (increments use count, clears center)
 *
 * Death protection is handled externally by the soulbound cache in Radon.java.
 */
public class TownScrollItem extends Item {

    // ── NBT keys ──────────────────────────────────────────────────────────
    private static final String KEY_TOWN_SET = "TownSet";
    private static final String KEY_TOWN_X   = "TownCenterX";
    private static final String KEY_TOWN_Y   = "TownCenterY";
    private static final String KEY_TOWN_Z   = "TownCenterZ";
    private static final String KEY_USE_COUNT = "UseCount";
    private static final String KEY_MAX_USES  = "MaxUses";

    public static final int DEFAULT_MAX_USES = 2;

    public TownScrollItem(Settings settings) {
        super(settings);
    }

    // ── Right-click ───────────────────────────────────────────────────────

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient) return TypedActionResult.pass(stack);

        NbtCompound data = readData(stack);

        // Sneak + use → pack up (if a town is already set and uses remain)
        if (user.isSneaking() && data.getBoolean(KEY_TOWN_SET)) {
            int used    = data.getInt(KEY_USE_COUNT);
            int maxUses = data.contains(KEY_MAX_USES) ? data.getInt(KEY_MAX_USES) : DEFAULT_MAX_USES;

            if (used >= maxUses) {
                user.sendMessage(
                        Text.literal("No relocation charges remaining.").formatted(Formatting.RED),
                        true);
                return TypedActionResult.fail(stack);
            }

            // Increment use count and clear town center
            data.putInt(KEY_USE_COUNT, used + 1);
            data.remove(KEY_TOWN_SET);
            data.remove(KEY_TOWN_X);
            data.remove(KEY_TOWN_Y);
            data.remove(KEY_TOWN_Z);
            writeData(stack, data);

            user.sendMessage(
                    Text.literal("Town packed up.  (" + (used + 1) + "/" + maxUses + " relocations used)")
                            .formatted(Formatting.YELLOW),
                    true);
            // TODO: notify DailySpawnManager to despawn bound NPCs
            return TypedActionResult.success(stack);
        }

        // No town set yet → establish town center at player's feet
        if (!data.getBoolean(KEY_TOWN_SET)) {
            BlockPos pos = user.getBlockPos();
            data.putBoolean(KEY_TOWN_SET, true);
            data.putInt(KEY_TOWN_X, pos.getX());
            data.putInt(KEY_TOWN_Y, pos.getY());
            data.putInt(KEY_TOWN_Z, pos.getZ());
            if (!data.contains(KEY_MAX_USES)) data.putInt(KEY_MAX_USES, DEFAULT_MAX_USES);
            writeData(stack, data);

            user.sendMessage(
                    Text.literal("Town center set at " + formatPos(pos) + ".")
                            .formatted(Formatting.GREEN),
                    true);
            // TODO: notify DailySpawnManager to bind any existing NPCs to this center
            return TypedActionResult.success(stack);
        }

        // Town is set → show status on the action bar
        BlockPos center = getTownCenter(stack);
        int used    = data.getInt(KEY_USE_COUNT);
        int maxUses = data.contains(KEY_MAX_USES) ? data.getInt(KEY_MAX_USES) : DEFAULT_MAX_USES;
        user.sendMessage(
                Text.literal("Town: " + formatPos(center)
                        + "  |  Relocations: " + used + "/" + maxUses
                        + "  |  Sneak+use to pack up")
                        .formatted(Formatting.YELLOW),
                true);
        return TypedActionResult.pass(stack);
    }

    // ── Tooltip ───────────────────────────────────────────────────────────

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context,
                              List<Text> tooltip, TooltipType type) {
        NbtCompound data = readData(stack);
        if (data.getBoolean(KEY_TOWN_SET)) {
            BlockPos center = new BlockPos(
                    data.getInt(KEY_TOWN_X),
                    data.getInt(KEY_TOWN_Y),
                    data.getInt(KEY_TOWN_Z));
            int used    = data.getInt(KEY_USE_COUNT);
            int maxUses = data.contains(KEY_MAX_USES) ? data.getInt(KEY_MAX_USES) : DEFAULT_MAX_USES;
            tooltip.add(Text.literal("Town: " + formatPos(center)).formatted(Formatting.YELLOW));
            tooltip.add(Text.literal("Relocations: " + used + "/" + maxUses).formatted(Formatting.GRAY));
        } else {
            tooltip.add(Text.literal("Right-click to set your town center").formatted(Formatting.GRAY));
            tooltip.add(Text.literal("Sneak+right-click to pack up").formatted(Formatting.DARK_GRAY));
        }
        tooltip.add(Text.literal("Soulbound").formatted(Formatting.AQUA));
    }

    // ── Public API (for DailySpawnManager and NPC systems) ───────────────

    /** Returns the stored town center, or null if one has not been placed. */
    public static BlockPos getTownCenter(ItemStack stack) {
        NbtCompound data = readData(stack);
        if (!data.getBoolean(KEY_TOWN_SET)) return null;
        return new BlockPos(data.getInt(KEY_TOWN_X), data.getInt(KEY_TOWN_Y), data.getInt(KEY_TOWN_Z));
    }

    public static boolean hasTownSet(ItemStack stack) {
        return readData(stack).getBoolean(KEY_TOWN_SET);
    }

    public static int getUseCount(ItemStack stack) {
        return readData(stack).getInt(KEY_USE_COUNT);
    }

    public static int getMaxUses(ItemStack stack) {
        NbtCompound data = readData(stack);
        return data.contains(KEY_MAX_USES) ? data.getInt(KEY_MAX_USES) : DEFAULT_MAX_USES;
    }

    public static boolean canRelocate(ItemStack stack) {
        return getUseCount(stack) < getMaxUses(stack);
    }

    // ── Component helpers ─────────────────────────────────────────────────

    private static NbtCompound readData(ItemStack stack) {
        NbtComponent comp = stack.get(DataComponentTypes.CUSTOM_DATA);
        return comp != null ? comp.copyNbt() : new NbtCompound();
    }

    private static void writeData(ItemStack stack, NbtCompound nbt) {
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
    }

    // ── Utility ───────────────────────────────────────────────────────────

    private static String formatPos(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}
