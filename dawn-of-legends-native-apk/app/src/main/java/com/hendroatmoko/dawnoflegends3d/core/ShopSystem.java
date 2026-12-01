package com.hendroatmoko.dawnoflegends3d.core;

import com.hendroatmoko.dawnoflegends3d.GameDefs;
import com.hendroatmoko.dawnoflegends3d.GameWorld;
import com.hendroatmoko.dawnoflegends3d.PlayerProfile;
import com.hendroatmoko.dawnoflegends3d.data.GameDatabase;
import com.hendroatmoko.dawnoflegends3d.data.HeroData;
import com.hendroatmoko.dawnoflegends3d.data.ItemData;

/**
 * In-Game Shop, Inventory (6 Slots), Boots Upgrade Tree & Jungle/Roam Blessing Engine.
 * Recalculates all Hero stats in real time (Base + Level + Emblem/Talents + Items + Clock of Destiny Stacks + Blood Wings Shield).
 */
public final class ShopSystem {

    public static int getEffectivePrice(GameWorld.Hero h, ItemData it, GameDatabase db) {
        if (h == null || it == null) return 9999;
        // Discount when upgrading base Boots -> Arcane / Demon / Warrior Boots!
        if (it.isUpgradedBoot && h.hasItem("boots")) {
            ItemData base = db.getItem("boots");
            return Math.max(50, it.cost - (base != null ? base.cost : 220));
        }
        return it.cost;
    }

    public static boolean hasAnyBoots(GameWorld.Hero h, GameDatabase db) {
        for (String id : h.items) {
            ItemData it = db.getItem(id);
            if (it != null && (it.isBootBase || it.isUpgradedBoot)) return true;
        }
        return false;
    }

    public static boolean hasUpgradedBoots(GameWorld.Hero h, GameDatabase db) {
        for (String id : h.items) {
            ItemData it = db.getItem(id);
            if (it != null && it.isUpgradedBoot) return true;
        }
        return false;
    }

    public static String getCannotBuyReason(GameWorld.Hero h, ItemData it, GameDatabase db) {
        if (h == null || it == null) return "Invalid";
        if (it.isBlessing) {
            if (!hasAnyBoots(h, db)) return "Beli Boots dulu!";
            if (it.id.equals(h.blessingId)) return "TERPASANG";
            if (h.gold < it.cost) return "Emas kurang";
            return null;
        }
        if (h.hasItem(it.id)) return "TERPASANG";
        if (it.isBootBase && hasAnyBoots(h, db)) return "Sudah punya Boots";
        if (it.isUpgradedBoot && hasUpgradedBoots(h, db)) return "Boots sudah di-upgrade";
        int price = getEffectivePrice(h, it, db);
        if (h.gold < price) return "Emas kurang";
        boolean replacesBoot = it.isUpgradedBoot && h.hasItem("boots");
        if (!replacesBoot && h.items.size() >= 6) return "Slot Penuh (6/6)";
        return null;
    }

    public static boolean buyItem(GameWorld.Hero h, ItemData it, GameDatabase db, PlayerProfile profile) {
        if (getCannotBuyReason(h, it, db) != null) return false;
        int price = getEffectivePrice(h, it, db);
        h.gold -= price;

        if (it.isBlessing) {
            h.blessingId = it.id;
            h.blessingActiveSkill = it.activeSkill;
            h.blessingCd = 0f;
        } else if (it.isUpgradedBoot && h.hasItem("boots")) {
            int idx = h.items.indexOf("boots");
            if (idx >= 0) h.items.set(idx, it.id);
            else h.items.add(it.id);
        } else {
            h.items.add(it.id);
        }

        recalculateStats(h, db, profile, true);
        return true;
    }

    public static ItemData getRecommendedItem(GameWorld.Hero h, GameDatabase db) {
        if (h == null) return null;
        HeroData hd = db.getHero(h.heroId);
        boolean isMage = hd != null && ("Mage".equals(hd.role) || "Support".equals(hd.role));
        boolean isTank = hd != null && "Tank".equals(hd.role);

        String[] buildOrder;
        if (isMage) {
            buildOrder = new String[]{"boots", "arcane_boots", "clock_of_destiny", "genius_wand", "holy_crystal", "blood_wings", "divine_glaive"};
        } else if (isTank) {
            buildOrder = new String[]{"boots", "warrior_boots", "conceal", "antique_cuirass", "athenas_shield", "dominance_ice", "oracle", "immortality"};
        } else {
            buildOrder = new String[]{"boots", "warrior_boots", "bloody_retribution", "berserkers_fury", "endless_battle", "blade_of_despair", "malefic_roar", "immortality"};
        }

        for (String id : buildOrder) {
            ItemData it = db.getItem(id);
            if (it != null && getCannotBuyReason(h, it, db) == null) return it;
        }
        return null;
    }

