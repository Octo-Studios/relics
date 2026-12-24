package it.hurts.sskirillss.relics.client.screen.description.misc;

import com.ibm.icu.lang.UCharacter;
import com.ibm.icu.text.ArabicShaping;
import com.ibm.icu.text.ArabicShapingException;
import com.ibm.icu.text.Bidi;
import com.ibm.icu.text.BreakIterator;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.SubStringSource;
import net.minecraft.util.FormattedCharSequence;
import org.apache.commons.lang3.mutable.MutableInt;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public class TextJustificator {
    private static final Pattern PLACEHOLDER_RE = Pattern.compile("([()%]*)%(\\d+)\\$s([()%]*)");
    private static final Pattern NEWLINE = Pattern.compile("\\R");
    private static final ArabicShaping ARABIC_SHAPING = new ArabicShaping(ArabicShaping.LETTERS_SHAPE);
    private static final String OBJECT_REPLACEMENT = "\uFFFC";
    private static final int BOX_PADDING = 5;

    public record StatBox(int index, String prefix, String suffix) {
        public String format(String value) {
            return prefix + value + suffix;
        }
    }

    @Getter
    @AllArgsConstructor
    public static class LineEntry {
        @Setter
        private MutableComponent rawLine;
        private final boolean justify;
    }

    private record Stat(StatBox box, FormattedCharSequence text, int width, int color) {
    }

    public record Word(FormattedCharSequence text, float x, float width, StatBox statBox, int color) {
    }

    public record LayoutLine(List<Word> words) {
    }

    public static List<LayoutLine> justifyStyledText(Font font, Component text, int maxWidth) {
        var result = new ArrayList<LayoutLine>();

        new Paragraph(font, text, List.of()).wrap(result, maxWidth, true);

        return result;
    }

    public static List<LayoutLine> layoutJustifiedLines(Font font, List<LineEntry> entries, List<MutableComponent> dynamicComponents, int maxWidth) {
        var result = new ArrayList<LayoutLine>();

        for (var entry : entries)
            new Paragraph(font, entry.getRawLine(), dynamicComponents).wrap(result, maxWidth, entry.isJustify());

        return result;
    }

    private static class Paragraph {
        private final SubStringSource source;
        private final String text;
        private final int[] offsets;
        private final float[] widths;
        private final Map<Integer, Stat> stats = new HashMap<>();
        private final BitSet breaks = new BitSet();
        private final boolean rtl;

        private Paragraph(Font font, Component component, List<MutableComponent> values) {
            source = SubStringSource.create(component, UCharacter::getMirror, Paragraph::shape);
            rtl = font.isBidirectional();

            var raw = source.getPlainText();
            var matcher = PLACEHOLDER_RE.matcher(raw);
            var plain = new StringBuilder();

            offsets = new int[raw.length() + 1];

            while (!values.isEmpty() && matcher.find()) {
                var index = Integer.parseInt(matcher.group(2)) - 1;
                var value = values.get(index);
                var box = new StatBox(index, matcher.group(1), matcher.group(3));
                var style = value.getStyle();
                var label = Component.literal(box.prefix()).withStyle(style).append(value).append(box.suffix()).getVisualOrderText();
                var color = style.getColor() == null ? DescriptionUtils.TEXT_COLOR : style.getColor().getValue();

                matcher.appendReplacement(plain, OBJECT_REPLACEMENT);
                stats.put(plain.length() - 1, new Stat(box, label, font.width(label) + BOX_PADDING, color));
                offsets[plain.length()] = matcher.end() - matcher.start() - 1;
            }

            text = matcher.appendTail(plain).toString();
            widths = new float[raw.length() + 1];

            measure(font);

            var iterator = BreakIterator.getLineInstance(Locale.ROOT);

            iterator.setText(text);

            for (var i = iterator.first(); i != BreakIterator.DONE; i = iterator.next())
                breaks.set(i);
        }

        private void measure(Font font) {
            var cursor = new MutableInt();
            var splitter = font.getSplitter();

            for (var part : source.substring(0, source.getPlainText().length(), false)) {
                part.accept((index, style, codePoint) -> {
                    var position = cursor.getAndAdd(Character.charCount(codePoint));

                    widths[position] = splitter.stringWidth(FormattedCharSequence.codepoint(codePoint, style));

                    return true;
                });
            }

            var width = 0F;

            for (var i = 0; i < text.length(); i++) {
                offsets[i + 1] += offsets[i] + 1;

                var stat = stats.get(i);
                var advance = stat == null ? widths[offsets[i]] : stat.width();

                widths[i] = width;
                width += advance;
            }

            widths[text.length()] = width;
        }

        private static String shape(String text) {
            try {
                return ARABIC_SHAPING.shape(text);
            } catch (ArabicShapingException e) {
                return text;
            }
        }

        private void wrap(List<LayoutLine> lines, int maxWidth, boolean justify) {
            var matcher = NEWLINE.matcher(text);
            var start = 0;

            while (matcher.find()) {
                wrap(lines, start, matcher.start(), maxWidth, justify);
                start = matcher.end();
            }

            wrap(lines, start, text.length(), maxWidth, justify);
        }

        private void wrap(List<LayoutLine> lines, int start, int end, int maxWidth, boolean justify) {
            while (end > start && Character.isWhitespace(text.charAt(end - 1)))
                end--;

            if (justify)
                start = skipSpaces(start, end);

            if (start == end) {
                lines.add(new LayoutLine(List.of()));

                return;
            }

            var bidi = new Bidi(text.substring(start, end), rtl ? Bidi.LEVEL_DEFAULT_RTL : Bidi.LEVEL_DEFAULT_LTR);
            var base = start;

            while (start < end) {
                var fit = start;
                var stop = start;

                while (fit < end) {
                    var next = text.offsetByCodePoints(fit, 1);

                    if (widths[next] - widths[start] > maxWidth && !Character.isWhitespace(text.charAt(fit)))
                        break;

                    fit = next;

                    if (breaks.get(fit))
                        stop = fit;
                }

                if (fit == end)
                    stop = end;
                else if (stop == start) {
                    var clusters = BreakIterator.getCharacterInstance(Locale.ROOT);

                    clusters.setText(text);
                    stop = clusters.isBoundary(fit) ? fit : clusters.preceding(fit);

                    if (stop <= start)
                        stop = clusters.following(start);
                }

                var visible = stop;

                while (visible > start && Character.isWhitespace(text.charAt(visible - 1)))
                    visible--;

                if (visible > start) {
                    var line = bidi.setLine(start - base, visible - base);
                    var remaining = Math.max(0F, maxWidth - (widths[visible] - widths[start]));

                    lines.add(layout(line, start, visible, remaining, justify && stop < end, bidi.baseIsLeftToRight()));
                }

                start = skipSpaces(stop, end);
            }
        }

        private int skipSpaces(int start, int end) {
            while (start < end && Character.isWhitespace(text.charAt(start)))
                start++;

            return start;
        }

        private BitSet gaps(Bidi line, int start, int end) {
            var gaps = new BitSet();

            for (var i = breaks.nextSetBit(start + 1); i >= 0 && i < end; i = breaks.nextSetBit(i + 1)) {
                var previous = i - start - 1;
                var position = line.getVisualIndex(previous);

                if (Character.isWhitespace(text.charAt(i - 1)) || (line.getLevelAt(previous) & 1) == 0)
                    position++;

                if (position > 0 && position < end - start)
                    gaps.set(position);
            }

            if (gaps.isEmpty()) {
                var clusters = BreakIterator.getCharacterInstance(Locale.ROOT);

                clusters.setText(text.substring(start, end));

                for (var i = clusters.next(); i != BreakIterator.DONE && i < end - start; i = clusters.next())
                    gaps.set(line.isRightToLeft() ? end - start - i : i);
            }

            return gaps;
        }

        private LayoutLine layout(Bidi line, int start, int end, float extra, boolean justify, boolean leftToRight) {
            var cuts = new BitSet();
            var spacing = new float[end - start + 1];
            var x = leftToRight ? 0F : extra;

            if (justify && extra > 0F) {
                var gaps = gaps(line, start, end);
                var count = gaps.cardinality();
                var used = 0;
                var applied = 0F;

                for (var i = gaps.nextSetBit(0); i >= 0; i = gaps.nextSetBit(i + 1)) {
                    used++;

                    var total = used == count ? extra : Math.round(extra * used / count);

                    if (total == applied)
                        continue;

                    cuts.set(i);
                    spacing[i] = total - applied;
                    applied = total;
                }

                if (count > 0)
                    x = 0F;
            }

            for (var index : stats.keySet()) {
                if (index < start || index >= end)
                    continue;

                var visual = line.getVisualIndex(index - start);

                cuts.set(visual);
                cuts.set(visual + 1);
            }

            var words = new ArrayList<Word>();
            var visual = 0;

            for (var i = 0; i < line.countRuns(); i++) {
                var run = line.getVisualRun(i);
                var stop = visual + run.getLength();
                var logical = start + (run.isOddRun() ? run.getLimit() : run.getStart());

                cuts.set(stop);

                while (visual < stop) {
                    var next = cuts.nextSetBit(visual + 1);
                    var length = next - visual;
                    var from = run.isOddRun() ? logical - length : logical;
                    var to = from + length;
                    var stat = stats.get(from);
                    var advance = widths[to] - widths[from];

                    x += spacing[visual];

                    if (stat == null) {
                        var sequence = FormattedCharSequence.composite(source.substring(offsets[from], offsets[to] - offsets[from], run.isOddRun()));

                        words.add(new Word(sequence, x, advance, null, DescriptionUtils.TEXT_COLOR));
                    } else
                        words.add(new Word(stat.text(), x, advance, stat.box(), stat.color()));

                    x += advance;
                    logical = run.isOddRun() ? from : to;
                    visual = next;
                }
            }

            return new LayoutLine(words);
        }
    }

    public static void renderJustifiedDescriptionWithStatBoxes(GuiGraphics graphics, int startX, int startY, Font font, List<LayoutLine> layoutLines) {
        renderJustifiedDescriptionWithStatBoxes(graphics, startX, startY, font, layoutLines, -1, -1);
    }

    public static StatBox renderJustifiedDescriptionWithStatBoxes(GuiGraphics graphics, int startX, int startY, Font font, List<LayoutLine> layoutLines, double mouseX, double mouseY) {
        StatBox hovered = null;

        var y = startY;

        for (var line : layoutLines) {
            for (var word : line.words()) {
                var x = startX + word.x();
                var top = y;

                if (word.statBox() != null) {
                    var left = Math.round(x);
                    var width = (int) word.width();

                    graphics.renderOutline(left, y - 1, width, font.lineHeight + 2, 0xFF000000 | word.color());

                    if (mouseX >= left && mouseX < left + width && mouseY >= y - 1 && mouseY < y + font.lineHeight + 1)
                        hovered = word.statBox();

                    x = left + 3;
                    top++;
                }

                font.drawInBatch(word.text(), x, top, word.color(), false, graphics.pose().last().pose(), graphics.bufferSource(), Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            }

            y += font.lineHeight + 1;
        }

        graphics.flush();

        return hovered;
    }
}
