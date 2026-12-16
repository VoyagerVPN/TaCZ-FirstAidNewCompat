package ru.ranazy.tacz_firstaid_new_compat.compat.firstaid;

import ichttt.mods.firstaid.api.enums.EnumPlayerPart;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public class BodypartHitbox {

    public enum BodypartSlot {
        HEAD(EnumPlayerPart.HEAD, EquipmentSlot.HEAD),
        BODY(EnumPlayerPart.BODY, EquipmentSlot.CHEST),
        LEFT_ARM(EnumPlayerPart.LEFT_ARM, EquipmentSlot.CHEST),
        RIGHT_ARM(EnumPlayerPart.RIGHT_ARM, EquipmentSlot.CHEST),
        LEFT_LEG(EnumPlayerPart.LEFT_LEG, EquipmentSlot.LEGS),
        RIGHT_LEG(EnumPlayerPart.RIGHT_LEG, EquipmentSlot.LEGS),
        LEFT_FOOT(EnumPlayerPart.LEFT_FOOT, EquipmentSlot.FEET),
        RIGHT_FOOT(EnumPlayerPart.RIGHT_FOOT, EquipmentSlot.FEET);

        private final EnumPlayerPart part;
        private final EquipmentSlot armorSlot;

        BodypartSlot(EnumPlayerPart part, EquipmentSlot armorSlot) {
            this.part = part;
            this.armorSlot = armorSlot;
        }

        public EnumPlayerPart getPart() {
            return part;
        }

        public EquipmentSlot getArmorSlot() {
            return armorSlot;
        }

        public static BodypartSlot fromPart(EnumPlayerPart part) {
            for (BodypartSlot slot : values()) {
                if (slot.part == part) {
                    return slot;
                }
            }
            return null;
        }
    }

    private static final AABB HEAD_BOX = new AABB(-0.2, 1.5, -0.2, 0.2, 1.8, 0.2);
    private static final AABB BODY_BOX = new AABB(-0.2, 0.7, -0.15, 0.2, 1.5, 0.15);
    private static final AABB LEFT_ARM_BOX = new AABB(0.2, 0.7, -0.15, 0.4, 1.5, 0.15);
    private static final AABB RIGHT_ARM_BOX = new AABB(-0.4, 0.7, -0.15, -0.2, 1.5, 0.15);
    private static final AABB LEFT_LEG_BOX = new AABB(0.0, 0.15, -0.15, 0.2, 0.7, 0.15);
    private static final AABB RIGHT_LEG_BOX = new AABB(-0.2, 0.15, -0.15, 0.0, 0.7, 0.15);
    private static final AABB LEFT_FOOT_BOX = new AABB(0.0, 0.0, -0.2, 0.2, 0.15, 0.2);
    private static final AABB RIGHT_FOOT_BOX = new AABB(-0.2, 0.0, -0.2, 0.0, 0.15, 0.2);

    private static final BodypartSlot[] CHECK_ORDER = {
        BodypartSlot.HEAD,
        BodypartSlot.LEFT_ARM,
        BodypartSlot.RIGHT_ARM,
        BodypartSlot.LEFT_LEG,
        BodypartSlot.RIGHT_LEG,
        BodypartSlot.LEFT_FOOT,
        BodypartSlot.RIGHT_FOOT,
        BodypartSlot.BODY
    };

    public static AABB getHitbox(BodypartSlot slot) {
        return switch (slot) {
            case HEAD -> HEAD_BOX;
            case BODY -> BODY_BOX;
            case LEFT_ARM -> LEFT_ARM_BOX;
            case RIGHT_ARM -> RIGHT_ARM_BOX;
            case LEFT_LEG -> LEFT_LEG_BOX;
            case RIGHT_LEG -> RIGHT_LEG_BOX;
            case LEFT_FOOT -> LEFT_FOOT_BOX;
            case RIGHT_FOOT -> RIGHT_FOOT_BOX;
        };
    }

    @Nullable
    public static EnumPlayerPart getHitPart(Vec3 localPoint) {
        for (BodypartSlot slot : CHECK_ORDER) {
            if (getHitbox(slot).contains(localPoint)) {
                return slot.getPart();
            }
        }
        return null;
    }

    @Nullable
    public static Vec3 getHitPoint(Vec3 start, Vec3 end) {
        Vec3 closest = null;
        double distance = Double.MAX_VALUE;
        for (BodypartSlot slot : CHECK_ORDER) {
            AABB box = getHitbox(slot);
            if (box.contains(start)) {
                return start;
            }
            var hit = box.clip(start, end);
            if (hit.isPresent()) {
                double distSq = start.distanceToSqr(hit.get());
                if (distSq < distance) {
                    closest = hit.get();
                    distance = distSq;
                }
            }
        }
        if (closest == null) {
            return null;
        }
        Vec3 delta = end.subtract(start);
        if (delta.lengthSqr() < 1.0e-12) {
            return closest;
        }
        return closest.add(delta.normalize().scale(1.0e-6));
    }

    public static Vec3 getPartCenter(EnumPlayerPart part) {
        BodypartSlot slot = BodypartSlot.fromPart(part);
        if (slot == null) {
            return Vec3.ZERO;
        }
        return getHitbox(slot).getCenter();
    }

    public static EnumPlayerPart getClosestPart(Vec3 localPoint) {
        EnumPlayerPart closest = EnumPlayerPart.BODY;
        double minDistance = Double.MAX_VALUE;

        for (BodypartSlot slot : BodypartSlot.values()) {
            Vec3 center = getPartCenter(slot.getPart());
            double distance = center.distanceToSqr(localPoint);
            if (distance < minDistance) {
                minDistance = distance;
                closest = slot.getPart();
            }
        }
        return closest;
    }
}