    public static void recalculateStats(GameWorld.Hero h, GameDatabase db, PlayerProfile profile, boolean healDelta) {
        HeroData d = db.getHero(h.heroId);
        if (d == null) return;

        float oldMaxHp = Math.max(1f, h.maxHp);
        float oldMaxMana = Math.max(1f, h.maxMana);

        // 1) Base Hero Stats + Level Scaling
        int lv = Math.max(0, h.lvl - 1);
        float maxHp = d.hp + lv * 125f;
        float maxMana = d.mana + lv * 55f;
        float atk = d.physAtk + lv * 10f;
        float mag = d.magAtk + lv * 11f;
        float armor = d.armor + lv * 2.5f;
        float mr = d.magicRes + lv * 2.0f;
        float spd = d.moveSpd;
        float atkSpd = d.atkSpd + lv * 0.02f;
        float crit = d.critChance;
        float critDmg = 0f;
        float lifesteal = d.lifesteal;
        float physPen = 0f;
        float magPen = 0f;
        float manaRegen = 14f;

        // 2) Active Emblem + 3 Talents for Player
        if (h.isPlayer && profile != null) {
            GameDefs.EmblemDef em = profile.getActiveEmblem();
            if (em != null) {
                maxHp += em.hp; atk += em.atk; mag += em.mag;
                armor += em.armor; mr += em.armor * 0.6f; spd += em.spd;
                lifesteal += em.lifesteal; crit += em.crit;
            }
            String[] tids = {profile.talent0, profile.talent1, profile.talent2};
            for (String tid : tids) {
                GameDefs.TalentDef td = profile.getTalentById(tid);
                if (td != null) {
                    maxHp += td.hp; atk += td.atk; mag += td.mag;
                    armor += td.armor; spd += td.spd; lifesteal += td.lifesteal; crit += td.crit;
                }
            }
        }

        // 3) All Equipped Items (up to 6 slots)
        boolean hasHolyCrystal = false;
        boolean hasBloodWings = false;
        boolean hasOracle = false;
        for (String iid : h.items) {
            ItemData it = db.getItem(iid);
            if (it == null) continue;
            maxHp += it.hp; maxMana += it.mana; atk += it.physAtk; mag += it.magAtk;
            armor += it.armor; mr += it.magicRes; atkSpd += it.atkSpd; spd += it.moveSpd;
            crit += it.critChance; critDmg += it.critDmg; lifesteal += it.lifesteal;
            physPen += it.physPen; magPen += it.magPen; manaRegen += it.manaRegen;
            if ("holy_crystal".equals(it.id)) hasHolyCrystal = true;
            if ("blood_wings".equals(it.id)) hasBloodWings = true;
            if ("oracle".equals(it.id)) hasOracle = true;
        }

        // 4) Clock of Destiny Stacks (+35 HP & +5 Magic per stack, max 10)
        if (h.hasItem("clock_of_destiny")) {
            maxHp += h.clockStacks * 35f;
            mag += h.clockStacks * 5f;
        }

        // 5) Holy Crystal (+20% Total Magic Power)
        if (hasHolyCrystal) mag *= 1.20f;

        // 6) Blood Wings Guard Shield (150% Magic Power -> regenerating Shield, +30% with Oracle)
        float maxShield = 0f;
        if (hasBloodWings) {
            maxShield = mag * 1.50f * (hasOracle ? 1.30f : 1.0f);
        }

        h.maxHp = maxHp;
        h.maxMana = maxMana;
        h.atk = atk;
        h.mag = mag;
        h.armor = armor;
        h.magicRes = mr;
        h.spd = spd;
        h.atkSpd = atkSpd;
        h.crit = Math.min(0.85f, crit);
        h.critDmgBonus = critDmg;
        h.lifesteal = Math.min(0.65f, lifesteal);
        h.physPen = physPen;
        h.magPen = magPen;
        h.manaRegen = manaRegen;
        h.bloodWingsMaxShield = maxShield;

        if (healDelta) {
            if (maxHp > oldMaxHp) h.hp = Math.min(h.maxHp, h.hp + (maxHp - oldMaxHp));
            if (maxMana > oldMaxMana) h.mana = Math.min(h.maxMana, h.mana + (maxMana - oldMaxMana));
            if (maxShield > h.shieldHp) h.shieldHp = maxShield;
        } else {
            h.hp = Math.min(h.hp, h.maxHp);
            h.mana = Math.min(h.mana, h.maxMana);
        }
    }
}
