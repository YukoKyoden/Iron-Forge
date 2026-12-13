package com.vigoroushandshake.settlement;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;

public final class KingdomGear {
    private KingdomGear() {}
    public static String enchantId(Holder<Enchantment> e) {
        return e.unwrapKey().map(k -> k.location().getNamespace().equals("minecraft") ? k.location().getPath() : k.location().toString()).orElse("");
    }
    public static int enchantTier(Holder<Enchantment> e,int level) {
        return KingdomGearRules.enchantTier(enchantId(e),level,e.value().getMaxLevel());
    }
    public static int required(ItemStack stack) {
        if(stack.isEmpty()) return 0;
        ResourceLocation id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        int tier=KingdomGearRules.itemTier(id.getNamespace(),id.getPath());
        String ns=id.getNamespace();
        if(ns.equals("magistuarmory")||ns.equals("epic_knights")) {
            if(stack.getItem() instanceof ArmorItem || stack.getItem() instanceof TieredItem || stack.getItem() instanceof ShieldItem)
                tier=Math.max(tier,id.getPath().contains("netherite")?3:id.getPath().contains("diamond")?2:0);
        }
        if(ns.equals("simplyswords") && stack.getItem() instanceof TieredItem && tier==0) tier=4;
        if((ns.equals("cataclysm")||ns.equals("mowziesmobs")) &&
            (stack.getItem() instanceof ArmorItem||stack.getItem() instanceof TieredItem)) tier=Math.max(tier,4);
        for(int t=1;t<=5;t++) if(stack.is(TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("settlement_system","gear/"+SettlementTier.values()[t].name().toLowerCase(java.util.Locale.ROOT))))) tier=Math.max(tier,t);
        for(var entry:EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet())
            tier=Math.max(tier,enchantTier(entry.getKey(),entry.getIntValue()));
        return tier;
    }
    public static int requiredForge(ItemStack stack) {
        if(stack.isEmpty())return 0;
        int t=required(stack);if(t>0)return t+1;
        String path=BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if(path.matches("iron_(sword|axe|pickaxe|shovel|hoe|helmet|chestplate|leggings|boots)")||
            (path.startsWith("iron_")&&(stack.getItem() instanceof TieredItem||stack.getItem() instanceof ArmorItem)))return 1;
        return 0;
    }
    public static int xpTier(ItemStack stack) {
        int tier=0;
        for(var entry:EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet())
            if(entry.getIntValue()>entry.getKey().value().getMaxLevel())
                tier=Math.max(tier,enchantTier(entry.getKey(),entry.getIntValue()));
        return tier;
    }
    public static String label(int tier) { return tier>=6?"Unsupported enchantment":SettlementTier.values()[Math.max(0,tier)].label; }
}
