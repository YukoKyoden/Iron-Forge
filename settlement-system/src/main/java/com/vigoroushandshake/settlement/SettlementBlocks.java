package com.vigoroushandshake.settlement;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;

public final class SettlementBlocks {
    private SettlementBlocks() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SettlementSystem.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SettlementSystem.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SettlementSystem.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SettlementSystem.ID);

    public static final DeferredBlock<SettlementCoreBlock> CORE = BLOCKS.register("settlement_core",
        () -> new SettlementCoreBlock(BlockBehaviour.Properties.of().strength(4.0F, 1200.0F)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SettlementCoreBlockEntity>> CORE_BLOCK_ENTITY =
        BLOCK_ENTITIES.register("settlement_core",
            () -> BlockEntityType.Builder.of(SettlementCoreBlockEntity::new, CORE.get()).build(null));

    public static final DeferredBlock<Block> DEFENSE = BLOCKS.registerSimpleBlock("defense_marker",
        BlockBehaviour.Properties.of().strength(2.0F).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> INDUSTRY = BLOCKS.registerSimpleBlock("industry_marker",
        BlockBehaviour.Properties.of().strength(2.0F).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> LIVING = BLOCKS.registerSimpleBlock("living_marker",
        BlockBehaviour.Properties.of().strength(2.0F).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> WATCHTOWER = BLOCKS.registerSimpleBlock("watchtower_marker",
        BlockBehaviour.Properties.of().strength(3.0F).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> GATEHOUSE = BLOCKS.registerSimpleBlock("gatehouse_marker",
        BlockBehaviour.Properties.of().strength(3.0F).noCollission().noOcclusion());
    public static final DeferredBlock<Block> BALLISTA = BLOCKS.registerSimpleBlock("ballista_marker",
        BlockBehaviour.Properties.of().strength(3.0F).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> TRAP = BLOCKS.registerSimpleBlock("trap_marker",
        BlockBehaviour.Properties.of().strength(2.0F).requiresCorrectToolForDrops());

    public static final DeferredItem<BlockItem> CORE_ITEM = ITEMS.registerSimpleBlockItem("settlement_core", CORE);
    public static final DeferredItem<BlockItem> DEFENSE_ITEM = ITEMS.registerSimpleBlockItem("defense_marker", DEFENSE);
    public static final DeferredItem<BlockItem> INDUSTRY_ITEM = ITEMS.registerSimpleBlockItem("industry_marker", INDUSTRY);
    public static final DeferredItem<BlockItem> LIVING_ITEM = ITEMS.registerSimpleBlockItem("living_marker", LIVING);
    public static final DeferredItem<BlockItem> WATCHTOWER_ITEM = ITEMS.registerSimpleBlockItem("watchtower_marker", WATCHTOWER);
    public static final DeferredItem<BlockItem> GATEHOUSE_ITEM = ITEMS.registerSimpleBlockItem("gatehouse_marker", GATEHOUSE);
    public static final DeferredItem<BlockItem> BALLISTA_ITEM = ITEMS.registerSimpleBlockItem("ballista_marker", BALLISTA);
    public static final DeferredItem<BlockItem> TRAP_ITEM = ITEMS.registerSimpleBlockItem("trap_marker", TRAP);
    public static final DeferredItem<BuildersWandItem> BUILDERS_WAND = ITEMS.register("builders_wand",
        () -> new BuildersWandItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("settlements",
        () -> CreativeModeTab.builder()
            .title(Component.literal("Settlements"))
            .icon(() -> new ItemStack(CORE_ITEM.get()))
            .displayItems((parameters, output) -> {
                output.accept(CORE_ITEM.get());
                output.accept(DEFENSE_ITEM.get());
                output.accept(INDUSTRY_ITEM.get());
                output.accept(LIVING_ITEM.get());
                output.accept(WATCHTOWER_ITEM.get());
                output.accept(GATEHOUSE_ITEM.get());
                output.accept(BALLISTA_ITEM.get());
                output.accept(TRAP_ITEM.get());
                output.accept(BUILDERS_WAND.get());
            }).build());

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
    }
}
