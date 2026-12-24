package it.hurts.sskirillss.relics.client.screen.description.ability;

import com.mojang.blaze3d.platform.InputConstants;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.api.relics.description.DescriptionCategories;
import it.hurts.sskirillss.relics.api.relics.description.DescriptionCategory;
import it.hurts.sskirillss.relics.api.relics.description.DescriptionSubcategories;
import it.hurts.sskirillss.relics.api.relics.description.DescriptionSubcategory;
import it.hurts.sskirillss.relics.client.screen.base.IHoverableWidget;
import it.hurts.sskirillss.relics.client.screen.base.IPagedDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.base.ITabbedDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.ability.widgets.*;
import it.hurts.sskirillss.relics.client.screen.description.base.DescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.general.widgets.RankModifierToggleWidget;
import it.hurts.sskirillss.relics.client.screen.description.general.widgets.ScrollbarWidget;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import it.hurts.sskirillss.relics.client.screen.description.relic.widgets.AbilityDescriptionContainerWidget;
import it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen;
import it.hurts.sskirillss.relics.client.screen.utils.ScreenUtils;
import it.hurts.sskirillss.relics.client.screen.utils.SelectionSlide;
import it.hurts.sskirillss.relics.client.screen.utils.misc.StrikeProgress;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.description.ability.C2SPacketAbilityUnlock;
import it.hurts.sskirillss.relics.network.packets.research.C2SOpenResearch;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.data.GUIRenderer;
import it.hurts.sskirillss.relics.utils.data.SpriteAnchor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public class AbilityDescriptionScreen extends DescriptionScreen implements ITabbedDescriptionScreen, IPagedDescriptionScreen {
    public static final int REQUIRED_LOCK_HITS = 5;
    private final Map<String, StrikeProgress> lockStrikes = new HashMap<>();
    private String pendingResearch;

    @Getter
    @Setter
    private int page;

    @Getter
    @Setter
    private String selectedAbility;

    @Getter
    @Setter
    private DescriptionSubcategory subcategory = DescriptionSubcategories.getSubcategory("ability_description");

    @Getter
    private final SelectionSlide modeSlide = new SelectionSlide();

    @Getter
    private RerollAbilityActionWidget rerollButton;

    public AbilityDescriptionScreen(Player player, int container, int slot, Screen screen) {
        super(player, container, slot, screen);

        if (stack.getItem() instanceof IRelicItem relic) {
            var relicData = relic.getRelicData(player, stack);
            var abilities = relicData.getTemplate().getAbilities().getAbilities().keySet().stream().toList();

            if (this.selectedAbility == null)
                this.setSelectedAbility(abilities.getFirst());

            this.setPage(abilities.indexOf(getSelectedAbility()) / 4);
        }
    }

    @Override
    public void removed() {
        lockStrikes.clear();
        pendingResearch = null;

        super.removed();
    }

    public int getLockHits(String ability) {
        var progress = lockStrikes.get(ability);
        return progress == null ? 0 : StrikeProgress.remainingHits(progress.hits(), minecraft.level.getGameTime() - progress.lastHit());
    }

    public void strikeLock(AbilityCardWidget card) {
        var ability = card.getAbility();
        var hits = getLockHits(ability) + 1;

        if (hits > REQUIRED_LOCK_HITS)
            return;

        lockStrikes.put(ability, new StrikeProgress(hits, minecraft.level.getGameTime()));
        card.playLockStrike(hits);

        if (hits == REQUIRED_LOCK_HITS)
            NetworkHandler.sendToServer(new C2SPacketAbilityUnlock(container, slot, stack.getItem(), ability));
    }

    public void openResearch(String ability) {
        var relic = (IRelicItem) stack.getItem();
        var research = relic.getRelicData(minecraft.player, stack).getAbilitiesData().getAbilityData(ability).getResearchData();

        if (research.isResearched() || research.getComponent().isStarsFound()) {
            AbilityResearchScreen.open(this, research, List.of());

            return;
        }

        pendingResearch = ability;

        NetworkHandler.sendToServer(new C2SOpenResearch(container, slot, stack.getItem(), ability));
    }

    public void openResearch(String ability, ResourceLocation game, List<ResourceLocation> available) {
        if (!ability.equals(pendingResearch) || !(stack.getItem() instanceof IRelicItem relic))
            return;

        var research = relic.getRelicData(minecraft.player, stack).getAbilitiesData().getAbilityData(ability).getResearchData();

        if (game.equals(research.getGameId()))
            AbilityResearchScreen.open(this, research, available);
    }

    public void onResearchSync() {
        if (!(stack.getItem() instanceof IRelicItem relic))
            return;

        var abilities = relic.getRelicData(minecraft.player, stack).getAbilitiesData();
        lockStrikes.keySet().removeIf(id -> {
            var ability = abilities.getAbilityData(id);
            return ability == null || ability.getResearchData().isLockOpen();
        });
        rebuildWidgets();
    }

    @Override
    public void tick() {
        super.tick();

        modeSlide.tick();
    }

    @Override
    protected void init() {
        super.init();

        if (stack == null || !(stack.getItem() instanceof IRelicItem relic))
            return;

        var player = minecraft.player;

        var ability = this.getSelectedAbility();

        var relicData = relic.getRelicData(player, stack);
        var abilityData = relicData.getAbilitiesData().getAbilityData(ability);

        if (abilityData.getTemplate() == null)
            return;

        var abilities = relicData.getTemplate().getAbilities().getAbilities().keySet().stream().toList();

        var maxEntries = 4;

        var totalPages = (int) Math.ceil(abilities.size() / (double) maxEntries);

        if (totalPages > 0 && page >= totalPages)
            this.setPage(Math.max(totalPages - 1, 0));

        if (abilities.size() > maxEntries)
            this.addRenderableWidget(new AbilityPageScrollbarWidget(x + 279, y + 173, this));

        int startIndex = page * maxEntries;
        int endIndex = Math.min(startIndex + maxEntries, abilities.size());

        var paginatedAbilities = (startIndex < abilities.size() && startIndex >= 0) ? abilities.subList(startIndex, endIndex) : new ArrayList<String>();

        int xOff = 0;

        this.addRenderableWidget(new BigAbilityCardWidget(x + 59, y + 43, this));

        if (!paginatedAbilities.isEmpty()) {
            int objectWidth = 38;
            int containerWidth = 209;

            int count = paginatedAbilities.size();

            int spacing = objectWidth + 8 + (3 * (maxEntries - count));

            xOff = (containerWidth / 2) - (((objectWidth * count) + ((spacing - objectWidth) * Math.max(count - 1, 0))) / 2);

            this.addRenderableWidget(new AbilityCardsContainerWidget(this));

            for (String entry : paginatedAbilities) {
                this.addRenderableWidget(new AbilityCardWidget(x + 77 + xOff, y + 160, this, entry));

                xOff += spacing;
            }
        }

        rerollButton = abilityData.mayReroll() ? addRenderableWidget(new RerollAbilityActionWidget(x + 289, y + 84, this)) : null;

        var researchTemplate = abilityData.getTemplate().getResearchTemplate();

        if (!researchTemplate.getStars().isEmpty() && abilityData.isUnlocked())
            this.addRenderableWidget(new AbilityResearchWidget(x + 68, y + 64, this));

        var container = subcategory.getContainerWidget(this);

        this.addRenderableWidget(container);
        this.addRenderableWidget(new ScrollbarWidget(x + 279, y + 74, container));

        if (container instanceof AbilityDescriptionContainerWidget abilityContainer)
            for (var entry : abilityContainer.getRankModifierToggleEntries())
                this.addRenderableWidget(new RankModifierToggleWidget(abilityContainer, entry.rankModifier(), entry.lineIndex(), false));

        if (abilityData.isUnlocked())
            this.addRenderableWidget(new AbilityToggleWidget(x + AbilityToggleWidget.TOGGLE_X, y + AbilityToggleWidget.TOGGLE_Y, this));

        this.initModeButtons();
    }

    public void initModeButtons() {
        if (stack == null || !(stack.getItem() instanceof IRelicItem relic))
            return;

        var ability = this.getSelectedAbility();
        var player = minecraft.player;
        var abilityData = relic.getRelicData(player, stack).getAbilitiesData().getAbilityData(ability);
        var template = abilityData.getTemplate();

        if (abilityData.isUnlocked() && template != null && !template.getModes().isEmpty()) {
            this.addRenderableWidget(new AbilityModeWidget(x + 100, y + 53, this, 1));
            this.addRenderableWidget(new AbilityModeWidget(x + 56, y + 53, this, -1));
        }
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
        super.renderBackground(guiGraphics, pMouseX, pMouseY, pPartialTick);

        var player = Minecraft.getInstance().player;

        if (this.stack == null || !(this.stack.getItem() instanceof IRelicItem relic) || player == null)
            return;

        var ability = this.getSelectedAbility();

        var abilityData = relic.getRelicData(player, stack).getAbilitiesData().getAbilityData(ability);
        var template = abilityData.getTemplate();

        if (template == null)
            return;

        var poseStack = guiGraphics.pose();

        poseStack.pushPose();

        poseStack.scale(0.75F, 0.75F, 1F);

        var title = Component.translatableWithFallback("relics.description." + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + ".ability." + ability, ability);

        var modes = template.getModes();

        if (!modes.isEmpty())
            title.append(Component.literal(" [").append(Component.translatable("relics.description." + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + ".ability." + ability + ".mode." + abilityData.getMode())).append(Component.literal("]")));

        if (!abilityData.isUnlocked()) {
            title = ScreenUtils.stylizeWithReplacement(title, 1F, Style.EMPTY.withFont(ScreenUtils.ILLAGER_ALT_FONT).withColor(0x9E00B0), ability.length());

            var random = player.getRandom();

            var shakeX = MathUtils.randomFloat(random) * 0.5F;
            var shakeY = MathUtils.randomFloat(random) * 0.5F;

            poseStack.translate(shakeX, shakeY, 0F);
        } else
            title.withStyle(ChatFormatting.BOLD);

        guiGraphics.drawString(minecraft.font, title.withStyle(ChatFormatting.BOLD), (int) ((x + AbilityToggleWidget.TITLE_X + (abilityData.isUnlocked() ? AbilityToggleWidget.TITLE_OFFSET : 0)) * 1.33F), (int) ((y + 62) * 1.33F), DescriptionUtils.TEXT_COLOR, false);

        poseStack.popPose();

        poseStack.pushPose();

        GUIRenderer.begin(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/top_background_delimiter.png"), poseStack)
                .anchor(SpriteAnchor.TOP_LEFT)
                .pos(x + 107, y + 70)
                .end();

        poseStack.popPose();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
        var live = getLiveStack(minecraft.player);

        if (live.isEmpty())
            return;

        this.stack = live;

        super.render(guiGraphics, pMouseX, pMouseY, pPartialTick);

        for (GuiEventListener listener : this.children()) {
            if (listener instanceof AbstractButton button && button.isHovered()
                    && button instanceof IHoverableWidget widget) {
                guiGraphics.pose().pushPose();

                guiGraphics.pose().translate(0, 0, 100);

                widget.onHovered(guiGraphics, pMouseX, pMouseY);

                guiGraphics.pose().popPose();
            }
        }
    }

    @Override
    public boolean keyPressed(int pKeyCode, int pScanCode, int pModifiers) {
        if (Minecraft.getInstance().options.keyInventory.isActiveAndMatches(InputConstants.getKey(pKeyCode, pScanCode))) {
            this.onClose();

            return true;
        }

        return super.keyPressed(pKeyCode, pScanCode, pModifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        for (GuiEventListener listener : this.children()) {
            if (listener instanceof AbilityPageScrollbarWidget scrollbar && scrollbar.mouseScrolled(mouseX, mouseY, scrollX, scrollY))
                return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        screen.rebuildWidgets();

        Minecraft.getInstance().setScreen(screen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public DescriptionCategory getCategory() {
        return DescriptionCategories.getCategory("ability");
    }
}
