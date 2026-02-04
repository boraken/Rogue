package com.rogue.domain.combat;

import com.rogue.domain.GameConstants;
import com.rogue.domain.entities.Player;
import com.rogue.domain.entities.SessionStatistics;
import com.rogue.domain.entities.enemies.Enemy;
import com.rogue.domain.entities.enemies.EnemyType;

import java.util.Random;

/**
 * CombatSystem — боевая система игры.
 * Бой пошаговый: атака происходит при движении игрока на клетку монстра.
 * Расчёт атаки состоит из 3 этапов:
 *   1. Проверка попадания зависит от ловкости атакующего и цели.
 *   2. Расчёт урона зависит от силы и оружия.
 *   3. Применение урона — вычитание из здоровья цели.
 * Каждый тип монстра имеет особые правила боя:
 *   - Вампир: первая атака игрока всегда промахивается; урон снижает maxHealth.
 *   - Огр: после атаки отдыхает 1 ход, затем гарантированная контратака.
 *   - Змей-маг: шанс усыпить игрока на 1 ход.
 */
public class CombatSystem {

    private final Random random = new Random();

    /**
     * Выполняет атаку игрока по монстру.
     *
     * @param player игрок-атакующий
     * @param enemy  монстр-цель
     * @param battle информация о текущем бое (спец. флаги для вампира/огра/змея)
     * @param stats  статистика сессии (для подсчёта атак/промахов)
     * @return количество нанесённого урона (0 если промах)
     */
    public double playerAttack(Player player, Enemy enemy, BattleInfo battle, SessionStatistics stats) {
        // Проверка попадания.
        if (!checkHit(player.getAgility(), enemy.getAgility())) {
            stats.incrementMisses();
            return 0;
        }

        stats.incrementAttacks();

        // Особое правило вампира: первая атака по нему всегда промахивается.
        if (enemy.getType() == EnemyType.VAMPIRE && battle.isVampireFirstAttack()) {
            battle.setVampireFirstAttack(false);
            return 0;
        }

        // Особое правило: если игрок усыплён Snake Mage — пропуск хода.
        if (battle.isPlayerAsleep()) {
            battle.setPlayerAsleep(false);
            return 0;
        }

        // Расчёт урона.
        double damage = calculatePlayerDamage(player);
        enemy.takeDamage(damage);

        // Если монстр убит — дроп лута.
        if (!enemy.isAlive()) {
            int loot = calculateLoot(enemy);
            player.getBackpack().addTreasure(loot);
            stats.addTreasures(loot);
            stats.incrementEnemiesKilled();
        }

        return damage;
    }

    /**
     * Выполняет атаку монстра по игроку.
     *
     * @param player игрок-цель
     * @param enemy  монстр-атакующий
     * @param battle информация о бое
     * @return количество нанесённого урона
     */
    public double enemyAttack(Player player, Enemy enemy, BattleInfo battle) {
        // Особое правило огра: отдыхает после атаки.
        if (enemy.getType() == EnemyType.OGRE && battle.isOgreCooldown()) {
            battle.setOgreCooldown(false);
            // После отдыха — гарантированная контратака (без проверки попадания).
            double damage = calculateMonsterDamage(enemy);
            player.takeDamage(damage);
            return damage;
        }

        // Проверка попадания.
        if (!checkHit(enemy.getAgility(), player.getAgility())) {
            return 0;
        }

        // Расчёт урона.
        double damage = calculateMonsterDamage(enemy);
        player.takeDamage(damage);

        // Вампир: снижает максимальное здоровье игрока.
        if (enemy.getType() == EnemyType.VAMPIRE) {
            int drain = player.getMaxHealth() / GameConstants.MAX_HP_PART;
            player.setMaxHealth(player.getMaxHealth() - drain);
        }

        // Огр: после успешной атаки уходит на кулдаун.
        if (enemy.getType() == EnemyType.OGRE) {
            battle.setOgreCooldown(true);
        }

        // Змей-маг: шанс усыпить игрока.
        if (enemy.getType() == EnemyType.SNAKE_MAGE) {
            if (random.nextInt(100) < GameConstants.SLEEP_CHANCE) {
                battle.setPlayerAsleep(true);
            }
        }

        return damage;
    }

    // ==================== ПРОВЕРКА ПОПАДАНИЯ ====================

    /**
     * Проверяет, попала ли атака.
     *
     * @param attackerAgility ловкость атакующего
     * @param targetAgility   ловкость цели
     * @return true если попадание
     */
    private boolean checkHit(int attackerAgility, int targetAgility) {
        double chance = GameConstants.INITIAL_HIT_CHANCE
                      + (attackerAgility - targetAgility - GameConstants.STANDARD_AGILITY)
                        * GameConstants.AGILITY_FACTOR;
        return random.nextInt(100) < chance;
    }

    // ==================== РАСЧЁТ УРОНА ====================

    /**
     * Расчёт урона игрока без оружия и с оружием.
     */
    private double calculatePlayerDamage(Player player) {
        if (player.getWeaponStrength() == 0) {
            return GameConstants.INITIAL_DAMAGE
                 + (player.getStrength() - GameConstants.STANDARD_STRENGTH) * GameConstants.STRENGTH_FACTOR;
        } else {
            return player.getWeaponStrength() * (player.getStrength() + GameConstants.STRENGTH_ADDITION) / 100.0;
        }
    }

    /**
     * Расчёт урона монстра в зависимости от типа.
     */
    private double calculateMonsterDamage(Enemy enemy) {
        return switch (enemy.getType()) {
            case VAMPIRE -> 0; // Урон вампира = снижение maxHealth (обработано отдельно).
            case OGRE -> GameConstants.INITIAL_DAMAGE
                           + (enemy.getStrength() - GameConstants.STANDARD_STRENGTH)
                             * GameConstants.STRENGTH_FACTOR;
            case SNAKE_MAGE -> GameConstants.INITIAL_DAMAGE
                             + (enemy.getStrength() - GameConstants.STANDARD_STRENGTH)
                               * GameConstants.STRENGTH_FACTOR;
            default -> GameConstants.INITIAL_DAMAGE
                     + (enemy.getStrength() - GameConstants.STANDARD_STRENGTH)
                       * GameConstants.STRENGTH_FACTOR;
        };
    }

    // ==================== РАСЧЁТ ЛУТА ====================

    /**
     * Вычисляет количество сокровищ, выпадающих из побеждённого монстра.
     * Зависит от Hostility, Strength, Agility и Health монстра.
     */
    private int calculateLoot(Enemy enemy) {
        return (int)(enemy.getAgility() * GameConstants.LOOT_AGILITY_FACTOR
                   + enemy.getMaxHealth() * GameConstants.LOOT_HP_FACTOR
                   + enemy.getStrength() * GameConstants.LOOT_STRENGTH_FACTOR
                   + random.nextInt(20));
    }
}
