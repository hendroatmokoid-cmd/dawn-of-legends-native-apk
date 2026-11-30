package com.hendroatmoko.dawnoflegends3d;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Core MOBA Hero, Skill, Equipment & Arena Definitions.
 * Created by Hendro Atmoko
 */
public final class GameDefs {

    public static final float MAP_HALF = 52f;
    public static final float BLUE_FOUNTAIN_X = -46f, BLUE_FOUNTAIN_Z = 46f;
    public static final float RED_FOUNTAIN_X = 46f, RED_FOUNTAIN_Z = -46f;
    public static final float BLUE_NEXUS_X = -40f, BLUE_NEXUS_Z = 40f;
    public static final float RED_NEXUS_X = 40f, RED_NEXUS_Z = -40f;

    public static final float[][] LANE_TOP = {
            {-40f, 40f}, {-42f, 12f}, {-42f, -38f}, {-38f, -42f}, {12f, -42f}, {40f, -40f}
    };
    public static final float[][] LANE_MID = {
            {-40f, 40f}, {-24f, 24f}, {0f, 0f}, {24f, -24f}, {40f, -40f}
    };
    public static final float[][] LANE_BOT = {
            {-40f, 40f}, {-12f, 42f}, {38f, 42f}, {42f, 38f}, {42f, -12f}, {40f, -40f}
    };

    public static final class SkillDef {
        public final String name;
        public final String icon;
        public final float cd;
        public final float mana;
        public final String desc;

        public SkillDef(String name, String icon, float cd, float mana, String desc) {
            this.name = name;
            this.icon = icon;
            this.cd = cd;
            this.mana = mana;
            this.desc = desc;
        }
    }

    public static final class HeroDef {
        public final String id, name, role, icon, desc, portraitAsset;
        public final int colorHex, accentHex;
        public final float hp, mana, atk, mag, armor, spd, range, atkSpd, lifesteal;
        public final SkillDef[] skills;

        public HeroDef(String id, String name, String role, String icon, int colorHex, int accentHex,
                       float hp, float mana, float atk, float mag, float armor, float spd,
                       float range, float atkSpd, float lifesteal, String desc, SkillDef[] skills) {
            this.id = id;
            this.name = name;
            this.role = role;
            this.icon = icon;
            this.portraitAsset = "portraits/" + id + ".jpg";
            this.colorHex = colorHex;
            this.accentHex = accentHex;
            this.hp = hp;
            this.mana = mana;
            this.atk = atk;
            this.mag = mag;
            this.armor = armor;
            this.spd = spd;
            this.range = range;
            this.atkSpd = atkSpd;
            this.lifesteal = lifesteal;
            this.desc = desc;
            this.skills = skills;
        }
    }

    public static final class EquipmentDef {
        public final String id, name, icon, stat;
        public final int cost;
        public final float atk, mag, maxHp, maxMana, armor, spd, atkSpd, lifesteal, crit;

        public EquipmentDef(String id, String name, String icon, int cost, String stat,
                            float atk, float mag, float maxHp, float maxMana, float armor,
                            float spd, float atkSpd, float lifesteal, float crit) {
            this.id = id;
            this.name = name;
            this.icon = icon;
            this.cost = cost;
            this.stat = stat;
            this.atk = atk;
            this.mag = mag;
            this.maxHp = maxHp;
            this.maxMana = maxMana;
            this.armor = armor;
            this.spd = spd;
            this.atkSpd = atkSpd;
            this.lifesteal = lifesteal;
            this.crit = crit;
        }
    }

    public static final Map<String, HeroDef> HEROES = new LinkedHashMap<>();
    public static final String[] HERO_IDS = {"valen", "sylva", "lyra", "bastion"};

    public static final EquipmentDef[] EQUIPMENT = {
            new EquipmentDef("boots", "Swift Boots", "👢", 250, "+1.2 Speed, +15% AtkSpd", 0, 0, 0, 0, 0, 1.2f, 0.15f, 0, 0),
            new EquipmentDef("claws", "Haas's Claws", "🩸", 480, "+38 Atk, +20% Lifesteal", 38, 0, 0, 0, 0, 0, 0, 0.20f, 0),
            new EquipmentDef("fury", "Berserker's Fury", "🪓", 620, "+55 Atk, +25% Crit", 55, 0, 0, 0, 0, 0, 0, 0, 0.25f),
            new EquipmentDef("bod", "Blade of Despair", "🗡", 880, "+95 Atk, +0.6 Speed", 95, 0, 0, 0, 0, 0.6f, 0, 0, 0),
            new EquipmentDef("truncheon", "Lightning Truncheon", "⚡", 600, "+75 Magic, +250 Mana", 0, 75, 0, 250, 0, 0, 0, 0, 0),
            new EquipmentDef("crystal", "Holy Crystal", "💎", 850, "+125 Magic Power", 0, 125, 0, 0, 0, 0, 0, 0, 0),
            new EquipmentDef("ice", "Dominance Ice", "❄", 520, "+400 HP, +22 Armor", 0, 0, 400, 0, 22, 0, 0, 0, 0),
            new EquipmentDef("athena", "Athena's Shield", "🛡", 680, "+650 HP, +25 Armor", 0, 0, 650, 0, 25, 0, 0, 0, 0),
            new EquipmentDef("immortal", "Immortality", "👼", 820, "+750 HP, +32 Armor", 0, 0, 750, 0, 32, 0, 0, 0, 0)
    };

