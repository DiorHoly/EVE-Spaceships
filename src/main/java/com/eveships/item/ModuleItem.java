package com.eveships.item;

import com.eveships.core.ModuleDef;
import com.eveships.core.ShipDatabase;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/** A ship module. The module definition id is baked into the item instance. */
public class ModuleItem extends Item {
    public final String moduleId;

    public ModuleItem(String moduleId) {
        super(new Item.Properties().stacksTo(16).rarity(Rarity.COMMON));
        this.moduleId = moduleId;
    }

    public ModuleDef def() {
        return ShipDatabase.module(moduleId);
    }

    @Override
    public Component getName(ItemStack stack) {
        ModuleDef def = def();
        return Component.translatable("module.eveships." + moduleId,
                def == null ? moduleId : def.name);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        ModuleDef def = def();
        if (def == null) {
            tooltip.add(Component.literal("Unknown module: " + moduleId).withStyle(ChatFormatting.RED));
            return;
        }
        tooltip.add(Component.translatable("tooltip.eveships.category",
                Component.translatable("modulecategory.eveships." + def.category())).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.eveships.group",
                Component.translatable("modulegroup.eveships." + def.group())).withStyle(ChatFormatting.DARK_GRAY));
        if (def.powergrid > 0) {
            tooltip.add(Component.translatable("tooltip.eveships.pg_cost", fmt(def.powergrid)).withStyle(ChatFormatting.GOLD));
        }
        if (def.cpu > 0) {
            tooltip.add(Component.translatable("tooltip.eveships.cpu_cost", fmt(def.cpu)).withStyle(ChatFormatting.AQUA));
        }
        if (def.capacitorUse > 0 && def.cycleTime > 0) {
            tooltip.add(Component.translatable("tooltip.eveships.cap_cycle", fmt(def.capacitorUse), fmt(def.cycleTime)).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        for (Map.Entry<String, Double> e : def.attributes.entrySet()) {
            tooltip.add(Component.translatable("attr.eveships." + e.getKey(), fmt(e.getValue())).withStyle(ChatFormatting.GRAY));
        }
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.2f", v);
    }
}
