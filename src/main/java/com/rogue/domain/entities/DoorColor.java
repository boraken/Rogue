package com.rogue.domain.entities;

/**
 * DoorColor — цвета ключей и дверей.
 * Каждая дверь имеет цвет, и открыть её можно только ключом того же цвета.
 * Генератор дверей и ключей проверяет, что нет soft-lock'ов,
 * т.е. тупиков, где нужный ключ за закрытой дверью.
 */
public enum DoorColor {
    RED('R', "RED"),
    BLUE('B', "BLUE"),
    GREEN('G', "GREEN"),
    YELLOW('Y', "YELLOW");

    private final char symbol;
    private final String colorName;

    DoorColor(char symbol, String colorName) {
        this.symbol = symbol;
        this.colorName = colorName;
    }

    public char getSymbol() { return symbol; }
    public String getColorName() { return colorName; }
}
