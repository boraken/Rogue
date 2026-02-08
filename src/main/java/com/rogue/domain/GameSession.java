package com.rogue.domain;

import com.rogue.domain.balance.DifficultyAdapter;
import com.rogue.domain.combat.BattleInfo;
import com.rogue.domain.combat.CombatSystem;
import com.rogue.domain.entities.*;
import com.rogue.domain.entities.enemies.Enemy;
import com.rogue.domain.entities.enemies.EnemyType;
import com.rogue.domain.entities.items.*;
import com.rogue.domain.generation.LevelGenerator;
import com.rogue.domain.movement.EnemyAI;

import java.util.*;

/**
 * GameSession — центральный класс игровой сессии (бизнес-логика).
 * Координирует все подсистемы: генерацию, бой, движение, предметы.
 * Используется в Presentation для отрисовки.
 */
public class GameSession {

    /** Текущее состояние игрока. */
    private Player player;
    /** Текущий уровень подземелья. */
    private Level currentLevel;
    /** Статистика текущей сессии. */
    private SessionStatistics stats;

    /** Список активных боёв (игрок может быть рядом с несколькими монстрами). */
    private final List<BattleInfo> activeBattles = new ArrayList<>();

    /** Подсистемы. */
    private final LevelGenerator levelGenerator = new LevelGenerator();
    private final CombatSystem combatSystem = new CombatSystem();
    private final EnemyAI enemyAI = new EnemyAI();
    private final DifficultyAdapter difficultyAdapter = new DifficultyAdapter();

    /** Последнее сообщение для отображения (лог боя, подбор предмета и т.д.). */
    private String lastMessage = "";

    /** Флаг: игра окончена (смерть или прохождение). */
    private boolean gameOver = false;
    /** Флаг: игра пройдена (все 21 уровень). */
    private boolean gameWon = false;

    /** Режим ожидания ввода номера предмета (1-9) из рюкзака. */
    private ItemType pendingItemUse = null;

    /** Флаг: включён ли 3D-режим отображения. */
    private boolean mode3D = false;

    /**
     * Угол обзора камеры в радианах (используется только в 3D-режиме).
     * 0 = «юг» (вниз по карте), π/2 = «восток» (вправо), π = «север» (вверх).
     */
    private float viewAngle = 0.0f;

    /**
     * Начинает новую игру: создаёт игрока и генерирует первый уровень.
     */
    public void startNewGame() {
        this.player = new Player(new Position(0, 0));
        this.stats = new SessionStatistics();
        this.gameOver = false;
        this.gameWon = false;
        this.activeBattles.clear();
        this.viewAngle = 0.0f;
        this.mode3D = false;
        this.currentLevel = levelGenerator.generate(1, player, difficultyAdapter);
        this.stats.setLevel(1);
    }

    /**
     * Восстанавливает игру из сохранения.
     */
    public void restoreGame(Player player, Level level, SessionStatistics stats) {
        this.player = player;
        this.currentLevel = level;
        this.stats = stats;
        this.gameOver = false;
        this.gameWon = false;
        this.activeBattles.clear();
        // Task 9: сброс камеры 3D-режима при загрузке.
        this.viewAngle = 0.0f;
        this.mode3D = false;
    }

    // ==================== ОБРАБОТКА ХОДА ИГРОКА ====================

