package ru.ranazy.tacz_firstaid_new_compat.gametest;

import ru.ranazy.tacz_firstaid_new_compat.TaCZFirstAidNewCompat;

import com.tacz.guns.api.GunProperties;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.config.common.AmmoConfig;
import ichttt.mods.firstaid.FirstAidConfig;
import ichttt.mods.firstaid.common.damagesystem.PlayerDamageModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.enchantment.Enchantments;
import ichttt.mods.firstaid.common.RegistryObjects;
import ichttt.mods.firstaid.api.event.FirstAidLivingDamageEvent;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.pojo.data.gun.ExtraDamage;
import ichttt.mods.firstaid.api.damagesystem.AbstractPlayerDamageModel;
import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import ichttt.mods.firstaid.common.util.CommonUtils;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.LinkedList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicInteger;

import static ru.ranazy.tacz_firstaid_new_compat.gametest.DamageGameTests.assertHealth;

@GameTestHolder(TaCZFirstAidNewCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProjectileGameTests {
    @GameTest(template = "empty")
    public static void vanillaAndTaczCrawlUseShiftedBodyAndRejectEmptySpace(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        target.setNoGravity(true);
        try {
            for (boolean tacz : new boolean[]{false, true}) {
                IGunOperator.fromLivingEntity(target).getDataHolder().isCrawling = tacz;
                target.setForcedPose(net.minecraft.world.entity.Pose.SWIMMING);
                // Поза задаётся публичным API, её переход развивается настоящими тиками.
                for (int tick = 0; tick < 20; tick++) {
                    target.setPose(net.minecraft.world.entity.Pose.SWIMMING);
                    target.doTick();
                }
                target.setPose(net.minecraft.world.entity.Pose.SWIMMING);
                target.setYRot(0);
                target.yBodyRot = 0;
                resetHealth(target);
                helper.assertTrue(target.isVisuallySwimming() && target.getSwimAmount(1) == 1,
                        "Цель должна принять полную позу ползания: " + target.getPose() + ", " + target.getSwimAmount(1));
                // Голова (y=1.65) в vanilla смещается к z=0.65, высота середины y=0.3.
                fire(helper, target.position().add(-2, 0.3, 0.65), new Vec3(4, 0, 0), 10, 1);
                assertHealth(helper, CommonUtils.getDamageModel(target), EnumPlayerPart.HEAD, 90);
                // Луч вдоль X над моделью проходит сквозь белую коробку, но не через тело.
                fire(helper, target.position().add(-2, 0.58, 0), new Vec3(4, 0, 0), 10, 1);
                for (EnumPlayerPart part : EnumPlayerPart.values()) {
                    assertHealth(helper, CommonUtils.getDamageModel(target), part, part == EnumPlayerPart.HEAD ? 90 : 100);
                }
            }
            helper.succeed();
        } finally {
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void downedBodyOutsideVanillaBoxReceivesRealBullet(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(target);
        try {
            model.HEAD.currentHealth = 0;
            model.handlePostDamage(target, target.damageSources().generic());
            helper.assertTrue(model.isUnconscious() && model.getCollapseAnimationProgress() == 1,
                    "Цель должна полностью лежать");
            for (int yaw : new int[]{0, 90, 180, 270}) {
                target.yBodyRot = yaw;
                for (int pierce : new int[]{1, 2}) {
                    model.BODY.currentHealth = 100;
                    Vec3 start = target.position().add(new Vec3(0, 2, 1.2).yRot((float) Math.toRadians(-yaw)));
                    Vec3 velocity = new Vec3(0, -3, 0);
                    helper.assertTrue(target.getBoundingBox().clip(start, start.add(velocity)).isEmpty(),
                            "Регрессия должна обходить белый AABB");
                    fire(helper, start, velocity, 10, pierce);
                    // В First Aid New 1.3.7 критически лежачий игрок получает 0.1x урона по BODY.
                    assertHealth(helper, model, EnumPlayerPart.BODY, 99);
                }
            }
            helper.succeed();
        } finally {
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void realBulletRayHitsArmWithBothDamageComponents(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        try {
            fire(helper, target.position().add(0.25, 1.1, -2), new Vec3(0, 0, 4), 20, 1);
            AbstractPlayerDamageModel model = CommonUtils.getDamageModel(target);
            assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 80);
            assertHealth(helper, model, EnumPlayerPart.BODY, 100);
            helper.succeed();
        } finally {
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void realBulletsReachEveryPartAtFourRotations(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        // Фиксированные точки внутри восьми частей тела, независимо от кода преобразования компата.
        Map<EnumPlayerPart, Vec3> points = Map.of(
                EnumPlayerPart.HEAD, new Vec3(0, 1.65, 0), EnumPlayerPart.BODY, new Vec3(0, 1.1, 0),
                EnumPlayerPart.LEFT_ARM, new Vec3(0.25, 1.1, 0), EnumPlayerPart.RIGHT_ARM, new Vec3(-0.25, 1.1, 0),
                EnumPlayerPart.LEFT_LEG, new Vec3(0.1, 0.4, 0), EnumPlayerPart.RIGHT_LEG, new Vec3(-0.1, 0.4, 0),
                EnumPlayerPart.LEFT_FOOT, new Vec3(0.1, 0.075, 0), EnumPlayerPart.RIGHT_FOOT, new Vec3(-0.1, 0.075, 0));
        try {
            for (int yaw : new int[]{0, 90, 180, 270}) {
                target.setYRot(yaw);
                target.yBodyRot = yaw;
                for (var point : points.entrySet()) {
                    resetHealth(target);
                    float angle = (float) Math.toRadians(-yaw);
                    fire(helper, target.position().add(point.getValue().add(0, 0, -2).yRot(angle)),
                            new Vec3(0, 0, 4).yRot(angle), 10, 1);
                    for (EnumPlayerPart part : EnumPlayerPart.values()) {
                        assertHealth(helper, CommonUtils.getDamageModel(target), part, part == point.getKey() ? 90 : 100);
                    }
                }
            }
            helper.succeed();
        } finally {
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void onePiercingBulletUsesEachTargetsOwnHit(GameTestHelper helper) {
        ServerPlayer first = createTarget(helper);
        ServerPlayer second = createTarget(helper);
        second.setPos(first.position().add(0, 0, 2));
        second.setYRot(180);
        second.yBodyRot = 180;
        try {
            fire(helper, first.position().add(0.25, 1.1, -2), new Vec3(0, 0, 6), 20, 2);
            assertHealth(helper, CommonUtils.getDamageModel(first), EnumPlayerPart.LEFT_ARM, 80);
            assertHealth(helper, CommonUtils.getDamageModel(first), EnumPlayerPart.RIGHT_ARM, 100);
            assertHealth(helper, CommonUtils.getDamageModel(second), EnumPlayerPart.RIGHT_ARM, 80);
            assertHealth(helper, CommonUtils.getDamageModel(second), EnumPlayerPart.LEFT_ARM, 100);
            helper.succeed();
        } finally {
            first.discard();
            second.discard();
        }
    }

    @GameTest(template = "empty")
    public static void realExplosionDamagesTwoVictimsAndKeepsAllEnergy(GameTestHelper helper) {
        ServerPlayer first = createTarget(helper);
        ServerPlayer second = createTarget(helper);
        second.setPos(first.position().add(2, 0, 0));
        Map<ServerPlayer, Float> incoming = new HashMap<>();
        Consumer<LivingHurtEvent> observer = event -> {
            if (event.getEntity() == first || event.getEntity() == second) {
                incoming.merge((ServerPlayer) event.getEntity(), event.getAmount(), Float::sum);
            }
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingHurtEvent.class, observer);
        try {
            Vec3 center = first.position().add(0.3, 1.1, 0);
            helper.getLevel().explode(null, center.x, center.y, center.z, 2, Level.ExplosionInteraction.NONE);
            for (ServerPlayer target : List.of(first, second)) {
                helper.assertTrue(incoming.containsKey(target), "Настоящий взрыв должен достичь обеих целей");
                float damage = incoming.get(target);
                AbstractPlayerDamageModel model = CommonUtils.getDamageModel(target);
                EnumPlayerPart nearest = target == first ? EnumPlayerPart.LEFT_ARM : EnumPlayerPart.RIGHT_ARM;
                assertHealth(helper, model, nearest, 100 - damage * 0.5f);
                float remaining = 0;
                for (var part : model) {
                    remaining += part.currentHealth;
                }
                helper.assertTrue(Math.abs(800 - remaining - damage) < 0.001f, "Урон взрыва не должен теряться");
            }
            helper.succeed();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(observer);
            first.discard();
            second.discard();
        }
    }

    @GameTest(template = "empty")
    public static void realBulletRespectsWallAndCancelledHit(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        BlockPos wall = BlockPos.containing(target.position().add(0, 1, -1));
        var previousBlock = helper.getLevel().getBlockState(wall);
        Consumer<EntityHurtByGunEvent.Pre> cancel = event -> {
            if (event.getHurtEntity() == target) {
                event.setCanceled(true);
            }
        };
        try {
            helper.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            fire(helper, target.position().add(0.25, 1.1, -2), new Vec3(0, 0, 4), 20, 1);
            assertHealth(helper, CommonUtils.getDamageModel(target), EnumPlayerPart.LEFT_ARM, 100);
            helper.getLevel().setBlockAndUpdate(wall, previousBlock);
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, EntityHurtByGunEvent.Pre.class, cancel);
            fire(helper, target.position().add(0.25, 1.1, -2), new Vec3(0, 0, 4), 20, 1);
            assertHealth(helper, CommonUtils.getDamageModel(target), EnumPlayerPart.LEFT_ARM, 100);
            MinecraftForge.EVENT_BUS.unregister(cancel);
            fire(helper, target.position().add(0.25, 1.1, -2), new Vec3(0, 0, 4), 20, 1);
            assertHealth(helper, CommonUtils.getDamageModel(target), EnumPlayerPart.LEFT_ARM, 80);
            helper.succeed();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(cancel);
            helper.getLevel().setBlockAndUpdate(wall, previousBlock);
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void realShotsAllowRescueRepeatedCollapseAndDeath(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(target);
        boolean friendly = FirstAidConfig.SERVER.useFriendlyRandomDistribution.get();
        FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(false);
        try {
            fire(helper, target.position().add(0, 1.65, -2), new Vec3(0, 0, 4), 100, 1);
            helper.assertTrue(model.isCriticalDowned() && target.isAlive(), "Ранение головы должно вызвать критическое состояние");
            helper.assertTrue(model.rescueFromCriticalState(target, null, false), "New должен позволить спасение");
            helper.assertTrue(!model.isUnconscious() && model.HEAD.currentHealth > 0, "Спасение должно восстановить сознание и голову");
            fire(helper, target.position().add(0, 1.65, -2), new Vec3(0, 0, 4), model.HEAD.currentHealth, 1);
            helper.assertTrue(model.isCriticalDowned() && target.isAlive(), "Повторное ранение должно снова вызвать падение");
            // Диагональ проходит через грудь лежащей модели и через общий коллайдер New.
            fire(helper, target.position().add(0, 0.6, 2), new Vec3(0, -0.6, -2), 2000, 1);
            helper.assertTrue(!target.isAlive(), "Разрушение второй жизненно важной части должно вызвать смерть: "
                    + java.util.Arrays.stream(EnumPlayerPart.values()).map(part -> part + "=" + model.getFromEnum(part).currentHealth).toList());
            helper.succeed();
        } finally {
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(friendly);
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void friendlyModeAndTotemProtectAgainstRealShot(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(target);
        boolean friendly = FirstAidConfig.SERVER.useFriendlyRandomDistribution.get();
        try {
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(true);
            model.HEAD.currentHealth = 2;
            fire(helper, target.position().add(0, 1.65, -2), new Vec3(0, 0, 4), 20, 1);
            assertHealth(helper, model, EnumPlayerPart.HEAD, 1);
            helper.assertTrue(!model.isCriticalDowned(), "Friendly-режим должен сохранить последний HP");
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(false);
            target.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            fire(helper, target.position().add(0, 1.65, -2), new Vec3(0, 0, 4), 2, 1);
            helper.assertTrue(target.getOffhandItem().isEmpty(), "Тотем должен израсходоваться");
            helper.assertTrue(target.isAlive() && !model.isCriticalDowned() && model.HEAD.currentHealth > 0,
                    "Тотем должен сохранить жизнь и предотвратить критическое состояние");
            helper.succeed();
        } finally {
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(friendly);
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void realBulletsRespectAllArmorSlots(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        ItemStack[] armor = {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
                new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS)};
        EnumPlayerPart[] parts = {EnumPlayerPart.HEAD, EnumPlayerPart.LEFT_ARM, EnumPlayerPart.LEFT_LEG, EnumPlayerPart.LEFT_FOOT};
        Vec3[] points = {new Vec3(0, 1.65, -2), new Vec3(0.25, 1.1, -2), new Vec3(0.1, 0.4, -2), new Vec3(0.1, 0.075, -2)};
        try {
            for (int index = 0; index < slots.length; index++) {
                resetHealth(target);
                equip(target, slots[index], armor[index]);
                fire(helper, target.position().add(points[index]), new Vec3(0, 0, 4), 10, 1);
                float health = CommonUtils.getDamageModel(target).getFromEnum(parts[index]).currentHealth;
                helper.assertTrue(health > 90 && health < 100, slots[index] + " должен частично защитить " + parts[index]);
                helper.assertTrue(armor[index].getDamageValue() > 0, "Броня должна изнашиваться");
                equip(target, slots[index], ItemStack.EMPTY);
            }
            helper.succeed();
        } finally {
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void enchantmentResistanceAndMorphineKeepTheirDamageRules(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        try {
            ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
            equip(target, EquipmentSlot.CHEST, chest);
            Vec3 start = target.position().add(0.25, 1.1, -2);
            fire(helper, start, new Vec3(0, 0, 4), 10, 1);
            float plain = CommonUtils.getDamageModel(target).LEFT_ARM.currentHealth;
            resetHealth(target);
            chest.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
            fire(helper, start, new Vec3(0, 0, 4), 10, 1);
            helper.assertTrue(CommonUtils.getDamageModel(target).LEFT_ARM.currentHealth > plain,
                    "Защитное зачарование должно дополнительно уменьшить урон");
            equip(target, EquipmentSlot.CHEST, ItemStack.EMPTY);
            resetHealth(target);
            target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 0));
            fire(helper, start, new Vec3(0, 0, 4), 10, 1);
            float expected = 100 - 2.5f - 7.5f * (1 - FirstAidConfig.SERVER.resistanceReductionPercentPerLevel.get() / 100f);
            assertHealth(helper, CommonUtils.getDamageModel(target), EnumPlayerPart.LEFT_ARM, expected);
            target.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            resetHealth(target);
            target.addEffect(new MobEffectInstance(RegistryObjects.MORPHINE_EFFECT.get(), 200, 0));
            fire(helper, start, new Vec3(0, 0, 4), 10, 1);
            assertHealth(helper, CommonUtils.getDamageModel(target), EnumPlayerPart.LEFT_ARM, 90);
            helper.assertTrue(target.hasEffect(RegistryObjects.MORPHINE_EFFECT.get()), "Попадание не должно снимать морфин");
            helper.succeed();
        } finally {
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void firstAidCancellationRestoresHealthAndNextShotWorks(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        AbstractPlayerDamageModel model = CommonUtils.getDamageModel(target);
        // Для проверки загрузки отменённого состояния используем штатные лимиты здоровья New.
        model.deserializeNBT(new PlayerDamageModel().serializeNBT());
        Map<EnumPlayerPart, Float> before = new HashMap<>();
        for (EnumPlayerPart part : EnumPlayerPart.values()) {
            before.put(part, model.getFromEnum(part).currentHealth);
        }
        AtomicInteger cancelled = new AtomicInteger();
        Consumer<FirstAidLivingDamageEvent> cancel = event -> {
            if (event.getEntity() == target) {
                cancelled.incrementAndGet();
                event.setCanceled(true);
            }
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, FirstAidLivingDamageEvent.class, cancel);
        try {
            fire(helper, target.position().add(0.25, 1.1, -2), new Vec3(0, 0, 4), 2, 1);
            helper.assertTrue(cancelled.get() == 2, "New должен отменить обе составляющие пули");
            for (var part : before.entrySet()) {
                assertHealth(helper, model, part.getKey(), part.getValue());
            }
            MinecraftForge.EVENT_BUS.unregister(cancel);
            fire(helper, target.position().add(0.25, 1.1, -2), new Vec3(0, 0, 4), 2, 1);
            assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, before.get(EnumPlayerPart.LEFT_ARM) - 2);
            helper.succeed();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(cancel);
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void fallFireAndMeleeStillUseFirstAid(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        float[] incoming = {0};
        Consumer<LivingHurtEvent> observer = event -> {
            if (event.getEntity() == target) {
                incoming[0] += event.getAmount();
            }
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingHurtEvent.class, observer);
        try {
            Zombie attacker = new Zombie(helper.getLevel());
            attacker.setPos(target.position().add(0, 0, -2));
            for (var source : List.of(target.damageSources().fall(), target.damageSources().inFire(), target.damageSources().mobAttack(attacker))) {
                resetHealth(target);
                incoming[0] = 0;
                target.hurt(source, 10);
                float health = 0;
                for (var part : CommonUtils.getDamageModel(target)) {
                    health += part.currentHealth;
                }
                // Vanilla учитывает сложность для удара моба до LivingHurtEvent.
                helper.assertTrue(incoming[0] > 0 && Math.abs(800 - health - incoming[0]) < 0.001f,
                        source.getMsgId() + ": входящий урон=" + incoming[0] + ", снято=" + (800 - health));
            }
            helper.succeed();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(observer);
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void realShotsDistinguishBothSidesOfBodyPartBoundaries(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        Vec3[] points = {new Vec3(0.199, 1.1, -2), new Vec3(0.201, 1.1, -2),
                new Vec3(0, 1.499, -2), new Vec3(0, 1.501, -2),
                new Vec3(0.1, 0.149, -2), new Vec3(0.1, 0.151, -2)};
        EnumPlayerPart[] expected = {EnumPlayerPart.BODY, EnumPlayerPart.LEFT_ARM,
                EnumPlayerPart.BODY, EnumPlayerPart.HEAD, EnumPlayerPart.LEFT_FOOT, EnumPlayerPart.LEFT_LEG};
        try {
            for (int direction : new int[]{-1, 1}) {
                for (int index = 0; index < points.length; index++) {
                    resetHealth(target);
                    fire(helper, target.position().add(points[index].x, points[index].y, 2 * direction),
                            new Vec3(0, 0, -4 * direction), 10, 1);
                    assertHealth(helper, CommonUtils.getDamageModel(target), expected[index], 90);
                }
            }
            helper.succeed();
        } finally {
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void realExplosionCanCauseCriticalCondition(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(target);
        boolean friendly = FirstAidConfig.SERVER.useFriendlyRandomDistribution.get();
        FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(false);
        try {
            model.HEAD.currentHealth = 1;
            Vec3 center = target.position().add(0, 1.65, 0);
            helper.getLevel().explode(null, center.x, center.y, center.z, 2, Level.ExplosionInteraction.NONE);
            helper.assertTrue(model.isCriticalDowned() && target.isAlive(), "Взрыв должен вызвать критическое состояние New");
            helper.succeed();
        } finally {
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(friendly);
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void collapseDuringRealShotDoesNotMoveItsPiercingComponent(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(target);
        boolean friendly = FirstAidConfig.SERVER.useFriendlyRandomDistribution.get();
        FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(false);
        try {
            model.HEAD.currentHealth = 1;
            fire(helper, target.position().add(0, 1.65, -2), new Vec3(0, 0, 4), 20, 1);
            helper.assertTrue(model.isCriticalDowned(), "Первая составляющая должна вызвать падение");
            for (EnumPlayerPart part : EnumPlayerPart.values()) {
                assertHealth(helper, model, part, part == EnumPlayerPart.HEAD ? 0 : 100);
            }
            helper.succeed();
        } finally {
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(friendly);
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void successiveExplosionsChangeSideAndKeepBrokenFootEnergy(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        AbstractPlayerDamageModel model = CommonUtils.getDamageModel(target);
        float[] incoming = {0};
        Consumer<LivingHurtEvent> observer = event -> {
            if (event.getEntity() == target) {
                incoming[0] += event.getAmount();
            }
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingHurtEvent.class, observer);
        try {
            for (int side : new int[]{-1, 1}) {
                resetHealth(target);
                Vec3 center = target.position().add(side * 0.3, 1.1, 0);
                helper.getLevel().explode(null, center.x, center.y, center.z, 2, Level.ExplosionInteraction.NONE);
                helper.assertTrue(side < 0 ? model.RIGHT_ARM.currentHealth < model.LEFT_ARM.currentHealth
                                : model.LEFT_ARM.currentHealth < model.RIGHT_ARM.currentHealth,
                        "Каждый взрыв должен использовать свой центр");
            }
            resetHealth(target);
            model.LEFT_FOOT.currentHealth = 0;
            incoming[0] = 0;
            Vec3 center = target.position().add(0.1, 0.075, 0);
            helper.getLevel().explode(null, center.x, center.y, center.z, 2, Level.ExplosionInteraction.NONE);
            float health = 0;
            for (var part : model) {
                health += part.currentHealth;
            }
            helper.assertTrue(incoming[0] > 0 && Math.abs(700 - health - incoming[0]) < 0.001f,
                    "Настоящий взрыв не должен терять урон в разрушенной стопе");
            helper.succeed();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(observer);
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void globalAbsorptionProtectsAgainstBulletAndExplosion(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        AbstractPlayerDamageModel model = CommonUtils.getDamageModel(target);
        try {
            target.setAbsorptionAmount(12);
            fire(helper, target.position().add(0.25, 1.1, -2), new Vec3(0, 0, 4), 20, 1);
            helper.assertTrue(target.getAbsorptionAmount() == 0, "Поглощение должно полностью израсходоваться пулей");
            assertHealth(helper, model, EnumPlayerPart.LEFT_ARM, 92);

            resetHealth(target);
            target.setAbsorptionAmount(100);
            Vec3 center = target.position().add(0.3, 1.1, 0);
            helper.getLevel().explode(null, center.x, center.y, center.z, 2, Level.ExplosionInteraction.NONE);
            helper.assertTrue(target.getAbsorptionAmount() < 100, "Взрыв должен расходовать глобальное поглощение");
            for (EnumPlayerPart part : EnumPlayerPart.values()) {
                assertHealth(helper, model, part, 100);
            }
            helper.succeed();
        } finally {
            target.setAbsorptionAmount(0);
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void teamFriendlyFireIsRespectedByEntityUtilMixin(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        ServerPlayer shooter = DamageGameTests.createPlayer(helper);
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        String teamName = "tacz_new_compat_ff_test";
        PlayerTeam team = scoreboard.getPlayerTeam(teamName);
        if (team == null) {
            team = scoreboard.addPlayerTeam(teamName);
        }
        boolean previousConfig = AmmoConfig.IGNORE_TEAM_FRIENDLY_FIRE.get();
        try {
            AmmoConfig.IGNORE_TEAM_FRIENDLY_FIRE.set(true);
            team.setAllowFriendlyFire(false);
            scoreboard.addPlayerToTeam(target.getScoreboardName(), team);
            scoreboard.addPlayerToTeam(shooter.getScoreboardName(), team);

            fireWithShooter(helper, shooter, target.position().add(0.25, 1.1, -2), new Vec3(0, 0, 4), 20, 1);
            assertHealth(helper, CommonUtils.getDamageModel(target), EnumPlayerPart.LEFT_ARM, 100);

            team.setAllowFriendlyFire(true);
            fireWithShooter(helper, shooter, target.position().add(0.25, 1.1, -2), new Vec3(0, 0, 4), 20, 1);
            assertHealth(helper, CommonUtils.getDamageModel(target), EnumPlayerPart.LEFT_ARM, 80);
            helper.succeed();
        } finally {
            AmmoConfig.IGNORE_TEAM_FRIENDLY_FIRE.set(previousConfig);
            scoreboard.removePlayerTeam(team);
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void footBulletSpilloverFlowsThroughLegAndRespectsBrokenLegRatio(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        AbstractPlayerDamageModel model = CommonUtils.getDamageModel(target);
        try {
            model.LEFT_FOOT.currentHealth = 0;
            model.LEFT_LEG.currentHealth = 4;
            fire(helper, target.position().add(0.1, 0.075, -2), new Vec3(0, 0, 4), 20, 1);
            assertHealth(helper, model, EnumPlayerPart.LEFT_FOOT, 0);
            assertHealth(helper, model, EnumPlayerPart.LEFT_LEG, 0);
            assertHealth(helper, model, EnumPlayerPart.BODY, 90);

            resetHealth(target);
            model.LEFT_FOOT.currentHealth = 0;
            model.LEFT_LEG.currentHealth = 0;
            fire(helper, target.position().add(0.1, 0.075, -2), new Vec3(0, 0, 4), 20, 1);
            assertHealth(helper, model, EnumPlayerPart.BODY, 92);
            helper.succeed();
        } finally {
            target.discard();
        }
    }

    @GameTest(template = "empty")
    public static void friendlyModeProtectsLimbSpilloverToBody(GameTestHelper helper) {
        ServerPlayer target = createTarget(helper);
        PlayerDamageModel model = (PlayerDamageModel) CommonUtils.getDamageModel(target);
        boolean friendly = FirstAidConfig.SERVER.useFriendlyRandomDistribution.get();
        try {
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(true);
            model.LEFT_ARM.currentHealth = 0;
            model.BODY.currentHealth = 2;
            fire(helper, target.position().add(0.25, 1.1, -2), new Vec3(0, 0, 4), 20, 1);
            assertHealth(helper, model, EnumPlayerPart.BODY, 1);
            helper.assertTrue(!model.isCriticalDowned(), "Friendly-режим должен защищать корпус при переливе с руки");
            helper.succeed();
        } finally {
            FirstAidConfig.SERVER.useFriendlyRandomDistribution.set(friendly);
            target.discard();
        }
    }

    static void equip(ServerPlayer target, EquipmentSlot slot, ItemStack stack) {
        target.getAttributes().removeAttributeModifiers(target.getItemBySlot(slot).getAttributeModifiers(slot));
        target.setItemSlot(slot, stack);
        target.getAttributes().addTransientAttributeModifiers(stack.getAttributeModifiers(slot));
    }

    static ServerPlayer createTarget(GameTestHelper helper) {
        ServerPlayer player = DamageGameTests.createPlayer(helper);
        // Проходит штатная защита после появления; hurt и обработчики модов не подменяются.
        for (int tick = 0; tick < 61; tick++) {
            player.tick();
        }
        resetHealth(player);
        helper.getLevel().addNewPlayer(player);
        return player;
    }

    static void resetHealth(ServerPlayer player) {
        player.invulnerableTime = 0;
        CommonUtils.getDamageModel(player).forEach(part -> {
            part.setMaxHealth(100);
            part.currentHealth = 100;
        });
    }

    static void fire(GameTestHelper helper, Vec3 start, Vec3 velocity, float damage, int pierce) {
        fireWithShooter(helper, DamageGameTests.createPlayer(helper), start, velocity, damage, pierce);
    }

    static void fireWithShooter(GameTestHelper helper, ServerPlayer shooter, Vec3 start, Vec3 velocity, float damage, int pierce) {
        boolean pvp = helper.getLevel().getServer().isPvpAllowed();
        helper.getLevel().getServer().setPvpAllowed(true);
        try {
            EntityKineticBullet bullet = bullet(helper, shooter, start, damage, pierce);
            try {
                bullet.setDeltaMovement(velocity);
                // Настоящий тик TaCZ сам ищет столкновение и вызывает урон; координату попадания не задаём.
                bullet.tick();
            } finally {
                bullet.discard();
            }
        } finally {
            helper.getLevel().getServer().setPvpAllowed(pvp);
        }
    }

    private static EntityKineticBullet bullet(GameTestHelper helper, ServerPlayer shooter, Vec3 start, float damage, int pierce) {
        shooter.setPos(start.add(3, 0, 0));
        ResourceLocation gunId = new ResourceLocation("tacz", "ak47");
        var gunData = TimelessAPI.getCommonGunIndex(gunId).orElseThrow().getGunData();
        var gun = GunItemBuilder.create().setId(gunId).build();
        var cache = new AttachmentCacheProperty();
        cache.eval(gun, gunData);
        cache.setCache(GunProperties.DAMAGE, new LinkedList<>(List.of(new ExtraDamage.DistanceDamagePair(Float.POSITIVE_INFINITY, damage))));
        cache.setCache(GunProperties.EFFECTIVE_RANGE, Float.POSITIVE_INFINITY);
        cache.setCache(GunProperties.ARMOR_IGNORE, 0.25f);
        cache.setCache(GunProperties.HEADSHOT_MULTIPLIER, 1f);
        cache.setCache(GunProperties.PIERCE, pierce);
        IGunOperator.fromLivingEntity(shooter).getDataHolder().cacheProperty = cache;
        EntityKineticBullet bullet = new EntityKineticBullet(helper.getLevel(), shooter, gun,
                gunData.getAmmoId(), gunId, false, gunData, gunData.getBulletData());
        bullet.setPos(start);
        return bullet;
    }
}
