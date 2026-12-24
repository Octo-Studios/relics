package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.api.research.ResearchGame;
import it.hurts.sskirillss.relics.client.renderer.GlowRenderer;
import it.hurts.sskirillss.relics.client.renderer.sky.AstralSprites;
import it.hurts.sskirillss.relics.client.screen.base.IHoverableWidget;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.base.DescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import it.hurts.sskirillss.relics.client.screen.description.research.misc.ResearchLink;
import it.hurts.sskirillss.relics.client.screen.description.research.misc.ThreadTint;
import it.hurts.sskirillss.relics.client.screen.description.research.particles.FogParticles;
import it.hurts.sskirillss.relics.client.screen.description.research.particles.ResearchParticleData;
import it.hurts.sskirillss.relics.client.screen.description.research.widgets.ChangeResearchGameWidget;
import it.hurts.sskirillss.relics.client.screen.description.research.widgets.HintWidget;
import it.hurts.sskirillss.relics.client.screen.description.research.widgets.ResearchGameWidget;
import it.hurts.sskirillss.relics.client.screen.description.research.widgets.StarWidget;
import it.hurts.sskirillss.relics.client.screen.utils.ParticleStorage;
import it.hurts.sskirillss.relics.init.RelicsCoreShaders;
import it.hurts.sskirillss.relics.init.RelicsResearchScreens;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.research.PacketChangeResearchGame;
import it.hurts.sskirillss.relics.network.packets.research.PacketResearchAction;
import it.hurts.sskirillss.relics.network.packets.research.PacketResearchHint;
import it.hurts.sskirillss.relics.research.ConstellationStage;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.data.GUIRenderer;
import it.hurts.sskirillss.relics.utils.data.SpriteAnchor;
import lombok.Getter;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import javax.annotation.Nullable;
import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;

@OnlyIn(Dist.CLIENT)
public abstract class AbilityResearchScreen extends DescriptionScreen {
    protected static final int PIXEL_SIZE = ResearchTemplate.CARD_SCALE;
    protected static final int CARD_WIDTH = ResearchTemplate.CARD_WIDTH * PIXEL_SIZE;
    protected static final int CARD_HEIGHT = ResearchTemplate.CARD_HEIGHT * PIXEL_SIZE;
    protected static final float STAR_RADIUS = CARD_WIDTH * 0.12F;
    private static final int GLOW_COLOR = 0xD65AFF;
    static final int MAX_RESEARCH_PROGRESS = 40;
    static final int INK_FADE_MS = 400;

    static final int BACKGROUND_LEFT = 60;
    static final int BACKGROUND_TOP = 45;
    protected static final int PAGE_CENTER = ResearchScroll.PAGE_CENTER;
    private static final int BOARD_LEFT = PAGE_CENTER - 87 / 2;
    private static final int BOARD_TOP = ResearchScroll.SCROLL_TOP + ResearchScroll.SCROLL_HEIGHT - 4;

    private static TextureTarget panelTarget;

    private final ResearchFog fog = new ResearchFog(this);
    private final ResearchScroll scroll = new ResearchScroll(this);
    ResearchTransitions transitions;

    protected final Map<Integer, Vec2> stars = new LinkedHashMap<>();
    protected final Map<Integer, StarWidget> widgets = new LinkedHashMap<>();
    protected FogParticles fogParticles;
    protected List<ResearchLink> links = List.of();
    protected List<Consumer<ResearchGuide>> guideScenes = List.of();
    protected ResearchComponent lastResearch;
    protected ResourceLocation cardTexture;
    protected int researchProgress;
    protected float fogSpread;

    private ResearchGame game;
    private ResourceLocation gameId;
    private List<ResourceLocation> availableGames;
    private List<Integer> hintedStars = List.of();
    private String gamePrefix;
    private Language layoutLanguage;
    private ResourceLocation cardLocation;
    private ResearchCounter hoveredCounter;

    @Getter
    private boolean showingInstructions;

    @Getter
    private int availableHintCount;

    @Getter
    private boolean hintActive;

    public final String ability;

    protected AbilityResearchScreen(AbilityDescriptionScreen screen, String ability) {
        super(Minecraft.getInstance().player, screen.container, screen.slot, screen);

        this.ability = ability;
    }