    /**
     * Обрабатывает нажатие клавиши движения (WASD).
     * Это основной метод игрового цикла.
     *
     * @param dir направление движения
     */
    public void handleMove(Direction dir) {
        if (gameOver) return;

        // Если ждём выбор предмета — игнорируем движение
        if (pendingItemUse != null) return;

        lastMessage = "";

        // Вычисляем целевую позицию
        Position target = dir.apply(player.getPosition());

        // Проверяем: есть ли монстр на целевой клетке
        Enemy enemyAtTarget = currentLevel.findEnemyAt(target);
        if (enemyAtTarget != null) {
            // Атака: игрок движется на клетку монстра = удар
            handleCombatTurn(enemyAtTarget);

            // мимик раскрывается при атаке
        } else if (currentLevel.findMimicAt(target) != null) {
            Enemy mimic = currentLevel.findMimicAt(target);
            mimic.setMimicking(false);
            handleCombatTurn(mimic);

        } else if (currentLevel.isBlockedByLockedDoor(target)) {
            Door door = currentLevel.findDoorAt(target);
            if (door != null && player.hasKey(door.getColor())) {
                // Ключ есть — открываем дверь и проходим
                door.unlock();
                player.setPosition(target);
                stats.incrementMoves();
                lastMessage = "Открыли " + door.getColor().name() + " дверь!";
                pickUpItem(target);
            } else {
                // Ключа нет — проход заблокирован
                lastMessage = "Дверь заперта! Нужен " +
                        (door != null ? door.getColor().name() : "???") + " ключ.";
            }
        } else if (currentLevel.isPassable(target)) {
            // Обычное движение
            player.setPosition(target);
            stats.incrementMoves();
            pickUpItem(target);

            // Проверяем выход
            if (target.equals(currentLevel.getExitPosition())) {
                advanceToNextLevel();
                return;
            }
        }

        // Обновляем видимость (туман войны)
        updateVisibility();

        // Ход монстров
        enemyAI.moveAllEnemies(currentLevel, player);

        // Обновляем боевые контакты (монстры могут подойти к игроку)
        updateBattleContacts();

        // Контратаки монстров по игроку
        processEnemyAttacks();

        // Тикаем баффы игрока
        player.tickBuffs();

        // Обновляем видимость призраков
        updateGhostVisibility();

        // Проверяем смерть игрока
        if (!player.isAlive()) {
            gameOver = true;
            lastMessage = "Вы погибли в подземелье!";
        }
    }

    // ==================== БОЙ ====================

    /**
     * Обрабатывает боевой ход: игрок атакует монстра.
     * Сюда попадают только раскрытые монстры.
     * Замаскированные мимики обрабатываются в handleMove при наступании на их клетку.
     */
    private void handleCombatTurn(Enemy enemy) {
        BattleInfo battle = findOrCreateBattle(enemy);

        double dmg = combatSystem.playerAttack(player, enemy, battle, stats);
        if (dmg > 0) {
            lastMessage = String.format("Вы ударили %c за %.0f урона!", enemy.getSymbol(), dmg);
        } else {
            lastMessage = "Промах!";
        }

        if (!enemy.isAlive()) {
            lastMessage += String.format(" %c повержен!", enemy.getSymbol());
            currentLevel.removeDeadEnemies();
            battle.setActive(false);
        }
    }

    /**
     * Обрабатывает контратаки всех монстров, находящихся рядом с игроком.
     */
    private void processEnemyAttacks() {
        // Создаём копию, т.к. список может меняться
        for (BattleInfo battle : new ArrayList<>(activeBattles)) {
            if (!battle.isActive()) continue;
            Enemy enemy = battle.getEnemy();
            if (!enemy.isAlive()) { battle.setActive(false); continue; }

            // Проверяем, ещё ли монстр рядом
            if (!isInContact(player.getPosition(), enemy)) {
                battle.setActive(false);
                continue;
            }

            double dmg = combatSystem.enemyAttack(player, enemy, battle);
            if (dmg > 0) {
                lastMessage += String.format(" %c нанёс вам %.0f урона.", enemy.getSymbol(), dmg);
            }
        }
        // Убираем неактивные бои
        activeBattles.removeIf(b -> !b.isActive());
    }

    /**
     * Обновляет список активных боёв (монстры, подошедшие к игроку).
     */
    private void updateBattleContacts() {
        for (Enemy enemy : currentLevel.getAllEnemies()) {
            if (!enemy.isAlive()) continue;
            // Замаскированный мимик не вступает в бой — он «прикидывается предметом».
            // Бой начнётся только после раскрытия (isMimicking == false),
            // которое происходит при атаке игроком (см. блок findMimicAt в movePlayer).
            if (enemy.isMimicking()) continue;
            if (isInContact(player.getPosition(), enemy)) {
                findOrCreateBattle(enemy);
            }
        }
    }

