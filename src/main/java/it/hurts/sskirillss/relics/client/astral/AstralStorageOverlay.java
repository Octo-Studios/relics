package it.hurts.sskirillss.relics.client.astral;

import com.mojang.blaze3d.platform.InputConstants;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.init.RelicsHotkeys;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SManageAstralSatchel;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SManageAstralSatchel.Action;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = Relics.MODID, value = Dist.CLIENT)
public class AstralStorageOverlay {
    private static final Minecraft MC = Minecraft.getInstance();

    private static AstralStorageOverlay active;
    private static RenderTooltipEvent.Pre hoveredTooltip;
    private static int button = -1;

    private final AbstractContainerScreen<?> screen;
    private final Slot slot;
    private final AstralStorageView view;
    private final Map<Integer, Slot> dragSlots = new LinkedHashMap<>();

    private boolean overField;
    private ScreenEvent.MouseButtonPressed.Pre inventoryPress;
    private UUID pickup;
    private AstralStorageView.Icon lastClick;
    private long lastClickTime;

    private AstralStorageOverlay(AbstractContainerScreen<?> screen, Slot slot, int x, int y) {
        this.screen = screen;
        this.slot = slot;
        this.view = new AstralStorageView(screen, slot.getItem(), x, y, hoveredTooltip);
    }

    public static boolean isMouseOver() {
        return active != null && (active.overField || active.view.getHeld() != null);
    }

    public static void animatePickup(GuiGraphics graphics, ItemStack stack) {
        if (active == null || active.pickup == null || active.screen.getMenu().getCarried() != stack)
            return;

        var scale = active.view.getItemScale(active.pickup);

        graphics.pose().last().pose().scale(scale, scale, 1F);
    }

    private static Slot hoveredSlot(AbstractContainerScreen<?> screen) {
        var slot = screen.getSlotUnderMouse();

        if (slot instanceof CreativeModeInventoryScreen.SlotWrapper wrapper)
            return wrapper.target;

        if (screen instanceof CreativeModeInventoryScreen && slot != null) {
            var menu = MC.player.inventoryMenu;
            var index = menu.findSlot(slot.container, slot.getContainerSlot());

            return index.isPresent() ? menu.getSlot(index.getAsInt()) : null;
        }

        return slot;
    }

    private static boolean canOpen(Slot slot) {
        return AstralSatchelItem.canManage(MC.player, slot) && slot.isActive() && !slot.isFake()
                && slot.allowModification(MC.player) && !MC.player.isSpectator();
    }

    private static void close() {
        if (active == null)
            return;

        active.view.release();

        active = null;
    }