    public static void open(AbilityDescriptionScreen screen, ResearchData research, List<ResourceLocation> available) {
        Minecraft.getInstance().setScreen(create(screen, research, available));
    }

    private static AbilityResearchScreen create(AbilityDescriptionScreen screen, ResearchData research, List<ResourceLocation> available) {
        var id = research.getGameId();
        var next = RelicsResearchScreens.create(id, screen, research.getAbilityData().getId());

        next.game = research.getGame();
        next.gameId = id;
        next.gamePrefix = ResearchTranslations.gamePrefix(id);
        next.availableGames = available;

        return next;
    }

    public ResearchData getResearch() {
        var relic = (IRelicItem) stack.getItem();

        return relic.getRelicData(minecraft.player, stack).getAbilitiesData().getAbilityData(ability).getResearchData();
    }

    public void updateGames(ResourceLocation selected, List<ResourceLocation> available) {
        var research = getResearch();

        if (!selected.equals(research.getGameId()))
            return;

        if (game != research.getGame())
            showGame(research, available);
        else if (!availableGames.equals(available)) {
            availableGames = available;
            updateGameButtons(research);
        }
    }

    private void showGame(ResearchData research, List<ResourceLocation> available) {
        var next = create((AbilityDescriptionScreen) screen, research, available);
        var constellation = next.game == ConstellationStage.INSTANCE;

        if (!research.isResearched())
            fog.startCardFade();

        scroll.changePage(research.isResearched());

        if (constellation)
            next.fog.startChange(hasFog());

        next.transitions = transitions;
        transitions = null;
        minecraft.setScreen(next);

        if (minecraft.screen != next) {
            if (minecraft.screen == this)
                transitions = next.transitions;
            else if (next.transitions != null)
                next.transitions.release();

            next.transitions = null;
            return;
        }

        if (constellation) {
            var particles = ParticleStorage.getParticlesData();
            var previous = particles.remove(getClass());

            if (previous != null)
                particles.computeIfAbsent(next.getClass(), key -> new ArrayList<>()).addAll(previous);
        }
    }

    protected void submitAction(List<Integer> input) {
        var research = getResearch();

        if (game == research.getGame() && research.getAbilityData().mayResearch())
            NetworkHandler.sendToServer(new PacketResearchAction(container, slot, ability, research.getGameId(), input));
    }

    public void requestGameChange(int step) {
        if (!(stack.getItem() instanceof IRelicItem))
            return;

        var research = getResearch();

        if (game == research.getGame())
            NetworkHandler.sendToServer(new PacketChangeResearchGame(container, slot, ability, research.getGameId(), step));
    }

    public void requestHints(boolean all) {
        var research = getResearch();

        if (game == research.getGame())
            NetworkHandler.sendToServer(new PacketResearchHint(container, slot, ability, research.getGameId(), all ? getAvailableHintCount() : 1, all));
    }

    protected boolean isDrawn(ResearchLink link) {
        return lastResearch.isResearched();
    }

    protected List<Integer> getHints() {
        return lastResearch.getGameState(gameId).hints();
    }

    protected List<Integer> getHintedStars() {
        return List.of();
    }

    public boolean shouldShowConnections(int star, boolean highlighted) {
        return highlighted || hintedStars.contains(star);
    }

    public int getOccupiedConnectionsCount(int index) {
        var count = 0;

        for (var link : links)
            if ((link.from() == index || link.to() == index) && isDrawn(link))
                count++;

        return count;
    }

    @Override
    protected void init() {
        super.init();

        if (transitions == null)
            transitions = new ResearchTransitions();

        if (stack == null || !(stack.getItem() instanceof IRelicItem relic))
            return;

        var data = relic.getRelicData(minecraft.player, stack).getAbilitiesData().getAbilityData(ability);
        var template = data.getTemplate();

        if (template == null)
            return;

        researchProgress = 0;
        lastResearch = null;
        layoutLanguage = null;
        clearStatusMessage();

        stars.clear();
        widgets.clear();
        fog.reset();
        ParticleStorage.getParticles(this).clear();
        fogParticles = new FogParticles(this, CARD_WIDTH, CARD_HEIGHT);

        var research = data.getResearchData();

        updateGameButtons(research);
        addRenderableWidget(scroll.createTab(false));
        addRenderableWidget(scroll.createTab(true));
        addWidget(scroll.init());

        var pattern = template.getResearchTemplate();

        for (var star : pattern.getStars().values()) {
            var pos = star.getPos().scale(PIXEL_SIZE);

            stars.put(star.getIndex(), pos);
            widgets.put(star.getIndex(), new StarWidget(cardLeft() + (int) pos.x - 9, cardTop() + (int) pos.y - 9, this, star, pattern.getConnectedStars(star).size()));
        }

        links = pattern.getLinks().entries().stream()
                .map(pair -> new ResearchLink(pair.getKey(), pair.getValue(), stars.get(pair.getKey()), stars.get(pair.getValue())))
                .toList();

        initGame(pattern);
        syncResearch(research);
    }