    /**
     * Проверяет, находится ли монстр в контакте с позицией.
     * Контакт = соседняя клетка (для обычных монстров), диагональная (для Змей-Мага),
     * или та же клетка (для мимика, только что раскрывшегося на позиции игрока).
     */
    private boolean isInContact(Position pos, Enemy enemy) {
        // Та же клетка — возможно после раскрытия мимика
        if (pos.equals(enemy.getPosition())) return true;
        if (pos.isAdjacentTo(enemy.getPosition())) return true;
        if (enemy.getType() == EnemyType.SNAKE_MAGE) {
            return pos.isDiagonallyAdjacentTo(enemy.getPosition());
        }
        return false;
    }

    /**
     * Ищет BattleInfo для монстра или создаёт новый.
     */
    private BattleInfo findOrCreateBattle(Enemy enemy) {
        for (BattleInfo b : activeBattles) {
            if (b.getEnemy() == enemy) return b;
        }
        BattleInfo b = new BattleInfo(enemy);
        activeBattles.add(b);
        return b;
    }

    // ==================== ПРЕДМЕТЫ ====================

    /**
     * Подбирает предмет на текущей клетке (автоматически в рюкзак).
     */
    private void pickUpItem(Position pos) {
        Item item = currentLevel.findItemAt(pos);
        if (item == null) return;

        // Если предмет — ключ, обрабатываем отдельно
        if (item instanceof Key key) {
            player.addKey(key.getKeyColor());
            currentLevel.removeItem(item);
            lastMessage = "Подобрали " + key.getKeyColor().name() + " ключ!";
            return;
        }

        boolean picked = false;
        switch (item.getType()) {
            case TREASURE -> {
                player.getBackpack().addTreasure(((Treasure) item).getValue());
                stats.addTreasures(((Treasure) item).getValue());
                lastMessage = "Подобрали сокровище! (+" + ((Treasure) item).getValue() + ")";
                picked = true;
            }
            case FOOD -> {
                picked = player.getBackpack().addFood((Food) item);
                if (picked) lastMessage = "Подобрали: " + item.getName();
            }
            case ELIXIR -> {
                picked = player.getBackpack().addElixir((Elixir) item);
                if (picked) lastMessage = "Подобрали: " + item.getName();
            }
            case SCROLL -> {
                picked = player.getBackpack().addScroll((Scroll) item);
                if (picked) lastMessage = "Подобрали: " + item.getName();
            }
            case WEAPON -> {
                picked = player.getBackpack().addWeapon((Weapon) item);
                if (picked) lastMessage = "Подобрали: " + item.getName();
            }
        }
        if (picked) {
            currentLevel.removeItem(item);
        } else if (item.getType() != ItemType.TREASURE) {
            lastMessage = "Рюкзак полон для этого типа предметов!";
        }
    }

    /**
     * Начинает процесс использования предмета из рюкзака.
     * Устанавливает режим ожидания выбора номера (1–9).
     *
     * @param type тип предмета для использования
     */
    public void requestItemUse(ItemType type) {
        if (gameOver) return;
        this.pendingItemUse = type;
    }

