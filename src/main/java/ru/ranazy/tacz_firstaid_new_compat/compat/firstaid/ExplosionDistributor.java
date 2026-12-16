package ru.ranazy.tacz_firstaid_new_compat.compat.firstaid;

import com.mojang.serialization.Codec;
import ichttt.mods.firstaid.FirstAidConfig;
import ichttt.mods.firstaid.api.damagesystem.AbstractDamageablePart;
import ichttt.mods.firstaid.api.damagesystem.AbstractPlayerDamageModel;
import ichttt.mods.firstaid.api.distribution.IDamageDistributionAlgorithm;
import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import ichttt.mods.firstaid.common.damagesystem.PlayerDamageModel;
import ichttt.mods.firstaid.common.util.ArmorUtils;
import ichttt.mods.firstaid.common.util.CommonUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.ranazy.tacz_firstaid_new_compat.TaCZFirstAidNewCompat;

import javax.annotation.Nullable;
import java.util.*;

@Mod.EventBusSubscriber(modid = TaCZFirstAidNewCompat.MOD_ID)
public class ExplosionDistributor implements IDamageDistributionAlgorithm {

    private static final Map<DamageSource, Vec3> EXPLOSION_CENTERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    @SubscribeEvent
    public static void captureExplosion(ExplosionEvent.Detonate event) {
        if (!event.getLevel().isClientSide) {
            EXPLOSION_CENTERS.put(event.getExplosion().getDamageSource(), event.getExplosion().getPosition());
        }
    }

    @Nullable
    public static Vec3 getExplosionCenter(DamageSource source) {
        return EXPLOSION_CENTERS.get(source);
    }

    public static final Codec<ExplosionDistributor> CODEC = Codec.unit(() -> new ExplosionDistributor(Vec3.ZERO));

    private final Vec3 explosionCenter;

    public ExplosionDistributor(Vec3 explosionCenter) {
        this.explosionCenter = explosionCenter;
    }

    @Override
    public float distributeDamage(
        float totalDamage,
        Player player,
        DamageSource source,
        boolean addStat
    ) {
        AbstractPlayerDamageModel damageModel = CommonUtils.getDamageModel(player);
        if (damageModel == null) {
            return totalDamage;
        }

        float remainingTotal = TacZDamageDistribution.consumeGlobalAbsorption(player, totalDamage);
        if (remainingTotal <= 0F) {
            if (player instanceof ServerPlayer serverPlayer) {
                CommonUtils.syncDamageModel(serverPlayer);
            }
            return 0F;
        }

        Map<EnumPlayerPart, Double> distances = new HashMap<>();
        for (EnumPlayerPart part : EnumPlayerPart.values()) {
            Vec3 partWorldPos = CoordinateTransform.getPartWorldPosition(player, part);
            distances.put(part, partWorldPos.distanceToSqr(explosionCenter));
        }

        List<Map.Entry<EnumPlayerPart, Double>> sortedParts = new ArrayList<>(distances.entrySet());
        sortedParts.sort(Map.Entry.comparingByValue());

        if (!sortedParts.isEmpty()) {
            applyExplosionDamage(damageModel, player, source, sortedParts.get(0).getKey(), remainingTotal * 0.50f, addStat);
        }
        if (sortedParts.size() >= 2) {
            applyExplosionDamage(damageModel, player, source, sortedParts.get(1).getKey(), remainingTotal * 0.25f, addStat);
        }
        if (sortedParts.size() >= 3) {
            applyExplosionDamage(damageModel, player, source, sortedParts.get(2).getKey(), remainingTotal * 0.15f, addStat);
        }
        if (sortedParts.size() > 3) {
            float remainingDamage = remainingTotal * 0.10f;
            float perPart = remainingDamage / (sortedParts.size() - 3);
            for (int i = 3; i < sortedParts.size(); i++) {
                applyExplosionDamage(damageModel, player, source, sortedParts.get(i).getKey(), perPart, addStat);
            }
        }

        return 0f;
    }

    private void applyExplosionDamage(
        AbstractPlayerDamageModel damageModel,
        Player player,
        DamageSource source,
        EnumPlayerPart partEnum,
        float damage,
        boolean addStat
    ) {
        float currentDamage = damage;
        EquipmentSlot armorSlot = getMappedSlot(partEnum);

        currentDamage = ArmorUtils.applyArmor(player, player.getItemBySlot(armorSlot), source, currentDamage, armorSlot);
        if (currentDamage <= 0F) {
            return;
        }

        currentDamage = ArmorUtils.applyEnchantmentModifiers(player, armorSlot, source, currentDamage);
        if (currentDamage > 0F) {
            currentDamage = ForgeHooks.onLivingDamage(player, source, currentDamage);
        }
        if (currentDamage <= 0F) {
            return;
        }

        AbstractDamageablePart part = damageModel.getFromEnum(partEnum);
        float multiplier = (damageModel instanceof PlayerDamageModel pdm)
                ? pdm.getIncomingPartDamageMultiplier(part) : 1.0f;
        float scaledDamage = currentDamage * multiplier;
        float minHealth = (part.canCauseDeath && FirstAidConfig.SERVER.useFriendlyRandomDistribution.get()) ? 1.0f : 0f;

        float undeliveredScaled = part.damage(scaledDamage, player, addStat, minHealth);
        float undelivered = multiplier > 0F ? undeliveredScaled / multiplier : 0F;

        if (player instanceof ServerPlayer serverPlayer) {
            CommonUtils.syncPart(serverPlayer, part);
        }

        if (undelivered > 0 && partEnum != EnumPlayerPart.BODY && partEnum != EnumPlayerPart.HEAD) {
            SpilloverHandler.applySpillover(player, partEnum, undelivered, true);
        }
    }

    private EquipmentSlot getMappedSlot(EnumPlayerPart part) {
        return switch (part) {
            case HEAD -> EquipmentSlot.HEAD;
            case BODY, LEFT_ARM, RIGHT_ARM -> EquipmentSlot.CHEST;
            case LEFT_LEG, RIGHT_LEG -> EquipmentSlot.LEGS;
            case LEFT_FOOT, RIGHT_FOOT -> EquipmentSlot.FEET;
        };
    }

    @Override
    public Codec<? extends IDamageDistributionAlgorithm> codec() {
        return CODEC;
    }
}
