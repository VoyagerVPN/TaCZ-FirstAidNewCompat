package ru.ranazy.tacz_firstaid_new_compat.compat.firstaid;

import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import ichttt.mods.firstaid.common.damagesystem.PlayerDamageModel;
import ichttt.mods.firstaid.common.util.CommonUtils;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Utility for converting world-space hit vectors to player-local coordinate space.
 * Handles player rotation and posture (standing/crawling).
 */
public class CoordinateTransform {

    /**
     * Converts a world-space hit position to player-local coordinates.
     * @param worldHit The hit position in world coordinates
     * @param player The player being hit
     * @return The hit position in local (player-relative) coordinates
     */
    public static Vec3 worldToLocal(Vec3 worldHit, Player player) {
        // Step 1: Translate to player-relative coordinates
        Vec3 relative = worldHit.subtract(player.position());

        // Step 2: Rotate by inverse player yaw to align with local axes
        PlayerDamageModel downed = getDownedModel(player);
        float yaw = -(downed != null || isCrawling(player) ? player.yBodyRot : player.getYRot()) * Mth.DEG_TO_RAD;
        float cos = Mth.cos(yaw);
        float sin = Mth.sin(yaw);

        double localX = relative.x * cos - relative.z * sin;
        double localZ = relative.x * sin + relative.z * cos;

        if (downed != null) {
            float progress = downed.getCollapseAnimationProgress();
            return new Vec3(localX, relative.y, localZ).xRot(progress * Mth.HALF_PI)
                    .add(0, 0.15 * progress, 0.20 * progress);
        }

        // Step 3: Apply crawl rotation if player is prone
        if (isCrawling(player)) {
            Vec3 upright = new Vec3(localX, relative.y, localZ).xRot(crawlAngle(player));
            return player.isVisuallySwimming() ? upright.add(0, 1, 0.3) : upright;
        } else {
            return new Vec3(localX, relative.y, localZ);
        }
    }

    /**
     * Checks if the player is in a crawling/prone state.
     * @param player The player to check
     * @return True if crawling
     */
    private static boolean isCrawling(Player player) {
        return !player.isPassenger() && player.getSwimAmount(1) > 0;
    }

    @Nullable
    private static PlayerDamageModel getDownedModel(Player player) {
        // New не применяет лежачий рендер к пассажиру; одна Pose не определяет потерю сознания.
        if (!player.isPassenger() && CommonUtils.getExistingDamageModel(player) instanceof PlayerDamageModel model
                && model.isUnconscious()) {
            return model;
        }
        return null;
    }

    /**
     * Rotates the local coordinates 90 degrees around the X-axis for crawling players.
     * This transforms "up" (Y) into "forward" (Z) and vice versa.
     * @param local The local coordinates for a standing player
     * @return The adjusted local coordinates for a crawling player
     */
    private static float crawlAngle(Player player) {
        // Vanilla PlayerRenderer задаёт ту же позу для люка и TaCZ crawl.
        return player.getSwimAmount(1) * (90 + (player.isInWater() ? player.getXRot() : 0)) * Mth.DEG_TO_RAD;
    }

    /**
     * Gets the center position of a bodypart in world coordinates.
     * @param player The player
     * @param part The bodypart
     * @return World position of the bodypart center
     */
    public static Vec3 getPartWorldPosition(Player player, EnumPlayerPart part) {
        Vec3 localCenter = BodypartHitbox.getPartCenter(part);
        return localToWorld(localCenter, player);
    }

    /**
     * Converts local coordinates back to world space.
     * @param local Local coordinates
     * @param player The player
     * @return World coordinates
     */
    public static Vec3 localToWorld(Vec3 local, Player player) {
        // Reverse crawl rotation if needed
        Vec3 adjusted;
        PlayerDamageModel downed = getDownedModel(player);
        if (downed != null) {
            // Поворот и смещение PlayerRendererMixin в New 1.3.1, в осях наших стоячих хитбоксов.
            float progress = downed.getCollapseAnimationProgress();
            adjusted = local.add(0, -0.15 * progress, -0.20 * progress).xRot(-progress * Mth.HALF_PI);
        } else if (isCrawling(player)) {
            adjusted = (player.isVisuallySwimming() ? local.add(0, -1, -0.3) : local).xRot(-crawlAngle(player));
        } else {
            adjusted = local;
        }

        // Rotate by player yaw
        float yaw = (downed != null || isCrawling(player) ? player.yBodyRot : player.getYRot()) * Mth.DEG_TO_RAD;
        float cos = Mth.cos(yaw);
        float sin = Mth.sin(yaw);

        double worldX = adjusted.x * cos - adjusted.z * sin;
        double worldZ = adjusted.x * sin + adjusted.z * cos;

        // Translate to world position
        return player.position().add(worldX, adjusted.y, worldZ);
    }
}