    static {
        HEROES.put("valen", new HeroDef(
                "valen", "Valen", "Fighter", "⚔", 0x2563EB, 0xFACC15,
                1350, 500, 96, 0, 22, 7.4f, 2.9f, 1.15f, 0.14f,
                "Pendekar pedang cahaya lincah dengan kombo lompat-tebas & lifesteal tinggi.",
                new SkillDef[]{
                        new SkillDef("Groundsplitter", "⚡", 6.5f, 55, "Lompat menerjang ke depan & menghantam area."),
                        new SkillDef("Whirling Smash", "🌀", 5.0f, 45, "Tebasan berputar 360° melukai semua musuh sekitar."),
                        new SkillDef("Fission Wave", "🌊", 16f, 100, "Gelombang pedang cahaya raksasa + Lifesteal!")
                }));
        HEROES.put("sylva", new HeroDef(
                "sylva", "Sylva", "Marksman", "🏹", 0x06B6D4, 0xE0F2FE,
                1040, 520, 104, 0, 14, 7.3f, 7.6f, 1.38f, 0.06f,
                "Pemanah bulan jarak jauh dengan kecepatan serang tinggi & hujan panah.",
                new SkillDef[]{
                        new SkillDef("Moon Arrow", "🏹", 7.5f, 50, "Panah bercabang 3 serangan sekaligus selama 5.5 detik!"),
                        new SkillDef("Eclipse Rain", "🌙", 8.0f, 65, "Hujan 20 panah bulan yang memperlambat musuh."),
                        new SkillDef("Hidden Moonlight", "✨", 18f, 90, "Lonjakan kecepatan gerak & attack speed maksimal!")
                }));
        HEROES.put("lyra", new HeroDef(
                "lyra", "Lyra", "Mage", "⚡", 0x9333EA, 0xFDE047,
                1020, 780, 58, 118, 14, 7.1f, 7.2f, 1.0f, 0f,
                "Penyihir petir dengan burst damage mematikan & stun bola halilintar.",
                new SkillDef[]{
                        new SkillDef("Forked Lightning", "⚡", 5.5f, 60, "5 cabang petir area kerucut ke arah musuh."),
                        new SkillDef("Ball Lightning", "🔮", 7.5f, 70, "Bola petir homing yang memberi STUN 1.65 detik!"),
                        new SkillDef("Thunder's Wrath", "🌩", 16f, 120, "5 halilintar raksasa dari langit menghancurkan area!")
                }));
        HEROES.put("bastion", new HeroDef(
                "bastion", "Bastion", "Tank", "🛡", 0xD97706, 0x94A3B8,
                1780, 520, 80, 0, 36, 7.0f, 2.7f, 0.95f, 0.05f,
                "Ksatria perisai kerajaan super tebal dengan serudukan & stun area.",
                new SkillDef[]{
                        new SkillDef("Attack Wave", "🔨", 5.5f, 45, "Menghantam tanah mengirim duri batu-emas & slow."),
                        new SkillDef("Sacred Charge", "🛡", 8.5f, 60, "Menerjang ke depan menyeruduk & stun musuh."),
                        new SkillDef("Implosion", "💥", 18f, 110, "Menarik seluruh musuh sekitar & STUN 1.85 detik!")
                }));
    }

    public static float[][] getLaneWaypoints(String lane, boolean isBlue) {
        float[][] src = "top".equals(lane) ? LANE_TOP : ("bot".equals(lane) ? LANE_BOT : LANE_MID);
        if (isBlue) return src;
        float[][] rev = new float[src.length][2];
        for (int i = 0; i < src.length; i++) {
            rev[i][0] = src[src.length - 1 - i][0];
            rev[i][1] = src[src.length - 1 - i][1];
        }
        return rev;
    }
}
