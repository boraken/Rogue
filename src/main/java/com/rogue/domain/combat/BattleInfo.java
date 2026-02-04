package com.rogue.domain.combat;

import com.rogue.domain.entities.enemies.Enemy;

/**
 * BattleInfo — состояние одного боя между игроком и конкретным монстром.
 * Хранит специальные флаги для особых механик монстров:
 *   - vampireFirstAttack: первая атака игрока по вампиру промахивается
 *   - ogreCooldown: огр отдыхает после атаки
 *   - playerAsleep: игрок усыплён Snake Mage
 *
 * Бой «активен», пока монстр жив и игрок рядом (на соседней клетке).
 */
public class BattleInfo {

    /** Монстр, с которым идёт бой. */
    private final Enemy enemy;
    /** Бой активен (монстр жив и рядом). */
    private boolean active;
    /** Флаг: первая атака по вампиру (всегда промах). */
    private boolean vampireFirstAttack;
    /** Флаг: огр на кулдауне после атаки. */
    private boolean ogreCooldown;
    /** Флаг: игрок усыплён Snake Mage. */
    private boolean playerAsleep;

    public BattleInfo(Enemy enemy) {
        this.enemy = enemy;
        this.active = true;
        this.vampireFirstAttack = true;
        this.ogreCooldown = false;
        this.playerAsleep = false;
    }

    public Enemy getEnemy() { return enemy; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public boolean isVampireFirstAttack() { return vampireFirstAttack; }
    public void setVampireFirstAttack(boolean v) { this.vampireFirstAttack = v; }

    public boolean isOgreCooldown() { return ogreCooldown; }
    public void setOgreCooldown(boolean v) { this.ogreCooldown = v; }

    public boolean isPlayerAsleep() { return playerAsleep; }
    public void setPlayerAsleep(boolean v) { this.playerAsleep = v; }
}
