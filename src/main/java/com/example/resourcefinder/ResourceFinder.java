package com.example.resourcefinder;

import com.example.resourcefinder.client.ResourcePickerScreen;
import com.example.resourcefinder.client.XrayState;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(ResourceFinder.MODID)
public class ResourceFinder {
    public static final String MODID = "resourcefinder";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredItem<Item> RESOURCE_FINDER = ITEMS.register("resource_finder",
            () -> new ResourceFinderItem(new Item.Properties().stacksTo(1)));

    public ResourceFinder(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        modEventBus.addListener(this::addCreative);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(RESOURCE_FINDER);
        }
    }

    public static class ResourceFinderItem extends Item {
        public ResourceFinderItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide) {
                handleClientUse(player);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }

        @OnlyIn(Dist.CLIENT)
        private void handleClientUse(Player player) {
            if (player.isShiftKeyDown()) {
                XrayState.targetBlock = null;
                player.displayClientMessage(Component.literal("§cПодсветка ресурсов отключена"), true);
            } else {
                Minecraft.getInstance().setScreen(new ResourcePickerScreen());
            }
        }
    }
}
