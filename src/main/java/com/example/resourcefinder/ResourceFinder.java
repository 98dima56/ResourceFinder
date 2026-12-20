package com.example.resourcefinder;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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

    public static class XrayState {
        @Nullable
        public static Block targetBlock = null;
    }

    @OnlyIn(Dist.CLIENT)
    public static class ResourcePickerScreen extends Screen {
        private EditBox searchBox;
        private final List<Block> allBlocks = new ArrayList<>();
        private final List<Block> filteredBlocks = new ArrayList<>();
        private int scrollOffset = 0;
        private static final int VISIBLE_ROWS = 8;

        public ResourcePickerScreen() {
            super(Component.literal("Выбор ресурса для поиска"));
            for (Block block : BuiltInRegistries.BLOCK) {
                if (block != Blocks.AIR && block.asItem() != Items.AIR) {
                    allBlocks.add(block);
                }
            }
        }

        @Override
        protected void init() {
            int centerX = this.width / 2;
            this.searchBox = new EditBox(this.font, centerX - 100, 25, 200, 20, Component.literal("Поиск..."));
            this.searchBox.setResponder(text -> {
                this.scrollOffset = 0;
                updateFilter(text);
            });
            this.addRenderableWidget(this.searchBox);
            this.setInitialFocus(this.searchBox);

            this.addRenderableWidget(Button.builder(Component.literal("Выключить подсветку"), btn -> {
                XrayState.targetBlock = null;
                this.onClose();
            }).bounds(centerX - 100, this.height - 30, 200, 20).build());

            updateFilter("");
        }

        private void updateFilter(String query) {
            filteredBlocks.clear();
            String q = query.toLowerCase(Locale.ROOT).trim();
            for (Block block : allBlocks) {
                String name = block.getName().getString().toLowerCase(Locale.ROOT);
                String id = BuiltInRegistries.BLOCK.getKey(block).toString().toLowerCase(Locale.ROOT);
                if (q.isEmpty() || name.contains(q) || id.contains(q)) {
                    filteredBlocks.add(block);
                }
            }
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            int maxScroll = Math.max(0, filteredBlocks.size() - VISIBLE_ROWS);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.signum(scrollY)));
            return true;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int centerX = this.width / 2;
            int startY = 55;
            for (int i = 0; i < VISIBLE_ROWS; i++) {
                int index = scrollOffset + i;
                if (index >= filteredBlocks.size()) break;
                int y = startY + i * 22;
                if (mouseX >= centerX - 110 && mouseX <= centerX + 110 && mouseY >= y && mouseY <= y + 20) {
                    Block selected = filteredBlocks.get(index);
                    XrayState.targetBlock = selected;
                    if (Minecraft.getInstance().player != null) {
                        Minecraft.getInstance().player.displayClientMessage(
                                Component.literal("§aПоиск ресурса: §f" + selected.getName().getString()), true);
                    }
                    this.onClose();
                    return true;
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(graphics, mouseX, mouseY, partialTick);
            super.render(graphics, mouseX, mouseY, partialTick);

            int centerX = this.width / 2;
            graphics.drawCenteredString(this.font, this.title, centerX, 10, 0xFFFFFF);

            int startY = 55;
            for (int i = 0; i < VISIBLE_ROWS; i++) {
                int index = scrollOffset + i;
                if (index >= filteredBlocks.size()) break;

                Block block = filteredBlocks.get(index);
                int y = startY + i * 22;
                boolean hovered = mouseX >= centerX - 110 && mouseX <= centerX + 110 && mouseY >= y && mouseY <= y + 20;

                graphics.fill(centerX - 110, y, centerX + 110, y + 20, hovered ? 0x80555555 : 0x60222222);
                graphics.renderItem(new ItemStack(block), centerX - 106, y + 2);
                graphics.drawString(this.font, block.getName(), centerX - 84, y + 6, 0xFFFFFF);
            }
        }
    }

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static class XrayRenderer {
        private static final int RADIUS = 48;
        private static final List<BlockPos> FOUND_POSITIONS = new ArrayList<>();
        private static int tickCounter = 0;

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            Player player = mc.player;
            Level level = mc.level;

            if (player == null || level == null || XrayState.targetBlock == null) {
                FOUND_POSITIONS.clear();
                return;
            }

            boolean hasFinder = player.getInventory().contains(RESOURCE_FINDER.get().getDefaultInstance());
            if (!hasFinder) {
                FOUND_POSITIONS.clear();
                return;
            }

            if (++tickCounter % 10 != 0) return;

            FOUND_POSITIONS.clear();
            BlockPos center = player.blockPosition();

            for (BlockPos pos : BlockPos.betweenClosed(
                    center.offset(-RADIUS, -RADIUS, -RADIUS),
                    center.offset(RADIUS, RADIUS, RADIUS))) {
                if (level.getBlockState(pos).is(XrayState.targetBlock)) {
                    FOUND_POSITIONS.add(pos.immutable());
                }
            }
        }
        private static final RenderType XRAY_LINES = RenderType.create(
                "xray_lines",
                com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR_NORMAL,
                com.mojang.blaze3d.vertex.VertexFormat.Mode.LINES,
                1536,
                false,
                false,
                RenderType.CompositeState.builder()
                        .setShaderState(net.minecraft.client.renderer.RenderStateShard.RENDERTYPE_LINES_SHADER)
                        .setLineState(new net.minecraft.client.renderer.RenderStateShard.LineStateShard(java.util.OptionalDouble.of(3.0)))
                        .setLayeringState(net.minecraft.client.renderer.RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                        .setTransparencyState(net.minecraft.client.renderer.RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                        .setOutputState(net.minecraft.client.renderer.RenderStateShard.ITEM_ENTITY_TARGET)
                        .setWriteMaskState(net.minecraft.client.renderer.RenderStateShard.COLOR_DEPTH_WRITE)
                        .setCullState(net.minecraft.client.renderer.RenderStateShard.NO_CULL)
                        .setDepthTestState(net.minecraft.client.renderer.RenderStateShard.NO_DEPTH_TEST)
                        .createCompositeState(false)
        );

               @SubscribeEvent
        public static void onRenderLevel(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
            if (FOUND_POSITIONS.isEmpty() || XrayState.targetBlock == null) return;

            Minecraft mc = Minecraft.getInstance();
            Vec3 camPos = event.getCamera().getPosition();
            PoseStack poseStack = event.getPoseStack();
            MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
            VertexConsumer consumer = bufferSource.getBuffer(XRAY_LINES);

            poseStack.pushPose();
            org.joml.Quaternionf camRot = new org.joml.Quaternionf(event.getCamera().rotation()).conjugate();
            poseStack.mulPose(camRot);
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

            for (BlockPos pos : FOUND_POSITIONS) {
                LevelRenderer.renderLineBox(
                        poseStack, consumer,
                        pos.getX(), pos.getY(), pos.getZ(),
                        pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0,
                        0.0F, 1.0F, 0.4F, 1.0F
                );
            }

            poseStack.popPose();
            bufferSource.endBatch(XRAY_LINES);
        }
    }
}
