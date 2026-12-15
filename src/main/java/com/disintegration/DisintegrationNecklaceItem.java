package com.disintegration;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class DisintegrationNecklaceItem extends Item {
    private static final double RANGE = 48.0;
    private static final int COOLDOWN_TICKS = 96;

    public DisintegrationNecklaceItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel) || player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.PASS;
        }

        Vec3 start = player.getEyePosition();
        Vec3 fullRangeEnd = start.add(player.getLookAngle().normalize().scale(RANGE));
        HitResult blockHit = level.clip(new ClipContext(
                start, fullRangeEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 end = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getLocation() : fullRangeEnd;
        double maxDistanceSquared = start.distanceToSqr(end);
        if (maxDistanceSquared <= 0.01) {
            return InteractionResult.PASS;
        }

        AABB searchBox = new AABB(start, end).inflate(1.0);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                player,
                start,
                end,
                searchBox,
                candidate -> candidate != player
                        && candidate instanceof LivingEntity living
                        && living.isAlive()
                        && !candidate.isSpectator(),
                maxDistanceSquared
        );
        if (entityHit == null || !(entityHit.getEntity() instanceof LivingEntity target)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer caster && SpellProtection.isProtected(caster, caster.getTeam(), target)) {
            return InteractionResult.PASS;
        }
        if (!SpellManager.start(serverLevel, player, target)) {
            return InteractionResult.PASS;
        }

        player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
        if (!player.isCreative() && !stack.isEmpty()) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(
            ItemStack itemStack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> builder,
            TooltipFlag tooltipFlag
    ) {
        builder.accept(Component.translatable("item.disintegration.disintegration_necklace.tooltip"));
        builder.accept(Component.translatable("item.disintegration.disintegration_necklace.hint"));
    }
}