    @SubscribeEvent
    public static void onRender(ContainerScreenEvent.Render.Foreground event) {
        hoveredTooltip = null;

        if (active == null)
            return;

        var screen = event.getContainerScreen();

        if (active.screen != screen || !canOpen(active.slot)) {
            close();

            return;
        }

        var x = event.getMouseX();
        var y = event.getMouseY();

        var graphics = event.getGuiGraphics();
        var pose = graphics.pose();

        if (!active.dragSlots.isEmpty() && active.view.getHeld() != null) {
            if (!active.view.contains(x, y))
                active.addDragSlot(hoveredSlot(screen));

            active.renderDistribution(graphics);
        }

        pose.pushPose();
        pose.translate(-screen.getGuiLeft(), -screen.getGuiTop(), 0F);

        active.view.render(graphics, screen, active.slot.getItem(), x, y);

        pose.popPose();

        if (active.view.isClosed())
            close();
        else
            active.overField = active.view.contains(x, y);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTooltip(RenderTooltipEvent.Pre event) {
        if (AstralTooltip.isRenderingEntry())
            return;

        if (event.getItemStack().getItem() instanceof AstralSatchelItem && MC.screen instanceof AbstractContainerScreen<?>)
            hoveredTooltip = event;

        if (active != null && (!active.view.isReady() || isMouseOver()
                || event.getItemStack() == active.slot.getItem() && !RelicsHotkeys.isHeld(RelicsHotkeys.RESEARCH_RELIC)))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRenderPost(ScreenEvent.Render.Post event) {
        if (active == null || active.screen != event.getScreen() || !active.overField || !active.view.isReady()
                || button != -1 || active.view.getHeld() != null || !active.screen.getMenu().getCarried().isEmpty())
            return;

        var selected = active.view.getHovered();

        if (selected != null)
            AstralTooltip.render(event.getGuiGraphics(), selected.entry(), event.getMouseX(), event.getMouseY());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPress(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen))
            return;

        var x = Mth.floor(event.getMouseX());
        var y = Mth.floor(event.getMouseY());

        var click = event.getButton();
        var carried = screen.getMenu().getCarried();
        var source = hoveredSlot(screen);

        var same = active != null && source == active.slot;
        var overWindow = active != null && active.view.contains(x, y);
        var held = active == null ? null : active.view.getHeld();
        var previous = active == null ? null : active.lastClick;

        if (active != null) {
            active.pickup = null;
            active.lastClick = null;
        }

        if (button == -1 && click == 1 && !Screen.hasShiftDown() && (held == null || same)
                && (!overWindow || same && !active.view.isReady()) && canOpen(source)) {
            if (same)
                active.view.toggle(hoveredTooltip != null && hoveredTooltip.getItemStack() == source.getItem() ? hoveredTooltip : null);
            else {
                close();

                active = new AstralStorageOverlay(screen, source, x, y);
            }

            button = click;

            event.setCanceled(true);

            return;
        }

        if (overWindow || held != null) {
            event.setCanceled(true);

            if (button != -1)
                return;

            button = click;

            if (!active.view.isReady())
                return;

            var selected = active.view.pick(x, y);

            if (active.shortcut(InputConstants.Type.MOUSE.getOrCreate(click), selected) || click > 1)
                return;

            if (!overWindow) {
                active.addDragSlot(source);

                return;
            }

            var now = Util.getMillis();

            if (click == 0 && !Screen.hasShiftDown() && previous != null && previous.contains(x, y)
                    && now - active.lastClickTime < GuiEventListener.DOUBLE_CLICK_THRESHOLD_MS) {
                active.send(Action.COLLECT, previous.entry().id(), x, y);

                active.view.hold(null);

                return;
            }

            if (held != null && click == 0 && selected == null && held.contains(x, y))
                active.view.hold(null);
            else if ((held != null || !carried.isEmpty()) && !active.view.isBorder(x, y))
                active.send(click == 1 ? Action.PLACE_ONE : Action.PLACE, selected == null ? null : selected.entry().id(), x, y);
            else if (selected != null) {
                var entry = selected.entry();

                if (click == 1)
                    active.send(Action.PICKUP_ONE, entry.id(), x, y);
                else if (Screen.hasShiftDown())
                    active.send(Action.QUICK_MOVE, entry.id(), x, y);
                else {
                    active.lastClick = selected;
                    active.lastClickTime = now;

                    if (entry.amount() > entry.stack().getMaxStackSize())
                        active.view.hold(selected);
                    else
                        active.send(Action.PICKUP, entry.id(), x, y);
                }
            } else if (click == 0)
                active.view.startDrag(x, y);

            return;
        }

        if (active == null)
            return;

        if (!carried.isEmpty()) {
            if (screen.getSlotUnderMouse() != null)
                active.inventoryPress = event;

            return;
        }

        if (active.view.isReady() && click == 0 && Screen.hasShiftDown() && source != null && source.container == MC.player.getInventory()
                && source.hasItem() && !(source.getItem().getItem() instanceof AstralSatchelItem)) {
            var point = active.view.freePosition();

            button = click;

            active.send(Action.QUICK_MOVE, null, point.x, point.y, source.index);

            event.setCanceled(true);
        }
    }

    private void addDragSlot(Slot target) {
        var entry = view.getHeld().entry();

        if (target != null && target != slot && target.container == MC.player.getInventory() && target.isActive() && !target.isFake()
                && screen.getMenu().canDragTo(target) && entry.amount() > dragSlots.size() && entry.distributionCount(target, 1, button == 1) > 0)
            dragSlots.put(target.index, screen.getSlotUnderMouse());
    }

    private void renderDistribution(GuiGraphics graphics) {
        var entry = view.getHeld().entry();
        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(0F, 0F, 110F);

        for (var target : dragSlots.values()) {
            var count = entry.distributionCount(target, dragSlots.size(), button == 1);

            if (count <= 0)
                continue;

            graphics.fill(target.x, target.y, target.x + 16, target.y + 16, 0x80FFFFFF);

            if (!target.hasItem())
                graphics.renderItem(entry.stack(), target.x, target.y);

            pose.pushPose();
            pose.translate(0F, 0F, 200F);

            AstralTooltip.drawCount(graphics, "+" + count, target.x, target.y, 0.75F, 0xFFFFFF, 1F);

            pose.popPose();
        }

        pose.popPose();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (active != null && (active.view.getHeld() != null || active.view.contains(event.getMouseX(), event.getMouseY())))
            event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDrag(ScreenEvent.MouseDragged.Pre event) {
        if (button != event.getMouseButton()) {
            if (active != null && active.view.contains(event.getMouseX(), event.getMouseY()))
                event.setCanceled(true);

            return;
        }

        if (active != null)
            active.view.drag(Mth.floor(event.getMouseX()), Mth.floor(event.getMouseY()));

        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRelease(ScreenEvent.MouseButtonReleased.Pre event) {
        if (active != null && active.inventoryPress != null && active.inventoryPress.getButton() == event.getButton()) {
            var press = active.inventoryPress;

            active.inventoryPress = null;

            if (!press.isCanceled() && active.view.contains(event.getMouseX(), event.getMouseY())) {
                active.screen.mouseReleased(press.getMouseX(), press.getMouseY(), press.getButton());

                event.setCanceled(true);
            }

            return;
        }

        if (button != event.getButton())
            return;

        if (active != null) {
            if (active.view.getHeld() != null && !active.dragSlots.isEmpty())
                active.send(button == 1 ? Action.PLACE_ONE : Action.PLACE, null, 0, 0, active.dragSlots.keySet().stream().mapToInt(Integer::intValue).toArray());

            active.dragSlots.clear();
            active.view.stopDrag();
        }

        button = -1;

        event.setCanceled(true);
    }

    private boolean shortcut(InputConstants.Key key, AstralStorageView.Icon icon) {
        var action = Action.SWAP;
        var target = -1;

        if (MC.options.keyPickItem.isActiveAndMatches(key))
            action = Action.CLONE;
        else if (MC.options.keyDrop.isActiveAndMatches(key))
            action = Screen.hasControlDown() ? Action.THROW_STACK : Action.THROW_ONE;
        else if (MC.options.keySwapOffhand.isActiveAndMatches(key))
            target = Inventory.SLOT_OFFHAND;
        else {
            for (var i = 0; i < MC.options.keyHotbarSlots.length; i++) {
                if (MC.options.keyHotbarSlots[i].isActiveAndMatches(key)) {
                    target = i;

                    break;
                }
            }

            if (target == -1)
                return false;
        }

        if (icon == null || view.getHeld() != null || !screen.getMenu().getCarried().isEmpty())
            return true;

        var entry = icon.entry();

        if (action == Action.SWAP) {
            if (entry.amount() > entry.stack().getMaxStackSize() && !MC.player.getInventory().getItem(target).isEmpty()) {
                var point = view.freePosition();

                send(action, entry.id(), point.x, point.y, target);
            } else
                send(action, entry.id(), icon.x(), icon.y(), target);
        } else if (action != Action.CLONE || MC.player.hasInfiniteMaterials())
            send(action, entry.id(), icon.x(), icon.y());

        return true;
    }

    private void send(Action action, UUID id, int x, int y, int... slots) {
        var held = view.getHeld();
        var packet = new C2SManageAstralSatchel(screen.getMenu().containerId, slot.index, action, slots, id,
                held == null ? null : held.entry().id(), view.horizontal(x), view.vertical(y));

        if (action == Action.PICKUP || action == Action.PICKUP_ONE)
            pickup = id;

        if (screen instanceof CreativeModeInventoryScreen && action != Action.THROW_ONE && action != Action.THROW_STACK)
            packet.apply(MC.player);
        else
            NetworkHandler.sendToServer(packet);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (!isMouseOver() || active.screen != event.getScreen() || event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE)
            return;

        var key = InputConstants.getKey(event.getKeyCode(), event.getScanCode());

        if (!MC.options.keyInventory.isActiveAndMatches(key) && active.shortcut(key, active.view.getHovered()))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onClose(ScreenEvent.Closing event) {
        close();

        hoveredTooltip = null;
        button = -1;
    }
}
