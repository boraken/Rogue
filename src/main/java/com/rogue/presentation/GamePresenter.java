package com.rogue.presentation;

import com.rogue.domain.GameConstants;
import com.rogue.domain.GameSession;
import com.rogue.domain.RayCaster3D;
import com.rogue.domain.entities.*;
import com.rogue.domain.entities.items.ItemType;
import com.rogue.domain.repository.GameRepository;

import java.util.Collections;
import java.util.List;

/**
 * GamePresenter — связующий слой между Domain и Presentation (паттерн MVP).
 * MVP (Model-View-Presenter):
 *   - Model: GameSession и все доменные классы (бизнес-логика).
 *   - View: GameView (отображение через Lanterna).
 *   - Presenter: этот класс — посредник.
 * Presenter получает команды от View (нажатия клавиш), вызывает методы Model,
 * затем передаёт обновлённые данные обратно в View для отрисовки.
 */
public class GamePresenter {

    /** Игровая сессия (доменный слой). */
    private final GameSession session;
    /** Репозиторий для сохранения/загрузки (data-слой). */
    private final GameRepository repository;

    /** Текущий экран приложения. */
    public enum Screen { TITLE, MENU, GAME, SCOREBOARD, GAME_OVER, VICTORY, ITEM_SELECT }
    private Screen currentScreen = Screen.TITLE;

    /** Курсор меню (индекс выбранного пункта). */
    private int menuCursor = 0;
    private static final int MENU_ITEMS = 4; // New, Load, Scoreboard, Exit

    public GamePresenter(GameSession session, GameRepository repository) {
        this.session = session;
        this.repository = repository;
    }

    // ==================== ОБРАБОТКА ВВОДА ====================

    /**
     * Обрабатывает нажатие клавиши движения (WASD).
     * Вызывается из View при нажатии WASD.
     */
    public void onMoveKey(Direction dir) {
        if (currentScreen == Screen.GAME) {
            int previousLevel = getSession().getCurrentLevel().getLevelNumber();
            session.handleMove(dir);
            if (previousLevel != getSession().getCurrentLevel().getLevelNumber()) {
                repository.saveSessionToScoreboard(session.getStats());
            }
            checkGameState();
            // Автосохранение после каждого хода
            autoSave();
        }
    }

    /**
     * Обрабатывает нажатие клавиши использования предмета.
     * h=оружие, j=еда, k=эликсир, e=свиток.
     */
    public void onItemKey(ItemType type) {
        if (currentScreen == Screen.GAME) {
            session.requestItemUse(type);
            currentScreen = Screen.ITEM_SELECT;
        }
    }

    /**
     * Обрабатывает выбор номера предмета (1–9).
     */
    public void onItemSelection(int number) {
        if (currentScreen == Screen.ITEM_SELECT) {
            session.handleItemSelection(number - 1); // 1-based → 0-based.
            currentScreen = Screen.GAME;
        }
    }

    /**
     * Отмена выбора предмета (Escape).
     */
    public void onCancelItemUse() {
        session.cancelItemUse();
        currentScreen = Screen.GAME;
    }

    /**
     * Обработка нажатия Enter на экране заголовка.
     */
    public void onTitleConfirm() {
        currentScreen = Screen.MENU;
    }

    /**
     * Перемещение курсора в меню.
     */
    public void onMenuUp() {
        menuCursor = (menuCursor - 1 + MENU_ITEMS) % MENU_ITEMS;
    }

    public void onMenuDown() {
        menuCursor = (menuCursor + 1) % MENU_ITEMS;
    }

    /**
     * Подтверждение выбора в меню.
     *
     * @return true если нужно завершить приложение (Exit)
     */
    public boolean onMenuConfirm() {
        switch (menuCursor) {
            case 0 -> { // New Game
                session.startNewGame();
                currentScreen = Screen.GAME;
            }
            case 1 -> { // Load Game
                if (repository.hasSave()) {
                    GameRepository.SaveData data = repository.loadGame();
                    if (data != null) {
                        session.restoreGame(data.player(), data.level(), data.stats());
                        currentScreen = Screen.GAME;
                    }
                }
            }
            case 2 -> currentScreen = Screen.SCOREBOARD; // Scoreboard
            case 3 -> {
                return true;
            }
        }
        return false;
    }

    /**
     * Возврат в меню из других экранов.
     */
    public void onReturnToMenu() {
        currentScreen = Screen.MENU;
        menuCursor = 0;
    }

    /**
     * Подтверждение на экране Game Over / Victory.
     */
    public void onGameOverConfirm() {
        // Сохраняем статистику в скорборд.
        repository.saveSessionToScoreboard(session.getStats());
        // Удаляем сейв (игра окончена).
        repository.deleteSave();
        currentScreen = Screen.MENU;
    }

    // ==================== ВНУТРЕННЯЯ ЛОГИКА ====================

    /**
     * Проверяет состояние игры после хода.
     */
    private void checkGameState() {
        if (session.isGameOver()) {
            currentScreen = session.isGameWon() ? Screen.VICTORY : Screen.GAME_OVER;
        }
    }

    /**
     * Автосохранение после каждого хода.
     */
    private void autoSave() {
        if (!session.isGameOver()) {
            repository.saveGame(session.getPlayer(), session.getCurrentLevel(), session.getStats());
        }
    }

    // ==================== ДАННЫЕ ДЛЯ VIEW ====================

    public Screen getCurrentScreen() { return currentScreen; }
    public int getMenuCursor() { return menuCursor; }
    public GameSession getSession() { return session; }

    public List<SessionStatistics> getScoreboard() {
        List<SessionStatistics> board = repository.loadScoreboard();
        Collections.sort(board); // Сортировка по сокровищам (Comparable).
        int limit = Math.min(board.size(), GameConstants.MAX_SCOREBOARD_SIZE);
        return board.subList(0, limit);
    }

    // ==================== 3D-РЕЖИМ ====================

    /**
     * Переключает режим отображения 2D ↔ 3D.
     * Вызывается из GameView при нажатии клавиши Tab.
     */
    public void onToggle3DMode() {
        session.toggle3DMode();
    }

    /**
     * Обрабатывает поворот камеры влево (клавиша A в 3D-режиме).
     * Поворот — бесплатное действие (не вызывает ход монстров).
     * Увеличение угла = поворот влево (против часовой стрелки).
     */
    public void onTurnLeft() {
        session.turnCamera(GameConstants.TURN_STEP_3D);
    }

    /**
     * Обрабатывает поворот камеры вправо (клавиша D в 3D-режиме).
     * Уменьшение угла = поворот вправо (по часовой стрелке).
     */
    public void onTurnRight() {
        session.turnCamera(-GameConstants.TURN_STEP_3D);
    }

    /**
     * Обрабатывает движение вперёд в 3D-режиме (клавиша W).
     * Угол обзора преобразуется в ближайшее кардинальное направление
     * (UP/DOWN/LEFT/RIGHT), затем вызывается обычный handleMove.
     * Таким образом вся игровая логика (бой, подбор предметов, переход
     * на следующий уровень) работает без изменений.
     */
    public void onMoveForward() {
        Direction dir = RayCaster3D.angleToDirection(session.getViewAngle());
        onMoveKey(dir);
    }

    /**
     * Обрабатывает движение назад в 3D-режиме (клавиша S).
     * Игрок движется спиной вперёд — камера не поворачивается.
     * Направление движения противоположно текущему углу обзора.
     */
    public void onMoveBackward() {
        Direction dir = RayCaster3D.angleToBackwardDirection(session.getViewAngle());
        onMoveKey(dir);
    }
}
