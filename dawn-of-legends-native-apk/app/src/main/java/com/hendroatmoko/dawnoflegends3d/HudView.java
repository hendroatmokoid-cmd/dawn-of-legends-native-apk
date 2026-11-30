package com.hendroatmoko.dawnoflegends3d;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Pure Native Android Multi-Touch MOBA HUD Overlay.
 * Independent multi-touch pointers for Analog Joystick, Hold-to-Attack, and Hold-to-Aim 3D Skills!
 */
public final class HudView extends View {

    public interface HudActions {
        void onOpenShop();
        void onOpenHeroMenu();
    }

    private final GameWorld world;
    private final SoundEngine sound;
    private final HudActions actions;
    private final Map<String, Bitmap> portraits = new HashMap<>();

    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpR = new RectF();
    private final Path clipPath = new Path();

    // Dynamic layout rects/circles updated onSizeChanged
    private float dp;
    private float joyCx, joyCy, joyR, knobX, knobY;
    private float atkCx, atkCy, atkR;
    private float minCx, minCy, subAtkR;
    private float turCx, turCy;
    private final float[] skCx = new float[3], skCy = new float[3];
    private float skR;
    private final float[] utilCx = new float[3], utilCy = new float[3];
    private float utilR;

    private final RectF rMinimap = new RectF();
    private final RectF rShopBtn = new RectF();
    private final RectF rQuickBuy = new RectF();
    private final RectF rScoreboard = new RectF();
    private final RectF rHeroBar = new RectF();
    private final RectF[] rTopBtns = new RectF[5]; // Musik, SFX, Mode, Cam, Hero
    private final RectF[] rPingBtns = new RectF[3]; // Serang, Kumpul, Mundur

    // Multi-touch pointer tracking
    private int joyPtr = -1;
    private int atkPtr = -1;
    private int aimPtr = -1;
    private int mapPtr = -1;
    private float aimStartX, aimStartY;

    // Announcer Banner State
    private String annTitle = null, annSub = null;
    private boolean annBlue = true;
    private long annExpireMs = 0;

    public HudView(Context ctx, GameWorld world, SoundEngine sound, HudActions actions) {
        super(ctx);
        this.world = world;
        this.sound = sound;
        this.actions = actions;
        this.dp = ctx.getResources().getDisplayMetrics().density;
        for (int i = 0; i < rTopBtns.length; i++) rTopBtns[i] = new RectF();
        for (int i = 0; i < rPingBtns.length; i++) rPingBtns[i] = new RectF();

        pStroke.setStyle(Paint.Style.STROKE);
        pText.setTextAlign(Paint.Align.CENTER);
        pText.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        loadPortraits(ctx);
    }

    private void loadPortraits(Context ctx) {
        for (String id : GameDefs.HERO_IDS) {
            try (InputStream is = ctx.getAssets().open("portraits/" + id + ".jpg")) {
                Bitmap raw = BitmapFactory.decodeStream(is);
                if (raw != null) {
                    int crop = Math.min(raw.getWidth(), (int) (raw.getHeight() * 0.65f));
                    int cx = (raw.getWidth() - crop) / 2;
                    Bitmap sq = Bitmap.createBitmap(raw, cx, (int) (raw.getHeight() * 0.03f), crop, crop);
                    portraits.put(id, Bitmap.createScaledBitmap(sq, 128, 128, true));
                    raw.recycle();
                }
            } catch (Exception ignored) {
            }
        }
    }

