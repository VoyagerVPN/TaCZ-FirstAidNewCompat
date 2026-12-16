package ru.ranazy.tacz_firstaid_new_compat.compat.firstaid;

import ichttt.mods.firstaid.FirstAidConfig;
import ichttt.mods.firstaid.api.damagesystem.AbstractDamageablePart;
import ichttt.mods.firstaid.api.damagesystem.AbstractPlayerDamageModel;
import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import ichttt.mods.firstaid.common.util.CommonUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public class SpilloverHandler {

    public static void applySpillover(
        Player player,
        EnumPlayerPart sourcePart,
        float remainingDamage,
        boolean isExplosion
    ) {
        if (sourcePart == EnumPlayerPart.HEAD || sourcePart == EnumPlayerPart.BODY) {
            return;
        }

        AbstractPlayerDamageModel damageModel = CommonUtils.getDamageModel(player);
        if (damageModel == null) {
            return;
        }

        if (sourcePart == EnumPlayerPart.LEFT_FOOT || sourcePart == EnumPlayerPart.RIGHT_FOOT) {
            handleFootSpillover(player, damageModel, sourcePart, remainingDamage, isExplosion);
            return;
        }

        float ratio = isExplosion ? 1.0f : 0.8f;
        float spilloverDamage = remainingDamage * ratio;

        if (spilloverDamage <= 0) {
            return;
        }

        applyToBody(player, damageModel, spilloverDamage);
    }

    private static void handleFootSpillover(
        Player player,
        AbstractPlayerDamageModel damageModel,
        EnumPlayerPart footPart,
        float remainingDamage,
        boolean isExplosion
    ) {
        EnumPlayerPart legPart = (footPart == EnumPlayerPart.LEFT_FOOT)
            ? EnumPlayerPart.LEFT_LEG
            : EnumPlayerPart.RIGHT_LEG;

        AbstractDamageablePart leg = damageModel.getFromEnum(legPart);
        float legSpillover = remainingDamage * (isExplosion ? 1.0f : 0.8f);

        if (leg.currentHealth > 0) {
            float legUndelivered = leg.damage(legSpillover, player, true);
            syncPart(player, damageModel, legPart);

            if (legUndelivered > 0) {
                applyToBody(player, damageModel, legUndelivered);
            }
        } else {
            float bodySpillover = remainingDamage * (isExplosion ? 1.0f : 0.4f);
            applyToBody(player, damageModel, bodySpillover);
        }
    }

    private static void applyToBody(Player player, AbstractPlayerDamageModel damageModel, float damage) {
        if (damage <= 0) {
            return;
        }
        AbstractDamageablePart body = damageModel.getFromEnum(EnumPlayerPart.BODY);
        float minHealth = (body.canCauseDeath && FirstAidConfig.SERVER.useFriendlyRandomDistribution.get()) ? 1.0f : 0f;
        body.damage(damage, player, true, minHealth);
        syncPart(player, damageModel, EnumPlayerPart.BODY);
    }

    private static void syncPart(Player player, AbstractPlayerDamageModel damageModel, EnumPlayerPart part) {
        if (player instanceof ServerPlayer serverPlayer) {
            AbstractDamageablePart partInstance = damageModel.getFromEnum(part);
            CommonUtils.syncPart(serverPlayer, partInstance);
        }
    }
}
