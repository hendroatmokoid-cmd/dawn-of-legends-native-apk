package com.hendroatmoko.dawnoflegends3d;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Core MOBA Hero, Skill, Equipment, Emblem, Shop & Reward Definitions.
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
        public final String name, icon, desc;
        public final float cd, mana;
        public SkillDef(String name, String icon, float cd, float mana, String desc) {
            this.name = name; this.icon = icon; this.cd = cd; this.mana = mana; this.desc = desc;
        }
    }

    public static final class HeroDef {
        public final String id, name, role, icon, desc, lore, portraitAsset;
        public final int colorHex, accentHex;
        public final float hp, mana, atk, mag, armor, spd, range, atkSpd, lifesteal;
        public final int statDurability, statOffense, statControl, statDifficulty;
        public final SkillDef[] skills;

        public HeroDef(String id, String name, String role, String icon, int colorHex, int accentHex,
                       float hp, float mana, float atk, float mag, float armor, float spd,
                       float range, float atkSpd, float lifesteal, String desc, String lore,
                       int dur, int off, int ctrl, int diff, SkillDef[] skills) {
            this.id = id; this.name = name; this.role = role; this.icon = icon;
            this.portraitAsset = "portraits/" + id + ".jpg";
            this.colorHex = colorHex; this.accentHex = accentHex;
            this.hp = hp; this.mana = mana; this.atk = atk; this.mag = mag; this.armor = armor;
            this.spd = spd; this.range = range; this.atkSpd = atkSpd; this.lifesteal = lifesteal;
            this.desc = desc; this.lore = lore;
            this.statDurability = dur; this.statOffense = off; this.statControl = ctrl; this.statDifficulty = diff;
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
            this.id = id; this.name = name; this.icon = icon; this.cost = cost; this.stat = stat;
            this.atk = atk; this.mag = mag; this.maxHp = maxHp; this.maxMana = maxMana;
            this.armor = armor; this.spd = spd; this.atkSpd = atkSpd; this.lifesteal = lifesteal; this.crit = crit;
        }
    }

    public static final class EmblemDef {
        public final String id, name, icon, bonusText;
        public final float hp, atk, mag, armor, spd, lifesteal, crit;
        public EmblemDef(String id, String name, String icon, String bonusText,
                         float hp, float atk, float mag, float armor, float spd, float lifesteal, float crit) {
            this.id = id; this.name = name; this.icon = icon; this.bonusText = bonusText;
            this.hp = hp; this.atk = atk; this.mag = mag; this.armor = armor;
            this.spd = spd; this.lifesteal = lifesteal; this.crit = crit;
        }
    }

    public static final class TalentDef {
        public final int tier; // 0, 1, 2
        public final String id, name, icon, desc;
        public final float hp, atk, mag, armor, spd, lifesteal, crit;
        public TalentDef(int tier, String id, String name, String icon, String desc,
                         float hp, float atk, float mag, float armor, float spd, float lifesteal, float crit) {
            this.tier = tier; this.id = id; this.name = name; this.icon = icon; this.desc = desc;
            this.hp = hp; this.atk = atk; this.mag = mag; this.armor = armor;
            this.spd = spd; this.lifesteal = lifesteal; this.crit = crit;
        }
    }

    public static final class ShopSkinDef {
        public final String id, heroId, name, tag, desc;
        public final int costBp, costDiamond, colorOverride, accentOverride;
        public ShopSkinDef(String id, String heroId, String name, String tag, String desc,
                           int costBp, int costDiamond, int colorOverride, int accentOverride) {
            this.id = id; this.heroId = heroId; this.name = name; this.tag = tag; this.desc = desc;
            this.costBp = costBp; this.costDiamond = costDiamond;
            this.colorOverride = colorOverride; this.accentOverride = accentOverride;
        }
    }

    public static final class RewardMissionDef {
        public final String id, title, desc, icon;
        public final int targetVal, bpReward, diamondReward, dustReward;
        public RewardMissionDef(String id, String title, String desc, String icon,
                                int targetVal, int bpReward, int diamondReward, int dustReward) {
            this.id = id; this.title = title; this.desc = desc; this.icon = icon;
            this.targetVal = targetVal; this.bpReward = bpReward;
            this.diamondReward = diamondReward; this.dustReward = dustReward;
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

    public static final EmblemDef[] EMBLEMS = {
            new EmblemDef("common", "Common Emblem", "⚔", "+275 HP · +22 Adaptive Atk", 275, 22, 22, 4, 0, 0, 0),
            new EmblemDef("tank", "Tank Emblem", "🛡", "+520 HP · +18 Armor", 520, 0, 0, 18, 0, 0, 0),
            new EmblemDef("fighter", "Fighter Emblem", "🔥", "+200 HP · +28 Atk · +10% Lifesteal", 200, 28, 0, 6, 0, 0.10f, 0),
            new EmblemDef("mage", "Mage Emblem", "⚡", "+150 HP · +42 Magic Power", 150, 0, 42, 0, 0.2f, 0, 0),
            new EmblemDef("marksman", "Marksman Emblem", "🏹", "+24 Atk · +12% Crit · +0.4 Speed", 0, 24, 0, 0, 0.4f, 0.04f, 0.12f)
    };

    public static final TalentDef[] TALENTS = {
            // Tier 0
            new TalentDef(0, "t0_thrill", "Thrill", "⚔", "+18 Adaptive Attack", 0, 18, 18, 0, 0, 0, 0),
            new TalentDef(0, "t0_swift", "Swift", "💨", "+0.6 Move Speed", 0, 0, 0, 0, 0.6f, 0, 0),
            new TalentDef(0, "t0_vitality", "Vitality", "❤", "+260 Max HP", 260, 0, 0, 0, 0, 0, 0),
            new TalentDef(0, "t0_fatal", "Fatal", "💥", "+10% Critical Chance", 0, 0, 0, 0, 0, 0, 0.10f),
            // Tier 1
            new TalentDef(1, "t1_agility", "Wilderness", "👟", "+0.5 Speed & +8 Armor", 0, 0, 0, 8, 0.5f, 0, 0),
            new TalentDef(1, "t1_tenacity", "Tenacity", "🛡", "+16 Armor & +180 HP", 180, 0, 0, 16, 0, 0, 0),
            new TalentDef(1, "t1_festival", "Festival Blood", "🩸", "+10% Lifesteal", 0, 0, 0, 0, 0, 0.10f, 0),
            // Tier 2
            new TalentDef(2, "t2_impure", "Impure Rage", "🔥", "+30 Adaptive Atk & +140 HP", 140, 30, 30, 0, 0, 0, 0),
            new TalentDef(2, "t2_concussive", "Concussive Blast", "💎", "+420 Max HP & +12 Armor", 420, 0, 0, 12, 0, 0, 0),
            new TalentDef(2, "t2_lethal", "Lethal Ignition", "⚡", "+36 Magic & +10% Crit", 0, 16, 36, 0, 0, 0, 0.10f)
    };

    public static final ShopSkinDef[] SHOP_SKINS = {
            new ShopSkinDef("skin_valen_flame", "valen", "Valen — Ascendant Flame", "EPIC", "Gauntlet api merah-emas menyala dengan aura petarung legendaris.", 1200, 0, 0xDC2626, 0xFDE047),
            new ShopSkinDef("skin_sylva_star", "sylva", "Sylva — Starlight Blossom", "SPECIAL", "Busur cahaya galaksi ungu-pink berkilau.", 1200, 0, 0xEC4899, 0xFDE047),
            new ShopSkinDef("skin_lyra_cyber", "lyra", "Lyra — Storm Empress", "COLLECTOR", "Jubah badai biru neon dengan orb petir kristal.", 0, 40, 0x0284C7, 0x38BDF8),
            new ShopSkinDef("skin_bastion_obsidian", "bastion", "Bastion — Dark Paladin", "ELITE", "Zirah obsidian gelap & perisai matahari menyala.", 950, 0, 0x1E293B, 0xF59E0B),
            new ShopSkinDef("skin_kael_crimson", "kael", "Kael — Blood Phantom", "EPIC", "Jubah bayangan merah darah dengan belati neon berkilau.", 1350, 0, 0xBE123C, 0xFB7185),
            new ShopSkinDef("skin_aurelia_seraph", "aurelia", "Aurelia — Solar Seraphim", "SPECIAL", "Sayap emas suci dengan halo cahaya penyembuh abadi.", 0, 35, 0xF59E0B, 0xFEF08A)
    };

    public static final RewardMissionDef[] REWARD_MISSIONS = {
            new RewardMissionDef("daily_login", "Hadiah Login Harian", "Klaim bonus harian Battle Points & Magic Dust!", "🎁", 1, 500, 10, 45),
            new RewardMissionDef("first_match", "Pejuang Land of Dawn", "Selesaikan 1 pertandingan Classic.", "⚔", 1, 450, 15, 30),
            new RewardMissionDef("win_3", "Raja Kemenangan", "Raih 3 kemenangan (Victory) di Land of Dawn.", "🏆", 3, 1200, 35, 80),
            new RewardMissionDef("turret_5", "Penghancur Menara", "Hancurkan total 5 Turret musuh.", "🏰", 5, 850, 20, 60),
            new RewardMissionDef("mvp_2", "Bintang MVP", "Raih gelar MVP sebanyak 2 kali.", "⭐", 2, 1000, 30, 75)
    };

    static {
        HEROES.put("valen", new HeroDef(
                "valen", "Valen", "Fighter", "⚔", 0x2563EB, 0xFACC15,
                1350, 500, 96, 0, 22, 7.4f, 2.9f, 1.15f, 0.14f,
                "Pendekar pedang cahaya lincah dengan kombo lompat-tebas & lifesteal tinggi.",
                "Ksatria Fajar penjaga gerbang Moniyan yang menguasai pedang kristal cahaya peninggalan kuno.",
                72, 86, 58, 52,
                new SkillDef[]{
                        new SkillDef("Groundsplitter", "⚡", 6.5f, 55, "Lompat menerjang ke depan & menghantam area."),
                        new SkillDef("Whirling Smash", "🌀", 5.0f, 45, "Tebasan berputar 360° melukai semua musuh sekitar."),
                        new SkillDef("Fission Wave", "🌊", 16f, 100, "Gelombang pedang cahaya raksasa + Lifesteal!")
                }));
        HEROES.put("sylva", new HeroDef(
                "sylva", "Sylva", "Marksman", "🏹", 0x06B6D4, 0xE0F2FE,
                1040, 520, 104, 0, 14, 7.3f, 7.6f, 1.38f, 0.06f,
                "Pemanah bulan jarak jauh dengan kecepatan serang tinggi & hujan panah.",
                "Pemanah terpilih dari Hutan Bulan Perak yang anak panahnya selalu menemukan sasaran di kegelapan.",
                44, 94, 52, 48,
                new SkillDef[]{
                        new SkillDef("Moon Arrow", "🏹", 7.5f, 50, "Panah bercabang 3 serangan sekaligus selama 5.5 detik!"),
                        new SkillDef("Eclipse Rain", "🌙", 8.0f, 65, "Hujan 20 panah bulan yang memperlambat musuh."),
                        new SkillDef("Hidden Moonlight", "✨", 18f, 90, "Lonjakan kecepatan gerak & attack speed maksimal!")
                }));
        HEROES.put("lyra", new HeroDef(
                "lyra", "Lyra", "Mage", "⚡", 0x9333EA, 0xFDE047,
                1020, 780, 58, 118, 14, 7.1f, 7.2f, 1.0f, 0f,
                "Penyihir petir dengan burst damage mematikan & stun bola halilintar.",
                "Archmage Menara Badai yang mengendalikan halilintar langit untuk meluluhlantakkan barisan musuh.",
                40, 92, 84, 60,
                new SkillDef[]{
                        new SkillDef("Forked Lightning", "⚡", 5.5f, 60, "5 cabang petir area kerucut ke arah musuh."),
                        new SkillDef("Ball Lightning", "🔮", 7.5f, 70, "Bola petir homing yang memberi STUN 1.65 detik!"),
                        new SkillDef("Thunder's Wrath", "🌩", 16f, 120, "5 halilintar raksasa dari langit menghancurkan area!")
                }));
        HEROES.put("bastion", new HeroDef(
                "bastion", "Bastion", "Tank", "🛡", 0xD97706, 0x94A3B8,
                1780, 520, 80, 0, 36, 7.0f, 2.7f, 0.95f, 0.05f,
                "Ksatria perisai kerajaan super tebal dengan serudukan & stun area.",
                "Panglima Paladin Benteng Emas yang perisai raksasanya belum pernah tembus sepanjang sejarah perang.",
                96, 56, 94, 42,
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
