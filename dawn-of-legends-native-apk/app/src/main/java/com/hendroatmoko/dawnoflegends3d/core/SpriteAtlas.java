package com.hendroatmoko.dawnoflegends3d.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import com.hendroatmoko.dawnoflegends3d.data.GameDatabase;
import com.hendroatmoko.dawnoflegends3d.data.HeroData;
import com.hendroatmoko.dawnoflegends3d.data.ItemData;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Memory-Optimized Sprite & Icon Atlas Cache:
 * - 6 Hero 6-Frame Transparent Spritesheets (576x96 -> 6 frames of 96x96)
 * - 24 Glossy Item Icons (64x64)
 * - Hero Portraits & Gameplay UI Sprites (Turrets, Minions, Coin, Recall)
 */
public final class SpriteAtlas {

    public final Map<String, Bitmap> heroSheets = new HashMap<>(); // archetype -> 576x96 strip
    public final Map<String, Bitmap> heroPortraits = new HashMap<>(); // heroId -> square portrait
    public final Map<String, Bitmap> itemIcons = new HashMap<>(); // itemId -> 64x64 bitmap
    public final Map<String, Bitmap> uiSprites = new HashMap<>(); // name -> bitmap

    public SpriteAtlas(Context ctx, GameDatabase db) {
        // 1) Load Hero Spritesheets & Portraits
        for (HeroData h : db.heroes.values()) {
            if (!heroSheets.containsKey(h.archetype)) {
                Bitmap sh = loadBitmap(ctx, h.spriteSheet);
                if (sh != null) heroSheets.put(h.archetype, sh);
            }
            Bitmap p = loadPortrait(ctx, h.portrait);
            if (p != null) heroPortraits.put(h.id, p);
        }

        // 2) Load all 24 Item Icons
        for (ItemData it : db.itemList) {
            Bitmap ic = loadBitmap(ctx, it.icon);
            if (ic != null) itemIcons.put(it.id, ic);
        }

        // 3) Load Gameplay UI Sprites
        String[] uiKeys = {
                "minion_blue", "minion_red", "minion_siege", "minion_archer",
                "turret_blue", "turret_red", "gold_coin", "recall_fx", "levelup_fx"
        };
        for (String k : uiKeys) {
            Bitmap b = loadBitmap(ctx, "sprites/ui/" + k + ".png");
            if (b != null) uiSprites.put(k, b);
        }
    }

    private Bitmap loadBitmap(Context ctx, String assetPath) {
        if (assetPath == null || assetPath.isEmpty()) return null;
        try (InputStream is = ctx.getAssets().open(assetPath)) {
            return BitmapFactory.decodeStream(is);
        } catch (Exception e) {
            return null;
        }
    }

    private Bitmap loadPortrait(Context ctx, String assetPath) {
        Bitmap raw = loadBitmap(ctx, assetPath);
        if (raw == null) return null;
        try {
            int crop = Math.min(raw.getWidth(), (int) (raw.getHeight() * 0.78f));
            int cx = Math.max(0, (raw.getWidth() - crop) / 2);
            int cy = Math.max(0, (int) (raw.getHeight() * 0.02f));
            Bitmap sq = Bitmap.createBitmap(raw, cx, cy, crop, crop);
            Bitmap scaled = Bitmap.createScaledBitmap(sq, 180, 180, true);
            if (sq != raw) sq.recycle();
            raw.recycle();
            return scaled;
        } catch (Exception e) {
            return raw;
        }
    }

    public Bitmap getItemIcon(String itemId) {
        return itemIcons.get(itemId);
    }

    public Bitmap getHeroSheet(String archetype) {
        return heroSheets.get(archetype);
    }

    public Bitmap getHeroPortrait(String heroId) {
        return heroPortraits.get(heroId);
    }
}
