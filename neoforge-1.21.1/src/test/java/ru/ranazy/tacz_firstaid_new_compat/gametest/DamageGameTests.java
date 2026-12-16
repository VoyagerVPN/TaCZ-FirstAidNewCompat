package ru.ranazy.tacz_firstaid_new_compat.gametest;

import ru.ranazy.tacz_firstaid_new_compat.TaCZFirstAidNewCompat;

import com.mojang.authlib.GameProfile;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.init.ModDamageTypes;
import ichttt.mods.firstaid.FirstAidConfig;
import ichttt.mods.firstaid.api.damagesystem.AbstractPlayerDamageModel;
import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import ichttt.mods.firstaid.common.damagesystem.PlayerDamageModel;
import ichttt.mods.firstaid.common.util.CommonUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import ru.ranazy.tacz_firstaid_new_compat.mixin.ExplosionAccessor;
import ru.ranazy.tacz_firstaid_new_compat.mixininterface.EntityKineticBulletExtension;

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
        resetHealth(player);

        boolean friendly = FirstAidConfig.SERVER.useFriendlyRandomDistribution.get();
        boolean pvp = helper.getLevel().getServer().isPvpAllowed();
        helper.getLevel().getServer().setPvpAllowed(true);
        try {
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(false);
            Vec3 center = player.position().add(0.3, 1.1, 0);
            Explosion explosion = new Explosion(helper.getLevel(), player,
                    center.x, center.y, center.z, 2, false, Explosion.BlockInteraction.KEEP);
            NeoForge.EVENT_BUS.post(new ExplosionEvent.Detonate(helper.getLevel(), explosion,
                    new ArrayList<>(List.of(player))));
            player.hurt(((ExplosionAccessor) explosion).tacZ_firstaid$getDamageSource(), 20);

            assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 90);
            assertHealth(helper, model, EnumPlayerPart.BODY, 95);
            assertHealth(helper, model, EnumPlayerPart.RIGHT_ARM, 97);
            for (EnumPlayerPart part : List.of(EnumPlayerPart.HEAD, EnumPlayerPart.LEFT_LEG,
                    EnumPlayerPart.RIGHT_LEG, EnumPlayerPart.LEFT_FOOT, EnumPlayerPart.RIGHT_FOOT)) {
                assertHealth(helper, model, part, 99.6f);
            }
            helper.succeed();
        } finally {
            helper.getLevel().getServer().setPvpAllowed(pvp);
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(friendly);
        }
    }

    @GameTest(template = "empty")
    public static void explosionSpilloverDoesNotLoseEnergyInFeet(GameTestHelper helper) {
        ServerPlayer player = createPlayer(helper);
        AbstractPlayerDamageModel model = CommonUtils.getDamageModel(player);
        resetHealth(player);
        model.LEFT_FOOT.currentHealth = 0;
        Vec3 center = player.position().add(0.1, 0.075, 0);
        boolean pvp = helper.getLevel().getServer().isPvpAllowed();
        helper.getLevel().getServer().setPvpAllowed(true);
        try {
            Explosion explosion = new Explosion(helper.getLevel(), player,
                    center.x, center.y, center.z, 2, false, Explosion.BlockInteraction.KEEP);
            NeoForge.EVENT_BUS.post(new ExplosionEvent.Detonate(helper.getLevel(), explosion,
                    new ArrayList<>(List.of(player))));
            player.hurt(((ExplosionAccessor) explosion).tacZ_firstaid$getDamageSource(), 20);
        } finally {
            helper.getLevel().getServer().setPvpAllowed(pvp);
        }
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
        resetHealth(player);
        model.LEFT_ARM.currentHealth = 2;
        EntityKineticBullet bullet = new EntityKineticBullet(EntityKineticBullet.TYPE, helper.getLevel());
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(player.position().add(0.3, 1.1, 0));
        player.hurt(bulletSource(helper, bullet, false), 20);
        player.invulnerableTime = 0;
        player.hurt(bulletSource(helper, bullet, true), 10);

        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 0);
        assertHealth(helper, model, EnumPlayerPart.BODY, 77.6f);
        assertHealth(helper, model, EnumPlayerPart.RIGHT_ARM, 100);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chestArmorProtectsArmsButNotAgainstPiercing(GameTestHelper helper) {
        ServerPlayer player = createPlayer(helper);
        AbstractPlayerDamageModel model = CommonUtils.getDamageModel(player);
        resetHealth(player);
        equip(player, EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        EntityKineticBullet bullet = new EntityKineticBullet(EntityKineticBullet.TYPE, helper.getLevel());
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(player.position().add(0.3, 1.1, 0));
        player.hurt(bulletSource(helper, bullet, false), 10);
        helper.assertTrue(model.LEFT_ARM.currentHealth > 90 && model.LEFT_ARM.currentHealth < 100,
                "Нагрудник должен частично поглотить обычную пулю в руку");
        model.LEFT_ARM.currentHealth = 100;
        player.invulnerableTime = 0;
        player.hurt(bulletSource(helper, bullet, true), 10);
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
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(player.position().add(-0.65, 0.2, 0.3));
        player.hurt(bulletSource(helper, bullet, true), 10);
        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 90);
        assertHealth(helper, model, EnumPlayerPart.RIGHT_LEG, 100);

        model.HEAD.currentHealth = 100;
        model.markExternalRevivePending(player);
        helper.assertTrue(!model.isUnconscious(), "После спасения лежачая поза должна отключиться");
        player.invulnerableTime = 0;
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(player.position().add(0.3, 1.1, 0));
        player.hurt(bulletSource(helper, bullet, true), 10);
        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 80);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bulletFollowsHalfCollapsedPose(GameTestHelper helper) {
        ServerPlayer player = createDownedPlayer(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(player);
        var savedState = model.serializeNBT();
        savedState.putInt("collapseAnimationTicks", 6);
        model.deserializeNBT(savedState);
        resetHealth(player);
        model.HEAD.currentHealth = 0;
        helper.assertTrue(model.getCollapseAnimationProgress() == 0.5f, "Наклон должен быть 45 градусов");
        player.yBodyRot = 180;
        EntityKineticBullet bullet = new EntityKineticBullet(EntityKineticBullet.TYPE, helper.getLevel());
        ((EntityKineticBulletExtension) bullet).tacZ_firstaid$setLastHitLocation(
                player.position().add(-0.3, 0.5833630945, -0.4419417382));
        player.hurt(bulletSource(helper, bullet, true), 10);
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
        boolean pvp = helper.getLevel().getServer().isPvpAllowed();
        helper.getLevel().getServer().setPvpAllowed(true);
        try {
            Explosion explosion = new Explosion(helper.getLevel(), player,
                    center.x, center.y, center.z, 2, false, Explosion.BlockInteraction.KEEP);
            NeoForge.EVENT_BUS.post(new ExplosionEvent.Detonate(helper.getLevel(), explosion,
                    new ArrayList<>(List.of(player))));
            player.hurt(((ExplosionAccessor) explosion).tacZ_firstaid$getDamageSource(), 20);
        } finally {
            helper.getLevel().getServer().setPvpAllowed(pvp);
        }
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
        player.hurt(bulletSource(helper, bullet, true), 10);
        assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 90);
        helper.succeed();
    }

    private static ServerPlayer createDownedPlayer(GameTestHelper helper) {
        ServerPlayer player = createPlayer(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(player);
        resetHealth(player);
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
        GameProfile profile = new GameProfile(UUID.randomUUID(), "CompatTest");
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                profile, ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(helper.getLevel().getServer(),
                new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(profile, false)) {
            @Override
            public void send(Packet<?> packet) {
            }
        };
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))));
        player.setYRot(0);
        for (int tick = 0; tick < 61; tick++) {
            player.tick();
        }
        return player;
    }

    static void resetHealth(ServerPlayer player) {
        player.invulnerableTime = 0;
        CommonUtils.getDamageModel(player).forEach(part -> {
            part.setMaxHealth(100);
            part.currentHealth = 100;
        });
    }

    static void equip(ServerPlayer target, EquipmentSlot slot, ItemStack stack) {
        ItemStack old = target.getItemBySlot(slot);
        old.forEachModifier(slot, (attr, mod) -> {
            var inst = target.getAttribute(attr);
            if (inst != null) {
                inst.removeModifier(mod.id());
            }
        });
        target.setItemSlot(slot, stack);
        stack.forEachModifier(slot, (attr, mod) -> {
            var inst = target.getAttribute(attr);
            if (inst != null) {
                inst.addOrReplacePermanentModifier(mod);
            }
        });
    }

    static void assertHealth(GameTestHelper helper, AbstractPlayerDamageModel model,
                             EnumPlayerPart part, float expected) {
        float actual = model.getFromEnum(part).currentHealth;
        helper.assertTrue(Math.abs(actual - expected) < 0.001f,
                part + ": ожидалось " + expected + ", получено " + actual);
    }
}
