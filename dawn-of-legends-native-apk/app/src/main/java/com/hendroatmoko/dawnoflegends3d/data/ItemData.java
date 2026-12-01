package com.hendroatmoko.dawnoflegends3d.data;

/**
 * Modular Item, Boots Upgrade & Jungle/Roam Blessing Data Model loaded from assets/data/items.json.
 */
public final class ItemData {
    public String id, name, cat, icon, stat, passiveId, passiveDesc;
    public String upgradeFrom, blessingType, activeSkill;
    public int cost;
    public boolean isBootBase, isUpgradedBoot, isBlessing;

    public float hp, mana, physAtk, magAtk, armor, magicRes;
    public float atkSpd, moveSpd, critChance, critDmg, lifesteal, physPen, magPen, manaRegen;
}
