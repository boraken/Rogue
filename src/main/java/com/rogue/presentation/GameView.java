package com.rogue.presentation;

import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.TextCharacter;
import com.googlecode.lanterna.TextColor;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;
import com.googlecode.lanterna.screen.Screen;
import com.googlecode.lanterna.screen.TerminalScreen;
import com.googlecode.lanterna.terminal.DefaultTerminalFactory;
import com.googlecode.lanterna.terminal.Terminal;

import com.rogue.domain.GameConstants;
import com.rogue.domain.GameSession;
import com.rogue.domain.RayCaster3D;
import com.rogue.domain.entities.*;
import com.rogue.domain.entities.enemies.Enemy;
import com.rogue.domain.entities.enemies.EnemyType;
import com.rogue.domain.entities.items.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * GameView — класс отображения игры через Lanterna.
 * Lanterna — Java-библиотека для создания текстовых (консольных) интерфейсов.
 * Аналог ncurses (C) или curses (Python).
 * Основные концепции Lanterna:
 *   - Terminal: низкоуровневое управление терминалом (курсор, символы, цвета).
 *   - Screen: буферизованный «экран» — рисуем в буфер, затем .refresh() отображает.
 *     Это избавляет от мерцания (double buffering).
 *   - TextCharacter: один символ с цветом переднего плана и фона.
 * Класс реализует главный цикл: рисование → ввод → обработка → повтор.
 */
public class GameView {

    /** Lanterna Screen — буферизованный экран для отрисовки. */
    private Screen screen;
    /** Presenter — связующее звено с бизнес-логикой. */
    private final GamePresenter presenter;

    /** Смещения для центрирования карты на экране. */
    private int offsetX, offsetY;

    // ==================== 3D-РЕЖИМ ====================
    //
    // Для 3D-рендеринга используется отдельный движок RayCaster3D,
    // который вычисляет псевдо-3D изображение методом Ray Casting.
    // Миникарта (2D-превью) рисуется в правом верхнем углу экрана.
    // используя тот же 2D-рендеринг, putChar проверяет, включён ли minimapMode, и перенаправляет
    // отрисовку в область миникарты с обрезкой по вьюпорту.

    /** Движок 3D-рендеринга (Ray Casting). Создаётся один раз. */
    private final RayCaster3D rayCaster = new RayCaster3D();

    /**
     * Флаг режима миникарты.
     * Когда true — putChar рисует в область миникарты (правый верхний угол).
     * Когда false — putChar рисует в обычную область (полный экран).
     */
    private boolean minimapMode = false;

    /** Координаты миникарты на экране (в символах терминала). */
    private int minimapScreenX, minimapScreenY;

    /**
     * Вьюпорт миникарты в координатах карты (map coordinates).
     * Определяет, какая часть карты видна на миникарте.
     * Вьюпорт центрирован на позиции игрока.
     */
    private int minimapViewMinX, minimapViewMinY;
    private int minimapViewW, minimapViewH;

    public GameView(GamePresenter presenter) {
        this.presenter = presenter;
    }

    /**
     * Инициализирует Lanterna и запускает главный цикл игры.
     */
    public void run() throws IOException {
        // DefaultTerminalFactory автоматически определяет тип терминала (Unix/Windows)
        Terminal terminal = new DefaultTerminalFactory().createTerminal();
        // TerminalScreen — «экран» с двойной буферизацией поверх Terminal
        screen = new TerminalScreen(terminal);
        screen.startScreen();           // Переключает терминал в «полноэкранный» режим
        screen.setCursorPosition(null);  // Скрывает мигающий курсор

        try {
            // Главный цикл: рисование → ввод → обработка
            boolean exit = false;
            while (!exit) {
                render(); // Отрисовка текущего экрана
                exit = handleInput(); // Ожидание и обработка нажатия клавиши
            }
        } finally {
            // Восстановление терминала при любом исходе (нормальный выход или ошибка)
            screen.stopScreen();
        }
    }

    // ==================== ОТРИСОВКА ====================

    /**
     * Перенаправляет отрисовку на метод, соответствующий текущему экрану.
     */
    private void render() throws IOException {
        screen.clear(); // Очищаем буфер

        // Вычисляем смещения для центрирования
        TerminalSize size = screen.getTerminalSize();
        offsetX = (size.getColumns() - GameConstants.MAP_WIDTH) / 2;
        offsetY = (size.getRows() - GameConstants.MAP_HEIGHT - 2) / 2;
        if (offsetX < 0) offsetX = 0;
        if (offsetY < 0) offsetY = 0;

        switch (presenter.getCurrentScreen()) {
            case TITLE -> renderTitleScreen(size);
            case MENU -> renderMenuScreen(size);
            case GAME -> {
                if (presenter.getSession().is3DMode()) {
                    renderGameScreen3D(size);
                } else {
                    renderGameScreen();
                }
            }
            case SCOREBOARD -> renderScoreboardScreen(size);
            case GAME_OVER -> renderGameOverScreen(size);
            case VICTORY -> renderVictoryScreen(size);
            case ITEM_SELECT -> {
                // Экран выбора предмета: рисуем игру + оверлей списка поверх.
                // renderItemSelectScreen() внутри вызывает renderGameScreen(),
                // поэтому для 3D-режима подменяем только фон
                if (presenter.getSession().is3DMode()) {
                    renderGameScreen3D(size);
                    renderItemSelectOverlay();
                } else {
                    renderItemSelectScreen();
                }
            }
        }

        screen.refresh(); // Отображаем буфер на экран
    }

    // ==================== ЭКРАН ЗАГОЛОВКА ====================

    private void renderTitleScreen(TerminalSize size) {
        String[] title = {
                "  ____   ___   ____ _   _ _____",
                "  |  _ \\ / _ \\ / ___| | | | ____|",
                "| |_) | | | | |  _| | | |  _|",
                " |  _ <| |_| | |_| | |_| | |___",
                "  |_| \\_\\\\___/ \\____|\\___/|_____|",
                "",
                "    It's Rogue we have here..",
                "",
                "  Нажмите любую клавишу для продолжения..."
        };
        int startY = (size.getRows() - title.length) / 2;
        for (int i = 0; i < title.length; i++) {
            drawString(
                    (size.getColumns() - title[i].length()) / 2,
                    startY + i,
                    title[i], TextColor.ANSI.CYAN, TextColor.ANSI.BLACK
            );
        }
    }

    // ==================== ЭКРАН МЕНЮ ====================

