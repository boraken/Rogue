package com.rogue.domain.repository;

import com.rogue.domain.entities.Level;
import com.rogue.domain.entities.Player;
import com.rogue.domain.entities.SessionStatistics;

import java.util.List;

/**
 * GameRepository — интерфейс репозитория для сохранения/загрузки прогресса.
 */
public interface GameRepository {

    /**
     * Сохраняет текущее состояние игры (игрок + уровень).
     *
     * @param player текущее состояние игрока
     * @param level  текущий уровень подземелья
     * @param stats  текущая статистика сессии
     */
    void saveGame(Player player, Level level, SessionStatistics stats);

    /**
     * Загружает сохранённое состояние игры.
     * Возвращает null, если сохранение отсутствует.
     *
     * @return объект SaveData с восстановленным состоянием, или null
     */
    SaveData loadGame();

    /**
     * Удаляет сохранение (при начале новой игры или смерти).
     */
    void deleteSave();

    /**
     * Проверяет, существует ли сохранение.
     */
    boolean hasSave();

    /**
     * Сохраняет статистику сессии в таблицу рекордов.
     */
    void saveSessionToScoreboard(SessionStatistics stats);

    /**
     * Загружает все записи таблицы рекордов.
     */
    List<SessionStatistics> loadScoreboard();

    /**
     * SaveData — контейнер для данных сохранения.
     * record — неизменяемый класс-контейнер (Java 16+).
     * Удобен для передачи нескольких связанных значений как одного объекта.
     */
    record SaveData(Player player, Level level, SessionStatistics stats) {}
}
