package it.hurts.sskirillss.relics.client.screen.description.misc;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class DescriptionTextures {
    public static final ResourceLocation PLATE_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/plate_background.png");
    public static final ResourceLocation PLATE_OUTLINE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/plate_outline.png");

    public static final ResourceLocation SPACE_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/background.png");

    public static final ResourceLocation TOP_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/top_background.png");
    public static final ResourceLocation BOTTOM_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/bottom_background.png");

    public static final ResourceLocation ACTION_BUTTON_OUTLINE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/action_button_outline.png");
    public static final ResourceLocation STAT_DELIMITER = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/stat_delimiter.png");

    public static final ResourceLocation TAB = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/bookmarks/tab.png");
    public static final ResourceLocation TAB_OUTLINE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/bookmarks/tab_outline.png");
    public static final ResourceLocation PAGE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/bookmarks/page.png");
    public static final ResourceLocation PAGE_OUTLINE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/bookmarks/page_outline.png");

    public static final ResourceLocation BIG_STAR_HOLE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/big_star_hole.png");
    public static final ResourceLocation BIG_STAR_ACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/big_star_active.png");
    public static final ResourceLocation BIG_STAR_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/big_star_inactive.png");

    public static final ResourceLocation ABILITY_SMALL_CARD_LOCK_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_lock_background.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_RESEARCH_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_research_background.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_FRAME_ACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_active.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_FRAME_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_inactive.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_FRAME_LOCKED_ACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_locked_active.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_FRAME_LOCKED_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_locked_inactive.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_FRAME_SELECTION = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_selection.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_LEVEL_SLUG_ACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_level_slug_active.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_LEVEL_SLUG_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_level_slug_inactive.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_PROGRESS_SLUG_ACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_progress_slug_active.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_PROGRESS_SLUG_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_progress_slug_inactive.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_QUALITY_SLUG_ACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_quality_slug_active.png");
    public static final ResourceLocation ABILITY_SMALL_CARD_QUALITY_SLUG_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/small_card_frame_quality_slug_inactive.png");

    public static final ResourceLocation SYNERGY_SMALL_CARD_LOCK_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/synergy/small_card_lock_background.png");
    public static final ResourceLocation SYNERGY_SMALL_CARD_FRAME_ACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/synergy/small_card_frame_active.png");
    public static final ResourceLocation SYNERGY_SMALL_CARD_FRAME_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/synergy/small_card_frame_inactive.png");
    public static final ResourceLocation SYNERGY_SMALL_CARD_FRAME_SELECTION = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/synergy/small_card_frame_selection.png");

    public static final ResourceLocation RESEARCH_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/research_background.png");
    public static final ResourceLocation RESEARCH_SCROLL_BAR = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/scroll_bar.png");
    public static final ResourceLocation RESEARCH_SCROLL_BAR_COUNTERS = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/scroll_bar_counters.png");
    public static final ResourceLocation RESEARCH_FOG = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/research_fog.png");
    public static final ResourceLocation RESEARCH_FOG_GARNET = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/research_fog_garnet.png");
    public static final ResourceLocation RESEARCH_LINE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/line.png");
    public static final ResourceLocation RESEARCH_STAR = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/star.png");
    public static final ResourceLocation RESEARCH_DOT = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/dot.png");
    public static final ResourceLocation RESEARCH_SCAN_CORNER = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/scan_corner.png");
    public static final ResourceLocation RESEARCH_PUZZLE_HINT_LONG = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/puzzle_hint_long.png");
    public static final ResourceLocation RESEARCH_PUZZLE_HINT_SHORT = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/puzzle_hint_short.png");
    public static final ResourceLocation RESEARCH_SHARD_STAR = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/shard_star.png");
    public static final ResourceLocation RESEARCH_CROSS_AXIS = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/cross_axis.png");
    public static final ResourceLocation RESEARCH_RING = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/ring.png");
    public static final ResourceLocation RESEARCH_RING_HIGHLIGHTED = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/ring_highlighted.png");
    public static final ResourceLocation RESEARCH_RING_HINT = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/ring_hint.png");
    public static final ResourceLocation RESEARCH_RING_ANCHOR = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/ring_anchor.png");
    public static final ResourceLocation RESEARCH_RING_SLOT = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/ring_slot.png");
    public static final ResourceLocation RESEARCH_RING_MARKER = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/ring_marker.png");
    public static final ResourceLocation RESEARCH_RING_POINT = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/ring_point.png");
    public static final ResourceLocation RESEARCH_GUIDE_CORNER = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/guide_corner.png");
    public static final ResourceLocation RESEARCH_GUIDE_CURSOR = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/guide_cursor.png");
    public static final ResourceLocation RESEARCH_GUIDE_MOUSE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/guide_mouse.png");
    public static final ResourceLocation RESEARCH_GUIDE_STAR = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/guide_star.png");
    public static final ResourceLocation RESEARCH_SAMPLE_FRAME = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/sample_frame.png");
    public static final ResourceLocation RESEARCH_SAMPLE_TICK_TOP = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/sample_tick_top.png");
    public static final ResourceLocation RESEARCH_SAMPLE_TICK_BOTTOM = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/sample_tick_bottom.png");
    public static final ResourceLocation RESEARCH_SAMPLE_TICK_LEFT = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/sample_tick_left.png");
    public static final ResourceLocation RESEARCH_SAMPLE_TICK_RIGHT = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/sample_tick_right.png");

    public static final ResourceLocation BIG_CARD_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/big_card_background.png");
    public static final ResourceLocation BIG_CARD_FRAME_ACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/big_card_frame_active.png");
    public static final ResourceLocation BIG_CARD_FRAME_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/big_card_frame_inactive.png");
    public static final ResourceLocation BIG_CARD_LEVEL_SLUG_ACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/big_card_frame_level_slug_active.png");
    public static final ResourceLocation BIG_CARD_LEVEL_SLUG_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/big_card_frame_level_slug_inactive.png");

    public static final ResourceLocation ABILITY_CHAINS_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/chains_inactive.png");

    public static final ResourceLocation SMALL_STAR_HOLE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/small_star_hole.png");
    public static final ResourceLocation SMALL_STAR_ACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/small_star_active.png");
    public static final ResourceLocation SMALL_STAR_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/small_star_inactive.png");

    public static final ResourceLocation PAGE_ARROW_UP = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/page_arrow_up.png");
    public static final ResourceLocation PAGE_ARROW_DOWN = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/page_arrow_down.png");
    public static final ResourceLocation PAGE_COUNTER = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/page_counter.png");

    public static final ResourceLocation LOCK_INACTIVE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/icons/lock_inactive.png");
    public static final ResourceLocation RESEARCH = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/ability/icons/research.png");

    public static final ResourceLocation RELIC_EXPERIENCE_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/relic/relic_experience_background.png");
    public static final ResourceLocation RELIC_EXPERIENCE_FILLER = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/relic/relic_experience_filler.png");
    public static final ResourceLocation RELIC_EXPERIENCE_OUTLINE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/relic/relic_experience_outline.png");

    public static final ResourceLocation PLATE_PLAYER_EXPERIENCE_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/plate_player_experience_background.png");
    public static final ResourceLocation PLATE_PLAYER_EXPERIENCE_FILLER = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/plate_player_experience_filler.png");

    public static final ResourceLocation LOGO = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/logo.png");

    public static final ResourceLocation HINT_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/hint_background.png");
    public static final ResourceLocation HINT_BUTTON = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/hint_button.png");
    public static final ResourceLocation HINT_OUTLINE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/hint_outline.png");
    public static final ResourceLocation CHANGE_GAME = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/dice.png");
    public static final ResourceLocation CHANGE_GAME_BROKEN = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/dice_broken.png");

    public static final ResourceLocation TIP_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/tip_background.png");
    public static final ResourceLocation TIP_OUTLINE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/tip_outline.png");

    public static final ResourceLocation BULB = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/bulb.png");
    public static final ResourceLocation BULB_BROKEN = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/bulb_broken.png");
    public static final ResourceLocation BULB_GLOWING = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/bulb_glowing.png");
    public static final ResourceLocation BULB_BURNING = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/research/bulb_burning.png");

    private static final ResourceLocation SMALL_CARD_MISSING = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/abilities/missing.png");

    @OnlyIn(Dist.CLIENT)
    public static ResourceLocation getAbilityCardTexture(ItemStack stack, String ability) {
        return resolveCardTexture(getAbilityCardLocation(stack, ability));
    }

    @OnlyIn(Dist.CLIENT)
    public static ResourceLocation getAbilityCardLocation(ItemStack stack, String ability) {
        var item = stack.getItem();

        if (!(item instanceof IRelicItem relic))
            return SMALL_CARD_MISSING;

        var player = Minecraft.getInstance().player;
        var icon = relic.getRelicData(player, stack).getAbilitiesData().getAbilityData(ability).getTemplate().getIcon().apply(player, stack, ability);

        return ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/abilities/" + BuiltInRegistries.ITEM.getKey(item).getPath() + "/" + icon + ".png");
    }

    @OnlyIn(Dist.CLIENT)
    public static ResourceLocation resolveCardTexture(ResourceLocation texture) {
        return Minecraft.getInstance().getResourceManager().getResource(texture).isPresent() ? texture : SMALL_CARD_MISSING;
    }

    @OnlyIn(Dist.CLIENT)
    public static ResourceLocation getSynergyCardTexture(ItemStack stack, String ability) {
        var item = stack.getItem();

        if (!(item instanceof IRelicItem relic))
            return SMALL_CARD_MISSING;

        var minecraft = Minecraft.getInstance();

        var texture = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/synergies/" + BuiltInRegistries.ITEM.getKey(item).getPath() + "/" + relic.getRelicData(minecraft.player, stack).getAbilitiesData().getSynergyData(ability).getTemplate().getIcon().apply(minecraft.player, stack, ability) + ".png");

        return resolveCardTexture(texture);
    }
}