    private void renderMenuScreen(TerminalSize size) {
        String[] items = { "  NEW  GAME  ", "  LOAD GAME  ", "  SCOREBOARD ", "  EXIT GAME  " };
        String header = "     GAME  MENU     ";
        int w = header.length() + 4;
        int h = items.length + 4;
        int sx = (size.getColumns() - w) / 2;
        int sy = (size.getRows() - h) / 2;

        drawString(sx, sy, header, TextColor.ANSI.YELLOW, TextColor.ANSI.BLACK);
        drawString(sx, sy + 1, "+" + "-".repeat(w - 2) + "+", TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);

        for (int i = 0; i < items.length; i++) {
            TextColor fg = (i == presenter.getMenuCursor()) ? TextColor.ANSI.YELLOW : TextColor.ANSI.WHITE;
            String prefix = (i == presenter.getMenuCursor()) ? ">> " : "   ";
            String suffix = (i == presenter.getMenuCursor()) ? " <<" : "   ";
            drawString(sx + 1, sy + 2 + i, prefix + items[i] + suffix, fg, TextColor.ANSI.BLACK);
        }

        drawString(sx, sy + 2 + items.length, "+" + "-".repeat(w - 2) + "+", TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
    }

    // ==================== ИГРОВОЙ ЭКРАН ====================

    /**
     * Отрисовка игрового экрана: карта + статусная панель + сообщения.
     */
    private void renderGameScreen() {
        GameSession session = presenter.getSession();
        Level level = session.getCurrentLevel();
        Player player = session.getPlayer();

        // 1. Отрисовка стен комнат
        renderRooms(level, player);

        // 2. Отрисовка коридоров
        renderCorridors(level, player);

        // 3. Отрисовка внутренностей видимой комнаты (пол)
        renderFloor(level, player);

        // 4. Отрисовка тумана войны для исследованных комнат
        renderFogForVisitedRooms(level, player);

        // 5 Отрисовка дверей
        renderDoors(level);

        // 6. Отрисовка предметов
        renderItems(level, player);

        // 7. Отрисовка выхода
        renderExit(level);

        // 8. Отрисовка монстров
        renderEnemies(level, player);

        // 9. Отрисовка игрока. В 3D-режиме символ игрока показывает направление взгляда.
        putChar(player.getPosition().x(), player.getPosition().y(),
                playerDirectionChar(), TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);

        // 10. Статусная панель внизу
        renderStatusBar(level, player);

        // 11. Последнее сообщение
        if (!session.getLastMessage().isEmpty()) {
            drawString(offsetX, offsetY + GameConstants.MAP_HEIGHT + 2,
                    session.getLastMessage(), TextColor.ANSI.YELLOW, TextColor.ANSI.BLACK);
        }
    }

    /**
     * Отрисовка комнат (стены: '-' горизонтальные, '|' вертикальные).
     */
    private void renderRooms(Level level, Player player) {
        for (int i = 0; i < level.getRooms().length; i++) {
            Room room = level.getRooms()[i];
            if (room == null) continue;

            // Комната видна, если: уже посещена или игрок в ней
            boolean inRoom = room.containsIncludingWalls(player.getPosition());
            if (!level.isRoomVisible(i) && !inRoom) continue;

            // Стены: периметр прямоугольника
            for (int y = room.getY(); y < room.getY() + room.getHeight(); y++) {
                for (int x = room.getX(); x < room.getX() + room.getWidth(); x++) {
                    boolean isTopBottom = (y == room.getY() || y == room.getY() + room.getHeight() - 1);
                    boolean isLeftRight = (x == room.getX() || x == room.getX() + room.getWidth() - 1);

                    if (isTopBottom || isLeftRight) {
                        // Проверяем: является ли эта клетка стены дверным проёмом
                        Position wallPos = new Position(x, y);
                        boolean isDoorway = false;
                        for (Corridor cor : level.getCorridors()) {
                            if (cor.containsInside(wallPos)) {
                                isDoorway = true;
                                break;
                            }
                        }

                        if (isDoorway) {
                            // Порог: '+' виден всегда, когда комната видна
                            putChar(x, y, '+', TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
                        } else if (isTopBottom) {
                            putChar(x, y, '-', TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
                        } else {
                            putChar(x, y, '|', TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
                        }
                    }
                }
            }

            if (inRoom) level.setRoomVisible(i);
        }
    }

    /**
     * Отрисовка коридоров (символ '#').
     */
    private void renderCorridors(Level level, Player player) {
        List<Corridor> corridors = level.getCorridors();
        for (int i = 0; i < corridors.size(); i++) {
            Corridor cor = corridors.get(i);
            boolean playerInCorridor = cor.containsInside(player.getPosition());

            if (!level.isCorridorVisible(i) && !playerInCorridor) continue;

            for (int y = cor.getY() + 1; y < cor.getY() + cor.getHeight() - 1; y++) {
                for (int x = cor.getX() + 1; x < cor.getX() + cor.getWidth() - 1; x++) {
                    Position p = new Position(x, y);
                    // Если пересечение с комнатой — рисуем '+' (дверной проём)
                    boolean inRoom = false;
                    for (Room r : level.getRooms()) {
                        if (r != null && r.containsIncludingWalls(p)) { inRoom = true; break; }
                    }
                    char ch = inRoom ? '+' : '#';
                    putChar(x, y, ch, TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
                }
            }

            if (playerInCorridor) level.setCorridorVisible(i);
        }
    }

    /**
     * Отрисовка пола комнаты (символ '.').
     * Два режима в зависимости от положения игрока:
     * РЕЖИМ 1 — Игрок ВНУТРИ комнаты (не на пороге):
     *   Рисуем весь пол целиком. Туман войны снят полностью.
     * РЕЖИМ 2 — Игрок НА ПОРОГЕ (threshold):
     *   Рисуем только клетки из thresholdVisibleCells — результат Ray-Casting.
     *   Это клетки внутри конуса ±45° с прямой видимостью (Bresenham).
     * Метод level.isPlayerOnThreshold() определяет режим.
     * Метод level.getThresholdVisibleCells() возвращает Set<Position> с результатом.
     */
    private void renderFloor(Level level, Player player) {
        // Ищем комнату, где находится игрок (включая порог)
        Room room = level.findRoomAtOrDoorway(player.getPosition());
        if (room == null) return; // Игрок в коридоре — пол не рисуем

        if (level.isPlayerOnThreshold()) {
            // Режим порога: рисуем только клетки конуса ±45°
            for (Position p : level.getThresholdVisibleCells()) {
                putChar(p.x(), p.y(), '.', TextColor.ANSI.DEFAULT, TextColor.ANSI.BLACK);
            }
        } else {
            for (int y = room.getY() + 1; y < room.getY() + room.getHeight() - 1; y++) {
                for (int x = room.getX() + 1; x < room.getX() + room.getWidth() - 1; x++) {
                    putChar(x, y, '.', TextColor.ANSI.DEFAULT, TextColor.ANSI.BLACK);
                }
            }
        }
    }

    /**
     * Туман войны: в посещённых комнатах (где нет игрока) — только пол (точки).
     */
    private void renderFogForVisitedRooms(Level level, Player player) {
        Room playerRoom = level.findRoomAtOrDoorway(player.getPosition());
        for (int i = 0; i < level.getRooms().length; i++) {
            Room room = level.getRooms()[i];
            if (room == null || room == playerRoom || !level.isRoomVisible(i)) continue;

            for (int y = room.getY() + 1; y < room.getY() + room.getHeight() - 1; y++) {
                for (int x = room.getX() + 1; x < room.getX() + room.getWidth() - 1; x++) {
                    putChar(x, y, ' ', TextColor.ANSI.DEFAULT, TextColor.ANSI.BLACK);
                }
            }
        }
    }

    // ==================== ДВЕРИ (Task 6) ====================

    /**
     * Отрисовка дверей.
     * Запертая дверь — заглавная буква цвета ('R', 'B', 'G', 'Y') на фоне цвета двери.
     * Открытая дверь — '+' (обычный дверной проём).
     * Двери отрисовываются только если они находятся в видимой области (посещённая комната или коридор).
     */
    private void renderDoors(Level level) {
        for (Door door : level.getDoors()) {
            Position pos = door.getPosition();

            boolean visible = false;

            // Проверяем комнаты
            for (int i = 0; i < level.getRooms().length; i++) {
                Room room = level.getRooms()[i];
                if (room != null && level.isRoomVisible(i)
                        && room.containsIncludingWalls(pos)) {
                    visible = true;
                    break;
                }
            }

            // Проверяем коридоры (дверь стоит на пересечении стены и коридора)
            if (!visible) {
                List<Corridor> corridors = level.getCorridors();
                for (int i = 0; i < corridors.size(); i++) {
                    if (level.isCorridorVisible(i)
                            && corridors.get(i).containsIncludingWalls(pos)) {
                        visible = true;
                        break;
                    }
                }
            }

            if (!visible) continue;

            if (door.isOpen()) {
                putChar(pos.x(), pos.y(), '+', TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
            } else {
                TextColor doorColor = getDoorDisplayColor(door.getColor());
                putChar(pos.x(), pos.y(), door.getColor().getSymbol(),
                        TextColor.ANSI.BLACK, doorColor);
            }
        }
    }

    /**
     * Возвращает цвет Lanterna для DoorColor.
     */
    private TextColor getDoorDisplayColor(DoorColor color) {
        return switch (color) {
            case RED -> TextColor.ANSI.RED;
            case BLUE -> TextColor.ANSI.BLUE;
            case GREEN -> TextColor.ANSI.GREEN;
            case YELLOW -> TextColor.ANSI.YELLOW;
        };
    }

    /**
     * Отрисовка предметов в комнате игрока.
     *   На пороге: предмет рисуется только если его позиция
     *              входит в thresholdVisibleCells (видима в конусе ±45°).
     *   Внутри комнаты: все предметы видны без ограничений.
     */
    private void renderItems(Level level, Player player) {
        Room room = level.findRoomAtOrDoorway(player.getPosition());
        if (room == null) return;

        // Флаг режима порога: один раз для всего цикла (оптимизация)
        boolean onThreshold = level.isPlayerOnThreshold();

        for (Item item : room.getItems()) {
            if (item.getPosition() == null) continue;

            if (onThreshold && !level.isThresholdVisible(item.getPosition())) continue;

            // Ключи отображаются как 'K' в цвете соответствующей двери
            if (item instanceof Key key) {
                TextColor keyColor = getDoorDisplayColor(key.getKeyColor());
                putChar(item.getPosition().x(), item.getPosition().y(),
                        'K', keyColor, TextColor.ANSI.BLACK);
                continue;
            }

            TextColor color = getItemColor(item);
            char symbol = item.getType().getSymbol();
            // Мимик в режиме маскировки выглядит как случайный предмет
            putChar(item.getPosition().x(), item.getPosition().y(), symbol, color, TextColor.ANSI.BLACK);
        }
    }

    /**
     * Отрисовка выхода (символ 'E' голубым цветом).
     * Три ситуации, когда выход виден:
     *   1. Комната с выходом уже посещена (isRoomVisible) — выход виден всегда.
     *   2. Игрок в той же комнате (не на пороге) — выход виден.
     *   3. Игрок на пороге комнаты с выходом, и выход попадает в конус ±45° —
     *      isThresholdVisible(exitPos) вернёт true.
     */
    private void renderExit(Level level) {
        Position exit = level.getExitPosition();
        Room room = level.findRoomAt(exit);
        if (room == null) return;

        int roomIdx = level.findRoomIndexAt(exit);

        // Ситуация 1 и 2: комната открыта → выход виден
        if (level.isRoomVisible(roomIdx)) {
            putChar(exit.x(), exit.y(), 'E', TextColor.ANSI.CYAN, TextColor.ANSI.BLACK);
            return;
        }

        // Ситуация 3: игрок на пороге, смотрит в комнату с выходом.
        // Проверяем, попадает ли выход в конус видимости.
        if (level.isPlayerOnThreshold() && level.isThresholdVisible(exit)) {
            putChar(exit.x(), exit.y(), 'E', TextColor.ANSI.CYAN, TextColor.ANSI.BLACK);
        }
    }

    /**
     * Отрисовка монстров.
     *    На пороге: монстр рисуется только если его позиция видима в конусе ±45°.
     *    Внутри комнаты: все монстры в той же комнате/коридоре видны.
     */
    private void renderEnemies(Level level, Player player) {
        // Один раз определяем режим для всего цикла (оптимизация: не вызываем каждую итерацию)
        boolean onThreshold = level.isPlayerOnThreshold();

        for (Enemy enemy : level.getAllEnemies()) {
            if (!enemy.isAlive()) continue;
            if (!enemy.isVisible()) continue;

            // На пороге: скрываем монстров вне конуса видимости
            if (onThreshold) {
                boolean enemyInRoom = level.findRoomAt(enemy.getPosition()) != null;
                // Если enemyInRoom == false — враг в коридоре, фильтр не применяем
                if (enemyInRoom && !level.isThresholdVisible(enemy.getPosition())) continue;
            }

            // Замаскированный мимик рисуется как предмет, под который притворяется
            if (enemy.getType() == EnemyType.MIMIC && enemy.isMimicking()) {
                // Показываем мимика только если он в видимой области (та же комната)
                if (isInSameArea(player.getPosition(), enemy.getPosition(), level)) {
                    ItemType disguise = enemy.getDisguisedAs();
                    char symbol = (disguise != null) ? disguise.getSymbol() : '*';
                    // Если мимик притворяется ключом — рисуем в цвете конкретного ключа,
                    // чтобы визуально совпадал с настоящими ключами на уровне.
                    TextColor color;
                    if (disguise == ItemType.KEY && enemy.getDisguisedKeyColor() != null) {
                        color = getDoorDisplayColor(enemy.getDisguisedKeyColor());
                    } else {
                        color = getDisguiseColor(disguise);
                    }
                    putChar(enemy.getPosition().x(), enemy.getPosition().y(),
                            symbol, color, TextColor.ANSI.BLACK);
                }
                continue;
            }

            // Обычные (раскрытые) монстры — рисуем стандартным символом и цветом
            if (isInSameArea(player.getPosition(), enemy.getPosition(), level)) {
                TextColor color = getEnemyColor(enemy.getType());
                putChar(enemy.getPosition().x(), enemy.getPosition().y(),
                        enemy.getSymbol(), color, TextColor.ANSI.BLACK);
            }
        }
    }

    /**
     * Статусная панель: уровень, золото, здоровье, ловкость, сила.
     */
    private void renderStatusBar(Level level, Player player) {
        int y = offsetY + GameConstants.MAP_HEIGHT + 1;
        String status = String.format(
                "LVL: %-4d  GLD: %-6d  HP: %.0f/%-5d  AGI: %-4d  STR: %d(+%d)",
                level.getLevelNumber(),
                player.getBackpack().getTreasureValue(),
                player.getHealth(), player.getMaxHealth(),
                player.getAgility(),
                player.getStrength(), player.getWeaponStrength()
        );
        drawString(offsetX, y, status, TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);

        // Отображение собранных ключей.
        // Каждый ключ показывается цветной буквой рядом со статусной панелью.
        if (!player.getCollectedKeys().isEmpty()) {
            int keyX = offsetX + status.length() + 2;
            drawString(keyX, y, "Keys:", TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
            keyX += 6;
            for (DoorColor dc : player.getCollectedKeys()) {
                TextColor color = getDoorDisplayColor(dc);
                putChar(keyX, y, dc.getSymbol(), color, TextColor.ANSI.BLACK);
                keyX += 2;
            }
        }
    }

    // ==================== ЭКРАН ВЫБОРА ПРЕДМЕТОВ ====================

    private void renderItemSelectScreen() {
        // Сначала рисуем игровой экран
        renderGameScreen();

        GameSession session = presenter.getSession();
        ItemType type = session.getPendingItemUse();
        if (type == null) return;

        Backpack bp = session.getPlayer().getBackpack();
        List<? extends Item> items = switch (type) {
            case FOOD -> bp.getFoods();
            case ELIXIR -> bp.getElixirs();
            case SCROLL -> bp.getScrolls();
            case WEAPON -> bp.getWeapons();
            default -> List.of();
        };

        int y = 1;
        drawString(1, y++, "=== Выберите предмет (1-9, Esc — отмена) ===",
                TextColor.ANSI.YELLOW, TextColor.ANSI.BLACK);

        // Пункт "0. Дропнуть текущее оружие" — только в меню оружия
        // и только если у игрока есть экипированное оружие.
        if (type == ItemType.WEAPON && session.getPlayer().getEquippedWeapon() != null) {
            Weapon equipped = session.getPlayer().getEquippedWeapon();
            drawString(1, y++, "0. Дропнуть " + equipped.getName()
                            + " [Сила: " + equipped.getWeaponStrength() + "]",
                    TextColor.ANSI.RED, TextColor.ANSI.BLACK);
        }

        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            String info = (i + 1) + ". " + item.getName() + describeItem(item);
            drawString(1, y++, info, TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
        }
        if (items.isEmpty()) {
            drawString(1, y, "              [В РЮКЗАКЕ ПУСТО]", TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
        }
    }

    private String describeItem(Item item) {
        return switch (item) {
            case Food f -> " [HP+" + f.getToRegen() + "]";
            case Elixir e -> " [" + e.getStat().getDisplayName() + "+" + e.getIncrease() + ", " + e.getDuration() + " ходов]";
            case Scroll s -> " [" + s.getStat().getDisplayName() + "+" + s.getIncrease() + " навсегда]";
            case Weapon w -> " [Сила: " + w.getWeaponStrength() + "]";
            default -> "";
        };
    }


    // ==================== 3D-РЕНДЕРИНГ ====================

    /**
     * Полный рендеринг игрового экрана в 3D-режиме.
     * Порядок отрисовки:
     *   1. Ray Casting → заполнение основного вида.
     *   2. Миникарта → 2D-превью в правом верхнем углу.
     *   3. Статус-бар → информация об игроке внизу.
     *   4. Последнее сообщение → лог боя/подбора предметов.
     *
     * @param termSize размер терминала (для расчёта позиций)
     */
    private void renderGameScreen3D(TerminalSize termSize) {
        GameSession session = presenter.getSession();
        Level level = session.getCurrentLevel();
        Player player = session.getPlayer();

        int screenW = termSize.getColumns();
        int screenH = termSize.getRows() - 2; // -2 для статус-бара и сообщения.
        if (screenH < 5) screenH = 5;

        // Ray Casting — основной 3D-вид
        // buildWallMap() строит булеву карту стен из комнат/коридоров.
        // render() трассирует лучи и возвращает символьный буфер.
        // Затем буфер выводится на экран символ за символом.

        rayCaster.buildWallMap(level);
        char[][] scene = rayCaster.render(
                player.getPosition().x(), player.getPosition().y(),
                session.getViewAngle(),
                screenW, screenH
        );

        // Sprite Casting — враги, предметы, выход
        // Собираем все видимые сущности в список SpriteData. Для каждого спрайта указываем:
        // координаты, символ, индекс цвета.
        // renderSprites() проецирует их в 3D-буфер с проверкой окклюзии по depth buffer
        // (спрайт рисуется, только если он ближе стены).
        // Цветовые индексы (colorIndex):
        //   0 = WHITE, 1 = GREEN, 2 = RED, 3 = YELLOW, 4 = CYAN, 5 = BLUE
        // Мимик в замаскированном режиме выглядит как предмет (ItemType),
        // точно так же, как в 2D-рендеринге.

        List<RayCaster3D.SpriteData> sprites = new ArrayList<>();

        // Выход (символ 'E', голубой)
        Position exit = level.getExitPosition();
        sprites.add(new RayCaster3D.SpriteData(exit.x(), exit.y(), 'E', 4));

        // Предметы в комнате игрока
        Room playerRoom = level.findRoomAtOrDoorway(player.getPosition());
        if (playerRoom != null) {
            for (Item item : playerRoom.getItems()) {
                if (item.getPosition() == null) continue;
                int ci = itemColorIndex(item);
                char sym = item.getType().getSymbol();
                if (item instanceof Key key) {
                    sym = 'K';
                    ci = doorColorIndex(key.getKeyColor());
                }
                sprites.add(new RayCaster3D.SpriteData(
                        item.getPosition().x(), item.getPosition().y(), sym, ci));
            }
        }

        // Враги (видимые, в той же области)
        for (Enemy enemy : level.getAllEnemies()) {
            if (!enemy.isAlive() || !enemy.isVisible()) continue;

            // Замаскированный мимик рисуется как предмет
            if (enemy.getType() == EnemyType.MIMIC && enemy.isMimicking()) {
                if (isInSameArea(player.getPosition(), enemy.getPosition(), level)) {
                    ItemType disguise = enemy.getDisguisedAs();
                    char sym = (disguise != null) ? disguise.getSymbol() : '*';
                    int ci;
                    if (disguise == ItemType.KEY && enemy.getDisguisedKeyColor() != null) {
                        ci = doorColorIndex(enemy.getDisguisedKeyColor());
                    } else {
                        ci = disguiseColorIndex(disguise);
                    }
                    sprites.add(new RayCaster3D.SpriteData(
                            enemy.getPosition().x(), enemy.getPosition().y(), sym, ci));
                }
                continue;
            }

            // Обычный враг — рисуем, если в видимой области
            if (isInSameArea(player.getPosition(), enemy.getPosition(), level)) {
                int ci = enemyColorIndex(enemy.getType());
                sprites.add(new RayCaster3D.SpriteData(
                        enemy.getPosition().x(), enemy.getPosition().y(),
                        enemy.getSymbol(), ci));
            }
        }

        // Запускаем sprite casting: проецируем спрайты в scene-буфер.
        // colorMap хранит индекс цвета для каждой ячейки (-1 = нет спрайта)
        int[][] colorMap = rayCaster.renderSprites(
                scene, player.getPosition().x(), player.getPosition().y(),
                session.getViewAngle(), screenW, screenH, sprites
        );

        // Массив цветов стен: для столбцов, где луч попал в запертую дверь
        int[] doorWallColors = rayCaster.getWallColorPerColumn();

        // Выводим 3D-сцену на терминал.
        // Приоритет цвета: спрайт > дверь > обычная стена/пол
        for (int y = 0; y < screenH; y++) {
            for (int x = 0; x < screenW; x++) {
                char ch = scene[y][x];
                TextColor fg;
                if (colorMap[y][x] >= 0) {
                    // Спрайт (враг, предмет, выход).
                    fg = spriteIndexToColor(colorMap[y][x]);
                } else if (doorWallColors != null && x < doorWallColors.length
                        && doorWallColors[x] >= 0 && isWallChar3D(ch)) {
                    // Запертая дверь — рисуем юникод-блок стены цветом двери.
                    fg = spriteIndexToColor(doorWallColors[x]);
                } else {
                    fg = select3DColor(ch);
                }
                screen.setCharacter(x, y, TextCharacter.fromCharacter(ch, fg, TextColor.ANSI.BLACK)[0]);
            }
        }

        // Миникарта (2D-превью)
        // Рисуем уменьшенную 2D-карту в правом верхнем углу.
        // Используем существующие render-методы через minimapMode.

        render2DMinimap(level, player, termSize);

        // Статусная панель
        // Рисуем внизу экрана (как в обычном 2D-режиме).
        // offsetX/Y устанавливаем так, чтобы статус-бар был на месте.

        int statusY = termSize.getRows() - 2;
        String status = String.format(
                "LVL: %-4d  GLD: %-6d  HP: %.0f/%-5d  AGI: %-4d  STR: %d(+%d)",
                level.getLevelNumber(),
                player.getBackpack().getTreasureValue(),
                player.getHealth(), player.getMaxHealth(),
                player.getAgility(),
                player.getStrength(), player.getWeaponStrength()
        );
        drawString(0, statusY, status, TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);

        // Ключи
        if (!player.getCollectedKeys().isEmpty()) {
            int keyX = status.length() + 2;
            drawString(keyX, statusY, "Keys:", TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
            keyX += 6;
            for (DoorColor dc : player.getCollectedKeys()) {
                TextColor color = getDoorDisplayColor(dc);
                screen.setCharacter(keyX, statusY,
                        TextCharacter.fromCharacter(dc.getSymbol(), color, TextColor.ANSI.BLACK)[0]);
                keyX += 2;
            }
        }

        // Последнее сообщение
        if (!session.getLastMessage().isEmpty()) {
            drawString(0, termSize.getRows() - 1,
                    session.getLastMessage(), TextColor.ANSI.YELLOW, TextColor.ANSI.BLACK);
        }
    }

    /**
     * Рисует 2D-миникарту в правом верхнем углу экрана.
     * Включаем minimapMode → вызываем обычные render-методы →
     * putChar автоматически транслирует координаты карты в координаты миникарты → выключаем minimapMode.
     * Вьюпорт миникарты (видимая часть карты) центрирован на игроке.
     * Размер вьюпорта = MINIMAP_WIDTH × MINIMAP_HEIGHT (1/4 от полной карты).
     *
     * @param level   текущий уровень
     * @param player  игрок
     * @param termSize размер терминала
     */
    private void render2DMinimap(Level level, Player player, TerminalSize termSize) {
        // Размер миникарты в символах
        minimapViewW = GameConstants.MINIMAP_WIDTH;
        minimapViewH = GameConstants.MINIMAP_HEIGHT;

        // Позиция миникарты на экране: правый верхний угол, с отступом 1 символ от края.
        minimapScreenX = termSize.getColumns() - minimapViewW - 1;
        minimapScreenY = 1;

        // Вьюпорт центрирован на игроке.
        // Math.max/Math.min — ограничиваем вьюпорт границами карты,
        // чтобы он не вышел за пределы
        minimapViewMinX = player.getPosition().x() - minimapViewW / 2;
        minimapViewMinY = player.getPosition().y() - minimapViewH / 2;
        // не выходим за левый/верхний край карты
        minimapViewMinX = Math.max(0, minimapViewMinX);
        minimapViewMinY = Math.max(0, minimapViewMinY);
        // не выходим за правый/нижний край карты
        if (minimapViewMinX + minimapViewW > GameConstants.MAP_WIDTH) {
            minimapViewMinX = GameConstants.MAP_WIDTH - minimapViewW;
        }
        if (minimapViewMinY + minimapViewH > GameConstants.MAP_HEIGHT) {
            minimapViewMinY = GameConstants.MAP_HEIGHT - minimapViewH;
        }

        // Рисуем рамку миникарты
        int frameX = minimapScreenX - 1;
        int frameY = minimapScreenY - 1;
        int frameW = minimapViewW + 2;
        int frameH = minimapViewH + 2;

        for (int y = frameY; y < frameY + frameH; y++) {
            for (int x = frameX; x < frameX + frameW; x++) {
                boolean isBorder = (y == frameY || y == frameY + frameH - 1
                        || x == frameX || x == frameX + frameW - 1);
                if (isBorder) {
                    char borderCh = (y == frameY || y == frameY + frameH - 1) ? '-' : '|';
                    if (x >= 0 && x < termSize.getColumns()
                            && y >= 0 && y < termSize.getRows()) {
                        screen.setCharacter(x, y,
                                TextCharacter.fromCharacter(borderCh, TextColor.ANSI.CYAN, TextColor.ANSI.BLACK)[0]);
                    }
                }
            }
        }

        // Заголовок миникарты
        String title = "[MAP]";
        int titleX = minimapScreenX + (minimapViewW - title.length()) / 2;
        drawString(titleX, frameY, title, TextColor.ANSI.CYAN, TextColor.ANSI.BLACK);

        // Заливаем фон миникарты чёрным
        for (int y = minimapScreenY; y < minimapScreenY + minimapViewH; y++) {
            for (int x = minimapScreenX; x < minimapScreenX + minimapViewW; x++) {
                if (x >= 0 && x < termSize.getColumns()
                        && y >= 0 && y < termSize.getRows()) {
                    screen.setCharacter(x, y,
                            TextCharacter.fromCharacter(' ', TextColor.ANSI.BLACK, TextColor.ANSI.BLACK)[0]);
                }
            }
        }

        // Включаем режим миникарты и вызываем обычные render-методы

        minimapMode = true;

        // 1. Комнаты (стены)
        renderRooms(level, player);
        // 2. Коридоры
        renderCorridors(level, player);
        // 3. Пол видимой комнаты
        renderFloor(level, player);
        // 4. Туман войны для посещённых комнат
        renderFogForVisitedRooms(level, player);
        // 4.5. Двери
        renderDoors(level);
        // 5. Предметы
        renderItems(level, player);
        // 6. Выход
        renderExit(level);
        // 7. Монстры
        renderEnemies(level, player);
        // 8. Игрок — в 3D-режиме символ показывает направление взгляда
        putChar(player.getPosition().x(), player.getPosition().y(),
                playerDirectionChar(), TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);

        // Выключаем режим миникарты. Дальнейшие вызовы putChar будут рисовать в обычной области.
        minimapMode = false;
    }

    /**
     * Выбирает цвет для символа 3D-сцены в зависимости от самого символа.
     *
     * @param ch символ из буфера 3D-рендеринга
     * @return цвет переднего плана для Lanterna
     */
    private TextColor select3DColor(char ch) {
        return switch (ch) {
            // Стены (юникод-блоки): чем ближе — тем ярче.
            case '░' -> TextColor.ANSI.WHITE_BRIGHT;          // ░ █ ближняя, самая дальняя стена
            case '▒' -> TextColor.ANSI.BLACK_BRIGHT;          // ▓ средняя стена
            case '▓' -> TextColor.ANSI.BLACK_BRIGHT;        // ▒ дальняя стена

            // Пол: символы '#', 'X', '~', '-'.
            case '#' -> TextColor.ANSI.GREEN;               // ближний пол
            case 'X' -> TextColor.ANSI.GREEN;               // средний пол
            case '~' -> TextColor.ANSI.GREEN;             // дальний пол
            case '-' -> TextColor.ANSI.GREEN;             // самый дальний пол

            // Пустота (потолок, невидимая область).
            default -> TextColor.ANSI.BLACK;
        };
    }

    /**
     * Проверяет, является ли символ стеновым (юникод-блок).
     * Используется для определения, нужно ли окрашивать столбец цветом двери:
     * цвет применяется только к стеновым символам, а не к полу или потолку.
     */
    private boolean isWallChar3D(char ch) {
        return ch == '░' || ch == '▒' || ch == '▓';
    }

    // Цветовые индексы для спрайтов
    // Спрайты передаются в RayCaster3D (domain-слой) как числовой индекс,
    // а не TextColor (Lanterna = presentation-слой). Это сохраняет
    // Clean Architecture: domain не зависит от Lanterna.
    // Соглашение об индексах:
    //   0 = WHITE, 1 = GREEN, 2 = RED, 3 = YELLOW, 4 = CYAN, 5 = BLUE

    /** Индекс цвета для типа врага. */
    private int enemyColorIndex(EnemyType type) {
        return switch (type) {
            case ZOMBIE -> 1;       // GREEN
            case VAMPIRE -> 2;      // RED
            case GHOST -> 0;        // WHITE
            case OGRE -> 3;         // YELLOW
            case SNAKE_MAGE -> 0;   // WHITE
            case MIMIC -> 0;        // WHITE
        };
    }

    /** Индекс цвета для предмета. */
    private int itemColorIndex(Item item) {
        return switch (item) {
            case Food f -> 2;       // RED
            case Elixir e -> switch (e.getStat()) {
                case HEALTH -> 2;   // RED
                case AGILITY -> 1;  // GREEN
                case STRENGTH -> 5; // BLUE
            };
            case Scroll s -> switch (s.getStat()) {
                case HEALTH -> 2;   // RED
                case AGILITY -> 1;  // GREEN
                case STRENGTH -> 5; // BLUE
            };
            case Weapon w -> 5;     // BLUE
            case Treasure t -> 3;   // YELLOW
            default -> 0;           // WHITE
        };
    }

    /** Индекс цвета для DoorColor (ключи, двери мимика). */
    private int doorColorIndex(DoorColor color) {
        return switch (color) {
            case RED -> 2;
            case BLUE -> 5;
            case GREEN -> 1;
            case YELLOW -> 3;
        };
    }

    /** Индекс цвета для маскировки мимика по ItemType. */
    private int disguiseColorIndex(ItemType type) {
        if (type == null) return 3; // YELLOW
        return switch (type) {
            case TREASURE -> 3;     // YELLOW
            case FOOD -> 2;         // RED
            case ELIXIR -> 1;       // GREEN
            case SCROLL -> 5;       // BLUE
            case WEAPON -> 5;       // BLUE
            case KEY -> 0;          // WHITE
        };
    }

    /**
     * Преобразует числовой индекс цвета спрайта в TextColor Lanterna.
     * Обратная операция к *ColorIndex-методам выше.
     * @param index индекс цвета (0–5)
     * @return цвет Lanterna для отрисовки спрайта
     */
    private TextColor spriteIndexToColor(int index) {
        return switch (index) {
            case 1 -> TextColor.ANSI.GREEN;
            case 2 -> TextColor.ANSI.RED;
            case 3 -> TextColor.ANSI.YELLOW;
            case 4 -> TextColor.ANSI.CYAN;
            case 5 -> TextColor.ANSI.BLUE;
            default -> TextColor.ANSI.WHITE; // 0 и прочие
        };
    }

    /**
     * Оверлей выбора предметов для 3D-режима.
     * Рисуется поверх 3D-сцены (после renderGameScreen3D).
     * Содержимое — то же, что в renderItemSelectScreen, но без
     * вызова renderGameScreen() (3D-сцена уже нарисована).
     */
    private void renderItemSelectOverlay() {
        GameSession session = presenter.getSession();
        ItemType type = session.getPendingItemUse();
        if (type == null) return;

        Backpack bp = session.getPlayer().getBackpack();
        List<? extends Item> items = switch (type) {
            case FOOD -> bp.getFoods();
            case ELIXIR -> bp.getElixirs();
            case SCROLL -> bp.getScrolls();
            case WEAPON -> bp.getWeapons();
            default -> List.of();
        };

        int y = 1;
        drawString(1, y++, "=== Выберите предмет (1-9, Esc — отмена) ===",
                TextColor.ANSI.YELLOW, TextColor.ANSI.BLACK);

        if (type == ItemType.WEAPON && session.getPlayer().getEquippedWeapon() != null) {
            Weapon equipped = session.getPlayer().getEquippedWeapon();
            drawString(1, y++, "0. Дропнуть " + equipped.getName()
                            + " [Сила: " + equipped.getWeaponStrength() + "]",
                    TextColor.ANSI.RED, TextColor.ANSI.BLACK);
        }

        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            String info = (i + 1) + ". " + item.getName() + describeItem(item);
            drawString(1, y++, info, TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
        }
        if (items.isEmpty()) {
            drawString(1, y, "              [В РЮКЗАКЕ ПУСТО]",
                    TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
        }
    }

    // ==================== ЭКРАНЫ: СКОРБОРД, GAME OVER, VICTORY ====================

    private void renderScoreboardScreen(TerminalSize size) {
        List<SessionStatistics> board = presenter.getScoreboard();
        int y = 2;
        drawString(2, y++, "=== SCOREBOARD (sorted by treasure) ===", TextColor.ANSI.YELLOW, TextColor.ANSI.BLACK);
        drawString(2, y++, String.format("%-8s %-6s %-8s %-6s %-8s %-8s %-8s %-8s %-8s",
                        "Gold", "Lvl", "Kills", "Food", "Elixirs", "Scrolls", "Hits", "Misses", "Moves"),
                TextColor.ANSI.CYAN, TextColor.ANSI.BLACK);
        drawString(2, y++, "-".repeat(74), TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);

        for (SessionStatistics s : board) {
            if (y >= size.getRows() - 2) break;
            drawString(2, y++, String.format("%-8d %-6d %-8d %-6d %-8d %-8d %-8d %-8d %-8d",
                            s.getTreasures(), s.getLevel(), s.getEnemiesKilled(), s.getFoodConsumed(),
                            s.getElixirsDrunk(), s.getScrollsRead(), s.getAttacks(), s.getMisses(), s.getMoves()),
                    TextColor.ANSI.WHITE, TextColor.ANSI.BLACK);
        }

        drawString(2, y + 1, "Press ESCAPE to return to menu.",
                TextColor.ANSI.YELLOW, TextColor.ANSI.BLACK);
    }

    private void renderGameOverScreen(TerminalSize size) {
        String[] lines = {
                " __   __  ___   _   _   ___  ___ ___ ___",
                " \\ \\ / / / _ \\ | | | | |   \\|_ _| __|   \\",
                "  \\ V / | (_) || |_| | | |) || || _|| |) |",
                "   |_|   \\___/  \\___/  |___/|___|___|___/",
                "",
                "   Press ENTER to continue..."
        };
        int sy = (size.getRows() - lines.length) / 2;
        for (int i = 0; i < lines.length; i++) {
            drawString((size.getColumns() - lines[i].length()) / 2, sy + i,
                    lines[i], TextColor.ANSI.RED, TextColor.ANSI.BLACK);
        }
    }

    private void renderVictoryScreen(TerminalSize size) {
        String[] lines = {
                " __   _____ ___ _____ ___  _____   __",
                " \\ \\ / /_ _/ __|_   _/ _ \\|  _ \\ \\ / /",
                "  \\ V / | | (__  | || (_) | |_) \\ V /",
                "   |_| |___\\___| |_| \\___/|_.__/ |_|",
                "",
                "  Congratulations! You conquered the dungeon!",
                "",
                "  Press ENTER to continue..."
        };
        int sy = (size.getRows() - lines.length) / 2;
        for (int i = 0; i < lines.length; i++) {
            drawString((size.getColumns() - lines[i].length()) / 2, sy + i,
                    lines[i], TextColor.ANSI.GREEN, TextColor.ANSI.BLACK);
        }
    }

    // ==================== ОБРАБОТКА ВВОДА ====================

    /**
     * Ожидает нажатие клавиши и обрабатывает его.
     * screen.readInput() — блокирующий вызов. Программа «стоит» до нажатия.
     * KeyStroke — объект, содержащий информацию о нажатой клавише.
     * KeyType — тип клавиши (Character — обычный символ, Escape, Enter, ArrowUp и т.д.).
     *
     * @return true, если нужно завершить приложение
     */
    private boolean handleInput() throws IOException {
        KeyStroke key = screen.readInput();
        if (key == null) return false;

        // Обработка в зависимости от текущего экрана.
        return switch (presenter.getCurrentScreen()) {
            case TITLE -> { handleTitleInput(); yield false; }
            case MENU -> handleMenuInput(key);
            case GAME -> { handleGameInput(key); yield false; }
            case SCOREBOARD -> { handleScoreboardInput(key); yield false; }
            case GAME_OVER, VICTORY -> { handleEndScreenInput(key); yield false; }
            case ITEM_SELECT -> { handleItemSelectInput(key); yield false; }
        };
    }

    private void handleTitleInput() {
        presenter.onTitleConfirm();
    }

    private boolean handleMenuInput(KeyStroke key) {
        if (key.getKeyType() == KeyType.ArrowUp || isChar(key, 'w')) {
            presenter.onMenuUp();
        } else if (key.getKeyType() == KeyType.ArrowDown || isChar(key, 's')) {
            presenter.onMenuDown();
        } else if (key.getKeyType() == KeyType.Enter) {
            return presenter.onMenuConfirm();
        } else if (key.getKeyType() == KeyType.Escape) {
            return true;
        }
        return false;
    }

    /**
     * Обработка ввода на игровом экране.
     * 2D-режим (стандартный):
     *   W/A/S/D — движение по 4 направлениям (вверх/влево/вниз/вправо)
     *
     * 3D-режим (от первого лица):
     *   W — движение ВПЕРЁД (в направлении взгляда)
     *   S — движение НАЗАД (спиной, камера НЕ поворачивается)
     *   A — поворот камеры ВЛЕВО (бесплатное действие, враги не ходят)
     *   D — поворот камеры ВПРАВО (бесплатное действие)
     *
     * Tab — переключение между режимами 2D и 3D.
     *
     * Предметы (h/j/k/e) и Escape работают одинаково в обоих режимах.
     */
    private void handleGameInput(KeyStroke key) {
        // Tab — переключение 2D ↔ 3D.
        // Некоторые терминалы передают Tab как KeyType.Tab,
        // другие — как KeyType.Character с символом '\t'.
        // Обрабатываем оба варианта для надёжности.
        if (key.getKeyType() == KeyType.Tab
                || (key.getKeyType() == KeyType.Character && key.getCharacter() == '\t')) {
            presenter.onToggle3DMode();
            return;
        }

        // Общие клавиши (одинаковые в обоих режимах).
        if (isChar(key, 'h')) { presenter.onItemKey(ItemType.WEAPON); return; }
        if (isChar(key, 'j')) { presenter.onItemKey(ItemType.FOOD); return; }
        if (isChar(key, 'k')) { presenter.onItemKey(ItemType.ELIXIR); return; }
        if (isChar(key, 'e')) { presenter.onItemKey(ItemType.SCROLL); return; }
        if (key.getKeyType() == KeyType.Escape) { presenter.onReturnToMenu(); return; }

        // WASD: смысл зависит от режима.
        if (presenter.getSession().is3DMode()) {
            // ── 3D-режим ────────────────────────────────────────────────────
            if (isChar(key, 'w')) presenter.onMoveForward();
            else if (isChar(key, 's')) presenter.onMoveBackward();
            else if (isChar(key, 'a')) presenter.onTurnLeft();
            else if (isChar(key, 'd')) presenter.onTurnRight();
        } else {
            // ── 2D-режим (стандартный) ──────────────────────────────────────
            if (isChar(key, 'w')) presenter.onMoveKey(Direction.UP);
            else if (isChar(key, 's')) presenter.onMoveKey(Direction.DOWN);
            else if (isChar(key, 'a')) presenter.onMoveKey(Direction.LEFT);
            else if (isChar(key, 'd')) presenter.onMoveKey(Direction.RIGHT);
        }
    }

    private void handleScoreboardInput(KeyStroke key) {
        if (key.getKeyType() == KeyType.Escape) presenter.onReturnToMenu();
    }

    private void handleEndScreenInput(KeyStroke key) {
        if (key.getKeyType() == KeyType.Enter) presenter.onGameOverConfirm();
    }

    private void handleItemSelectInput(KeyStroke key) {
        if (key.getKeyType() == KeyType.Escape) {
            presenter.onCancelItemUse();
        } else if (key.getKeyType() == KeyType.Character) {
            char c = key.getCharacter();
            if (c >= '1' && c <= '9') {
                presenter.onItemSelection(c - '0');
                // Клавиша '0' — дроп текущего оружия.
            } else if (c == '0') {
                presenter.onItemSelection(0);
            }
        }
    }

    // ==================== УТИЛИТЫ ОТРИСОВКИ ====================

    /**
     * Возвращает символ игрока в зависимости от режима и направления взгляда.
     * 2D-режим: '@' (классический символ roguelike).
     * 3D-режим: стрелка в направлении взгляда камеры.
     *   ^ — смотрит вверх (на север)
     *   v — смотрит вниз (на юг)
     *   < — смотрит влево (на запад)
     *   > — смотрит вправо (на восток)
     */
    private char playerDirectionChar() {
        if (!presenter.getSession().is3DMode()) return '@';
        Direction dir = RayCaster3D.angleToDirection(presenter.getSession().getViewAngle());
        return switch (dir) {
            case UP -> '^';
            case DOWN -> 'v';
            case LEFT -> '<';
            case RIGHT -> '>';
            default -> '@';
        };
    }

    /**
     * Ставит один символ на экран с учётом смещения (offset).
     * screen.setCharacter(col, row, TextCharacter) — устанавливает символ в буфере экрана.
     * TextCharacter содержит символ + цвет переднего плана + цвет фона.
     * Когда minimapMode == true, координаты (mapX, mapY) пересчитываются в позицию на миникарте:
     *   1. Проверяем, попадает ли точка во вьюпорт (видимая область карты).
     *   2. Вычисляем экранную позицию относительно миникарты.
     */
    private void putChar(int mapX, int mapY, char ch, TextColor fg, TextColor bg) {
        TerminalSize size = screen.getTerminalSize();

        if (minimapMode) {
            // Режим миникарты: транслируем map-координаты в вьюпорт
            // mapX, mapY — координаты на полной карте.
            // minimapViewMinX/Y — левый верхний угол вьюпорта (центрирован на игроке).
            // minimapScreenX/Y — позиция миникарты на экране терминала.
            // Проверяем: попадает ли точка в видимую часть карты. Если нет — пропускаем (клиппинг).

            int relX = mapX - minimapViewMinX;
            int relY = mapY - minimapViewMinY;

            // Клиппинг: отсекаем точки за пределами вьюпорта миникарты.
            if (relX < 0 || relX >= minimapViewW || relY < 0 || relY >= minimapViewH) {
                return;
            }

            int screenX = minimapScreenX + relX;
            int screenY = minimapScreenY + relY;

            if (screenX >= 0 && screenX < size.getColumns()
                    && screenY >= 0 && screenY < size.getRows()) {
                screen.setCharacter(screenX, screenY, TextCharacter.fromCharacter(ch, fg, bg)[0]);
            }
        } else {
            // Обычный режим: прямая трансляция со смещением
            int screenX = offsetX + mapX;
            int screenY = offsetY + mapY;

            if (screenX >= 0 && screenX < size.getColumns()
                    && screenY >= 0 && screenY < size.getRows()) {
                screen.setCharacter(screenX, screenY, TextCharacter.fromCharacter(ch, fg, bg)[0]);
            }
        }
    }

    /**
     * Рисует строку текста на экране.
     */
    private void drawString(int x, int y, String text, TextColor fg, TextColor bg) {
        TerminalSize size = screen.getTerminalSize();
        for (int i = 0; i < text.length(); i++) {
            int sx = x + i;
            if (sx >= 0 && sx < size.getColumns() && y >= 0 && y < size.getRows()) {
                screen.setCharacter(sx, y, TextCharacter.fromCharacter(text.charAt(i), fg, bg)[0]);
            }
        }
    }

    /**
     * Проверяет, нажата ли конкретная буква (case-insensitive).
     */
    private boolean isChar(KeyStroke key, char c) {
        return key.getKeyType() == KeyType.Character
                && Character.toLowerCase(key.getCharacter()) == c;
    }

    /**
     * Проверяет, находятся ли две позиции в одной комнате или коридоре.
     */
    private boolean isInSameArea(Position a, Position b, Level level) {
        for (Room room : level.getRooms()) {
            if (room != null
                    && room.containsIncludingWalls(a)
                    && room.containsIncludingWalls(b)) return true;
        }

        for (Corridor cor : level.getCorridors()) {
            if (cor.containsInside(a) && cor.containsInside(b)) return true;
        }

        return false;
    }

    /**
     * Возвращает цвет Lanterna для типа монстра.
     */
    private TextColor getEnemyColor(EnemyType type) {
        return switch (type) {
            case ZOMBIE -> TextColor.ANSI.GREEN;
            case VAMPIRE -> TextColor.ANSI.RED;
            case GHOST -> TextColor.ANSI.WHITE;
            case OGRE -> TextColor.ANSI.YELLOW;
            case SNAKE_MAGE -> TextColor.ANSI.WHITE;
            case MIMIC -> TextColor.ANSI.WHITE;
        };
    }

    /**
     * Возвращает цвет Lanterna для предмета.
     */
    private TextColor getItemColor(Item item) {
        return switch (item) {
            case Food f -> TextColor.ANSI.RED;
            case Elixir e -> switch (e.getStat()) {
                case HEALTH -> TextColor.ANSI.RED;
                case AGILITY -> TextColor.ANSI.GREEN;
                case STRENGTH -> TextColor.ANSI.BLUE;
            };
            case Scroll s -> switch (s.getStat()) {
                case HEALTH -> TextColor.ANSI.RED;
                case AGILITY -> TextColor.ANSI.GREEN;
                case STRENGTH -> TextColor.ANSI.BLUE;
            };
            case Weapon w -> TextColor.ANSI.BLUE;
            case Treasure t -> TextColor.ANSI.YELLOW;
            default -> TextColor.ANSI.WHITE;
        };
    }

    /**
     * Возвращает цвет для маскировки мимика на основе типа предмета.
     * Мимик притворяется конкретным ItemType. Здесь определяется цвет,
     * которым этот «предмет» будет отрисован на карте.
     * Для эликсиров и свитков выбирается случайный цвет из возможных,
     * т.к. у реальных эликсиров/свитков цвет зависит от StatType,
     * которого у мимика нет.
     *
     * @param type тип предмета, под который маскируется мимик (может быть null)
     * @return цвет для Lanterna
     */
    private TextColor getDisguiseColor(ItemType type) {
        if (type == null) return TextColor.ANSI.YELLOW;
        return switch (type) {
            case TREASURE -> TextColor.ANSI.YELLOW;
            case FOOD -> TextColor.ANSI.RED;
            case ELIXIR -> TextColor.ANSI.GREEN;
            case SCROLL -> TextColor.ANSI.BLUE;
            case WEAPON -> TextColor.ANSI.BLUE;
            // Ключи рисуются отдельно в renderItems (через getDoorDisplayColor),
            // сюда управление не дойдёт. Ветка для исчерпывающего switch.
            case KEY -> TextColor.ANSI.WHITE;
        };
    }
}