    private void updateGameButtons(ResearchData research) {
        children().stream()
                .filter(widget -> widget instanceof HintWidget || widget instanceof ResearchGameWidget || widget instanceof ChangeResearchGameWidget)
                .toList().forEach(this::removeWidget);

        var boardX = x + BOARD_LEFT;
        var buttonY = y + BOARD_TOP + 6;

        if (game == ConstellationStage.INSTANCE || research.isResearched()) {
            addRenderableWidget(new HintWidget(boardX + 32, buttonY, this));

            return;
        }

        var previous = research.getAdjacentGame(-1, availableGames);
        var remaining = research.getRemainingGames(availableGames).count();

        addRenderableWidget(new HintWidget(boardX + (previous == null ? 17 : 11), buttonY, this));
        addRenderableWidget(new ChangeResearchGameWidget(boardX + (previous == null ? 47 : 45), buttonY, this, remaining));

        if (previous != null) {
            addRenderableWidget(new ResearchGameWidget(boardX + 36, buttonY + 1, this, -1, previous));
            addRenderableWidget(new ResearchGameWidget(boardX + 67, buttonY + 1, this, 1, research.getAdjacentGame(1, availableGames)));
        }
    }

    protected void initGame(ResearchTemplate pattern) {

    }

    private void syncResearch(ResearchData research) {
        var component = research.getComponent();

        if (component.equals(lastResearch))
            return;

        var previous = lastResearch;
        var finished = isGameCompleted(component);

        lastResearch = component;
        availableHintCount = finished ? 0 : research.getAvailableHints().size();
        hintActive = availableHintCount > 0 && game.isHintActive(research);

        if (!research.isResearched())
            researchProgress = 0;

        if (!finished)
            syncProgress(research);
        else if (previous == null || !isGameCompleted(previous))
            onGameCompleted(previous);

        var previousHints = hintedStars;
        hintedStars = getHintedStars();

        if (previous != null) {
            var completed = component.isResearched() && !previous.isResearched();

            if (completed) {
                if (game != ConstellationStage.INSTANCE)
                    updateGameButtons(research);

                showingInstructions = false;
                scroll.changePage(true);
            } else if (!showingInstructions && component.isStarsFound() && !previous.isStarsFound())
                scroll.changePage(false);

            for (var entry : widgets.entrySet())
                if (completed || hintedStars.contains(entry.getKey()) && !previousHints.contains(entry.getKey()))
                    entry.getValue().flash();
        }
    }

    private boolean isGameCompleted(ResearchComponent component) {
        return component.isResearched() || game != ConstellationStage.INSTANCE && component.isStarsFound();
    }

    protected void syncProgress(ResearchData research) {
        for (var widget : widgets.values())
            widget.visible = false;
    }

    protected void onGameCompleted(@Nullable ResearchComponent previous) {
        for (var widget : widgets.values())
            widget.visible = true;
    }

    protected boolean isAnimating() {
        return false;
    }

    @Override
    public void rebuildWidgets() {
        stack = DescriptionUtils.gatherRelicStack(minecraft.player, slot);

        super.rebuildWidgets();
    }

