package ru.ranazy.tacz_firstaid_new_compat.gametest;

import ru.ranazy.tacz_firstaid_new_compat.TaCZFirstAidNewCompat;

import com.mojang.authlib.GameProfile;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.api.entity.IGunOperator;
import net.minecraft.world.entity.vehicle.Boat;
import com.tacz.guns.init.ModDamageTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.ranazy.tacz_firstaid_new_compat.mixininterface.EntityKineticBulletExtension;
import ichttt.mods.firstaid.FirstAidConfig;
import ichttt.mods.firstaid.api.damagesystem.AbstractPlayerDamageModel;
import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import ichttt.mods.firstaid.common.util.CommonUtils;
import ichttt.mods.firstaid.common.damagesystem.PlayerDamageModel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder(TaCZFirstAidNewCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DamageGameTests {
    @GameTest(template = "empty")
    public static void explosionUsesBlastCenterAndPreservesDamage(GameTestHelper helper) {
        ServerPlayer player = createPlayer(helper);
        AbstractPlayerDamageModel model = CommonUtils.getDamageModel(player);
        helper.assertTrue(model != null, "У игрока должна быть модель First Aid");
        model.forEach(part -> {
            part.setMaxHealth(100);
            part.currentHealth = 100;
        });

        boolean friendly = FirstAidConfig.SERVER.useFriendlyRandomDistribution.get();
        try {
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(false);
            Vec3 center = player.position().add(0.3, 1.1, 0);
            Explosion explosion = new Explosion(helper.getLevel(), player,
                    center.x, center.y, center.z, 2, false, Explosion.BlockInteraction.KEEP);
            MinecraftForge.EVENT_BUS.post(new ExplosionEvent.Detonate(helper.getLevel(), explosion,
                    new ArrayList<>(List.of(player))));
            LivingHurtEvent damage = new LivingHurtEvent(player, explosion.getDamageSource(), 20);
            MinecraftForge.EVENT_BUS.post(damage);

            helper.assertTrue(damage.isCanceled(), "First Aid должен обработать урон вместо vanilla");
            assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 90);
            assertHealth(helper, model, EnumPlayerPart.BODY, 95);
            assertHealth(helper, model, EnumPlayerPart.RIGHT_ARM, 97);
            for (EnumPlayerPart part : List.of(EnumPlayerPart.HEAD, EnumPlayerPart.LEFT_LEG,
                    EnumPlayerPart.RIGHT_LEG, EnumPlayerPart.LEFT_FOOT, EnumPlayerPart.RIGHT_FOOT)) {
                assertHealth(helper, model, part, 99.6f);
            }
            helper.succeed();
        } finally {
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(friendly);
        }
    }

    @GameTest(template = "empty")
    public static void explosionSpilloverDoesNotLoseEnergyInFeet(GameTestHelper helper) {
        ServerPlayer player = createPlayer(helper);
        AbstractPlayerDamageModel model = CommonUtils.getDamageModel(player);
        model.forEach(part -> {
            part.setMaxHealth(100);
            part.currentHealth = 100;
        });
        model.LEFT_FOOT.currentHealth = 0;
        Vec3 center = player.position().add(0.1, 0.075, 0);
        Explosion explosion = new Explosion(helper.getLevel(), player,
                center.x, center.y, center.z, 2, false, Explosion.BlockInteraction.KEEP);
        MinecraftForge.EVENT_BUS.post(new ExplosionEvent.Detonate(helper.getLevel(), explosion,
                new ArrayList<>(List.of(player))));
        MinecraftForge.EVENT_BUS.post(new LivingHurtEvent(player, explosion.getDamageSource(), 20));
        assertHealth(helper, model, EnumPlayerPart.LEFT_LEG, 87);
        float totalHealth = 0;
        for (var part : model) {
            totalHealth += part.currentHealth;
        }
        helper.assertTrue(Math.abs(totalHealth - 680) < 0.001f, "Взрыв должен передать все 20 HP урона");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bulletDamageComponentsKeepHitAndSpillover(GameTestHelper helper) {
        ServerPlayer player = createPlayer(helper);
        AbstractPlayerDamageModel model = CommonUtils.getDamageModel(player);
        model.forEach(part -> {
            part.setMaxHealth(100);
            part.currentHealth = 100;
        });
        model.LEFT_ARM.currentHealth = 2;
        EntityKineticBullet bullet = new EntityKineticBullet(EntityKineticBullet.TYPE, helper.getLevel());
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(player.position().add(0.3, 1.1, 0));
        MinecraftForge.EVENT_BUS.post(new LivingHurtEvent(player, bulletSource(helper, bullet, false), 20));
        MinecraftForge.EVENT_BUS.post(new LivingHurtEvent(player, bulletSource(helper, bullet, true), 10));

        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 0);
        assertHealth(helper, model, EnumPlayerPart.BODY, 77.6f);
        assertHealth(helper, model, EnumPlayerPart.RIGHT_ARM, 100);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chestArmorProtectsArmsButNotAgainstPiercing(GameTestHelper helper) {
        ServerPlayer player = createPlayer(helper);
        AbstractPlayerDamageModel model = CommonUtils.getDamageModel(player);
        model.LEFT_ARM.setMaxHealth(100);
        model.LEFT_ARM.currentHealth = 100;
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        // Атрибуты экипировки в игре обновляются на тике; тест наносит урон сразу.
        player.getAttributes().addTransientAttributeModifiers(
                player.getItemBySlot(EquipmentSlot.CHEST).getAttributeModifiers(EquipmentSlot.CHEST));
        EntityKineticBullet bullet = new EntityKineticBullet(EntityKineticBullet.TYPE, helper.getLevel());
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(player.position().add(0.3, 1.1, 0));
        MinecraftForge.EVENT_BUS.post(new LivingHurtEvent(player, bulletSource(helper, bullet, false), 10));
        helper.assertTrue(model.LEFT_ARM.currentHealth > 90 && model.LEFT_ARM.currentHealth < 100,
                "Нагрудник должен частично поглотить обычную пулю в руку");
        model.LEFT_ARM.currentHealth = 100;
        MinecraftForge.EVENT_BUS.post(new LivingHurtEvent(player, bulletSource(helper, bullet, true), 10));
        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 90);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void downedBulletFollowsBodyAndReturnsToStandingAfterRevive(GameTestHelper helper) {
        ServerPlayer player = createDownedPlayer(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(player);
        player.yBodyRot = 90;
        player.setYRot(0);
        EntityKineticBullet bullet = new EntityKineticBullet(EntityKineticBullet.TYPE, helper.getLevel());
        // Точка левой руки внутри габаритов New после поворота корпуса на 90 градусов.
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(player.position().add(-0.65, 0.2, 0.3));
        MinecraftForge.EVENT_BUS.post(new LivingHurtEvent(player, bulletSource(helper, bullet, true), 10));
        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 90);
        assertHealth(helper, model, EnumPlayerPart.RIGHT_LEG, 100);

        model.HEAD.currentHealth = 100;
        model.markExternalRevivePending(player);
        helper.assertTrue(!model.isUnconscious(), "После спасения лежачая поза должна отключиться");
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(player.position().add(0.3, 1.1, 0));
        MinecraftForge.EVENT_BUS.post(new LivingHurtEvent(player, bulletSource(helper, bullet, true), 10));
        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 80);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bulletFollowsHalfCollapsedPose(GameTestHelper helper) {
        ServerPlayer player = createDownedPlayer(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(player);
        // Публичный формат сохранения New: шесть оставшихся тиков из двенадцати дают наклон 45°.
        var savedState = model.serializeNBT();
        savedState.putInt("collapseAnimationTicks", 6);
        model.deserializeNBT(savedState);
        // Загрузка NBT восстанавливает лимиты из конфига, поэтому возвращаем тестовый запас здоровья.
        model.forEach(part -> {
            part.setMaxHealth(100);
            part.currentHealth = 100;
        });
        model.HEAD.currentHealth = 0;
        helper.assertTrue(model.getCollapseAnimationProgress() == 0.5f, "Наклон должен быть 45 градусов");
        player.yBodyRot = 180;
        EntityKineticBullet bullet = new EntityKineticBullet(EntityKineticBullet.TYPE, helper.getLevel());
        // Независимо рассчитанная точка руки: (0.3, 0.8, 0), смещения New, наклон 45°, yaw 180°.
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(
                player.position().add(-0.3, 0.5833630945, -0.4419417382));
        MinecraftForge.EVENT_BUS.post(new LivingHurtEvent(player, bulletSource(helper, bullet, true), 10));
        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 90);
        assertHealth(helper, model, EnumPlayerPart.RIGHT_ARM, 100);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void explosionUsesDownedBodyCenters(GameTestHelper helper) {
        ServerPlayer player = createDownedPlayer(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(player);
        player.yBodyRot = 90;
        Vec3 center = player.position().add(-0.95, 0.2, 0.3);
        Explosion explosion = new Explosion(helper.getLevel(), player,
                center.x, center.y, center.z, 2, false, Explosion.BlockInteraction.KEEP);
        MinecraftForge.EVENT_BUS.post(new ExplosionEvent.Detonate(helper.getLevel(), explosion,
                new ArrayList<>(List.of(player))));
        MinecraftForge.EVENT_BUS.post(new LivingHurtEvent(player, explosion.getDamageSource(), 20));
        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 90);
        // В First Aid New 1.3.7 лежачий игрок получает 0.1x урона по жизненно важным частям (BODY).
        assertHealth(helper, model, EnumPlayerPart.BODY, 99.5f);
        assertHealth(helper, model, EnumPlayerPart.RIGHT_ARM, 97);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void downedPassengerKeepsUprightHitboxes(GameTestHelper helper) {
        ServerPlayer player = createDownedPlayer(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(player);
        Boat boat = new Boat(helper.getLevel(), player.getX(), player.getY(), player.getZ());
        helper.assertTrue(player.startRiding(boat, true), "Игрок должен стать пассажиром");
        EntityKineticBullet bullet = new EntityKineticBullet(EntityKineticBullet.TYPE, helper.getLevel());
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(player.position().add(0.3, 1.1, 0));
        MinecraftForge.EVENT_BUS.post(new LivingHurtEvent(player, bulletSource(helper, bullet, true), 10));
        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 90);

        helper.succeed();
    }

    private static ServerPlayer createDownedPlayer(GameTestHelper helper) {
        ServerPlayer player = createPlayer(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(player);
        model.forEach(part -> {
            part.setMaxHealth(100);
            part.currentHealth = 100;
        });
        model.HEAD.currentHealth = 0;
        model.handlePostDamage(player, player.damageSources().generic());
        helper.assertTrue(model.isCriticalDowned(), "New должен перевести игрока в критическое состояние");
        helper.assertTrue(model.getCollapseAnimationProgress() == 1, "Игрок должен лежать полностью");
        return player;
    }

    private static DamageSource bulletSource(GameTestHelper helper, EntityKineticBullet bullet, boolean piercing) {
        return new DamageSource(helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(piercing ? ModDamageTypes.BULLET_IGNORE_ARMOR : ModDamageTypes.BULLET), bullet);
    }

    static ServerPlayer createPlayer(GameTestHelper helper) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "CompatTest"));
        // Подменяется только сеть: урон и модель здоровья обрабатывают настоящие моды.
        player.connection = new ServerGamePacketListenerImpl(helper.getLevel().getServer(),
                new Connection(PacketFlow.SERVERBOUND), player) {
            @Override
            public void send(Packet<?> packet) {
            }
        };
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1))));
        player.setYRot(0);
        return player;
    }

    static void assertHealth(GameTestHelper helper, AbstractPlayerDamageModel model,
                                     EnumPlayerPart part, float expected) {
        float actual = model.getFromEnum(part).currentHealth;
        helper.assertTrue(Math.abs(actual - expected) < 0.001f,
                part + ": ожидалось " + expected + ", получено " + actual);
    }
}
