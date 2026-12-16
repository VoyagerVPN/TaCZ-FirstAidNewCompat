package ru.ranazy.tacz_firstaid_new_compat.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import ichttt.mods.firstaid.api.damagesystem.AbstractPlayerDamageModel;
import ichttt.mods.firstaid.api.distribution.IDamageDistributionAlgorithm;
import ichttt.mods.firstaid.common.damagesystem.distribution.DamageDistribution;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.ranazy.tacz_firstaid_new_compat.compat.firstaid.ExplosionDistributor;
import ru.ranazy.tacz_firstaid_new_compat.compat.firstaid.TacZDamageDistribution;
import ru.ranazy.tacz_firstaid_new_compat.mixininterface.EntityKineticBulletExtension;

@Mixin(value = DamageDistribution.class, remap = false)
public class FirstAidDamageDistributionMixin {

    @ModifyVariable(method = "handleDamageTaken", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static IDamageDistributionAlgorithm replaceDistribution(
            IDamageDistributionAlgorithm algorithm,
            IDamageDistributionAlgorithm originalAlgorithm,
            AbstractPlayerDamageModel damageModel,
            float damage,
            Player player,
            DamageSource source,
            boolean addStat,
            boolean redistributeIfLeft) {
        Vec3 explosionCenter = ExplosionDistributor.getExplosionCenter(source);
        if (explosionCenter != null) {
            return new ExplosionDistributor(explosionCenter);
        }
        if (source.getDirectEntity() instanceof EntityKineticBullet bullet) {
            Vec3 hit = ((EntityKineticBulletExtension) bullet).tacZ_firstaid$getLastHitLocation();
            if (hit != null) {
                return new TacZDamageDistribution(hit,
                        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$getLastHitPart());
            }
        }
        return algorithm;
    }
}
