package com.rogue.domain.entities;

/**
 * Corridor — сегмент коридора между комнатами.
 *
 * Коридор — это прямоугольная область, по которой можно перемещаться.
 * Один «логический» коридор между двумя комнатами может состоять
 * из 1–3 сегментов (прямой или с изгибами).
 */
public class Corridor {

    /** Координаты левого верхнего угла сегмента коридора. */
    private final int x, y;
    /** Размеры сегмента (ширина и высота, включая стены коридора). */
    private final int width, height;

    public Corridor(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /**
     * Проверяет, находится ли позиция ВНУТРИ коридора (не на стене).
     * Внутренняя область: x+1..x+width-2, y+1..y+height-2.
     */
    public boolean containsInside(Position pos) {
        return pos.x() > x && pos.x() < x + width - 1
            && pos.y() > y && pos.y() < y + height - 1;
    }

    /**
     * Проверяет, находится ли позиция в пределах коридора (включая стены).
     */
    public boolean containsIncludingWalls(Position pos) {
        return pos.x() >= x && pos.x() < x + width
            && pos.y() >= y && pos.y() < y + height;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
}
