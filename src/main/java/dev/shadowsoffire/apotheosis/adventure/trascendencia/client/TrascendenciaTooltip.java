package dev.shadowsoffire.apotheosis.adventure.trascendencia.client;

import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantment;
import java.util.Set;
import java.util.Map;
import java.util.HashSet;
import net.minecraft.ChatFormatting;
import dev.shadowsoffire.apotheosis.adventure.trascendencia.Substats;
import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.mojang.datafixers.util.Either;

import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.client.SocketTooltipRenderer;
import dev.shadowsoffire.apotheosis.adventure.loot.LootCategory;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.adventure.trascendencia.TrascendenciaObjects.Element;
import dev.shadowsoffire.attributeslib.api.ALObjects;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * El tooltip de Trascendencia para el equipo: marco por rareza, nombre centrado, números grandes,
 * líneas con ícono de elemento y, a la derecha, las gemas reales con su calidad y lo que suman.
 * Shift + rueda desplaza el contenido cuando no entra en la pantalla; Ctrl muestra una versión mínima.
 * Alt guarda el ítem para compararlo con otro (ver ComparePanels). Ctrl+Alt muestra el tooltip original.
 */
public class TrascendenciaTooltip {

    public static record PanelComponent(ItemStack stack, List<FormattedText> lines) implements TooltipComponent {}

    /** Solo equipo: armas, armaduras, herramientas y escudos. */
    public static boolean qualifies(ItemStack stack) {
        // Ctrl+Alt muestra el tooltip original de vanilla; con una comparación abierta no hay tooltip suelto
        return isGear(stack) && !(TooltipKeys.compareHeld() && TooltipKeys.compactHeld()) && !ComparePanels.locked();
    }