    public void showBanner(String title, String sub, boolean isBlue) {
        annTitle = title;
        annSub = sub;
        annBlue = isBlue;
        annExpireMs = System.currentTimeMillis() + 2800L;
        postInvalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float pad = 10f * dp;
        float mmSz = Math.min(114f * dp, h * 0.30f);
        rMinimap.set(pad, pad, pad + mmSz, pad + mmSz);
        rShopBtn.set(pad, rMinimap.bottom + 6f * dp, pad + 106f * dp, rMinimap.bottom + 34f * dp);
        rQuickBuy.set(pad, rShopBtn.bottom + 6f * dp, pad + 132f * dp, rShopBtn.bottom + 46f * dp);

        float sbW = 196f * dp, sbH = 44f * dp;
        rScoreboard.set(w * 0.5f - sbW * 0.5f, 6f * dp, w * 0.5f + sbW * 0.5f, 6f * dp + sbH);

        // Top-right 5 compact pills
        float btnW = 54f * dp, btnH = 28f * dp, gap = 5f * dp;
        float startX = w - pad - (btnW * 5 + gap * 4);
        for (int i = 0; i < 5; i++) {
            float bx = startX + i * (btnW + gap);
            rTopBtns[i].set(bx, pad, bx + btnW, pad + btnH);
        }

        // Quick Ping buttons below top-right
        float pW = 74f * dp, pH = 24f * dp;
        for (int i = 0; i < 3; i++) {
            float py = pad + btnH + 8f * dp + i * (pH + 5f * dp);
            rPingBtns[i].set(w - pad - pW, py, w - pad, py + pH);
        }

        // Bottom-Left Analog Joystick
        joyR = Math.min(58f * dp, h * 0.165f);
        joyCx = pad + joyR + 18f * dp;
        joyCy = h - pad - joyR - 10f * dp;
        knobX = joyCx;
        knobY = joyCy;

        // Bottom-Center Hero Bar + Recall/Regen/Flicker
        float hbW = Math.min(256f * dp, w * 0.34f), hbH = 44f * dp;
        rHeroBar.set(w * 0.5f - hbW * 0.5f, h - 8f * dp - hbH, w * 0.5f + hbW * 0.5f, h - 8f * dp);
        utilR = Math.min(21f * dp, h * 0.06f);
        float uY = rHeroBar.top - 8f * dp - utilR;
        float uGap = utilR * 2.45f;
        for (int i = 0; i < 3; i++) {
            utilCx[i] = w * 0.5f + (i - 1) * uGap;
            utilCy[i] = uY;
        }

        // Bottom-Right Mobile Legends Arc Combat Cluster
        float sc = Math.min(1f, h / (395f * dp));
        atkR = 38f * dp * sc;
        atkCx = w - pad - atkR - 12f * dp;
        atkCy = h - pad - atkR - 8f * dp;

        subAtkR = 19f * dp * sc;
        minCx = atkCx - atkR - subAtkR - 10f * dp * sc;
        minCy = atkCy + 10f * dp * sc;
        turCx = atkCx + 6f * dp * sc;
        turCy = atkCy - atkR - subAtkR - 10f * dp * sc;

        skR = 27f * dp * sc;
        float arcR = atkR + skR + 42f * dp * sc;
        double[] angles = {Math.toRadians(172), Math.toRadians(136), Math.toRadians(100)};
        for (int i = 0; i < 3; i++) {
            skCx[i] = atkCx + (float) Math.cos(angles[i]) * arcR;
            skCy[i] = atkCy - (float) Math.sin(angles[i]) * arcR;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        synchronized (world) {
            if (!world.running && !world.ended) return;
            drawProjectedHpBars(c);
            drawFloatingTexts(c);
            drawMinimap(c);
            drawShopAndQuickBuy(c);
            drawScoreboard(c);
            drawTopButtons(c);
            drawPingButtons(c);
            drawJoystick(c);
            drawBottomCenterHud(c);
            drawCombatCluster(c);
            drawWarningsAndBanner(c);
        }
    }

    private void drawProjectedHpBars(Canvas c) {
        for (GameWorld.Hero h : world.heroes) {
            if (!h.alive || !h.onScreen) continue;
            float bw = 54f * dp, bh = 7f * dp;
            float x = h.screenX - bw * 0.5f, y = h.screenY - bh;
            pFill.setColor(0xDD0A0F1C);
            c.drawRect(x - 1, y - 1, x + bw + 1, y + bh + 1, pFill);
            int col = h.isPlayer ? 0xFF4ADE80 : ("blue".equals(h.team) ? 0xFF38BDF8 : 0xFFEF4444);
            pFill.setColor(col);
            float pct = Math.max(0.01f, h.hp / h.maxHp);
            c.drawRect(x, y, x + bw * pct, y + bh, pFill);
            pText.setTextSize(9.5f * dp);
            pText.setColor(0xFFF8FAFC);
            c.drawText("Lv." + h.lvl + " " + h.name, h.screenX, y - 3f * dp, pText);
        }
        for (GameWorld.Turret t : world.turrets) {
            if (!t.alive || !t.onScreen) continue;
            float bw = (t.nexus ? 74f : 52f) * dp, bh = 7f * dp;
            float x = t.screenX - bw * 0.5f, y = t.screenY - bh;
            pFill.setColor(0xDD0A0F1C);
            c.drawRect(x - 1, y - 1, x + bw + 1, y + bh + 1, pFill);
            pFill.setColor("blue".equals(t.team) ? 0xFF38BDF8 : 0xFFF87171);
            c.drawRect(x, y, x + bw * Math.max(0.01f, t.hp / t.maxHp), y + bh, pFill);
            if ((t.nexus && world.isNexusShielded(t.team)) || world.isInnerTurretShielded(t)) {
                pText.setTextSize(9f * dp);
                pText.setColor(0xFFFDE047);
                c.drawText("SHIELD", t.screenX, y - 3f * dp, pText);
            }
        }
        for (GameWorld.JungleMob j : world.jungle) {
            if (!j.alive || !j.onScreen) continue;
            float bw = ("lord".equals(j.mobKind) ? 68f : 42f) * dp, bh = 6f * dp;
            float x = j.screenX - bw * 0.5f, y = j.screenY - bh;
            pFill.setColor(0xDD0A0F1C);
            c.drawRect(x - 1, y - 1, x + bw + 1, y + bh + 1, pFill);
            pFill.setColor(0xFFFACC15);
            c.drawRect(x, y, x + bw * Math.max(0.01f, j.hp / j.maxHp), y + bh, pFill);
            if ("lord".equals(j.mobKind)) {
                pText.setTextSize(9.5f * dp);
                pText.setColor(0xFFFDE047);
                c.drawText("LORD OF DAWN", j.screenX, y - 3f * dp, pText);
            }
        }
        for (GameWorld.Minion m : world.minions) {
            if (!m.alive || !m.onScreen) continue;
            float bw = 24f * dp, bh = 4f * dp;
            float x = m.screenX - bw * 0.5f, y = m.screenY - bh;
            pFill.setColor(0xCC0A0F1C);
            c.drawRect(x, y, x + bw, y + bh, pFill);
            pFill.setColor("blue".equals(m.team) ? 0xFF38BDF8 : 0xFFF87171);
            c.drawRect(x, y, x + bw * Math.max(0.01f, m.hp / m.maxHp), y + bh, pFill);
        }
    }

    private void drawFloatingTexts(Canvas c) {
        for (GameWorld.FloatText f : world.floats) {
            if (!f.onScreen) continue;
            int a = (int) (Math.min(1f, f.life * 1.6f) * 255);
            pText.setTextSize(f.sizeSp * dp);
            pText.setColor(Color.argb(a, 0, 0, 0));
            c.drawText(f.text, f.screenX + 1.5f, f.screenY + 1.5f, pText);
            pText.setColor((f.color & 0x00FFFFFF) | (a << 24));
            c.drawText(f.text, f.screenX, f.screenY, pText);
        }
    }

    private void drawMinimap(Canvas c) {
        pFill.setColor(0xEA0B1520);
        c.drawRoundRect(rMinimap, 8f * dp, 8f * dp, pFill);
        pStroke.setColor(0xAAeab308);
        pStroke.setStrokeWidth(2f * dp);
        c.drawRoundRect(rMinimap, 8f * dp, 8f * dp, pStroke);

        float sz = rMinimap.width();
        float ox = rMinimap.left, oy = rMinimap.top;
        // River & Lanes
        pStroke.setColor(0xFF0284C7); pStroke.setStrokeWidth(4f * dp);
        c.drawLine(ox + 3, oy + 3, ox + sz - 3, oy + sz - 3, pStroke);
        pStroke.setColor(0xFF6B5E4A); pStroke.setStrokeWidth(3f * dp);
        c.drawLine(ox + sz * 0.1f, oy + sz * 0.9f, ox + sz * 0.9f, oy + sz * 0.1f, pStroke);
        c.drawLine(ox + sz * 0.1f, oy + sz * 0.9f, ox + sz * 0.1f, oy + sz * 0.1f, pStroke);
        c.drawLine(ox + sz * 0.1f, oy + sz * 0.1f, ox + sz * 0.9f, oy + sz * 0.1f, pStroke);
        c.drawLine(ox + sz * 0.1f, oy + sz * 0.9f, ox + sz * 0.9f, oy + sz * 0.9f, pStroke);
        c.drawLine(ox + sz * 0.9f, oy + sz * 0.9f, ox + sz * 0.9f, oy + sz * 0.1f, pStroke);

        for (GameWorld.Turret t : world.turrets) {
            if (!t.alive) continue;
            pFill.setColor("blue".equals(t.team) ? 0xFF38BDF8 : 0xFFF87171);
            float mx = ox + ((t.x + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
            float my = oy + ((t.z + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
            c.drawCircle(mx, my, (t.nexus ? 4.5f : 2.8f) * dp, pFill);
        }
        for (GameWorld.JungleMob j : world.jungle) {
            if (!j.alive) continue;
            pFill.setColor("lord".equals(j.mobKind) ? 0xFFFACC15 : 0xFFA78BFA);
            float mx = ox + ((j.x + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
            float my = oy + ((j.z + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
            c.drawCircle(mx, my, ("lord".equals(j.mobKind) ? 4f : 2.2f) * dp, pFill);
        }
        for (GameWorld.Minion m : world.minions) {
            if (!m.alive) continue;
            pFill.setColor("blue".equals(m.team) ? 0xFF93C5FD : 0xFFFCA5A5);
            float mx = ox + ((m.x + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
            float my = oy + ((m.z + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
            c.drawCircle(mx, my, 1.3f * dp, pFill);
        }
        for (GameWorld.Hero h : world.heroes) {
            if (!h.alive) continue;
            pFill.setColor(h.isPlayer ? 0xFFFDE047 : ("blue".equals(h.team) ? 0xFF22C55E : 0xFFEF4444));
            float mx = ox + ((h.x + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
            float my = oy + ((h.z + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
            c.drawCircle(mx, my, (h.isPlayer ? 4.2f : 3.0f) * dp, pFill);
        }
        for (GameWorld.PingMark pm : world.pings) {
            pStroke.setColor(pm.color); pStroke.setStrokeWidth(2f * dp);
            float mx = ox + ((pm.x + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
            float my = oy + ((pm.z + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
            float rad = (1f + (1f - pm.life / 3.5f) * 8f) * dp;
            c.drawCircle(mx, my, rad, pStroke);
        }

        // Live Camera Viewport Box on Minimap (moves smoothly when dragging minimap!)
        float camMx = ox + ((world.camFocusX + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
        float camMy = oy + ((world.camFocusZ + GameDefs.MAP_HALF) / (GameDefs.MAP_HALF * 2f)) * sz;
        float vw = sz * 0.24f, vh = sz * 0.16f;
        float left = Math.max(ox + 2, Math.min(ox + sz - vw - 2, camMx - vw * 0.5f));
        float top = Math.max(oy + 2, Math.min(oy + sz - vh - 2, camMy - vh * 0.5f));
        pStroke.setColor(world.mapPanActive ? 0xFFFDE047 : 0xEEFFFFFF);
        pStroke.setStrokeWidth((world.mapPanActive ? 2.0f : 1.3f) * dp);
        c.drawRect(left, top, left + vw, top + vh, pStroke);
    }

    private void drawShopAndQuickBuy(Canvas c) {
        if (world.player == null) return;
        pFill.setColor(0xEB221A0C);
        c.drawRoundRect(rShopBtn, 14f * dp, 14f * dp, pFill);
        pStroke.setColor(0xFFEAB308); pStroke.setStrokeWidth(1.5f * dp);
        c.drawRoundRect(rShopBtn, 14f * dp, 14f * dp, pStroke);
        pText.setTextSize(11.5f * dp); pText.setColor(0xFFFEF08A);
        c.drawText((int) world.player.gold + "g  ·  Toko", rShopBtn.centerX(), rShopBtn.centerY() + 4f * dp, pText);

        GameDefs.EquipmentDef rec = world.getRecommendedQuickBuy();
        if (rec != null) {
            pFill.setColor(0xEB101B30);
            c.drawRoundRect(rQuickBuy, 8f * dp, 8f * dp, pFill);
            pStroke.setColor(0xFF38BDF8); pStroke.setStrokeWidth(1.5f * dp);
            c.drawRoundRect(rQuickBuy, 8f * dp, 8f * dp, pStroke);
            pText.setTextSize(10f * dp); pText.setColor(Color.WHITE);
            c.drawText(rec.icon + " " + rec.name, rQuickBuy.centerX(), rQuickBuy.top + 16f * dp, pText);
            pText.setTextSize(9.5f * dp); pText.setColor(0xFFFDE047);
            c.drawText("Beli Cepat " + rec.cost + "g", rQuickBuy.centerX(), rQuickBuy.top + 31f * dp, pText);
        }
    }

    private void drawScoreboard(Canvas c) {
        pFill.setColor(0xEA0C1526);
        c.drawRoundRect(rScoreboard, 10f * dp, 10f * dp, pFill);
        pStroke.setColor(0x99EAB308); pStroke.setStrokeWidth(1.5f * dp);
        c.drawRoundRect(rScoreboard, 10f * dp, 10f * dp, pStroke);

        pText.setTextSize(18f * dp);
        pText.setColor(0xFF38BDF8);
        c.drawText(String.valueOf(world.blueScore), rScoreboard.left + 26f * dp, rScoreboard.centerY() + 6f * dp, pText);
        pText.setColor(0xFFF87171);
        c.drawText(String.valueOf(world.redScore), rScoreboard.right - 26f * dp, rScoreboard.centerY() + 6f * dp, pText);

        int mins = (int) (world.time / 60f), secs = (int) (world.time % 60f);
        String tStr = String.format("%02d:%02d", mins, secs);
        pText.setTextSize(12.5f * dp); pText.setColor(0xFFFEF08A);
        c.drawText(tStr, rScoreboard.centerX(), rScoreboard.top + 17f * dp, pText);

        if (world.player != null) {
            pText.setTextSize(9.5f * dp); pText.setColor(0xFFCBD5E1);
            c.drawText("K/D/A: " + world.player.kills + "/" + world.player.deaths + "/" + world.player.assists,
                    rScoreboard.centerX(), rScoreboard.top + 33f * dp, pText);
        }
    }

    private void drawTopButtons(Canvas c) {
        String[] labels = {
                sound.bgmOn ? "Musik" : "Mute",
                sound.sfxOn ? "SFX" : "NoSFX",
                world.powerSaveMode ? "Adem" : "60FPS",
                "Kamera",
                "Hero"
        };
        boolean[] active = {sound.bgmOn, sound.sfxOn, world.powerSaveMode, false, false};
        for (int i = 0; i < 5; i++) {
            pFill.setColor(0xDD0C1322);
            c.drawRoundRect(rTopBtns[i], 7f * dp, 7f * dp, pFill);
            pStroke.setColor(active[i] ? 0xFF38BDF8 : 0x88EAB308);
            pStroke.setStrokeWidth(1.3f * dp);
            c.drawRoundRect(rTopBtns[i], 7f * dp, 7f * dp, pStroke);
            pText.setTextSize(10f * dp);
            pText.setColor(active[i] ? 0xFF7DD3FC : 0xFFF8FAFC);
            c.drawText(labels[i], rTopBtns[i].centerX(), rTopBtns[i].centerY() + 3.5f * dp, pText);
        }
    }

    private void drawPingButtons(Canvas c) {
        String[] labels = {"Serang!", "Kumpul!", "Mundur!"};
        int[] cols = {0xFFF87171, 0xFF38BDF8, 0xFFFACC15};
        for (int i = 0; i < 3; i++) {
            pFill.setColor(0xDD0B1220);
            c.drawRoundRect(rPingBtns[i], 12f * dp, 12f * dp, pFill);
            pStroke.setColor(cols[i]); pStroke.setStrokeWidth(1.3f * dp);
            c.drawRoundRect(rPingBtns[i], 12f * dp, 12f * dp, pStroke);
            pText.setTextSize(9.5f * dp); pText.setColor(cols[i]);
            c.drawText(labels[i], rPingBtns[i].centerX(), rPingBtns[i].centerY() + 3.5f * dp, pText);
        }
    }

    private void drawJoystick(Canvas c) {
        pFill.setColor(0x660F172A);
        c.drawCircle(joyCx, joyCy, joyR, pFill);
        pStroke.setColor(0x8894A3B8); pStroke.setStrokeWidth(2f * dp);
        c.drawCircle(joyCx, joyCy, joyR, pStroke);
        pFill.setColor(0xDD38BDF8);
        c.drawCircle(knobX, knobY, joyR * 0.40f, pFill);
        pStroke.setColor(0xFFFEF08A); pStroke.setStrokeWidth(2f * dp);
        c.drawCircle(knobX, knobY, joyR * 0.40f, pStroke);
    }

    private void drawBottomCenterHud(Canvas c) {
        GameWorld.Hero p = world.player;
        if (p == null) return;

        // Recall Channeling Bar
        if (p.recallTimer > 0) {
            tmpR.set(rHeroBar.centerX() - 80f * dp, utilCy[0] - utilR - 26f * dp, rHeroBar.centerX() + 80f * dp, utilCy[0] - utilR - 6f * dp);
            pFill.setColor(0xE8090F1C); c.drawRoundRect(tmpR, 10f * dp, 10f * dp, pFill);
            pStroke.setColor(0xFF38BDF8); pStroke.setStrokeWidth(1.5f * dp); c.drawRoundRect(tmpR, 10f * dp, 10f * dp, pStroke);
            pText.setTextSize(10f * dp); pText.setColor(0xFFBAE6FD);
            c.drawText(String.format("Recall ke Base... %.1fs", p.recallTimer), tmpR.centerX(), tmpR.centerY() + 3.5f * dp, pText);
        }

        // Utility Spells: Recall, Regen, Flicker
        String[] uTxt = {"RCL", "H+", "FLK"};
        int[] uRim = {0xFF60A5FA, 0xFF4ADE80, 0xFFFACC15};
        float[] uCd = {0f, p.regenCd, p.flickerCd};
        for (int i = 0; i < 3; i++) {
            pFill.setColor(0xDD10203A);
            c.drawCircle(utilCx[i], utilCy[i], utilR, pFill);
            pStroke.setColor(uRim[i]); pStroke.setStrokeWidth(2f * dp);
            c.drawCircle(utilCx[i], utilCy[i], utilR, pStroke);
            pText.setTextSize(10.5f * dp); pText.setColor(Color.WHITE);
            c.drawText(uTxt[i], utilCx[i], utilCy[i] + 3.5f * dp, pText);
            if (uCd[i] > 0.1f) {
                pFill.setColor(0xBB05080F); c.drawCircle(utilCx[i], utilCy[i], utilR, pFill);
                pText.setTextSize(11f * dp); pText.setColor(0xFFFEF08A);
                c.drawText(String.valueOf((int) Math.ceil(uCd[i])), utilCx[i], utilCy[i] + 4f * dp, pText);
            }
        }

        // Hero Status Bar + Circular Portrait Avatar + Level Orb
        pFill.setColor(0xEA090F1B);
        c.drawRoundRect(rHeroBar, 10f * dp, 10f * dp, pFill);
        pStroke.setColor(0x99EAB308); pStroke.setStrokeWidth(1.5f * dp);
        c.drawRoundRect(rHeroBar, 10f * dp, 10f * dp, pStroke);

        float avR = 17f * dp;
        float avCx = rHeroBar.left + 8f * dp + avR, avCy = rHeroBar.centerY();
        Bitmap bm = portraits.get(p.heroId);
        if (bm != null) {
            c.save();
            clipPath.reset();
            clipPath.addCircle(avCx, avCy, avR, Path.Direction.CW);
            c.clipPath(clipPath);
            c.drawBitmap(bm, null, new RectF(avCx - avR, avCy - avR, avCx + avR, avCy + avR), null);
            c.restore();
        }
        pStroke.setColor(0xFFFEF08A); pStroke.setStrokeWidth(1.8f * dp);
        c.drawCircle(avCx, avCy, avR, pStroke);

        // Level orb
        pFill.setColor(0xFFFACC15);
        c.drawCircle(avCx + avR * 0.72f, avCy + avR * 0.72f, 8.5f * dp, pFill);
        pText.setTextSize(9f * dp); pText.setColor(0xFF0F172A);
        c.drawText(String.valueOf(p.lvl), avCx + avR * 0.72f, avCy + avR * 0.72f + 3f * dp, pText);

        // HP, Mana, EXP Tracks
        float bx = avCx + avR + 10f * dp, bw = rHeroBar.right - 10f * dp - bx;
        float hpY = rHeroBar.top + 8f * dp, hpH = 12f * dp;
        pFill.setColor(0xFF1E293B); c.drawRoundRect(bx, hpY, bx + bw, hpY + hpH, 5f * dp, 5f * dp, pFill);
        pFill.setColor(0xFF22C55E); c.drawRoundRect(bx, hpY, bx + bw * Math.max(0, p.hp / p.maxHp), hpY + hpH, 5f * dp, 5f * dp, pFill);
        pText.setTextSize(8.5f * dp); pText.setColor(Color.WHITE);
        c.drawText((int) Math.ceil(p.hp) + " / " + (int) p.maxHp, bx + bw * 0.5f, hpY + 9.5f * dp, pText);

        float mnY = hpY + hpH + 4f * dp, mnH = 7f * dp;
        pFill.setColor(0xFF1E293B); c.drawRoundRect(bx, mnY, bx + bw, mnY + mnH, 3f * dp, 3f * dp, pFill);
        pFill.setColor(0xFF38BDF8); c.drawRoundRect(bx, mnY, bx + bw * Math.max(0, p.mana / p.maxMana), mnY + mnH, 3f * dp, 3f * dp, pFill);

        float exY = mnY + mnH + 3f * dp, exH = 4f * dp;
        pFill.setColor(0xFF1E293B); c.drawRoundRect(bx, exY, bx + bw, exY + exH, 2f * dp, 2f * dp, pFill);
        pFill.setColor(0xFFC084FC); c.drawRoundRect(bx, exY, bx + bw * Math.min(1f, p.exp / p.maxExp), exY + exH, 2f * dp, 2f * dp, pFill);
    }

    private void drawCombatCluster(Canvas c) {
        GameWorld.Hero p = world.player;
        if (p == null) return;
        GameDefs.HeroDef def = GameDefs.HEROES.get(p.heroId);

        // Main Basic Attack Button
        pFill.setColor(world.atkHold ? 0xFFEF4444 : 0xFFB91C1C);
        c.drawCircle(atkCx, atkCy, atkR, pFill);
        pStroke.setColor(0xFFFDE047); pStroke.setStrokeWidth(3f * dp);
        c.drawCircle(atkCx, atkCy, atkR, pStroke);
        pText.setTextSize(22f * dp); pText.setColor(Color.WHITE);
        c.drawText("⚔", atkCx, atkCy + 8f * dp, pText);

        // Focus Minion & Focus Turret Sub-Buttons
        pFill.setColor(0xE80F172A);
        c.drawCircle(minCx, minCy, subAtkR, pFill);
        c.drawCircle(turCx, turCy, subAtkR, pFill);
        pStroke.setColor(0xFF94A3B8); pStroke.setStrokeWidth(1.8f * dp);
        c.drawCircle(minCx, minCy, subAtkR, pStroke);
        c.drawCircle(turCx, turCy, subAtkR, pStroke);
        pText.setTextSize(9.5f * dp); pText.setColor(0xFFF8FAFC);
        c.drawText("MIN", minCx, minCy + 3.5f * dp, pText);
        c.drawText("TUR", turCx, turCy + 3.5f * dp, pText);

        // 3 Arc Skill Buttons (S1, S2, Ultimate)
        for (int i = 0; i < 3; i++) {
            boolean isUlt = (i == 2);
            pFill.setColor(isUlt ? 0xFF581C87 : 0xFF1E3A8A);
            c.drawCircle(skCx[i], skCy[i], skR, pFill);
            pStroke.setColor(isUlt ? 0xFFFACC15 : 0xFF38BDF8);
            pStroke.setStrokeWidth(2.4f * dp);
            c.drawCircle(skCx[i], skCy[i], skR, pStroke);

            pText.setTextSize(16f * dp); pText.setColor(Color.WHITE);
            c.drawText(def.skills[i].icon, skCx[i], skCy[i] + 5f * dp, pText);

            // Skill Level Dots
            for (int d = 0; d < 4; d++) {
                pFill.setColor(d < p.skLvls[i] ? 0xFFFDE047 : 0xFF334155);
                c.drawCircle(skCx[i] + (d - 1.5f) * 6.5f * dp, skCy[i] + skR + 4f * dp, 2.4f * dp, pFill);
            }

            // Skill Cooldown Mask
            if (p.skCds[i] > 0.05f) {
                pFill.setColor(0xCC05080F);
                c.drawCircle(skCx[i], skCy[i], skR, pFill);
                pText.setTextSize(13f * dp); pText.setColor(0xFFFEF08A);
                c.drawText(String.valueOf((int) Math.ceil(p.skCds[i])), skCx[i], skCy[i] + 5f * dp, pText);
            }

            // Skill Upgrade '+' Button
            if (p.skillPts > 0 && p.skLvls[i] < 4) {
                float py = skCy[i] - skR - 4f * dp;
                pFill.setColor(0xFFFACC15);
                c.drawCircle(skCx[i], py, 10.5f * dp, pFill);
                pStroke.setColor(Color.WHITE); pStroke.setStrokeWidth(1.4f * dp);
                c.drawCircle(skCx[i], py, 10.5f * dp, pStroke);
                pText.setTextSize(13f * dp); pText.setColor(0xFF0F172A);
                c.drawText("+", skCx[i], py + 4.5f * dp, pText);
            }
        }
    }

    private void drawWarningsAndBanner(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (annTitle != null && System.currentTimeMillis() < annExpireMs) {
            tmpR.set(w * 0.5f - 170f * dp, 56f * dp, w * 0.5f + 170f * dp, 104f * dp);
            pFill.setColor(annBlue ? 0xE60369A1 : 0xE6991B1B);
            c.drawRoundRect(tmpR, 8f * dp, 8f * dp, pFill);
            pStroke.setColor(0xFFFDE047); pStroke.setStrokeWidth(2f * dp);
            c.drawRoundRect(tmpR, 8f * dp, 8f * dp, pStroke);
            pText.setTextSize(16f * dp); pText.setColor(0xFFFEF08A);
            c.drawText(annTitle, tmpR.centerX(), tmpR.top + 22f * dp, pText);
            if (annSub != null) {
                pText.setTextSize(10.5f * dp); pText.setColor(Color.WHITE);
                c.drawText(annSub, tmpR.centerX(), tmpR.top + 39f * dp, pText);
            }
        }

        if (world.playerTargetedByTurret) {
            tmpR.set(w * 0.5f - 132f * dp, 110f * dp, w * 0.5f + 132f * dp, 134f * dp);
            pFill.setColor(0xE0B91C1C); c.drawRoundRect(tmpR, 12f * dp, 12f * dp, pFill);
            pStroke.setColor(0xFFFCA5A5); pStroke.setStrokeWidth(1.5f * dp); c.drawRoundRect(tmpR, 12f * dp, 12f * dp, pStroke);
            pText.setTextSize(10.5f * dp); pText.setColor(Color.WHITE);
            c.drawText("AWAS: TURRET MENARGET ANDA!", tmpR.centerX(), tmpR.centerY() + 3.5f * dp, pText);
        }

        if (world.player != null && !world.player.alive && world.running) {
            tmpR.set(w * 0.5f - 105f * dp, h * 0.42f - 44f * dp, w * 0.5f + 105f * dp, h * 0.42f + 44f * dp);
            pFill.setColor(0xE60A0E18); c.drawRoundRect(tmpR, 14f * dp, 14f * dp, pFill);
            pStroke.setColor(0xFFEF4444); pStroke.setStrokeWidth(2f * dp); c.drawRoundRect(tmpR, 14f * dp, 14f * dp, pStroke);
            pText.setTextSize(13f * dp); pText.setColor(0xFFFCA5A5);
            c.drawText("Anda Telah Gugur!", tmpR.centerX(), tmpR.top + 24f * dp, pText);
            pText.setTextSize(26f * dp); pText.setColor(0xFFFDE047);
            c.drawText(String.valueOf((int) Math.ceil(world.player.respawnTimer)), tmpR.centerX(), tmpR.top + 58f * dp, pText);
            pText.setTextSize(10f * dp); pText.setColor(0xFF94A3B8);
            c.drawText("Hidup kembali di Base...", tmpR.centerX(), tmpR.top + 76f * dp, pText);
        }
    }

    private boolean hitCircle(float x, float y, float cx, float cy, float r) {
        return Math.hypot(x - cx, y - cy) <= r;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!world.running) return false;
        int act = ev.getActionMasked();
        int idx = ev.getActionIndex();
        int pid = ev.getPointerId(idx);

        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
            float x = ev.getX(idx), y = ev.getY(idx);

            // 0) Drag-to-Pan Minimap Camera (Just like Mobile Legends!)
            if (rMinimap.contains(x, y)) {
                mapPtr = pid;
                world.mapPanActive = true;
                updateMapPan(x, y);
                return true;
            }

            // 1) Top Bar & Pings & Shop
            if (rShopBtn.contains(x, y)) { actions.onOpenShop(); return true; }
            if (rQuickBuy.contains(x, y)) {
                GameDefs.EquipmentDef rec = world.getRecommendedQuickBuy();
                if (rec != null) world.buyEquipmentFor(world.player, rec);
                return true;
            }
            for (int i = 0; i < 5; i++) {
                if (rTopBtns[i].contains(x, y)) {
                    if (i == 0) sound.bgmOn = !sound.bgmOn;
                    else if (i == 1) sound.sfxOn = !sound.sfxOn;
                    else if (i == 2) world.powerSaveMode = !world.powerSaveMode;
                    else if (i == 3) world.zoomPreset = (world.zoomPreset + 1) % 3;
                    else if (i == 4) actions.onOpenHeroMenu();
                    return true;
                }
            }
            for (int i = 0; i < 3; i++) {
                if (rPingBtns[i].contains(x, y)) {
                    world.sendPing(i == 0 ? "attack" : (i == 1 ? "gather" : "retreat"));
                    return true;
                }
            }

            // 2) Utility Spells (Recall, Regen, Flicker)
            for (int i = 0; i < 3; i++) {
                if (hitCircle(x, y, utilCx[i], utilCy[i], utilR * 1.25f)) {
                    if (i == 0) world.triggerRecall();
                    else if (i == 1) world.triggerRegen();
                    else world.triggerFlicker();
                    return true;
                }
            }

            // 3) Skill '+' Upgrades
            if (world.player != null && world.player.skillPts > 0) {
                for (int i = 0; i < 3; i++) {
                    if (world.player.skLvls[i] < 4 && hitCircle(x, y, skCx[i], skCy[i] - skR - 4f * dp, 16f * dp)) {
                        world.upgradeSkill(i);
                        return true;
                    }
                }
            }

            // 4) Hold-to-Aim 3D Skills (S1 / S2 / Ultimate)
            for (int i = 0; i < 3; i++) {
                if (hitCircle(x, y, skCx[i], skCy[i], skR * 1.18f)) {
                    aimPtr = pid; aimStartX = x; aimStartY = y;
                    world.aimActive = true; world.aimSkillIdx = i; world.aimDragged = false;
                    if (world.player != null) world.aimRotY = world.player.rotY;
                    return true;
                }
            }

            // 5) Basic Attack, Focus Minion, Focus Turret (Holdable!)
            if (hitCircle(x, y, atkCx, atkCy, atkR * 1.18f)) {
                atkPtr = pid; world.atkHold = true; world.targetPriority = "auto";
                world.performBasicAttack(world.player, "auto");
                return true;
            }
            if (hitCircle(x, y, minCx, minCy, subAtkR * 1.25f)) {
                atkPtr = pid; world.atkHold = true; world.targetPriority = "minion";
                world.performBasicAttack(world.player, "minion");
                return true;
            }
            if (hitCircle(x, y, turCx, turCy, subAtkR * 1.25f)) {
                atkPtr = pid; world.atkHold = true; world.targetPriority = "turret";
                world.performBasicAttack(world.player, "turret");
                return true;
            }

            // 6) Virtual Analog Joystick (Generous left-half touch zone!)
            if (joyPtr == -1 && (hitCircle(x, y, joyCx, joyCy, joyR * 1.85f) || (x < getWidth() * 0.36f && y > getHeight() * 0.45f))) {
                joyPtr = pid;
                updateJoy(x, y);
                return true;
            }
        } else if (act == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < ev.getPointerCount(); i++) {
                int id = ev.getPointerId(i);
                float x = ev.getX(i), y = ev.getY(i);
                if (id == mapPtr) {
                    updateMapPan(x, y);
                } else if (id == joyPtr) {
                    updateJoy(x, y);
                } else if (id == aimPtr && world.aimActive) {
                    float dx = x - aimStartX, dy = y - aimStartY;
                    if (Math.hypot(dx, dy) > 14f * dp) {
                        world.aimDragged = true;
                        world.aimRotY = (float) Math.atan2(dx, dy);
                    }
                }
            }
            return true;
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_POINTER_UP || act == MotionEvent.ACTION_CANCEL) {
            if (pid == mapPtr || act == MotionEvent.ACTION_CANCEL) {
                mapPtr = -1; world.mapPanActive = false;
            }
            if (pid == joyPtr || act == MotionEvent.ACTION_CANCEL) {
                joyPtr = -1; world.joyX = 0; world.joyZ = 0; knobX = joyCx; knobY = joyCy;
            }
            if (pid == atkPtr || act == MotionEvent.ACTION_CANCEL) {
                atkPtr = -1; world.atkHold = false;
            }
            if (pid == aimPtr || act == MotionEvent.ACTION_CANCEL) {
                if (world.aimActive) {
                    int sk = world.aimSkillIdx;
                    Float rot = world.aimDragged ? world.aimRotY : null;
                    world.aimActive = false;
                    if (act != MotionEvent.ACTION_CANCEL) world.castSkill(world.player, sk, rot);
                }
                aimPtr = -1;
            }
            return true;
        }
        return true;
    }

    private void updateMapPan(float x, float y) {
        float fx = Math.max(0f, Math.min(1f, (x - rMinimap.left) / Math.max(1f, rMinimap.width())));
        float fz = Math.max(0f, Math.min(1f, (y - rMinimap.top) / Math.max(1f, rMinimap.height())));
        world.mapPanX = (fx * 2f - 1f) * GameDefs.MAP_HALF;
        world.mapPanZ = (fz * 2f - 1f) * GameDefs.MAP_HALF;
    }

    private void updateJoy(float x, float y) {
        float dx = (x - joyCx) / joyR, dy = (y - joyCy) / joyR;
        float len = (float) Math.hypot(dx, dy);
        if (len > 1f) { dx /= len; dy /= len; }
        world.joyX = dx;
        world.joyZ = dy;
        knobX = joyCx + dx * joyR * 0.72f;
        knobY = joyCy + dy * joyR * 0.72f;
    }
}
