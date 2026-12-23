package com.eveships.item;

import com.eveships.core.ShipHull;
import com.eveships.core.ShipDatabase;
import com.eveships.entity.ShipEntity;
import com.eveships.init.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Places a pilotable ship. The hull definition id is baked into the item. */
public class ShipItem extends Item {
    public final String hullId;

    public ShipItem(String hullId) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
        this.hullId = hullId;
    }

    public ShipHull hull() {
        return ShipDatabase.ship(hullId);
    }

    @Override
    public Component getName(ItemStack stack) {
        ShipHull hull = hull();
        return Component.translatable("ship.eveships." + hullId, hull == null ? hullId : hull.name);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        ShipEntity ship = ModEntities.SHIP.get().create(level);
        if (ship == null) {
            return InteractionResult.FAIL;
        }
        ship.setHullId(hullId);
        ship.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0.0f);
        ship.setYRot(player.getYRot());
        ship.setXRot(0.0f);
        ship.unstuck(); // never deploy buried in the ground
        level.addFreshEntity(ship);
        if (!player.getAbilities().instabuild) {
            ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        ShipHull h = hull();
        if (h == null) {
            tooltip.add(Component.literal("Unknown hull: " + hullId).withStyle(ChatFormatting.RED));
            return;
        }
        tooltip.add(Component.literal(h.name).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.eveships.race",
                Component.translatable("race.eveships." + h.race)).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.eveships.class",
                Component.translatable("hullclass.eveships." + h.hullClass)).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.eveships.slots", h.slots.high, h.slots.mid, h.slots.low, h.slots.rig)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.eveships.powergrid", fmt(h.powergrid)).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.eveships.cpu", fmt(h.cpu)).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.eveships.speed", fmt(h.maxVelocity)).withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.eveships.signature", fmt(h.signatureRadius)).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.eveships.mass", fmt(h.mass), String.format("%.2f", h.agility))
                .withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.translatable("tooltip.eveships.ehp", fmt(h.shieldHP + h.armorHP + h.hullHP)).withStyle(ChatFormatting.RED));
        tooltip.add(Component.translatable("tooltip.eveships.ride_hint").withStyle(ChatFormatting.DARK_GREEN));
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.2f", v);
    }
}
