package dev.shadowsoffire.apotheosis.adventure.trascendencia.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.mojang.datafixers.util.Either;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Tooltip de Trascendencia para todo lo que no es equipo: marco del color de su rareza, nombre,
 * categoría con su rango y debajo las líneas de siempre. Los bloques de construcción no vienen en
 * rangos.json, así que quedan con el tooltip normal. Ctrl+Alt muestra el original.
 */
public class GeneralTooltip {

    public static record GeneralComponent(ItemStack stack, List<FormattedText> lines, RangosData.Entry entry) implements TooltipComponent {}

    public static boolean qualifies(ItemStack stack) {
        return !stack.isEmpty() && !TrascendenciaTooltip.isGear(stack) && RangosData.get(stack) != null
            && !(TooltipKeys.compareHeld() && TooltipKeys.compactHeld()) && !ComparePanels.locked();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void gather(RenderTooltipEvent.GatherComponents e) {
        ItemStack stack = e.getItemStack();
        if (!qualifies(stack)) return;
        List<FormattedText> lines = new ArrayList<>();
        for (Either<FormattedText, TooltipComponent> el : e.getTooltipElements()) {
            // si otro mod muestra una imagen (contenido de una mochila, un mapa), se deja el tooltip como está
            if (el.right().isPresent()) return;
            el.ifLeft(lines::add);
        }
        e.getTooltipElements().clear();
        e.getTooltipElements().add(Either.right(new GeneralComponent(stack, lines, RangosData.get(stack))));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void color(RenderTooltipEvent.Color e) {
        if (!qualifies(e.getItemStack())) return;
        e.setBackgroundStart(0);
        e.setBackgroundEnd(0);
        e.setBorderStart(0);
        e.setBorderEnd(0);
    }

    static final int PAD = TrascendenciaTooltip.PAD;
    static final int LINE = TrascendenciaTooltip.LINE;

    public static class GeneralRenderer implements ClientTooltipComponent {

        private final Font font;
        private final int color;
        private final int tier;
        private final Component banner;
        private final FormattedText name;
        private final Component subtitle;
        private final List<FormattedCharSequence> rows = new ArrayList<>();
        private final int width;
        private final int fullHeight;
        private final int visibleHeight;
        private final ItemStack stack;

        public GeneralRenderer(GeneralComponent comp) {
            this.font = Minecraft.getInstance().font;
            this.stack = comp.stack();
            RangosData.Entry e = comp.entry();
            this.color = RangosData.color(e);
            this.tier = RangosData.frameTier(e);
            // la banda con el nombre de la rareza solo desde Inusual: en lo común sería ruido
            this.banner = e.rarity() >= 1 ? Component.literal(RangosData.rarityName(e).getString().toUpperCase()) : null;
            List<FormattedText> lines = comp.lines();
            this.name = lines.isEmpty() ? this.stack.getHoverName() : lines.get(0);
            this.subtitle = Component.empty().append(RangosData.category(e)).append(" · ").append(RangosData.rank(e));

            int maxLeft = TrascendenciaTooltip.maxLeftWidth();
            int widest = 0;
            for (int i = 1; i < lines.size(); i++) {
                for (FormattedCharSequence seq : this.font.split(lines.get(i), maxLeft)) {
                    this.rows.add(seq);
                    widest = Math.max(widest, this.font.width(seq));
                }
            }
            while (!this.rows.isEmpty() && this.font.width(this.rows.get(this.rows.size() - 1)) == 0)
                this.rows.remove(this.rows.size() - 1);

            int headW = Math.max(this.font.width(this.name) + 16, (int) (this.font.width(this.subtitle) * 0.75F) + 16);
            if (this.banner != null) headW = Math.max(headW, (int) (this.font.width(this.banner) * 0.75F) + 30);
            this.width = PAD * 2 + Math.max(Math.max(headW, widest), 100);

            int h = PAD + (this.banner != null ? 10 : 0) + 11 + 9;
            if (!this.rows.isEmpty()) h += 6 + this.rows.size() * LINE;
            this.fullHeight = h + PAD;
            this.visibleHeight = Math.min(this.fullHeight, Math.max(60, TrascendenciaTooltip.PanelRenderer.defaultMaxHeight()));

            if (!ItemStack.matches(this.stack, TrascendenciaTooltip.scrollStack)) {
                TrascendenciaTooltip.scrollStack = this.stack.copy();
                TrascendenciaTooltip.scroll = 0;
            }
            TrascendenciaTooltip.maxScroll = this.fullHeight - this.visibleHeight;
            TrascendenciaTooltip.scroll = Mth.clamp(TrascendenciaTooltip.scroll, 0, Math.max(0, TrascendenciaTooltip.maxScroll));
        }

        @Override
        public int getHeight() {
            return this.visibleHeight;
        }

        @Override
        public int getWidth(Font font) {
            return this.width;
        }

        @Override
        public void renderText(Font font, int x, int y, Matrix4f matrix, BufferSource buffer) {}

        @Override
        public void renderImage(Font font, int x0, int y0, GuiGraphics gfx) {
            TrascendenciaTooltip.lastRender = Util.getMillis();
            int w = this.width, h = this.visibleHeight;
            Frame.draw(gfx, x0, y0, w, h, this.color, this.tier);
            int max = Math.max(0, TrascendenciaTooltip.maxScroll);
            int off = max > 0 ? TrascendenciaTooltip.scroll : 0;
            gfx.enableScissor(x0 + 2, y0 + 3, x0 + w - 2, y0 + h - 3);
            int cx = x0 + w / 2;
            int y = y0 + PAD - off;
            if (this.banner != null) {
                small(gfx, this.banner, cx, y, 0xFF000000 | Frame.lighten(this.color, 0.35F), true);
                int bw = (int) (font.width(this.banner) * 0.75F) + 16;
                gfx.fill(cx - bw / 2, y - 2, cx + bw / 2, y - 1, 0xFF000000 | this.color);
                gfx.fill(cx - bw / 2, y + 7, cx + bw / 2, y + 8, 0xFF000000 | this.color);
                y += 10;
            }
            FormattedCharSequence nameSeq = net.minecraft.locale.Language.getInstance().getVisualOrder(this.name);
            gfx.drawString(font, nameSeq, cx - font.width(nameSeq) / 2, y, 0xFFFFFFFF, true);
            y += 11;
            small(gfx, this.subtitle, cx, y, 0xFF8F8F8F, true);
            y += 9;
            if (!this.rows.isEmpty()) {
                for (int i = 0; i < w - 2 * PAD; i++) {
                    float t = 1 - Math.abs(i / (float) (w - 2 * PAD) * 2 - 1);
                    gfx.fill(x0 + PAD + i, y + 2, x0 + PAD + i + 1, y + 3, ((int) (t * 0x88) << 24) | 0xFFFFFF);
                }
                y += 6;
                for (FormattedCharSequence r : this.rows) {
                    gfx.drawString(font, r, x0 + PAD, y, 0xFFD6D6D6, true);
                    y += LINE;
                }
            }
            gfx.disableScissor();
            if (max > 0) {
                if (off > 0) small(gfx, Component.literal("▲"), cx, y0 + 4, 0xCCFFFFFF, true);
                if (off < max) {
                    gfx.fillGradient(x0 + 2, y0 + h - 26, x0 + w - 2, y0 + h - 3, 0x00000000, 0xE0000000);
                    int bounce = (int) Math.round(Math.sin(Util.getMillis() / 160.0) * 1.5 + 1.5);
                    gfx.drawString(font, "▼", cx - font.width("▼") / 2, y0 + h - 20 + bounce, 0xEEFFFFFF, true);
                    small(gfx, Component.translatable("tooltip.trascendencia.scroll_hint", TooltipKeys.name(TooltipKeys.SCROLL)), cx, y0 + h - 10, 0xFFB0B0B0, true);
                }
            }
        }

        private void small(GuiGraphics gfx, Component c, int x, int y, int color, boolean centered) {
            gfx.pose().pushPose();
            float w = this.font.width(c) * 0.75F;
            gfx.pose().translate(centered ? x - w / 2F : x, y, 0);
            gfx.pose().scale(0.75F, 0.75F, 1);
            gfx.drawString(this.font, c, 0, 0, color, true);
            gfx.pose().popPose();
        }
    }
}