    @Override
    public void tick() {
        super.tick();

        if (!(stack.getItem() instanceof IRelicItem))
            return;

        var research = getResearch();
        var next = research.getGame();

        if (next == null) {
            onClose();

            return;
        }

        if (game != next && next != ConstellationStage.INSTANCE) {
            showGame(research, availableGames);

            return;
        }

        syncResearch(research);

        if (game != next && !research.isResearched() && !isAnimating()) {
            showGame(research, List.of());

            return;
        }

        if (hasFog() && researchProgress < MAX_RESEARCH_PROGRESS)
            fogParticles.tick();

        transitions.tick(this);

        for (var widget : widgets.values())
            if (widget.visible)
                widget.onTick();

        if (research.isResearched() && researchProgress < MAX_RESEARCH_PROGRESS) {
            researchProgress++;

            if (researchProgress % 3 == 0) {
                var progress = linkProgress(0F);

                for (var link : links) {
                    var count = Mth.ceil(link.length() * progress / 4F);

                    for (var i = 0; i < count; i++)
                        spawnParticle(link.chord(progress * i / count));
                }
            }
        }
    }

    protected void spawnParticle(Vec2 point) {
        if (point.x < 0 || point.x > CARD_WIDTH || point.y < 0 || point.y > CARD_HEIGHT)
            return;

        var random = minecraft.player.getRandom();

        spawnParticle(point, 20 + random.nextInt(40 + researchProgress), random.nextFloat() * 0.025F);
    }

    protected ResearchParticleData spawnParticle(Vec2 point, int lifeTime, float verticalAcceleration) {
        var random = minecraft.player.getRandom();
        var particle = new ResearchParticleData(new Color(100 + random.nextInt(150), random.nextInt(25), 200 + random.nextInt(50)),
                cardLeft() + point.x + MathUtils.randomFloat(random), cardTop() + point.y + MathUtils.randomFloat(random),
                1F + random.nextFloat() * 0.25F, lifeTime, verticalAcceleration);

        ParticleStorage.addParticle(this, particle);

        return particle;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
        super.renderBackground(guiGraphics, pMouseX, pMouseY, pPartialTick);

        var player = minecraft.player;

        if (lastResearch == null || player == null)
            return;

        var poseStack = guiGraphics.pose();

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

        var now = Util.getMillis();

        transitions.update(now);
        fog.update(now, game == ConstellationStage.INSTANCE);
        updateResources();

        var time = player.tickCount + pPartialTick;

        RelicsCoreShaders.REVEAL_SHADER.safeGetUniform("Time").set(time / 20F);

        poseStack.pushPose();

        renderCard(guiGraphics, pMouseX, pMouseY, pPartialTick);

        var paths = new ArrayList<List<Vec2>>();

        collectPaths(paths, pPartialTick);

        if (!paths.isEmpty() || widgets.values().stream().anyMatch(widget -> widget.visible))
            renderPanel(poseStack, cardLeft(), cardTop(), CARD_WIDTH, CARD_HEIGHT, true, () -> drawGlow(paths));

        pushCard(guiGraphics);

        for (var path : paths)
            drawLink(poseStack, path, time);

        poseStack.popPose();

        for (var widget : widgets.values())
            if (widget.visible)
                widget.renderWidget(guiGraphics, pMouseX, pMouseY, pPartialTick);

        guiGraphics.disableScissor();

        poseStack.translate(0, 0, 1);

        if (hasFog() && researchProgress < MAX_RESEARCH_PROGRESS)
            fog.render(guiGraphics, paths, cursor(pMouseX, pMouseY), pPartialTick, now, game != ConstellationStage.INSTANCE && !lastResearch.isResearched());

        if (researchProgress == 0)
            renderOverlay(guiGraphics, pMouseX, pMouseY, pPartialTick);

        if (hasFog() && researchProgress < MAX_RESEARCH_PROGRESS)
            fogParticles.render(guiGraphics, cardLeft(), cardTop(), pMouseX, pMouseY, pPartialTick, fogSpread == 1F);

        RenderSystem.disableDepthTest();
        guiGraphics.blit(DescriptionTextures.RESEARCH_BACKGROUND, x + BACKGROUND_LEFT, y + BACKGROUND_TOP, 0, 0, 246, 176, 246, 176);
        RenderSystem.enableDepthTest();

        hoveredCounter = scroll.render(guiGraphics, pMouseX, pMouseY, now, pPartialTick);

        poseStack.popPose();

        RenderSystem.disableDepthTest();
        GUIRenderer.begin(DescriptionTextures.HINT_BACKGROUND, poseStack)
                .anchor(SpriteAnchor.TOP_LEFT)
                .pos(x + BOARD_LEFT, y + BOARD_TOP)
                .end();
        RenderSystem.enableDepthTest();
    }

