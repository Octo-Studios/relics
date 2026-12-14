package it.hurts.sskirillss.relics.client.astral;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.dev.chromatic_aberration.ChromaticAberration;
import it.hurts.sskirillss.relics.dev.chromatic_aberration.ChromaticAberrationManager;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SPushAstralSatchelItem;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SSetAstralSatchelActive;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SSetAstralSatchelAim;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SSyncAstralSatchelCamera;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SWithdrawAstralSatchelItem;
import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class AstralSpace {
    public static final float HIT_RADIUS = 0.65F;
    public static final float HOVER_GROWTH = 0.08F;
    public static final float TRANSITION_DURATION = 1.6F;
    public static final int WITHDRAW_ALL = -1;
    public static final int WITHDRAW_STACK = 0;

    private static final Minecraft MC = Minecraft.getInstance();
    private static final long CLOCK_START = System.nanoTime();

    private static Phase phase = Phase.NONE;
    private static boolean scene;
    private static boolean released;
    private static long phaseStart;
    private static long lastUseAt;
    private static Vec3 camera = Vec3.ZERO;
    private static Vec3 previousCamera = Vec3.ZERO;
    private static Vec3 velocity = Vec3.ZERO;
    private static Vec3 previousVelocity = Vec3.ZERO;
    private static Vec3 sentCamera = Vec3.ZERO;
    private static UUID aimedId;
    private static UUID sentAim;

    @Getter
    private static double radius = AstralSatchelItem.DEFAULT_RADIUS;
    @Getter
    private static boolean visuallyFlawless;

    private enum Phase {
        NONE, ENTER, EXIT
    }

    public static boolean isRendering() {
        return scene && phase == Phase.NONE;
    }

    public static boolean isTransitioning() {
        return scene && phase != Phase.NONE;
    }

    public static boolean isActive() {
        return scene && phase != Phase.EXIT;
    }

    public static boolean isLocked() {
        return (scene || phase != Phase.NONE) && !released;
    }

    public static boolean isEngaged() {
        return scene || phase != Phase.NONE;
    }

    public static void enter(int slot) {
        var player = MC.player;

        if (player == null || isEngaged())
            return;

        AstralSatchelItem.setSlot(player, slot);

        beginScene();

        setPhase(Phase.ENTER);

        lastUseAt = phaseStart;

        echo();

        NetworkHandler.sendToServer(new C2SSetAstralSatchelActive(true, slot));
    }

    public static void exit() {
        if (!scene || phase != Phase.NONE)
            return;

        beginExit();
        syncCamera();

        NetworkHandler.sendToServer(new C2SSetAstralSatchelActive(false, -1));
    }

    public static void beginExit() {
        if (!isActive())
            return;

        setPhase(Phase.EXIT);

        released = true;

        echo();
    }

    private static void hardExit() {
        if (MC.player != null && isEngaged() && !released)
            NetworkHandler.sendToServer(new C2SSetAstralSatchelActive(false, -1));

        endScene();

        phase = Phase.NONE;
    }

    private static void echo() {
        if (MC.player == null || MC.level == null)
            return;

        ChromaticAberrationManager.add(MC.level, ChromaticAberration.builder(MC.player)
                .radius(Integer.MAX_VALUE)
                .strength(0.045F)
                .duration(32)
                .fadeInTime(8)
                .fadeOutTime(20)
                .build());
    }

    private static void setPhase(Phase value) {
        var now = System.nanoTime();

        if (phase == Phase.ENTER && value == Phase.EXIT) {
            var remaining = (long) (TRANSITION_DURATION * 1.0E9F) - (now - phaseStart);

            phaseStart = now - Math.max(0L, remaining);
        } else
            phaseStart = now;

        phase = value;
    }

    private static void beginScene() {
        var stack = AstralSatchelItem.find(MC.player);

        updateSatchel(stack);

        scene = true;
        released = false;
        camera = AstralSatchelItem.getReturnPosition(stack, radius);
        previousCamera = camera;
        velocity = Vec3.ZERO;
        previousVelocity = Vec3.ZERO;
        sentCamera = camera;
        sentAim = null;

        AstralMotion.begin(getEntries());
        AstralFX.init();
    }

    private static void updateSatchel(ItemStack stack) {
        var satchel = (AstralSatchelItem) stack.getItem();

        radius = satchel.getRadius(MC.player, stack);
        visuallyFlawless = satchel.getRelicData(MC.player, stack).isVisuallyFlawless();
    }

    private static void endScene() {
        scene = false;
        visuallyFlawless = false;
        aimedId = null;

        if (MC.player != null)
            AstralSatchelItem.setSlot(MC.player, -1);

        AstralTooltip.reset();
        AstralMotion.reset();
        AstralFX.reset();
        AstralSceneBuffer.release();
    }

    public static int getWithdrawAmount() {
        return Screen.hasShiftDown() ? WITHDRAW_ALL : WITHDRAW_STACK;
    }

    public static void markUse() {
        lastUseAt = System.nanoTime();
    }

    public static boolean canExit() {
        return System.nanoTime() - lastUseAt > 450_000_000L;
    }

    public static void reset() {
        phase = Phase.NONE;

        endScene();
    }

    public static float getTime() {
        return (System.nanoTime() - CLOCK_START) / 1.0E9F;
    }

    public static AstralPalette getPalette() {
        return visuallyFlawless ? AstralPalette.GOLDEN : AstralPalette.DEFAULT;
    }

    public static float getCoverage() {
        var progress = ease(Mth.clamp((System.nanoTime() - phaseStart) / 1.0E9F / TRANSITION_DURATION, 0F, 1F));

        return switch (phase) {
            case NONE -> 0F;
            case ENTER -> progress;
            case EXIT -> 1F - progress;
        };
    }

    static float ease(float t) {
        return t * 0.5F + (t * t * (3F - 2F * t)) * 0.5F;
    }

    public static float getSpeed(float partialTick) {
        return Mth.lerp(partialTick, (float) previousVelocity.length(), (float) velocity.length());
    }

    public static Vec3 getCamera(float partialTick) {
        return previousCamera.lerp(camera, partialTick);
    }

    public static List<AstralSatchelItem.Entry> getEntries() {
        var player = MC.player;

        if (player == null)
            return List.of();

        return AstralSatchelItem.getEntries(AstralSatchelItem.find(player));
    }

    public static void tick() {
        var player = MC.player;
        var stack = player == null ? ItemStack.EMPTY : AstralSatchelItem.find(player);

        if (stack.isEmpty()) {
            hardExit();

            return;
        }

        updateSatchel(stack);

        var elapsed = (System.nanoTime() - phaseStart) / 1.0E9F;

        if (phase == Phase.ENTER && elapsed >= TRANSITION_DURATION) {
            setPhase(Phase.NONE);
        } else if (phase == Phase.EXIT && elapsed >= TRANSITION_DURATION) {
            endScene();

            setPhase(Phase.NONE);
        }

        if (!scene)
            return;

        previousCamera = AstralSatchelItem.clamp(camera, radius);

        var look = player.getViewVector(1F);
        var yaw = Math.toRadians(player.getYRot());
        var right = new Vec3(-Math.cos(yaw), 0D, -Math.sin(yaw));
        var options = MC.options;
        var wish = Vec3.ZERO;

        if (MC.screen == null && phase != Phase.EXIT) {
            if (options.keyUp.isDown())
                wish = wish.add(look);

            if (options.keyDown.isDown())
                wish = wish.subtract(look);

            if (options.keyRight.isDown())
                wish = wish.add(right);

            if (options.keyLeft.isDown())
                wish = wish.subtract(right);

            if (options.keyJump.isDown())
                wish = wish.add(0D, 1D, 0D);

            if (options.keyShift.isDown())
                wish = wish.subtract(0D, 1D, 0D);
        }

        var speed = options.keySprint.isDown() ? 0.09D : 0.045D;

        previousVelocity = velocity;
        velocity = velocity.scale(0.82D);

        if (wish.lengthSqr() > 1.0E-6D)
            velocity = velocity.add(wish.normalize().scale(speed));
        else if (velocity.lengthSqr() < Mth.square(LivingEntity.MIN_MOVEMENT_DISTANCE))
            velocity = Vec3.ZERO;

        camera = AstralSatchelItem.clamp(previousCamera.add(velocity), radius);

        AstralMotion.tick(getEntries());
        AstralFX.tick();

        if (phase == Phase.EXIT)
            return;

        if (player.tickCount % 2 == 0)
            syncCamera();
    }

    private static void syncCamera() {
        if (!camera.equals(sentCamera)) {
            sentCamera = camera;

            NetworkHandler.sendToServer(new C2SSyncAstralSatchelCamera(camera.toVector3f()));
        }
    }

    private static void push() {
        if (aimedId == null)
            return;

        markUse();

        NetworkHandler.sendToServer(new C2SPushAstralSatchelItem(aimedId, MC.player.getViewVector(1F).toVector3f()));
    }

    static int updateAim(List<AstralSatchelItem.Entry> entries, Vec3 origin, float partialTick) {
        var look = MC.player.getViewVector(1F);
        var reach = MC.player.entityInteractionRange() * AstralSatchelItem.REACH_MULTIPLIER;
        var best = -1;
        var bestScore = Double.MAX_VALUE;
        var bestDistance = Double.MAX_VALUE;

        for (var i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            var offset = AstralMotion.getPosition(entry, partialTick, 1F).subtract(origin);
            var along = offset.dot(look);

            if (along <= 0.2D || along > reach)
                continue;

            var miss = offset.cross(look).length();

            if (miss > HIT_RADIUS)
                continue;

            var score = miss / along;

            if (entry.id().equals(aimedId))
                score /= 1F + HOVER_GROWTH;

            if (score < bestScore || score == bestScore && along < bestDistance) {
                best = i;
                bestScore = score;
                bestDistance = along;
            }
        }

        aimedId = best < 0 ? null : entries.get(best).id();

        return best;
    }

    @EventBusSubscriber(modid = Relics.MODID, value = Dist.CLIENT)
    public static class Events {
        @SubscribeEvent
        public static void onClientTickPre(ClientTickEvent.Pre event) {
            if (AstralSpace.isActive() && !Objects.equals(aimedId, sentAim)) {
                sentAim = aimedId;

                NetworkHandler.sendToServer(new C2SSetAstralSatchelAim(Optional.ofNullable(aimedId)));
            }
        }

        @SubscribeEvent
        public static void onClientTickPost(ClientTickEvent.Post event) {
            if (AstralSpace.isEngaged())
                AstralSpace.tick();
        }

        @SubscribeEvent
        public static void onMovementInput(MovementInputUpdateEvent event) {
            if (!AstralSpace.isLocked())
                return;

            var input = event.getInput();

            input.leftImpulse = 0F;
            input.forwardImpulse = 0F;
            input.up = false;
            input.down = false;
            input.left = false;
            input.right = false;
            input.jumping = false;
            input.shiftKeyDown = false;
        }

        @SubscribeEvent
        public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
            if (!AstralSpace.isLocked() || MC.player == null)
                return;

            if (AstralSpace.isActive() && event.isUseItem()) {
                var holdsSatchel = MC.player.getItemInHand(event.getHand()).getItem() instanceof AstralSatchelItem;

                if (aimedId == null && !holdsSatchel)
                    return;

                event.setSwingHand(false);
                event.setCanceled(true);

                if (aimedId != null) {
                    AstralSpace.markUse();

                    NetworkHandler.sendToServer(new C2SWithdrawAstralSatchelItem(aimedId, AstralSpace.getWithdrawAmount()));
                } else if (AstralSpace.canExit() && AstralSatchelItem.isLocked(MC.player, AstralSatchelItem.getSlot(MC.player, event.getHand()))) {
                    AstralSpace.exit();
                }

                return;
            }

            var pushing = AstralSpace.isActive() && event.isAttack();

            event.setSwingHand(pushing);
            event.setCanceled(true);

            if (pushing)
                AstralSpace.push();
        }

        @SubscribeEvent
        public static void onPlayerClone(ClientPlayerNetworkEvent.Clone event) {
            if (AstralSpace.isEngaged())
                AstralSpace.reset();
        }

        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            AstralSpace.reset();
        }

        @SubscribeEvent
        public static void onRenderGuiPre(RenderGuiEvent.Pre event) {
            AstralTooltip.renderCounts(event.getGuiGraphics());
        }

        @SubscribeEvent
        public static void onRenderGui(RenderGuiEvent.Post event) {
            AstralTooltip.render(event.getGuiGraphics());
        }
    }
}
