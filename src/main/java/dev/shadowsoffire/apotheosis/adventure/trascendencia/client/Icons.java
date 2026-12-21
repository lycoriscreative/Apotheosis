package dev.shadowsoffire.apotheosis.adventure.trascendencia.client;

import dev.shadowsoffire.apotheosis.adventure.trascendencia.TrascendenciaObjects.Element;
import net.minecraft.client.gui.GuiGraphics;

/** Íconos de 8×8 de cada elemento, con los colores del diseño aprobado. */
final class Icons {

    private Icons() {}

    static int color(Element el) {
        return switch (el) {
            case FIRE -> 0xFF7A2A;
            case ICE -> 0x8FE3FF;
            case LIGHTNING -> 0xFFE14A;
            case POISON -> 0x7DFF5A;
            case WIND -> 0xBDF5E6;
            case DARKNESS -> 0xA07BFF;
            case LIGHT -> 0xFFF2A8;
            case PRIMORDIAL -> 0xFFFFFF;
            case ARCANE -> 0xC77DFF;
        };
    }

    private static String[] shape(Element el) {
        return switch (el) {
            case FIRE -> new String[] { "...#....", "...##...", "..###...", "..####..", ".######.", ".##..##.", ".##..##.", "..####.." };
            case ICE -> new String[] { "...##...", "#..##..#", ".#.##.#.", "########", "########", ".#.##.#.", "#..##..#", "...##..." };
            case LIGHTNING -> new String[] { "....###.", "...###..", "..###...", ".######.", "...###..", "..###...", ".##.....", "#......." };
            case POISON -> new String[] { "...##...", "...##...", "..####..", ".######.", "########", "########", ".######.", "..####.." };
            case WIND -> new String[] { "....###.", ".......#", "#######.", "........", "########", "......#.", "....##..", "........" };
            case DARKNESS -> new String[] { "..####..", ".###....", "###.....", "###.....", "###.....", "###.....", ".###....", "..####.." };
            case LIGHT -> new String[] { "...##...", "...##...", "..####..", "########", "########", "..####..", "...##...", "...##..." };
            case PRIMORDIAL -> new String[] { "...##...", "...##...", "..####..", "########", "..####..", "...##...", "...##...", "........" };
            case ARCANE -> new String[] { "...##...", "..#..#..", ".#.##.#.", "#.#..#.#", "#.#..#.#", ".#.##.#.", "..#..#..", "...##..." };
        };
    }

    static void draw(GuiGraphics gfx, Element el, int x, int y) {
        int c = 0xFF000000 | color(el);
        String[] s = shape(el);
        for (int j = 0; j < s.length; j++) {
            for (int i = 0; i < s[j].length(); i++) {
                if (s[j].charAt(i) == '#') gfx.fill(x + i, y + j, x + i + 1, y + j + 1, c);
            }
        }
    }
}
