package fr.takuma.backrooms.client.screen;

import net.minecraft.client.gui.DrawContext;

/** Petites icônes pixel dessinées à la main (une lettre = un pixel). */
public final class Icons {
    private Icons() {}

    public static final String[] CROSS = {
            "X.....X", ".X...X.", "..X.X..", "...X...", "..X.X..", ".X...X.", "X.....X"};
    public static final String[] GEAR = {
            "...X...", ".XXXXX.", ".XX.XX.", "XX...XX", ".XX.XX.", ".XXXXX.", "...X..."};
    public static final String[] DOOR = {
            "XXXXX", "X...X", "X...X", "X..XX", "X...X", "X...X", "XXXXX"};
    public static final String[] SHIRT = {
            "XX.XX", "XXXXX", ".XXX.", ".XXX.", ".XXX."};
    public static final String[] PLAY = {
            "X....", "XXX..", "XXXX.", "XXXXX", "XXXX.", "XXX..", "X...."};
    public static final String[] ARROW = {
            "...X...", "....X..", ".....X.", "XXXXXXX", ".....X.", "....X..", "...X..."};
    public static final String[] SLIDERS = {
            "XXX.....", "XXXXXXXX", "XXX.....", "........", ".....XXX", "XXXXXXXX", ".....XXX"};

    public static void draw(DrawContext context, String[] icon, int x, int y, int scale, int color) {
        for (int row = 0; row < icon.length; row++) {
            String line = icon[row];
            for (int col = 0; col < line.length(); col++) {
                if (line.charAt(col) == 'X') {
                    context.fill(x + col * scale, y + row * scale, x + (col + 1) * scale, y + (row + 1) * scale, color);
                }
            }
        }
    }

    public static int width(String[] icon, int scale) {
        return icon[0].length() * scale;
    }

    public static int height(String[] icon, int scale) {
        return icon.length * scale;
    }
}
