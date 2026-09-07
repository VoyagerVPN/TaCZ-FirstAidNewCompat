package ru.ranazy.tacz_firstaid_new_compat.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.ranazy.tacz_firstaid_new_compat.compat.firstaid.BodypartHitbox;
import ru.ranazy.tacz_firstaid_new_compat.compat.firstaid.CoordinateTransform;

@Mixin(EntityRenderDispatcher.class)
public class BodypartDebugRendererMixin {
    @Inject(method = "renderHitbox", at = @At("TAIL"))
    private static void tacZ_firstaid$drawParts(PoseStack stack, VertexConsumer vertices, Entity entity,
            float partialTick, CallbackInfo ci) {
        if (!(entity instanceof Player player)) {
            return;
        }
        for (BodypartHitbox.BodypartSlot slot : BodypartHitbox.BodypartSlot.values()) {
            AABB box = BodypartHitbox.getHitbox(slot);
            Vec3[] corners = new Vec3[8];
            for (int i = 0; i < 8; i++) {
                corners[i] = CoordinateTransform.localToWorld(new Vec3(
                        (i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY,
                        (i & 4) == 0 ? box.minZ : box.maxZ), player).subtract(player.position());
            }
            int color = switch (slot) {
                case HEAD -> 0xff5555;
                case BODY -> 0xffdd55;
                case LEFT_ARM -> 0x55ff55;
                case RIGHT_ARM -> 0x00aaaa;
                case LEFT_LEG -> 0x5599ff;
                case RIGHT_LEG -> 0xaa55ff;
                case LEFT_FOOT -> 0xff55ff;
                case RIGHT_FOOT -> 0xff9955;
            };
            // Каждое ребро проводится один раз; геометрия общая с серверным попаданием.
            for (int i = 0; i < 8; i++) {
                for (int bit : new int[]{1, 2, 4}) {
                    if ((i & bit) != 0) continue;
                    Vec3 normal = corners[i | bit].subtract(corners[i]).normalize();
                    for (Vec3 point : new Vec3[]{corners[i], corners[i | bit]}) {
                        vertices.vertex(stack.last().pose(), (float) point.x, (float) point.y, (float) point.z)
                                .color((color >> 16) & 255, (color >> 8) & 255, color & 255, 255)
                                .normal(stack.last().normal(), (float) normal.x, (float) normal.y, (float) normal.z)
                                .endVertex();
                    }
                }
            }
        }
    }
}
