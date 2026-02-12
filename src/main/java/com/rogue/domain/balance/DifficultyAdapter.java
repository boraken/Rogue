package com.rogue.domain.balance;

import com.rogue.domain.entities.Player;
import com.rogue.domain.entities.SessionStatistics;

/**
 * DifficultyAdapter — система адаптивной сложности
 * Отслеживает, как игрок справляется:
 *   - Если часто теряет здоровье → добавляет больше еды.
 *   - Если легко проходит уровни → увеличивает число монстров.
 *
 * Возвращает модификаторы, которые LevelGenerator использует при генерации.
 */
public class DifficultyAdapter {

    /** Множитель количества монстров. */
    private double monsterMultiplier = 1.0;
    /** Множитель количества предметов. */
    private double itemMultiplier = 1.0;

    /** Счётчик легко пройденных уровней подряд. */
    private int easyLevelStreak = 0;

    /**
     * Обновляет параметры сложности на основе текущего состояния игрока.
     * Вызывается при переходе на новый уровень.
     *
     * @param player текущее состояние игрока
     * @param stats  статистика текущей сессии
     */
    public void adapt(Player player, SessionStatistics stats) {
        double healthRatio = player.getHealth() / player.getMaxHealth();

        if (healthRatio > 0.8) {
            // Игрок прошёл уровень почти без потерь — увеличиваем сложность.
            easyLevelStreak++;
            if (easyLevelStreak >= 2) {
                monsterMultiplier = Math.min(monsterMultiplier + 0.2, 2.0);
                itemMultiplier = Math.max(itemMultiplier - 0.1, 0.5);
            }
        } else if (healthRatio < 0.3) {
            // Игрок еле выжил — снижаем сложность.
            easyLevelStreak = 0;
            monsterMultiplier = Math.max(monsterMultiplier - 0.2, 0.5);
            itemMultiplier = Math.min(itemMultiplier + 0.2, 2.0);
        } else {
            easyLevelStreak = 0;
        }

    }

    public double getMonsterMultiplier() { return monsterMultiplier; }
    public double getItemMultiplier() { return itemMultiplier; }
}
