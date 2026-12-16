package ru.ranazy.tacz_firstaid_new_compat.mixininterface;

import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public interface EntityKineticBulletExtension {
    @Nullable
    Vec3 tacZ_firstaid$getLastHitLocation();

    void tacZ_firstaid$setLastHitLocation(@Nullable Vec3 location);

    @Nullable
    EnumPlayerPart tacZ_firstaid$getLastHitPart();
}