    /**
     * Обрабатывает выбор номера предмета (1–9).
     *
     * @param index индекс (0-based)
     */
    public void handleItemSelection(int index) {
        if (pendingItemUse == null) return;

        // index == -1 → нажата клавиша '0' → дроп текущего оружия
        if (index == -1 && pendingItemUse == ItemType.WEAPON) {
            // Дроп запрещён в коридоре: оружию некуда упасть
            if (currentLevel.findRoomAt(player.getPosition()) == null) {
                lastMessage = "Нельзя дропнуть оружие в коридоре.";
                pendingItemUse = null;
                return;
            }
            Weapon equipped = player.getEquippedWeapon();
            if (equipped != null) {
                // Кладём оружие на соседнюю свободную клетку
                equipped.setPosition(findAdjacentFreePosition(player.getPosition()));
                Room room = currentLevel.findRoomAt(player.getPosition());
                if (room != null) room.getItems().add(equipped);
                player.setEquippedWeapon(null);
                lastMessage = "Бросили на пол: " + equipped.getName();
            } else {
                lastMessage = "Нет экипированного оружия.";
            }
            pendingItemUse = null;
            return;
        }

        Backpack bp = player.getBackpack();
        switch (pendingItemUse) {
            case FOOD -> {
                Food food = bp.removeFood(index);
                if (food != null) {
                    player.heal(food.getToRegen());
                    stats.incrementFoodConsumed();
                    lastMessage = "Съели: " + food.getName() + " (+" + food.getToRegen() + " HP)";
                }
            }
            case ELIXIR -> {
                Elixir elixir = bp.removeElixir(index);
                if (elixir != null) {
                    player.addBuff(new Buff(elixir.getStat(), elixir.getIncrease(), elixir.getDuration()));
                    stats.incrementElixirsDrunk();
                    lastMessage = "Выпили: " + elixir.getName();
                }
            }
            case SCROLL -> {
                Scroll scroll = bp.removeScroll(index);
                if (scroll != null) {
                    player.permanentBoost(scroll.getStat(), scroll.getIncrease());
                    stats.incrementScrollsRead();
                    lastMessage = "Прочитали: " + scroll.getName() + " (+" + scroll.getIncrease() + " " + scroll.getStat().getDisplayName() + ")";
                }
            }
            case WEAPON -> {

                // Смена оружия запрещена в коридоре: старое оружие некуда класть
                // findRoomAt проверяет containsInside — null означает коридор или порог
                if (currentLevel.findRoomAt(player.getPosition()) == null) {
                    lastMessage = "Нельзя сменить оружие в коридоре.";
                    break;
                }
                Weapon weapon = bp.removeWeapon(index);
                if (weapon != null) {
                    // Если есть текущее оружие — кладём на пол
                    Weapon old = player.getEquippedWeapon();
                    if (old != null) {
                        old.setPosition(findAdjacentFreePosition(player.getPosition()));
                        Room room = currentLevel.findRoomAt(player.getPosition());
                        if (room != null) room.getItems().add(old);
                    }
                    player.setEquippedWeapon(weapon);
                    lastMessage = "Экипировали: " + weapon.getName() + " (сила: " + weapon.getWeaponStrength() + ")";
                }
            }
            default -> {}
        }
        pendingItemUse = null;
    }

    /** Отменяет ожидание выбора предмета. */
    public void cancelItemUse() {
        pendingItemUse = null;
    }

    /**
     * Ищет свободную соседнюю клетку (для сброса оружия).
     */
    private Position findAdjacentFreePosition(Position pos) {
        for (Direction dir : Direction.CARDINAL) {
            Position candidate = dir.apply(pos);
            if (currentLevel.isPassable(candidate) && currentLevel.findItemAt(candidate) == null) {
                return candidate;
            }
        }
        return pos; // Fallback: кладём на ту же клетку.
    }

    // ==================== ПЕРЕХОД НА СЛЕДУЮЩИЙ УРОВЕНЬ ====================

    /**
     * Переход на следующий уровень.
     */
    private void advanceToNextLevel() {
        int nextLevel = currentLevel.getLevelNumber() + 1;

        if (nextLevel > GameConstants.TOTAL_LEVELS) {
            gameOver = true;
            gameWon = true;
            lastMessage = "Поздравляем! Вы прошли все уровни!";
            return;
        }

        // Адаптация сложности
        difficultyAdapter.adapt(player, stats);

        // Генерируем новый уровень
        activeBattles.clear();
        // Ключи действуют только на текущем уровне (как в DOOM)
        player.clearKeys();
        currentLevel = levelGenerator.generate(nextLevel, player, difficultyAdapter);
        stats.setLevel(nextLevel);
        lastMessage = "Вы спустились на уровень " + nextLevel + "!";
    }

    // ==================== ВИДИМОСТЬ ====================

