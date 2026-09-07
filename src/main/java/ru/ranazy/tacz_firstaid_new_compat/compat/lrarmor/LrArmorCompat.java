package ru.ranazy.tacz_firstaid_new_compat.compat.lrarmor;

import me.xjqsh.lesraisinsarmor.handler.SuitHandler;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

// Отдельный класс загружается только при наличии LRarmor: Mixin не анализирует его внешний API.
public final class LrArmorCompat {
    public static void beforeDamage(Player player, DamageSource source, float damage) {
        SuitHandler.onPlayerHurt(new LivingHurtEvent(player, source, damage));
    }
}
