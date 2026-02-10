package com.rogue.domain.entities.items;

import com.rogue.domain.entities.DoorColor;
import com.rogue.domain.entities.Position;

/**
 * Key — цветной ключ для открытия двери.
 * Ключ имеет цвет (DoorColor). При подборе ключ добавляется в набор ключей игрока.
 * Ключи не занимают слоты в рюкзаке — они хранятся отдельно.
 * Как в DOOM, ключи отображаются на экране.
 * После открытия двери ключ не пропадает, игрок может открыть все двери того же цвета,
 * но только на уровне.
 */
public class Key extends Item {

    /** Цвет ключа — определяет, какую дверь можно открыть. */
    private final DoorColor keyColor;

    public Key(Position position, DoorColor keyColor) {
        // Имя ключа формируется из цвета.
        super(keyColor.name() + " Key", position);
        this.keyColor = keyColor;
    }

    /**
     * Возвращает тип предмета — KEY.
     */
    @Override
    public ItemType getType() { return ItemType.KEY; }

    public DoorColor getKeyColor() { return keyColor; }
}