    /**
     * Обновляет туман войны каждый ход.
     *   1. Если игрок внутри комнаты (не на пороге) → вся комната открывается навсегда.
     *   2. Если игрок на пороге → Ray-Casting + Bresenham, конус ±45°.
     *      Комната целиком не открывается — только видимые клетки конуса.
     *   3. Если игрок В КОРИДОРЕ → коридор помечается видимым навсегда.
     *      Т.е. посещённые комнаты/коридоры отображаются как стены даже после ухода игрока.
     */
    private void updateVisibility() {
        Position pos = player.getPosition();

        // Шаг 1: Определяем, стоит ли игрок на пороге
        boolean onThreshold = false;
        for (Room room : currentLevel.getRooms()) {
            if (room != null && FogOfWarSystem.isThreshold(pos, room, currentLevel)) {
                onThreshold = true;
                break;
            }
        }

        // Шаг 2: Открываем комнаты
        if (!onThreshold) {
            for (int i = 0; i < currentLevel.getRooms().length; i++) {
                Room room = currentLevel.getRooms()[i];
                // containsIncludingWalls: игрок в пределах комнаты (включая её стены)
                if (room != null && room.containsIncludingWalls(pos)) {
                    currentLevel.setRoomVisible(i);
                }
            }
        }

        // Шаг 3: Открываем коридоры
        // Коридоры всегда открываются целиком при нахождении в них игрока
        List<Corridor> corridors = currentLevel.getCorridors();
        for (int i = 0; i < corridors.size(); i++) {
            // containsInside: проходимые клетки коридора (не его стены-рамки).
            if (corridors.get(i).containsInside(pos)) {
                currentLevel.setCorridorVisible(i);
            }
        }

        // Шаг 4: Ray-Casting на пороге
        //   - Если игрок на пороге → бросает лучи в конусе ±45° (Bresenham).
        //   - Если не на пороге → возвращает Collections.emptySet().
        // Результат сохраняется в Level и используется GameView при отрисовке.
        Set<Position> thresholdVis = FogOfWarSystem.computeThresholdVisibility(pos, currentLevel);
        currentLevel.setThresholdVisibility(thresholdVis, onThreshold);
    }

    /**
     * Обновляет видимость призраков (случайная невидимость).
     */
    private void updateGhostVisibility() {
        Random rng = new Random();
        for (Enemy enemy : currentLevel.getAllEnemies()) {
            if (enemy.getType() == EnemyType.GHOST) {
                // Призрак невидим с шансом GHOST_INVISIBLE_CHANCE, если не в бою
                boolean inBattle = activeBattles.stream()
                        .anyMatch(b -> b.getEnemy() == enemy && b.isActive());
                if (inBattle) {
                    enemy.setVisible(true);
                } else {
                    enemy.setVisible(rng.nextInt(100) >= GameConstants.GHOST_INVISIBLE_CHANCE);
                }
            }
        }
    }

    // ==================== ГЕТТЕРЫ ====================

    public Player getPlayer() { return player; }
    public Level getCurrentLevel() { return currentLevel; }
    public SessionStatistics getStats() { return stats; }
    public String getLastMessage() { return lastMessage; }
    public boolean isGameOver() { return gameOver; }
    public boolean isGameWon() { return gameWon; }
    public ItemType getPendingItemUse() { return pendingItemUse; }

    // ==================== 3D-РЕЖИМ: ГЕТТЕРЫ И УПРАВЛЕНИЕ ====================

    /**
     * Возвращает true, если включён 3D-режим отображения.
     */
    public boolean is3DMode() { return mode3D; }

    /**
     * Переключает режим 2D ↔ 3D.
     * Вызывается из Presenter при нажатии клавиши переключения (Tab).
     */
    public void toggle3DMode() { mode3D = !mode3D; }

    /**
     * Возвращает текущий угол обзора камеры (для 3D-рендеринга).
     */
    public float getViewAngle() { return viewAngle; }

    /**
     * Поворачивает камеру на заданный угол, не делая шага.
     *
     * @param delta приращение угла (+ = влево, – = вправо)
     */
    public void turnCamera(float delta) {
        viewAngle += delta;
    }
}