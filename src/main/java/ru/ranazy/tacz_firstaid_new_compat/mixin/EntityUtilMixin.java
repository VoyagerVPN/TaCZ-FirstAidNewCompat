package ru.ranazy.tacz_firstaid_new_compat.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.EntityUtil;
import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import ichttt.mods.firstaid.common.util.CommonUtils;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.ranazy.tacz_firstaid_new_compat.compat.firstaid.BodypartHitbox;
import ru.ranazy.tacz_firstaid_new_compat.compat.firstaid.CoordinateTransform;

@Mixin(value = EntityUtil.class, remap = false)
public class EntityUtilMixin {
    @ModifyConstant(method = {"findEntityOnPath", "findEntitiesOnPath"}, constant = @Constant(doubleValue = 1.0))
    private static double tacZ_firstaid$includeProneBody(double radius, Projectile projectile, Vec3 start, Vec3 end) {
        // Голова лежащего игрока выходит за общий AABB больше чем на метр.
        return projectile instanceof EntityKineticBullet ? 2.0 : radius;
    }

    /**
     * Инъекция после проверок isBulletDamageIgnored и IGNORE_TEAM_FRIENDLY_FIRE в TaCZ 1.2.0.
     */
    @Inject(
        method = "getHitResult",
        at = @At(
            value = "INVOKE",
            target = "Lcom/tacz/guns/util/HitboxHelper;getFixedBoundingBox(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/AABB;"
        ),
        cancellable = true
    )
    private static void tacZ_firstaid$intersectParts(Projectile projectile, Entity entity, Vec3 start, Vec3 end,
            CallbackInfoReturnable<EntityKineticBullet.EntityResult> cir) {
        if (!(projectile instanceof EntityKineticBullet) || !(entity instanceof Player player)
                || CommonUtils.getExistingDamageModel(player) == null) {
            return;
        }
        Vec3 hit = BodypartHitbox.getHitPoint(CoordinateTransform.worldToLocal(start, player),
                CoordinateTransform.worldToLocal(end, player));
        cir.setReturnValue(hit == null ? null : new EntityKineticBullet.EntityResult(player,
                CoordinateTransform.localToWorld(hit, player), BodypartHitbox.getHitPart(hit) == EnumPlayerPart.HEAD));
    }
}
