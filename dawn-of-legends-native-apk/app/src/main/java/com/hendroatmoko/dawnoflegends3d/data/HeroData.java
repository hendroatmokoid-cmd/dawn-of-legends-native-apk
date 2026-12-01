package com.hendroatmoko.dawnoflegends3d.data;

/**
 * Modular Hero Data Model loaded from assets/data/heroes.json.
 * Easily scales to 12-20+ heroes without changing engine code!
 */
public final class HeroData {

    public static final class SkillData {
        public String name, icon, vfx, desc;
        public float cd, mana, baseDmg, physRatio, magRatio;
    }

    public String id, name, role, archetype, spriteSheet, portrait, icon, desc, lore;
    public int colorHex, accentHex;
    public int statDurability, statOffense, statControl, statDifficulty;

    public float hp, mana, physAtk, magAtk, armor, magicRes, atkSpd, moveSpd, range, lifesteal, critChance;
    public String passiveId, passiveName, passiveDesc;
    public SkillData[] skills = new SkillData[3];
}