    protected float cardBrightness(float partialTick) {
        return 0.5F + Mth.sin((minecraft.player.tickCount + partialTick) * 0.1F) * 0.1F;
    }

    protected boolean hasFog() {
        return true;
    }

    protected void renderCard(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        var brightness = cardBrightness(partialTick);

        GUIRenderer.begin(cardTexture, guiGraphics.pose())
                .anchor(SpriteAnchor.TOP_LEFT)
                .color(brightness, brightness, brightness, 1F)
                .pos(cardLeft(), cardTop())
                .texSize(CARD_WIDTH, CARD_HEIGHT)
                .end();
    }

    private float linkProgress(float partialTick) {
        return (float) Mth.smoothstep(Math.min(1F, (researchProgress - 1 + partialTick) / 10F));
    }

    protected void collectPaths(List<List<Vec2>> paths, float partialTick) {
        if (researchProgress == 0)
            return;

        var progress = linkProgress(partialTick);

        for (var link : links)
            paths.add(List.of(link.start(), link.chord(progress)));
    }

    protected void renderOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {

    }

    public void setShowingInstructions(boolean showingInstructions) {
        this.showingInstructions = showingInstructions;
        scroll.changeTab();
    }

    protected void onGoalChanged(boolean fadeCard) {
        fog.onGoalChanged(fadeCard);

        if (!showingInstructions)
            scroll.changePage(false);
    }

    protected void onSamplesChanged() {
        onSamplesChanged(Util.getMillis(), INK_FADE_MS);
    }

    protected void onSamplesChanged(long revealTime, int revealDuration) {
        if (!showingInstructions && transitions.hasScroll())
            transitions.startWindowFade(true, revealTime, revealDuration);
    }

    protected boolean isChangingSamples() {
        return transitions.isChangingSamples();
    }

    private void updateResources() {
        if (layoutLanguage != Language.getInstance()) {
            layoutLanguage = Language.getInstance();
            scroll.invalidateLayout();
            cardLocation = null;
        }

        var location = DescriptionTextures.getAbilityCardLocation(stack, ability);

        if (!location.equals(cardLocation)) {
            cardLocation = location;
            cardTexture = DescriptionTextures.resolveCardTexture(location);
        }
    }

    protected Component getStatusMessage() {
        return null;
    }

    protected void showMistake(String key) {
        scroll.status.show(gameText("message." + key));
    }

    protected void clearStatusMessage() {
        scroll.status.clear();
    }

    protected void buildGoal(GoalLayout goal) {
        goal.text(getRules());
    }

    protected final class GoalLayout {
        final List<Row> rows = new ArrayList<>();
        private int paragraphIndex;
        int height;

        public void text(Component text) {
            scroll.addGoalText(this, paragraphIndex++, text);
        }

        public void samples(int size, ObjIntConsumer<GuiGraphics> draw) {
            add(new Row(size + ResearchScroll.BURN_PADDING * 2, true, (graphics, top) -> draw.accept(graphics, top + ResearchScroll.BURN_PADDING)));
        }

        public void row(int height, ObjIntConsumer<GuiGraphics> draw) {
            add(new Row(height, false, draw));
        }

        private void add(Row row) {
            rows.add(row);
            height += row.height;
        }

        record Row(int height, boolean sample, ObjIntConsumer<GuiGraphics> draw) {
        }
    }

    protected ResearchCounter starCounter() {
        var found = 0;

        for (var widget : widgets.values())
            if (widget.visible)
                found++;

        return new ResearchCounter(ResearchCounter.Icon.STARS, "stars", found, stars.size());
    }

