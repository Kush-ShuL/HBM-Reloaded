package com.hbm.item.singularity;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SourceSingularityContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("hbm");
    public static final DeferredItem<SourceSingularityItem> PROTO = variant("singularity_proto", SourceSingularityItem.Kind.PROTO);
    public static final DeferredItem<SourceSingularityItem> SINGULARITY = variant("singularity", SourceSingularityItem.Kind.STANDARD);
    public static final DeferredItem<SourceSingularityItem> BLACK_HOLE = variant("black_hole", SourceSingularityItem.Kind.BLACK_HOLE);
    public static final DeferredItem<SourceSingularityItem> SPARK = variant("singularity_spark", SourceSingularityItem.Kind.SPARK);
    public static final DeferredItem<SourceSingularityItem> XEN = variant("crystal_xen", SourceSingularityItem.Kind.XEN);

    private static DeferredItem<SourceSingularityItem> variant(String id, SourceSingularityItem.Kind kind) {
        return ITEMS.register(id, () -> new SourceSingularityItem(kind));
    }

    public static void register(IEventBus bus) {
        for (String retired : List.of("singularity_counter_resonant", "singularity_super_heated")) {
            ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath("hbm", retired), SINGULARITY.getId());
        }
        ITEMS.register(bus);
    }

    public static List<ItemStack> creativeStacks(String tab) {
        return tab.equals("control") ? List.of(PROTO, SINGULARITY, BLACK_HOLE, SPARK, XEN).stream()
                .map(item -> new ItemStack(item.get())).toList() : List.of();
    }

    private SourceSingularityContent() {}
}
