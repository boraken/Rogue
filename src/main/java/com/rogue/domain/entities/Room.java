package com.rogue.domain.entities;

import com.rogue.domain.entities.enemies.Enemy;
import com.rogue.domain.entities.items.Item;

import java.util.ArrayList;
import java.util.List;

/**
 * Room — комната в подземелье.
 * Каждый уровень разделён на 9 секций (3×3 сетка).
 * В каждой секции генерируется одна комната случайного размера.
 * Комната определяется прямоугольником:
 *   - x, y — координаты левого верхнего угла
 *   - width, height — размеры (включая стены)
 *
 * Внутри комнаты могут находиться монстры и предметы.
 * Стены комнаты (по периметру) и запертые двери - непроходимы.
 */
public class Room {

    /** Координаты левого верхнего угла комнаты. */
    private final int x, y;
    /** Размеры комнаты (ширина и высота, включая стены). */
    private final int width, height;

    /** Список монстров в комнате. */
    private final List<Enemy> enemies;
    /** Список предметов на полу комнаты. */
    private final List<Item> items;

    /** Цвет двери, блокирующей вход. null — нет двери. */
    private DoorColor doorColor;
    /** Есть ли ключ в этой комнате. */
    private DoorColor keyColor;

    public Room(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.enemies = new ArrayList<>();
        this.items = new ArrayList<>();
        this.doorColor = null;
        this.keyColor = null;
    }

    // ==================== ПРОВЕРКИ ПРИНАДЛЕЖНОСТИ ====================

    /**
     * Проверяет, находится ли позиция внутри комнаты, не на стене.
     * Внутренняя область: x+1..x+width-2, y+1..y+height-2.
     *
     * @param pos проверяемая позиция
     * @return true, если позиция внутри комнаты (не на стене)
     */
    public boolean containsInside(Position pos) {
        return pos.x() > x && pos.x() < x + width - 1
            && pos.y() > y && pos.y() < y + height - 1;
    }

    /**
     * Проверяет, находится ли позиция в пределах комнаты (включая стены).
     */
    public boolean containsIncludingWalls(Position pos) {
        return pos.x() >= x && pos.x() < x + width
            && pos.y() >= y && pos.y() < y + height;
    }

    /**
     * Центр комнаты — используется для генерации коридоров.
     */
    public Position getCenter() {
        return new Position(x + width / 2, y + height / 2);
    }

    // ==================== ГЕТТЕРЫ ====================

    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }

    public List<Enemy> getEnemies() { return enemies; }
    public List<Item> getItems() { return items; }

    public DoorColor getDoorColor() { return doorColor; }
    public void setDoorColor(DoorColor color) { this.doorColor = color; }
    public DoorColor getKeyColor() { return keyColor; }
    public void setKeyColor(DoorColor color) { this.keyColor = color; }
}