    protected List<ResearchCounter> getCounters() {
        return List.of();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return scroll.mouseScrolled(mouseX, mouseY, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    protected void renderInstructions(GuiGraphics graphics, float partialTick) {
        scroll.renderInstructions(graphics, partialTick, game == ConstellationStage.INSTANCE);
    }

    protected void drawSampleBurn(PoseStack pose, int left, int top, int size) {
        scroll.drawBurnedWindow(pose, left, top, size, size, ResearchScroll.BURN_PADDING);
    }

    protected String getRulesKey() {
        return getHintKey();
    }

    protected MutableComponent gameText(String path) {
        return Component.translatable(ResearchTranslations.gameKey(getRulesKey(), path));
    }

    protected Component getRules() {
        return gameText("description");
    }

    public int getHintCost() {
        return getResearch().getHintPlayerExperienceCost();
    }

    public MutableComponent getCompletionText() {
        return Component.translatable(ResearchTranslations.sharedKey("completed"));
    }

    public String getHintKey() {
        return gamePrefix;
    }

    protected void drawCorners(PoseStack pose, float centerX, float centerY, float radiusX, float radiusY, int color) {
        drawCorners(pose, centerX, centerY, radiusX, radiusY, color, DescriptionTextures.RESEARCH_SCAN_CORNER, 8);
    }

    void drawCorners(PoseStack pose, float centerX, float centerY, float radiusX, float radiusY, int color, ResourceLocation texture, int size) {
        var tint = new Color(color, true);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        for (var dx = -1; dx <= 1; dx += 2) {
            for (var dy = -1; dy <= 1; dy += 2) {
                pose.pushPose();
                pose.translate(centerX + dx * radiusX, centerY + dy * radiusY, 0F);
                pose.scale(-dx, -dy, 1F);

                GUIRenderer.begin(texture, pose)
                        .anchor(SpriteAnchor.TOP_LEFT)
                        .texSize(size, size)
                        .color(tint)
                        .end();

                pose.popPose();
            }
        }

        RenderSystem.disableBlend();
    }

    float fogRadius(float progress) {
        return fog.fogRadius(progress);
    }

    protected void closeOpening(Consumer<BufferBuilder> draw) {
        fog.closeOpening(draw);
    }

    protected void closeCircle(Vec2 point, float radius) {
        closeOpening(mask -> maskSegment(mask, point, point, radius, 1F, 1F));
    }

    protected void closePath(List<Vec2> path) {
        fog.closePath(path);
    }

    protected void drawStarMask(BufferBuilder mask, float expansion) {
        fog.drawStarMask(mask, expansion);
    }

    protected float getCursorRadius() {
        return PIXEL_SIZE * 4F;
    }

    protected void drawCursorMask(BufferBuilder mask, Vec2 cursor) {
        fog.drawCursorMask(mask, cursor);
    }

    protected void maskSegment(BufferBuilder mask, Vec2 start, Vec2 end, float radius, float startLife, float endLife) {
        fog.maskSegment(mask, start, end, radius, startLife, endLife);
    }

    protected void maskSquare(BufferBuilder mask, Vec2 center, float radius, float corner, Vec2 star, float closingRadius) {
        fog.maskSquare(mask, center, radius, corner, star, closingRadius);
    }

    void renderFog(PoseStack pose, int left, int top, int width, int height, Consumer<BufferBuilder> shapes) {
        fog.renderFog(pose, left, top, width, height, shapes);
    }

    static TextureTarget createPanelTarget() {
        var target = new TextureTarget(CARD_WIDTH, CARD_HEIGHT, false, Minecraft.ON_OSX);

        target.setFilterMode(GL11.GL_NEAREST);
        target.setClearColor(0F, 0F, 0F, 0F);

        return target;
    }

    void drawPanel(TextureTarget target, Runnable draw) {
        var clipped = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);

        if (clipped)
            GlStateManager._disableScissorTest();

        var projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        var modelView = RenderSystem.getModelViewStack();

        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);

        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0F, CARD_WIDTH, CARD_HEIGHT, 0F, 1000F, 21000F), VertexSorting.ORTHOGRAPHIC_Z);

        modelView.pushMatrix();
        modelView.translation(0F, 0F, -11000F);

        RenderSystem.applyModelViewMatrix();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendEquation(GL14.GL_MAX);

        try {
            draw.run();
        } finally {
            RenderSystem.blendEquation(GL14.GL_FUNC_ADD);

            modelView.popMatrix();

            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorting);
            minecraft.getMainRenderTarget().bindWrite(true);

            if (clipped)
                GlStateManager._enableScissorTest();

            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    void renderPanel(PoseStack pose, int left, int top, int width, int height, boolean glow, Runnable draw) {
        if (panelTarget == null)
            panelTarget = createPanelTarget();

        drawPanel(panelTarget, draw);

        if (glow) {
            beginGlow();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
        } else {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(() -> RelicsCoreShaders.REVEAL_SHADER);
            RelicsCoreShaders.REVEAL_SHADER.setSampler("FogSampler", minecraft.getTextureManager().getTexture(DescriptionTextures.RESEARCH_FOG));
            RelicsCoreShaders.REVEAL_SHADER.setSampler("GarnetSampler", minecraft.getTextureManager().getTexture(DescriptionTextures.RESEARCH_FOG_GARNET));
        }

        RenderSystem.setShaderTexture(0, panelTarget.getColorTextureId());
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

        drawPanelQuad(pose, left, top, width, height, (float) width / CARD_WIDTH, 1F - (float) height / CARD_HEIGHT);

        if (glow)
            endGlow();
        else
            RenderSystem.disableBlend();
    }

    static void drawPanelQuad(PoseStack pose, int left, int top, int width, int height, float u, float v) {
        var matrix = pose.last().pose();
        var builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);

        builder.addVertex(matrix, left, top + height, 0F).setUv(0F, v);
        builder.addVertex(matrix, left + width, top + height, 0F).setUv(u, v);
        builder.addVertex(matrix, left + width, top, 0F).setUv(u, 1F);
        builder.addVertex(matrix, left, top, 0F).setUv(0F, 1F);

        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    protected static void drawMarkerGlow(PoseStack pose, float x, float y, int size, float radius, int color, int seed) {
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();

        var glow = GlowRenderer.beginSpots();

        GlowRenderer.spot(glow, pose.last().pose(), x, y, radius, GlowRenderer.phaseOffset(seed), FastColor.ARGB32.color(200, color), size);
        AstralSprites.end(glow);

        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
    }

    private void beginGlow() {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
    }

    private void endGlow() {
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    protected void drawGlow(List<List<Vec2>> paths) {
        var matrix = new Matrix4f();
        var starGlow = GlowRenderer.beginSpots();

        for (var entry : stars.entrySet()) {
            var widget = widgets.get(entry.getKey());

            if (!widget.visible)
                continue;

            var point = entry.getValue();
            var flash = widget.getFlash();
            var radius = 24F + flash * 6F;
            var alpha = (int) ((230F + flash * 15F) * widget.getOpacity());

            GlowRenderer.spot(starGlow, matrix, point.x + 0.5F, point.y + 0.5F, radius, GlowRenderer.phaseOffset(entry.getKey()),
                    FastColor.ARGB32.color(alpha, GLOW_COLOR), StarWidget.FRAME_SIZE);
        }

        AstralSprites.end(starGlow);

        if (paths.isEmpty())
            return;

        var lineGlow = GlowRenderer.beginLines(1F, 1F, 0F);

        for (var index = 0; index < paths.size(); index++) {
            var path = paths.get(index);
            var phase = GlowRenderer.phaseOffset(index);
            var active = isActiveThread(path);

            for (var i = 1; i < path.size(); i++) {
                var from = path.get(i - 1);
                var to = path.get(i);

                var tint = threadTint(path, i);
                var color = AstralSprites.mix(GLOW_COLOR, 0xFF2030, tint.error());
                var alpha = active ? (int) (220F * tint.opacity() * (1F - tint.error() * 0.5F)) : 180;

                GlowRenderer.line(lineGlow, from.x + 0.5F, from.y + 0.5F, to.x + 0.5F, to.y + 0.5F, 16F, phase, alpha << 24 | color);
            }
        }

        AstralSprites.end(lineGlow);
    }

    protected boolean isActiveThread(List<Vec2> path) {
        return false;
    }

    protected ThreadTint threadTint(List<Vec2> path, int index) {
        return ThreadTint.NORMAL;
    }

    protected Vec2 threadOffset(Vec2 previous, Vec2 point, Vec2 next) {
        return new Vec2(previous.y - next.y, next.x - previous.x).normalized().scale(2F);
    }

    private void drawLink(PoseStack poseStack, List<Vec2> path, float time) {
        if (path.size() < 2)
            return;

        var offset = Mth.sin((time + path.getFirst().length()) * 0.2F) * 0.1F;
        var color = 1.25F + offset;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(color, color, color, 1F);

        drawThread(poseStack.last().pose(), path, isActiveThread(path) ? 1F : 0.75F + offset, false);

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }

    protected void drawThread(Matrix4f matrix, List<Vec2> path, float opacity, boolean fade) {
        RenderSystem.disableCull();
        RenderSystem.setShader(fade ? () -> RelicsCoreShaders.ASTRAL_GLOW_SHADER : GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, DescriptionTextures.RESEARCH_LINE);

        var builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_TEX_COLOR);
        var frame = minecraft.level.getGameTime() / 2 % 6;
        var length = 0F;

        for (var i = 0; i < path.size(); i++) {
            var point = path.get(i);
            var prev = path.get(Math.max(0, i - 1));
            var next = path.get(Math.min(path.size() - 1, i + 1));
            var normal = threadOffset(prev, point, next);

            length += Mth.sqrt(point.distanceToSqr(prev));

            var tint = threadTint(path, i);
            var green = 1F - tint.error() * 0.8F;
            var blue = 1F - tint.error() * 0.9F;
            var alpha = opacity * tint.opacity();

            if (fade)
                alpha *= Math.min(1F, length / 4F) * (float) Mth.smoothstep(1F - (float) i / (path.size() - 1));

            builder.addVertex(matrix, point.x - normal.x, point.y - normal.y, 0).setUv(length / 6F, frame / 6F).setColor(1F, green, blue, alpha);
            builder.addVertex(matrix, point.x + normal.x, point.y + normal.y, 0).setUv(length / 6F, (frame + 1) / 6F).setColor(1F, green, blue, alpha);
        }

        BufferUploader.drawWithShader(builder.buildOrThrow());

        RenderSystem.enableCull();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
        hoveredCounter = null;

        super.render(guiGraphics, pMouseX, pMouseY, pPartialTick);

        var pose = guiGraphics.pose();

        pose.pushPose();
        pose.translate(0, 0, 100);

        if (hoveredCounter != null)
            DescriptionUtils.drawActionTooltip(guiGraphics, minecraft.font, List.of(hoveredCounter.tooltip(getRulesKey())), pMouseX + 2, pMouseY);

        for (var listener : this.children())
            if (listener instanceof AbstractButton button && button.visible && button.isHovered()
                    && button instanceof IHoverableWidget widget)
                widget.onHovered(guiGraphics, pMouseX, pMouseY);

        pose.popPose();
    }

    @Override
    public boolean keyPressed(int pKeyCode, int pScanCode, int pModifiers) {
        if (minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(pKeyCode, pScanCode))) {
            this.onClose();

            return true;
        }

        return super.keyPressed(pKeyCode, pScanCode, pModifiers);
    }

    protected final int cardLeft() {
        return x + BACKGROUND_LEFT + 7;
    }

    protected final int cardTop() {
        return y + BACKGROUND_TOP + 9;
    }

    protected Vec2 cursor(double mouseX, double mouseY) {
        return new Vec2((float) mouseX - cardLeft(), (float) mouseY - cardTop());
    }

    protected final boolean onCard(Vec2 point) {
        return point.x >= 0 && point.x < CARD_WIDTH && point.y >= 0 && point.y < CARD_HEIGHT;
    }

    protected final void enableCardScissor(GuiGraphics graphics) {
        graphics.enableScissor(cardLeft(), cardTop(), cardLeft() + CARD_WIDTH, cardTop() + CARD_HEIGHT);
    }

    protected final void pushCard(GuiGraphics graphics) {
        enableCardScissor(graphics);
        graphics.pose().pushPose();
        graphics.pose().translate(cardLeft(), cardTop(), 0F);
    }

    protected final void popCard(GuiGraphics graphics) {
        graphics.pose().popPose();
        graphics.disableScissor();
    }

    @Override
    protected void initTopScroll() {

    }

    @Override
    protected void initBottomScroll() {

    }

    @Override
    protected void renderTopScroll(GuiGraphics guiGraphics) {

    }

    @Override
    protected void renderBottomScroll(GuiGraphics guiGraphics) {

    }

    @Override
    public void removed() {
        if (transitions != null) {
            transitions.release();
            transitions = null;
        }

        super.removed();
    }

    @Override
    public void onClose() {
        screen.rebuildWidgets();

        minecraft.setScreen(screen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
