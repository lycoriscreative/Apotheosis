package dev.shadowsoffire.apotheosis.adventure.client;

import org.joml.Matrix4f;

import dev.shadowsoffire.apotheosis.Apotheosis;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketedGems;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemInstance;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

public class SocketTooltipRenderer implements ClientTooltipComponent {

    public static final ResourceLocation SOCKET = new ResourceLocation(Apotheosis.MODID, "textures/gui/socket.png");

    private final SocketComponent comp;
    /** Trascendencia: cada ranura ocupa una fila de 20 px con la gema real a tamaño completo. */
    private final int spacing = 20;

    public SocketTooltipRenderer(SocketComponent comp) {
        this.comp = comp;
    }

    @Override
    public int getHeight() {
        return this.spacing * this.comp.gems.size();
    }

    @Override
    public int getWidth(Font font) {
        int maxWidth = 0;
        for (GemInstance inst : this.comp.gems.gems()) {
            int w = font.width(getSocketDesc(inst));
            if (inst.isValid()) w = Math.max(w, font.width(inst.gemStack().getHoverName()));
            maxWidth = Math.max(maxWidth, w + 22);
        }
        return maxWidth;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics gfx) {
        for (int i = 0; i < this.comp.gems.size(); i++) {
            // marco de la ranura al doble de tamaño, para que entre la gema de 16 px
            gfx.blit(SOCKET, x, y + this.spacing * i, 18, 18, 0F, 0F, 9, 9, 9, 9);
        }
        for (GemInstance inst : this.comp.gems()) {
            if (inst.isValid()) {
                gfx.renderFakeItem(inst.gemStack(), x + 1, y + 1);
            }
            y += this.spacing;
        }
    }

    @Override
    public void renderText(Font pFont, int pX, int pY, Matrix4f pMatrix4f, BufferSource pBufferSource) {
        for (int i = 0; i < this.comp.gems.size(); i++) {
            GemInstance inst = this.comp.gems.get(i);
            int rowY = pY + this.spacing * i;
            if (inst.isValid()) {
                // nombre de la gema con el color de su calidad, y debajo lo que da en este ítem
                pFont.drawInBatch(inst.gemStack().getHoverName(), pX + 22, rowY + 1, 0xFFFFFF, true, pMatrix4f, pBufferSource, Font.DisplayMode.NORMAL, 0, 15728880);
                pFont.drawInBatch(getSocketDesc(inst), pX + 22, rowY + 11, 0xAABBCC, true, pMatrix4f, pBufferSource, Font.DisplayMode.NORMAL, 0, 15728880);
            }
            else {
                pFont.drawInBatch(getSocketDesc(inst), pX + 22, rowY + 6, 0x8899AA, true, pMatrix4f, pBufferSource, Font.DisplayMode.NORMAL, 0, 15728880);
            }
        }
    }

    public static Component getSocketDesc(GemInstance inst) {
        if (!inst.isValid()) return Component.translatable("socket.apotheosis.empty");
        return inst.getSocketBonusTooltip();
    }

    public static record SocketComponent(ItemStack socketed, SocketedGems gems) implements TooltipComponent {}

}
