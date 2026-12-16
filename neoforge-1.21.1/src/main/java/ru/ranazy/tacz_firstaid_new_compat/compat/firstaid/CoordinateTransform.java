package ru.ranazy.tacz_firstaid_new_compat.compat.firstaid;

import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import ichttt.mods.firstaid.common.damagesystem.PlayerDamageModel;
import ichttt.mods.firstaid.common.util.CommonUtils;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public class CoordinateTransform {

    public static Vec3 worldToLocal(Vec3 worldHit, Player player) {
        Vec3 relative = worldHit.subtract(player.position());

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

        if (isCrawling(player)) {
            Vec3 upright = new Vec3(localX, relative.y, localZ).xRot(crawlAngle(player));
            return player.isVisuallySwimming() ? upright.add(0, 1, 0.3) : upright;
        }
        return new Vec3(localX, relative.y, localZ);
    }

    private static boolean isCrawling(Player player) {
        return !player.isPassenger() && player.getSwimAmount(1) > 0;
    }

    @Nullable
    private static PlayerDamageModel getDownedModel(Player player) {
        if (!player.isPassenger() && CommonUtils.getExistingDamageModel(player) instanceof PlayerDamageModel model
                && model.isUnconscious()) {
            return model;
        }
        return null;
    }

    private static float crawlAngle(Player player) {
        return player.getSwimAmount(1) * (90 + (player.isInWater() ? player.getXRot() : 0)) * Mth.DEG_TO_RAD;
    }

    public static Vec3 getPartWorldPosition(Player player, EnumPlayerPart part) {
        Vec3 localCenter = BodypartHitbox.getPartCenter(part);
        return localToWorld(localCenter, player);
    }

    public static Vec3 localToWorld(Vec3 local, Player player) {
        Vec3 adjusted;
        PlayerDamageModel downed = getDownedModel(player);
        if (downed != null) {
            float progress = downed.getCollapseAnimationProgress();
            adjusted = local.add(0, -0.15 * progress, -0.20 * progress).xRot(-progress * Mth.HALF_PI);
        } else if (isCrawling(player)) {
            adjusted = (player.isVisuallySwimming() ? local.add(0, -1, -0.3) : local).xRot(-crawlAngle(player));
        } else {
            adjusted = local;
        }

        float yaw = (downed != null || isCrawling(player) ? player.yBodyRot : player.getYRot()) * Mth.DEG_TO_RAD;
        float cos = Mth.cos(yaw);
        float sin = Mth.sin(yaw);

        double worldX = adjusted.x * cos - adjusted.z * sin;
        double worldZ = adjusted.x * sin + adjusted.z * cos;

        return player.position().add(worldX, adjusted.y, worldZ);
    }
}