    public static boolean isGear(ItemStack stack) {
        return !stack.isEmpty() && !LootCategory.forItem(stack).isNone();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void gather(RenderTooltipEvent.GatherComponents e) {
        ItemStack stack = e.getItemStack();
        if (!qualifies(stack)) return;
        List<FormattedText> lines = new ArrayList<>();
        for (Either<FormattedText, TooltipComponent> el : e.getTooltipElements()) {
            el.ifLeft(lines::add);
            // las imágenes de otros mods y la de ranuras se reemplazan por la columna de gemas
        }
        e.getTooltipElements().clear();
        e.getTooltipElements().add(Either.right(new PanelComponent(stack, lines)));
    }

    // Desplazamiento con Shift + rueda: un solo tooltip visible a la vez
    static int scroll = 0;
    static int maxScroll = 0;
    static ItemStack scrollStack = ItemStack.EMPTY;
    static long lastRender = 0;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void wheel(ScreenEvent.MouseScrolled.Pre e) {
        if (ComparePanels.locked() || !TooltipKeys.scrollHeld() || maxScroll <= 0 || Util.getMillis() - lastRender > 150) return;
        scroll = Mth.clamp(scroll - (int) Math.signum(e.getScrollDelta()) * 14, 0, maxScroll);
        e.setCanceled(true);
    }

    /** Margen arriba y abajo: 6% del alto de la pantalla, al menos 8 px. */
    static int margin(int screenH) {
        return Math.max(8, Math.round(screenH * 0.06F));
    }

    /** Ancho máximo de la columna de texto: en proporción al ancho de la pantalla. */
    static int maxLeftWidth() {
        int sw = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        return Mth.clamp(Math.round(sw * 0.30F), 150, 280);
    }

    /** Dibuja el panel nosotros mismos para ubicarlo dentro de los márgenes de la pantalla. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void place(RenderTooltipEvent.Pre e) {
        if (e.getComponents().size() != 1) return;
        ClientTooltipComponent pr = e.getComponents().get(0);
        if (!(pr instanceof PanelRenderer) && !(pr instanceof GeneralTooltip.GeneralRenderer)) return;
        int sw = e.getScreenWidth(), sh = e.getScreenHeight();
        int w = pr.getWidth(e.getFont()), h = pr.getHeight();
        int m = margin(sh);
        int x = e.getX() + 12;
        if (x + w > sw - 4) x = Math.max(4, e.getX() - 16 - w);
        int y = Mth.clamp(e.getY() - 12, m, Math.max(m, sh - m - h));
        GuiGraphics gfx = e.getGraphics();
        gfx.pose().pushPose();
        gfx.pose().translate(0, 0, 400);
        pr.renderImage(e.getFont(), x, y, gfx);
        gfx.pose().popPose();
        e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void color(RenderTooltipEvent.Color e) {
        if (!qualifies(e.getItemStack())) return;
        // El marco lo dibuja el panel; el fondo de vanilla queda invisible
        e.setBackgroundStart(0);
        e.setBackgroundEnd(0);
        e.setBorderStart(0);
        e.setBorderEnd(0);
    }

    // ---------------------------------------------------------------------------------------------

    static final int PAD = 8;
    static final int GEM_COL = 64;
    static final int LINE = 10;

    public static class PanelRenderer implements ClientTooltipComponent {

        private final ItemStack stack;
        private final Font font;
        private final int tier;
        private final int color;
        private final Component banner;
        private final FormattedText name;
        private final Component subtitle;
        private final List<Element> chips = new ArrayList<>();
        private final List<String[]> bigNumbers = new ArrayList<>();
        private final List<Row> rows = new ArrayList<>();
        private final List<GemCell> gems = new ArrayList<>();
        private final int leftWidth;
        private final int width;
        private final int headerHeight;
        private final int bodyHeight;
        /** Ctrl: versión mínima con nombre, rareza, números grandes y gemas en fila. */
        private final boolean compact;
        private final int fullHeight;
        private final int visibleHeight;
        /** Fijado en una comparación: se desplaza con su propio valor y no toca el del tooltip suelto. */
        private final boolean pinned;
        int localScroll = 0;
        PanelRenderer compareTo;
        private final List<Double> bigValues = new ArrayList<>();
        private Component durText;
        /** Fracción de durabilidad restante; -1 si es irrompible. */
        private float durFrac;
        /** Ancho reservado a la derecha para la línea de durabilidad. */
        static final int DUR_W = 8;

        /** Una línea de stats; icon es el elemento y gem la gema que la aporta, si hay. */
        record Row(FormattedCharSequence text, Element icon, GemInstance gem, boolean indent) {}

        record GemCell(GemInstance inst, List<FormattedCharSequence> name, FormattedCharSequence quality, int height) {}

        public PanelRenderer(PanelComponent comp) {
            this(comp, false, defaultMaxHeight());
        }

        static int defaultMaxHeight() {
            int sh = Minecraft.getInstance().getWindow().getGuiScaledHeight();
            return sh - 2 * margin(sh);
        }

        public PanelRenderer(PanelComponent comp, boolean pinned, int maxHeight) {
            this.pinned = pinned;
            this.stack = comp.stack();
            this.font = Minecraft.getInstance().font;
            List<FormattedText> lines = comp.lines();

            // Rareza: la de Apotheosis si la tiene, si no la de vanilla
            DynamicHolder<LootRarity> rar = AffixHelper.getRarity(this.stack);
            if (rar.isBound()) {
                this.tier = 1 + rar.get().ordinal();
                this.color = rar.get().getColor().getValue();
                this.banner = Component.literal(rar.get().toComponent().getString().toUpperCase());
            }
            else if (RangosData.get(this.stack) != null) {
                // sin rareza de Apotheosis: la del catálogo (las 9 rarezas del pack)
                RangosData.Entry re = RangosData.get(this.stack);
                this.tier = RangosData.frameTier(re);
                this.color = RangosData.color(re);
                this.banner = Component.literal(RangosData.rarityName(re).getString().toUpperCase());
            }
            else {
                this.tier = this.stack.getRarity().ordinal();
                Integer c = this.stack.getRarity().color.getColor();
                this.color = c == null ? 0xAAAAAA : c;
                this.banner = null;
            }

            this.name = lines.isEmpty() ? this.stack.getHoverName() : lines.get(0);
            LootCategory cat = LootCategory.forItem(this.stack);
            RangosData.Entry rango = RangosData.get(this.stack);
            this.subtitle = rango == null ? Component.translatable(cat.getDescId())
                : Component.empty().append(Component.translatable(cat.getDescId())).append(" · ").append(RangosData.rank(rango));

            // Números grandes
            if (cat.isWeapon() || cat.isRanged() || cat == LootCategory.PICKAXE || cat == LootCategory.SHOVEL) {
                double dmg = value(EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE, 1);
                double crit = dmg * value(EquipmentSlot.MAINHAND, ALObjects.Attributes.CRIT_DAMAGE.get(), 1.5);
                if (!cat.isRanged()) {
                    this.bigNumbers.add(new String[] { I18n.get("tooltip.trascendencia.damage"), fmt(dmg), "FFFFFF" });
                    this.bigNumbers.add(new String[] { I18n.get("tooltip.trascendencia.crit"), fmt(crit), "FF9A6B" });
                    this.bigValues.add(dmg);
                    this.bigValues.add(crit);
                }
            }
            else if (cat.isArmor()) {
                EquipmentSlot slot = cat.getSlots()[0];
                double armor = value(slot, Attributes.ARMOR, 0), tough = value(slot, Attributes.ARMOR_TOUGHNESS, 0);
                this.bigNumbers.add(new String[] { I18n.get("tooltip.trascendencia.armor"), fmt(armor), "FFFFFF" });
                this.bigNumbers.add(new String[] { I18n.get("tooltip.trascendencia.toughness"), fmt(tough), "FFCF9A" });
                this.bigValues.add(armor);
                this.bigValues.add(tough);
            }

            // Chips de elemento: los que el ítem da como daño
            for (Element el : Element.values()) {
                for (EquipmentSlot slot : cat.getSlots()) {
                    if (!this.stack.getAttributeModifiers(slot).get(el.damage.get()).isEmpty() && !this.chips.contains(el)) this.chips.add(el);
                }
            }

            // Líneas: todo lo que no es nombre ni lo que ya está en los números grandes
            int maxLeft = maxLeftWidth();
            // durabilidad y encantamientos se muestran aparte, así que no se repiten como líneas sueltas
            Set<String> skipExact = new HashSet<>();
            Map<Enchantment, Integer> enchants = EnchantmentHelper.getEnchantments(this.stack);
            for (Map.Entry<Enchantment, Integer> en : enchants.entrySet())
                skipExact.add(en.getKey().getFullname(en.getValue()).getString());
            if (this.stack.isDamageableItem())
                skipExact.add(Component.translatable("item.durability", this.stack.getMaxDamage() - this.stack.getDamageValue(), this.stack.getMaxDamage()).getString());
            skipExact.add(Component.translatable("item.unbreakable").getString());
            String[] skip = { I18n.get(Attributes.ATTACK_DAMAGE.getDescriptionId()), I18n.get(Attributes.ARMOR.getDescriptionId()),
                I18n.get(Attributes.ARMOR_TOUGHNESS.getDescriptionId()) };
            int widest = 0;
            for (int i = 1; i < lines.size(); i++) {
                FormattedText t = lines.get(i);
                String s = t.getString();
                boolean skipLine = skipExact.contains(s);
                if (!this.bigNumbers.isEmpty()) {
                    for (String k : skip) {
                        if (!k.isEmpty() && s.contains(k) && !s.contains("%")) skipLine = true;
                    }
                }
                if (skipLine) continue;
                Element icon = null;
                for (Element el : Element.values()) {
                    if (s.contains(I18n.get(el.damage.get().getDescriptionId())) || s.contains(I18n.get(el.resistance.get().getDescriptionId()))) icon = el;
                }
                int indent = icon == null ? 0 : 11;
                boolean firstLine = true;
                for (FormattedCharSequence seq : this.font.split(t, maxLeft - indent)) {
                    this.rows.add(new Row(seq, firstLine ? icon : null, null, indent > 0));
                    widest = Math.max(widest, this.font.width(seq) + indent);
                    firstLine = false;
                }
            }
            while (!this.rows.isEmpty() && this.font.width(this.rows.get(this.rows.size() - 1).text()) == 0) {
                this.rows.remove(this.rows.size() - 1);
            }

            // Encantamientos: siempre todos, con nivel, aunque el ítem los tenga ocultos
            if (!enchants.isEmpty()) {
                this.rows.add(new Row(Component.translatable("tooltip.trascendencia.enchantments").withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText(), null, null, false));
                for (Map.Entry<Enchantment, Integer> en : enchants.entrySet()) {
                    Component c = Component.literal("· ").withStyle(ChatFormatting.DARK_GRAY)
                        .append(en.getKey().getFullname(en.getValue()).copy().withStyle(en.getKey().isCurse() ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE));
                    for (FormattedCharSequence seq : this.font.split(c, maxLeft)) {
                        this.rows.add(new Row(seq, null, null, false));
                        widest = Math.max(widest, this.font.width(seq));
                    }
                }
            }

            // Durabilidad: siempre visible, o "Irrompible"
            boolean unbreakable = !this.stack.isDamageableItem();
            if (unbreakable) {
                this.durText = Component.translatable("tooltip.trascendencia.unbreakable");
                this.durFrac = -1;
            }
            else {
                int max = this.stack.getMaxDamage(), cur = max - this.stack.getDamageValue();
                this.durText = Component.literal(String.format("%,d / %,d", cur, max));
                this.durFrac = max <= 0 ? 1 : cur / (float) max;
            }

            // Gemas engastadas: en la columna derecha va la gema con su nombre y calidad;
            // lo que suma va en la lista de stats, con un mini ícono de la gema
            int sockets = SocketHelper.getSockets(this.stack);
            if (sockets > 0) {
                List<GemInstance> list = SocketHelper.getGems(this.stack);
                for (int i = 0; i < sockets; i++) {
                    GemInstance inst = i < list.size() ? list.get(i) : null;
                    int w = (int) (GEM_COL / 0.75F);
                    if (inst != null && inst.isValid()) {
                        Component gemName = Component.translatable("item.apotheosis.gem." + inst.gem().getId());
                        List<FormattedCharSequence> n = this.font.split(gemName, w);
                        FormattedCharSequence q = Component.translatable("gem_quality." + inst.rarity().getId())
                            .withStyle(Style.EMPTY.withColor(inst.rarity().get().getColor())).getVisualOrderText();
                        int h = 18 + (n.size() + 1) * 7 + 4;
                        this.gems.add(new GemCell(inst, n, q, h));
                        boolean first = true;
                        for (FormattedCharSequence seq : this.font.split(SocketTooltipRenderer.getSocketDesc(inst), maxLeft - 11)) {
                            this.rows.add(new Row(seq, null, first ? inst : null, true));
                            widest = Math.max(widest, this.font.width(seq) + 11);
                            first = false;
                        }
                        // subestadísticas de la gema, debajo de lo que suma
                        for (Component sub : Substats.describe(inst.gemStack())) {
                            Component line = Component.literal("· ").withStyle(ChatFormatting.DARK_GRAY).append(sub);
                            for (FormattedCharSequence seq : this.font.split(line, maxLeft - 11)) {
                                this.rows.add(new Row(seq, null, null, true));
                                widest = Math.max(widest, this.font.width(seq) + 11);
                            }
                        }
                    }
                    else {
                        this.gems.add(new GemCell(null, this.font.split(Component.translatable("socket.apotheosis.empty"), w), null, 18 + 7 + 4));
                    }
                }
            }

            int bigW = 0;
            for (String[] b : this.bigNumbers) {
                bigW += Math.max(this.font.width(b[0]) * 0.75F, this.font.width(b[1]) * 1.5F) + 12 + (pinned ? 22 : 0);
            }
            this.leftWidth = Math.max(Math.max(widest, bigW), 140);
            int bodyW = this.leftWidth + (this.gems.isEmpty() ? 0 : 10 + GEM_COL) + DUR_W;
            int headW = Math.max(this.font.width(this.name) + 16, this.banner == null ? 0 : (int) (this.font.width(this.banner) * 0.75F) + 30);
            this.width = PAD * 2 + Math.max(bodyW, headW);

            int hh = 0;
            if (this.banner != null) hh += 10;
            hh += 11 + 9;
            if (!this.chips.isEmpty()) hh += 12;
            this.headerHeight = hh + 6;

            int left = (this.bigNumbers.isEmpty() ? 0 : 24) + this.rows.size() * LINE;
            // columna derecha: gemas (si hay) y siempre la durabilidad
            int right = 0;
            if (!this.gems.isEmpty()) {
                right = 10;
                for (GemCell g : this.gems)
                    right += g.height();
            }
            this.bodyHeight = Math.max(left, right);

            this.compact = !pinned && TooltipKeys.compactHeld() && !TooltipKeys.compareHeld();
            if (this.compact) {
                int nameW = this.font.width(this.name);
                int gemsW = this.gems.size() * 18;
                this.compactWidth = PAD * 2 + Math.max(Math.max(nameW, bigW), Math.max(gemsW, (int) (this.font.width(this.compactSubtitle()) * 0.75F)));
                this.fullHeight = PAD + 11 + 9 + (this.bigNumbers.isEmpty() ? 0 : 24) + (this.gems.isEmpty() ? 0 : 18) + PAD - 2;
                this.visibleHeight = this.fullHeight;
            }
            else {
                this.compactWidth = 0;
                this.fullHeight = PAD + this.headerHeight + this.bodyHeight + PAD + 6;
                // en la comparación el tooltip ocupa todo el alto disponible; suelto, solo lo que necesita
                this.visibleHeight = pinned ? Math.max(60, maxHeight) : Math.min(this.fullHeight, Math.max(60, maxHeight));
                if (pinned) {
                    // nada: la comparación lleva su propio desplazamiento
                }
                else if (!ItemStack.matches(this.stack, scrollStack)) {
                    scrollStack = this.stack.copy();
                    scroll = 0;
                }
                if (!pinned) {
                    maxScroll = this.fullHeight - this.visibleHeight;
                    scroll = Mth.clamp(scroll, 0, Math.max(0, maxScroll));
                }
            }
        }

        int overflow() {
            return Math.max(0, this.fullHeight - this.visibleHeight);
        }

        int widthPx() {
            return this.compact ? this.compactWidth : this.width;
        }

        private final int compactWidth;

        private Component compactSubtitle() {
            return this.banner == null ? this.subtitle : Component.empty().append(this.banner).append(" · ").append(this.subtitle);
        }

        private double value(EquipmentSlot slot, Attribute attr, double base) {
            double add = 0, mulBase = 0, mulTotal = 1;
            for (AttributeModifier m : this.stack.getAttributeModifiers(slot).get(attr)) {
                if (m.getOperation() == Operation.ADDITION) add += m.getAmount();
                else if (m.getOperation() == Operation.MULTIPLY_BASE) mulBase += m.getAmount();
                else mulTotal *= 1 + m.getAmount();
            }
            double v = base + add;
            return (v + v * mulBase) * mulTotal;
        }

        private static String fmt(double d) {
            return Math.abs(d - Math.rint(d)) < 0.05 ? String.valueOf((long) Math.rint(d)) : String.format("%.1f", d);
        }

        @Override
        public int getHeight() {
            return this.visibleHeight;
        }

        @Override
        public int getWidth(Font font) {
            return this.compact ? this.compactWidth : this.width;
        }

        @Override
        public void renderText(Font font, int x, int y, Matrix4f matrix, BufferSource buffer) {}

        @Override
        public void renderImage(Font font, int x0, int y0, GuiGraphics gfx) {
            lastRender = Util.getMillis();
            if (this.compact) {
                this.renderCompact(font, x0, y0, gfx);
                return;
            }
            int w = this.width, h = this.visibleHeight;
            Frame.draw(gfx, x0, y0, w, h, this.color, this.tier);
            int max = this.pinned ? this.overflow() : maxScroll;
            int off = max > 0 ? (this.pinned ? Mth.clamp(this.localScroll, 0, max) : scroll) : 0;
            gfx.enableScissor(x0 + 2, y0 + 3, x0 + w - 2, y0 + h - 3);
            this.renderContent(font, x0, y0 - off, gfx);
            gfx.disableScissor();
            this.renderDurabilityLine(x0, y0, w, h, gfx);
            if (max > 0) {
                // barra de desplazamiento y aviso
                int track = h - 12;
                int bar = Math.max(10, track * h / this.fullHeight);
                int by = y0 + 6 + (int) ((track - bar) * (off / (float) max));
                gfx.fill(x0 + w - 5, y0 + 6, x0 + w - 4, y0 + h - 6, 0x33FFFFFF);
                gfx.fill(x0 + w - 6, by, x0 + w - 3, by + bar, 0xCC000000 | Frame.lighten(this.color, 0.3F));
                // flechas: ▲ si ya bajaste, ▼ que rebota si queda más abajo
                if (off > 0) {
                    small(gfx, Component.literal("▲"), x0 + w / 2, y0 + 4, 0xCCFFFFFF, 0.75F, true);
                }
                if (off < max) {
                    gfx.fillGradient(x0 + 2, y0 + h - 26, x0 + w - 2, y0 + h - 3, 0x00000000, 0xE0000000);
                    int bounce = (int) Math.round(Math.sin(Util.getMillis() / 160.0) * 1.5 + 1.5);
                    small(gfx, Component.literal("▼"), x0 + w / 2, y0 + h - 20 + bounce, 0xEEFFFFFF, 1F, true);
                    Component hint = this.pinned ? Component.translatable("tooltip.trascendencia.scroll_hint_pinned")
                        : Component.translatable("tooltip.trascendencia.scroll_hint", TooltipKeys.name(TooltipKeys.SCROLL));
                    small(gfx, hint, x0 + w / 2, y0 + h - 10, 0xFFB0B0B0, 0.75F, true);
                }
            }
        }

        private void renderCompact(Font font, int x0, int y0, GuiGraphics gfx) {
            int w = this.compactWidth, h = this.visibleHeight;
            Frame.draw(gfx, x0, y0, w, h, this.color, Math.min(this.tier, 3));
            int cx = x0 + w / 2;
            int y = y0 + PAD;
            FormattedCharSequence nameSeq = net.minecraft.locale.Language.getInstance().getVisualOrder(this.name);
            gfx.drawString(font, nameSeq, cx - font.width(nameSeq) / 2, y, 0xFFFFFFFF, true);
            y += 11;
            small(gfx, this.compactSubtitle(), cx, y, 0xFF000000 | Frame.lighten(this.color, 0.35F), 0.75F, true);
            y += 9;
            if (!this.bigNumbers.isEmpty()) {
                int total = 0;
                for (String[] b : this.bigNumbers)
                    total += (int) Math.max(font.width(b[0]) * 0.75F, font.width(b[1]) * 1.5F) + 12;
                int bx = cx - (total - 12) / 2;
                for (String[] b : this.bigNumbers) {
                    small(gfx, Component.literal(b[0]), bx, y, 0xFF8A8A8A, 0.75F, false);
                    gfx.pose().pushPose();
                    gfx.pose().translate(bx, y + 8, 0);
                    gfx.pose().scale(1.5F, 1.5F, 1);
                    gfx.drawString(font, b[1], 0, 0, 0xFF000000 | Integer.parseInt(b[2], 16), true);
                    gfx.pose().popPose();
                    bx += (int) Math.max(font.width(b[0]) * 0.75F, font.width(b[1]) * 1.5F) + 12;
                }
                y += 24;
            }
            if (!this.gems.isEmpty()) {
                int gx = cx - this.gems.size() * 18 / 2 + 1;
                for (GemCell g : this.gems) {
                    if (g.inst() != null) gfx.renderFakeItem(g.inst().gemStack(), gx, y);
                    else Frame.emptySocket(gfx, gx, y);
                    gx += 18;
                }
            }
        }

        /** Todo el contenido del tooltip completo; se dibuja desplazado y recortado al marco. */
        private void renderContent(Font font, int x0, int y0, GuiGraphics gfx) {
            int w = this.width;

            int cx = x0 + w / 2;
            int y = y0 + PAD;
            if (this.banner != null) {
                small(gfx, this.banner, cx, y, 0xFF000000 | Frame.lighten(this.color, 0.35F), 0.75F, true);
                int bw = (int) (font.width(this.banner) * 0.75F) + 16;
                gfx.fill(cx - bw / 2, y - 2, cx + bw / 2, y - 1, 0xFF000000 | this.color);
                gfx.fill(cx - bw / 2, y + 7, cx + bw / 2, y + 8, 0xFF000000 | this.color);
                y += 10;
            }
            FormattedCharSequence nameSeq = net.minecraft.locale.Language.getInstance().getVisualOrder(this.name);
            gfx.drawString(font, nameSeq, cx - font.width(nameSeq) / 2, y, 0xFFFFFFFF, true);
            y += 11;
            small(gfx, this.subtitle, cx, y, 0xFF8F8F8F, 0.75F, true);
            y += 9;
            if (!this.chips.isEmpty()) {
                int total = 0;
                for (Element el : this.chips)
                    total += (int) (font.width(I18n.get("element.trascendencia." + el.id)) * 0.75F) + 18;
                int cxx = cx - total / 2;
                for (Element el : this.chips) {
                    int cw = (int) (font.width(I18n.get("element.trascendencia." + el.id)) * 0.75F) + 14;
                    int c = 0xFF000000 | Icons.color(el);
                    gfx.renderOutline(cxx, y + 1, cw, 10, c);
                    Icons.draw(gfx, el, cxx + 2, y + 2);
                    small(gfx, Component.translatable("element.trascendencia." + el.id), cxx + 11, y + 3, c, 0.75F, false);
                    cxx += cw + 4;
                }
                y += 12;
            }
            // divisor
            for (int i = 0; i < w - 2 * PAD; i++) {
                float t = 1 - Math.abs(i / (float) (w - 2 * PAD) * 2 - 1);
                gfx.fill(x0 + PAD + i, y + 2, x0 + PAD + i + 1, y + 3, ((int) (t * 0x88) << 24) | 0xFFFFFF);
            }
            y += 6;

            // columna izquierda
            int lx = x0 + PAD;
            int ly = y;
            if (!this.bigNumbers.isEmpty()) {
                int bx = lx;
                for (int bi = 0; bi < this.bigNumbers.size(); bi++) {
                    String[] b = this.bigNumbers.get(bi);
                    small(gfx, Component.literal(b[0]), bx, ly, 0xFF8A8A8A, 0.75F, false);
                    gfx.pose().pushPose();
                    gfx.pose().translate(bx, ly + 8, 0);
                    gfx.pose().scale(1.5F, 1.5F, 1);
                    gfx.drawString(font, b[1], 0, 0, 0xFF000000 | Integer.parseInt(b[2], 16), true);
                    gfx.pose().popPose();
                    int vw = (int) (font.width(b[1]) * 1.5F);
                    // comparación: diferencia contra el primer ítem, en verde si sube y en rojo si baja
                    Double other = this.compareTo == null ? null : this.compareTo.bigValue(b[0]);
                    int extra = 0;
                    if (other != null) {
                        double d = this.bigValues.get(bi) - other;
                        if (Math.abs(d) >= 0.05) {
                            String ds = (d > 0 ? "+" : "") + fmt(d);
                            small(gfx, Component.literal(ds), bx + vw + 2, ly + 13, d > 0 ? 0xFF6BE36B : 0xFFFF6B6B, 0.75F, false);
                            extra = (int) (font.width(ds) * 0.75F) + 3;
                        }
                    }
                    bx += (int) Math.max(font.width(b[0]) * 0.75F, vw + extra) + 12;
                }
                ly += 24;
            }

            for (Row r : this.rows) {
                int tx = r.indent() ? lx + 11 : lx;
                if (r.icon() != null) {
                    Icons.draw(gfx, r.icon(), lx, ly);
                }
                else if (r.gem() != null) {
                    // mini ícono de la gema que aporta esta línea
                    gfx.pose().pushPose();
                    gfx.pose().translate(lx, ly - 0.5F, 0);
                    gfx.pose().scale(0.5F, 0.5F, 1);
                    gfx.renderFakeItem(r.gem().gemStack(), 0, 0);
                    gfx.pose().popPose();
                }
                gfx.drawString(font, r.text(), tx, ly, 0xFFD6D6D6, true);
                ly += LINE;
            }

            // columna derecha: gemas y durabilidad
            int gx = x0 + PAD + this.leftWidth + 10;
            int gy = y;
            if (!this.gems.isEmpty()) {
                gfx.fill(gx - 5, y, gx - 4, y + this.bodyHeight, 0x1AFFFFFF);
                small(gfx, Component.translatable("tooltip.trascendencia.gems"), gx + GEM_COL / 2, gy, 0xFF8A8A8A, 0.75F, true);
                gy += 10;
                for (GemCell g : this.gems) {
                    int icx = gx + GEM_COL / 2 - 8;
                    if (g.inst() != null) {
                        gfx.fill(icx - 1, gy - 1, icx + 17, gy + 17, 0x40000000 | (g.inst().rarity().get().getColor().getValue() & 0xFFFFFF));
                        gfx.renderFakeItem(g.inst().gemStack(), icx, gy);
                    }
                    else {
                        Frame.emptySocket(gfx, icx, gy);
                    }
                    int ty = gy + 19;
                    for (FormattedCharSequence s : g.name()) {
                        smallSeq(gfx, s, gx + GEM_COL / 2, ty, g.inst() == null ? 0xFF9A9A9A : 0xFFE0E0E0);
                        ty += 7;
                    }
                    if (g.quality() != null) {
                        smallSeq(gfx, g.quality(), gx + GEM_COL / 2, ty, 0xFFFFFFFF);
                        ty += 7;
                    }
                    gy += g.height();
                }
                gy += 4;
            }
        }

        /**
         * Línea de durabilidad: su propia columna pegada al borde derecho, de arriba a abajo del marco.
         * Se vacía desde arriba y pasa de verde a amarillo a rojo; si es irrompible queda llena en cian.
         */
        private void renderDurabilityLine(int x0, int y0, int w, int h, GuiGraphics gfx) {
            int x = x0 + w - 11, top = y0 + 6, bottom = y0 + h - 6, lw = 3;
            gfx.fill(x, top, x + lw, bottom, 0xFF151515);
            if (this.durFrac < 0) {
                gfx.fill(x, top, x + lw, bottom, 0xFF6FE7FF);
                return;
            }
            float f = Mth.clamp(this.durFrac, 0, 1);
            int col = f > 0.5F ? lerp(0xE0C040, 0x55DD55, (f - 0.5F) * 2) : lerp(0xE05050, 0xE0C040, f * 2);
            int fillTop = bottom - Math.round((bottom - top) * f);
            gfx.fill(x, fillTop, x + lw, bottom, 0xFF000000 | col);
        }

        private static int lerp(int a, int b, float t) {
            return Frame.mix(a, b, t);
        }

        Double bigValue(String label) {
            for (int i = 0; i < this.bigNumbers.size(); i++)
                if (this.bigNumbers.get(i)[0].equals(label)) return this.bigValues.get(i);
            return null;
        }

        private void small(GuiGraphics gfx, Component c, int x, int y, int color, float scale, boolean centered) {
            gfx.pose().pushPose();
            int w = (int) (this.font.width(c) * scale);
            gfx.pose().translate(centered ? x - w / 2F : x, y, 0);
            gfx.pose().scale(scale, scale, 1);
            gfx.drawString(this.font, c, 0, 0, color, true);
            gfx.pose().popPose();
        }

        private void smallSeq(GuiGraphics gfx, FormattedCharSequence s, int cx, int y, int color) {
            gfx.pose().pushPose();
            float w = this.font.width(s) * 0.75F;
            gfx.pose().translate(cx - w / 2F, y, 0);
            gfx.pose().scale(0.75F, 0.75F, 1);
            gfx.drawString(this.font, s, 0, 0, color, true);
            gfx.pose().popPose();
        }
    }

}
