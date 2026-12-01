package com.hendroatmoko.dawnoflegends3d.core;

import com.hendroatmoko.dawnoflegends3d.GameWorld;

/**
 * Unified MOBA Combat Damage Formula Engine:
 * - Physical vs Armor (+ Physical Penetration)
 * - Magic vs Magic Resist (+ Magic Penetration)
 * - True Damage (ignores Armor & Magic Resist)
 * - Critical Strikes + Crit Damage + All Unique Item & Hero Passives!
 */
public final class DamageCalculator {

    public enum DamageType {
        PHYSICAL, MAGIC, TRUE
    }

    public static final class Result {
        public int finalDamage;
        public int shieldAbsorbed;
        public boolean isCrit;
        public boolean triggeredAthena;
        public boolean triggeredDespair;
        public boolean triggeredDireHit;
        public int bonusTrueDamage;
    }

    public static Result compute(GameWorld.Unit attacker, GameWorld.Unit target,
                                 float rawDmg, DamageType type, boolean canCrit) {
        Result res = new Result();
        if (target == null || !target.alive || rawDmg <= 0) return res;

        float dmg = rawDmg;
        GameWorld.Hero atkHero = (attacker instanceof GameWorld.Hero) ? (GameWorld.Hero) attacker : null;
        GameWorld.Hero defHero = (target instanceof GameWorld.Hero) ? (GameWorld.Hero) target : null;

        // 1) Attacker Buffs / Debuffs & Unique Passives
        if (atkHero != null) {
            if (type == DamageType.PHYSICAL) {
                if (atkHero.doomTimer > 0) dmg *= 1.15f;   // Berserker's Fury Doom passive (+15% PhysAtk)
                if (atkHero.deterTimer > 0) dmg *= 0.82f;  // Antique Cuirass Deter debuff (-18% PhysAtk)
                if (atkHero.flameStealTimer > 0) dmg *= 1.18f;
            }
            // Blade of Despair (+25% dmg if target HP < 50%)
            if (atkHero.hasItem("blade_of_despair") && target.hp < target.maxHp * 0.50f) {
                dmg *= 1.25f;
                res.triggeredDespair = true;
            }
            // Kael Assassin Passive (Shadow Mark: +20% Phys dmg if target HP < 50%)
            if (type == DamageType.PHYSICAL && "kael".equals(atkHero.heroId) && target.hp < target.maxHp * 0.50f) {
                dmg *= 1.20f;
            }
            // Glowing Wand Scorch Burn (+3% target max HP magic bonus)
            if (type == DamageType.MAGIC && atkHero.hasItem("glowing_wand") && !"turret".equals(target.kind)) {
                dmg += Math.min(220f, target.maxHp * 0.03f);
            }
            // Critical Strike (Berserker's Fury +40% CritDmg + Doom trigger!)
            if (canCrit && type == DamageType.PHYSICAL && Math.random() < atkHero.crit) {
                dmg *= (1.65f + atkHero.critDmgBonus);
                res.isCrit = true;
                if (atkHero.hasItem("berserkers_fury")) {
                    atkHero.doomTimer = 3.0f;
                }
            }
        }

        // 2) Armor / Magic Resist Mitigation (True Damage bypasses defenses!)
        if (type == DamageType.PHYSICAL) {
            float pen = atkHero != null ? atkHero.physPen : 0f;
            float effArmor = Math.max(0f, target.armor * (1f - Math.min(0.65f, pen / 100f)));
            dmg *= (100f / (100f + effArmor));
        } else if (type == DamageType.MAGIC) {
            float pen = atkHero != null ? atkHero.magPen : 0f;
            if (atkHero != null && "lyra".equals(atkHero.heroId)) pen += 15f; // Lyra Arcane Surge passive
            float effMr = Math.max(0f, target.magicRes * (1f - Math.min(0.65f, pen / 100f)));
            dmg *= (100f / (100f + effMr));
        }

        // 3) Defender Unique Passives (Bastion Bulwark, Antique Cuirass, Athena's Shield)
        if (defHero != null) {
            if ("bastion".equals(defHero.heroId) && defHero.hp < defHero.maxHp * 0.40f) {
                dmg *= 0.80f; // Bastion Aegis Bulwark (-20% dmg below 40% HP)
            }
            if (type == DamageType.PHYSICAL && defHero.hasItem("antique_cuirass") && atkHero != null) {
                atkHero.deterTimer = 2.5f; // Antique Cuirass reduces attacker PhysAtk!
            }
            if (type == DamageType.MAGIC && defHero.hasItem("athenas_shield")) {
                if (defHero.athenaActiveTimer > 0) {
                    dmg *= 0.75f; // -25% Magic burst!
                } else if (defHero.athenaCd <= 0) {
                    defHero.athenaActiveTimer = 4.0f;
                    defHero.athenaCd = 18.0f;
                    dmg *= 0.75f;
                    res.triggeredAthena = true;
                }
            }
        }

        // 4) Roam Blessing: Dire Hit (True Damage burst when target HP < 35%!)
        if (atkHero != null && "dire_hit".equals(atkHero.blessingId) && atkHero.direHitCd <= 0
                && target instanceof GameWorld.Hero && target.hp < target.maxHp * 0.35f) {
            atkHero.direHitCd = 22.0f;
            res.bonusTrueDamage = Math.round(140f + atkHero.lvl * 22f);
            res.triggeredDireHit = true;
        }

        // 5) Endless Battle: Divine Justice True Damage proc on Basic Attack after Skill!
        if (atkHero != null && canCrit && atkHero.endlessProcTimer > 0 && atkHero.hasItem("endless_battle")) {
            atkHero.endlessProcTimer = 0f;
            res.bonusTrueDamage += Math.round(atkHero.atk * 0.48f);
        }

        int total = Math.max(5, Math.round(dmg) + res.bonusTrueDamage);

        // 6) Energy Shield Absorption (Blood Wings, Aurelia Ult, Immortality)
        if (defHero != null && defHero.shieldHp > 0) {
            int abs = (int) Math.min(defHero.shieldHp, total);
            defHero.shieldHp -= abs;
            total -= abs;
            res.shieldAbsorbed = abs;
        }

        res.finalDamage = Math.max(0, total);
        return res;
    }
}
