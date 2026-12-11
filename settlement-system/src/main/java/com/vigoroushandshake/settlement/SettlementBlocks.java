package com.vigoroushandshake.settlement;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;
import net.minecraft.core.registries.Registries;

public final class SettlementBlocks {
    private SettlementBlocks() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SettlementSystem.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SettlementSystem.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SettlementSystem.ID);

    public static final DeferredBlock<Block> CORE = BLOCKS.registerSimpleBlock("settlement_core",
        BlockBehaviour.Properties.of().strength(4.0F).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> DEFENSE = BLOCKS.registerSimpleBlock("defense_marker",
        BlockBehaviour.Properties.of().strength(2.0F).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> INDUSTRY = BLOCKS.registerSimpleBlock("industry_marker",
        BlockBehaviour.Properties.of().strength(2.0F).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> LIVING = BLOCKS.registerSimpleBlock("living_marker",
        BlockBehaviour.Properties.of().strength(2.0F).requiresCorrectToolForDrops());

    public static final DeferredItem<BlockItem> CORE_ITEM = ITEMS.registerSimpleBlockItem("settlement_core", CORE);
    public static final DeferredItem<BlockItem> DEFENSE_ITEM = ITEMS.registerSimpleBlockItem("defense_marker", DEFENSE);
    public static final DeferredItem<BlockItem> INDUSTRY_ITEM = ITEMS.registerSimpleBlockItem("industry_marker", INDUSTRY);
    public static final DeferredItem<BlockItem> LIVING_ITEM = ITEMS.registerSimpleBlockItem("living_marker", LIVING);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("settlements",
        () -> CreativeModeTab.builder()
            .title(Component.literal("Settlements"))
            .icon(() -> new ItemStack(CORE_ITEM.get()))
            .displayItems((parameters, output) -> {
                output.accept(CORE_ITEM.get());
                output.accept(DEFENSE_ITEM.get());
                output.accept(INDUSTRY_ITEM.get());
                output.accept(LIVING_ITEM.get());
            }).build());

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
