package com.hendroatmoko.dawnoflegends3d.data;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Modular JSON Database Loader for Heroes & Items (assets/data/heroes.json & items.json).
 */
public final class GameDatabase {

    public final Map<String, HeroData> heroes = new LinkedHashMap<>();
    public final List<String> heroIds = new ArrayList<>();
    public final Map<String, ItemData> items = new LinkedHashMap<>();
    public final List<ItemData> itemList = new ArrayList<>();

    public GameDatabase(Context ctx) {
        loadHeroes(ctx);
        loadItems(ctx);
    }

    private String readAssetText(Context ctx, String path) throws Exception {
        try (InputStream is = ctx.getAssets().open(path)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        }
    }

    private void loadHeroes(Context ctx) {
        try {
            JSONObject root = new JSONObject(readAssetText(ctx, "data/heroes.json"));
            JSONArray arr = root.getJSONArray("heroes");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                HeroData h = new HeroData();
                h.id = o.getString("id");
                h.name = o.getString("name");
                h.role = o.getString("role");
                h.archetype = o.optString("archetype", "fighter");
                h.spriteSheet = o.optString("spriteSheet", "sprites/heroes/fighter_sheet.png");
                h.portrait = o.optString("portrait", "portraits/" + h.id + ".jpg");
                h.icon = o.optString("icon", "⚔");
                h.colorHex = Integer.parseInt(o.optString("colorHex", "2563EB"), 16);
                h.accentHex = Integer.parseInt(o.optString("accentHex", "FACC15"), 16);
                h.desc = o.optString("desc", "");
                h.lore = o.optString("lore", "");

                JSONObject r = o.optJSONObject("ratings");
                if (r != null) {
                    h.statDurability = r.optInt("durability", 50);
                    h.statOffense = r.optInt("offense", 50);
                    h.statControl = r.optInt("control", 50);
                    h.statDifficulty = r.optInt("difficulty", 50);
                }

                JSONObject st = o.getJSONObject("stats");
                h.hp = (float) st.optDouble("hp", 1200);
                h.mana = (float) st.optDouble("mana", 500);
                h.physAtk = (float) st.optDouble("physAtk", 85);
                h.magAtk = (float) st.optDouble("magAtk", 0);
                h.armor = (float) st.optDouble("armor", 20);
                h.magicRes = (float) st.optDouble("magicRes", 20);
                h.atkSpd = (float) st.optDouble("atkSpd", 1.0);
                h.moveSpd = (float) st.optDouble("moveSpd", 7.2);
                h.range = (float) st.optDouble("range", 3.0);
                h.lifesteal = (float) st.optDouble("lifesteal", 0.0);
                h.critChance = (float) st.optDouble("critChance", 0.08);

                JSONObject pa = o.optJSONObject("passive");
                if (pa != null) {
                    h.passiveId = pa.optString("id", "");
                    h.passiveName = pa.optString("name", "");
                    h.passiveDesc = pa.optString("desc", "");
                }

                JSONArray sks = o.getJSONArray("skills");
                for (int s = 0; s < 3 && s < sks.length(); s++) {
                    JSONObject so = sks.getJSONObject(s);
                    HeroData.SkillData sd = new HeroData.SkillData();
                    sd.name = so.getString("name");
                    sd.icon = so.optString("icon", "⚡");
                    sd.cd = (float) so.optDouble("cd", 6.0);
                    sd.mana = (float) so.optDouble("mana", 50);
                    sd.baseDmg = (float) so.optDouble("baseDmg", 120);
                    sd.physRatio = (float) so.optDouble("physRatio", 0);
                    sd.magRatio = (float) so.optDouble("magRatio", 0);
                    sd.vfx = so.optString("vfx", "");
                    sd.desc = so.optString("desc", "");
                    h.skills[s] = sd;
                }

                heroes.put(h.id, h);
                heroIds.add(h.id);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadItems(Context ctx) {
        try {
            JSONObject root = new JSONObject(readAssetText(ctx, "data/items.json"));
            JSONArray arr = root.getJSONArray("items");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                ItemData it = new ItemData();
                it.id = o.getString("id");
                it.name = o.getString("name");
                it.cat = o.optString("cat", "attack");
                it.icon = o.optString("icon", "");
                it.cost = o.optInt("cost", 500);
                it.stat = o.optString("stat", "");
                it.passiveId = o.optString("passiveId", "");
                it.passiveDesc = o.optString("passiveDesc", "");
                it.upgradeFrom = o.optString("upgradeFrom", "");
                it.blessingType = o.optString("blessingType", "");
                it.activeSkill = o.optString("activeSkill", "");
                it.isBootBase = o.optBoolean("isBootBase", false);
                it.isUpgradedBoot = o.optBoolean("isUpgradedBoot", false);
                it.isBlessing = o.optBoolean("isBlessing", false);

                it.hp = (float) o.optDouble("hp", 0);
                it.mana = (float) o.optDouble("mana", 0);
                it.physAtk = (float) o.optDouble("physAtk", 0);
                it.magAtk = (float) o.optDouble("magAtk", 0);
                it.armor = (float) o.optDouble("armor", 0);
                it.magicRes = (float) o.optDouble("magicRes", 0);
                it.atkSpd = (float) o.optDouble("atkSpd", 0);
                it.moveSpd = (float) o.optDouble("moveSpd", 0);
                it.critChance = (float) o.optDouble("critChance", 0);
                it.critDmg = (float) o.optDouble("critDmg", 0);
                it.lifesteal = (float) o.optDouble("lifesteal", 0);
                it.physPen = (float) o.optDouble("physPen", 0);
                it.magPen = (float) o.optDouble("magPen", 0);
                it.manaRegen = (float) o.optDouble("manaRegen", 0);

                items.put(it.id, it);
                itemList.add(it);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public HeroData getHero(String id) {
        HeroData h = heroes.get(id);
        return h != null ? h : (heroIds.isEmpty() ? null : heroes.get(heroIds.get(0)));
    }

    public ItemData getItem(String id) {
        return items.get(id);
    }

    public List<ItemData> getItemsByCategory(String cat) {
        List<ItemData> out = new ArrayList<>();
        for (ItemData it : itemList) {
            if ("all".equals(cat) || cat.equals(it.cat)) out.add(it);
        }
        return out;
    }
}
