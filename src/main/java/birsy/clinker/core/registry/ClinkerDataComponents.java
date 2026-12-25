package birsy.clinker.core.registry;

import birsy.clinker.common.item.components.*;
import birsy.clinker.common.ordnance.OrdnanceModifierSet;
import birsy.clinker.core.Clinker;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ClinkerDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENT_TYPES = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Clinker.MOD_ID);

    // page
    public static final Supplier<DataComponentType<PageContents>> PAGE = DATA_COMPONENT_TYPES.registerComponentType(
            "page", builder -> builder
                    .networkSynchronized(PageContents.STREAM_CODEC)
                    .persistent(PageContents.CODEC)
                    .cacheEncoding()
    );

    // ordnance
    public static final Supplier<DataComponentType<OrdnanceEffects>> ORDNANCE_EFFECTS = DATA_COMPONENT_TYPES.registerComponentType(
            "ordnance_effects",
            builder -> builder
                    .networkSynchronized(OrdnanceEffects.STREAM_CODEC)
                    .persistent(OrdnanceEffects.CODEC)
                    .cacheEncoding()
    );
    public static final Supplier<DataComponentType<OrdnanceModifierSet>> ORDNANCE_MODIFIERS = DATA_COMPONENT_TYPES.registerComponentType(
            "ordnance_modifiers",
            builder -> builder
                    .networkSynchronized(OrdnanceModifierSet.STREAM_CODEC)
                    .persistent(OrdnanceModifierSet.CODEC)
                    .cacheEncoding()
    );
    public static final Supplier<DataComponentType<FuseTimer>> FUSE_TIMER = DATA_COMPONENT_TYPES.registerComponentType(
            "fuse_timer",
            builder -> builder
                    .networkSynchronized(FuseTimer.STREAM_CODEC)
                    .persistent(FuseTimer.CODEC)
    );

    // alchemist's crossbow
    public static final Supplier<DataComponentType<LoadedItemStack>> LOADED_ITEM_STACK = DATA_COMPONENT_TYPES.registerComponentType(
            "loaded_item_stack",
            builder -> builder
                    .networkSynchronized(LoadedItemStack.STREAM_CODEC)
                    .persistent(LoadedItemStack.CODEC)
    );
    public static final Supplier<DataComponentType<CrossbowState>> CROSSBOW_STATE = DATA_COMPONENT_TYPES.registerComponentType(
            "crossbow_state",
            builder -> builder
                    .networkSynchronized(CrossbowState.STREAM_CODEC)
                    .persistent(CrossbowState.CODEC)
    );
    public static final Supplier<DataComponentType<CrossbowAttachment>> CROSSBOW_ATTACHMENT = DATA_COMPONENT_TYPES.registerComponentType(
            "crossbow_attachment",
            builder -> builder
                    .networkSynchronized(CrossbowAttachment.STREAM_CODEC)
                    .persistent(CrossbowAttachment.CODEC)
    );

    // heat duct block item
    public static final Supplier<DataComponentType<InProgressHeatDuct>> IN_PROGRESS_HEAT_DUCT = DATA_COMPONENT_TYPES.registerComponentType(
            "in_progress_heat_duct",
            builder -> builder.networkSynchronized(InProgressHeatDuct.STREAM_CODEC)
                              .persistent(InProgressHeatDuct.CODEC)
    );
}
