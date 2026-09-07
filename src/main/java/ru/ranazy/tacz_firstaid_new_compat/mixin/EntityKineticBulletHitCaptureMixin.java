package ru.ranazy.tacz_firstaid_new_compat.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.TacHitResult;
import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import ru.ranazy.tacz_firstaid_new_compat.compat.firstaid.BodypartHitbox;
import ru.ranazy.tacz_firstaid_new_compat.compat.firstaid.CoordinateTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.ranazy.tacz_firstaid_new_compat.mixininterface.EntityKineticBulletExtension;

/**
 * Captures the exact hit location when a TacZ bullet hits an entity.
 * This data is used by FirstAid integration for precise bodypart targeting.
 */
@Mixin(value = EntityKineticBullet.class, remap = false)
public class EntityKineticBulletHitCaptureMixin implements EntityKineticBulletExtension {

    @Unique
    private Vec3 tacZ_firstaid$lastHitLocation = null;

    @Unique
    private EnumPlayerPart tacZ_firstaid$lastHitPart = null;

    @Inject(
        method = "onHitEntity",
        at = @At("HEAD")
    )
    private void tacZ_firstaid$captureHitLocation(TacHitResult result, Vec3 startVec, Vec3 endVec, CallbackInfo ci) {
        Vec3 hitLocation = result.getLocation();
        tacZ_firstaid$lastHitPart = null;
        if (result.getEntity() instanceof Player player) {
            Vec3 partHit = BodypartHitbox.getHitPoint(CoordinateTransform.worldToLocal(startVec, player),
                    CoordinateTransform.worldToLocal(endVec, player));
            if (partHit != null) {
                hitLocation = CoordinateTransform.localToWorld(partHit, player);
            } else {
                partHit = CoordinateTransform.worldToLocal(hitLocation, player);
            }
            // Обе составляющие одной пули должны попасть в одну часть, даже если первая вызвала падение.
            tacZ_firstaid$lastHitPart = BodypartHitbox.getHitPart(partHit);
            if (tacZ_firstaid$lastHitPart == null) {
                tacZ_firstaid$lastHitPart = BodypartHitbox.getClosestPart(partHit);
            }
        }
        tacZ_firstaid$lastHitLocation = hitLocation;
    }

    @Override
    public Vec3 tacZ_firstaid$getLastHitLocation() {
        return tacZ_firstaid$lastHitLocation;
    }

    @Override
    public void tacZ_firstaid$setLastHitLocation(Vec3 location) {
        tacZ_firstaid$lastHitLocation = location;
        tacZ_firstaid$lastHitPart = null;
    }

    @Override
    public EnumPlayerPart tacZ_firstaid$getLastHitPart() {
        return tacZ_firstaid$lastHitPart;
    }
}
