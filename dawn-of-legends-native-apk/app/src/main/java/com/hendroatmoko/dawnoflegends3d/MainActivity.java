package com.hendroatmoko.dawnoflegends3d;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.hendroatmoko.dawnoflegends3d.core.ShopSystem;
import com.hendroatmoko.dawnoflegends3d.core.SpriteAtlas;
import com.hendroatmoko.dawnoflegends3d.data.GameDatabase;
import com.hendroatmoko.dawnoflegends3d.data.ItemData;

import java.util.List;

/**
 * Dawn of Legends 3D — 100% Native Android OpenGL ES 3D MOBA (v3.0.0, Zero WebView!)
 * Modular JSON Hero/Item Architecture + Sliced Spritesheets + Boots & Jungle/Roam Blessing Shop
 * Created by Hendro Atmoko
 */
public final class MainActivity extends Activity implements GameWorld.MatchListener, HudView.HudActions, LobbyUiManager.Callbacks {

    private GLSurfaceView glView;
    private HudView hudView;
    private SoundEngine sound;
    private PlayerProfile profile;
    private GameDatabase db;
    private SpriteAtlas atlas;
    private GameWorld world;
    private LobbyUiManager lobbyUi;

    private FrameLayout modalShop;
    private LinearLayout shopItemsContainer, equipSlotsRow, shopCatRow;
    private TextView shopGoldLabel, shopStatsStrip;
    private String activeShopCat = "all";
    private long lastBackMs = 0L;

    private static final String[][] SHOP_CATS = {
            {"all", "Semua (24)"},
            {"magic", "Magic"},
            {"attack", "Attack"},
            {"defense", "Defense"},
            {"movement", "Boots"},
            {"jungle", "Jungle"},
            {"roam", "Roam"}
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }

        profile = new PlayerProfile(this);
        sound = new SoundEngine(this);
        db = new GameDatabase(this);
        atlas = new SpriteAtlas(this, db);
        world = new GameWorld(sound, profile, db, this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#070B14"));

        // 1) Pure Native OpenGL ES 2.0 3D + Textured Sprite Surface
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        glView.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        hudView = new HudView(this, world, sound, atlas, this);
        glView.setRenderer(new MobaRenderer(world, atlas, () -> hudView.postInvalidate()));
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);

        root.addView(glView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(hudView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 2) Complete MLBB-style Home, Multi-Hero Gallery, Emblem, Toko, Profil, Reward, Lobby & Post-Match Analysis UI
        lobbyUi = new LobbyUiManager(this, world, db, atlas, profile, sound, this);
        lobbyUi.attachTo(root);

        // 3) Full 24-Item Shop Modal with Boots Upgrade & Jungle/Roam Blessing Tree
        modalShop = buildInMatchShopModal();
        modalShop.setVisibility(View.GONE);
        root.addView(modalShop, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        applyImmersiveFullscreen();
    }

    /* ==================== IN-MATCH EQUIPMENT, BOOTS & BLESSING SHOP MODAL ==================== */
    private FrameLayout buildInMatchShopModal() {
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(0xE6060B16);
        backdrop.setClickable(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(8), dp(12), dp(8));
        card.setBackground(roundBox(0xFF0E182D, 0xFFEAB308, 14, 2));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        clp.setMargins(dp(16), dp(10), dp(16), dp(10));
        backdrop.addView(card, clp);

        // Header Row
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("Toko Equipment, Boots & Blessing");
        title.setTextColor(0xFFFEF08A); title.setTextSize(14.5f); title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        shopGoldLabel = new TextView(this);
        shopGoldLabel.setTextColor(0xFFFEF08A); shopGoldLabel.setTextSize(13.5f); shopGoldLabel.setTypeface(null, Typeface.BOLD);
        shopGoldLabel.setPadding(0, 0, dp(10), 0);
        Button closeBtn = new Button(this);
        closeBtn.setText("Tutup"); closeBtn.setTextColor(Color.WHITE); closeBtn.setTextSize(11);
        closeBtn.setBackground(roundBox(0xFF1E293B, 0xFF94A3B8, 8, 1));
        closeBtn.setOnClickListener(v -> modalShop.setVisibility(View.GONE));
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(shopGoldLabel);
        head.addView(closeBtn, new LinearLayout.LayoutParams(dp(64), dp(30)));
        card.addView(head);

        // Equipped 6 Slots + 1 Blessing Slot + Real-Time Hero Stats Strip
        LinearLayout eqWrap = new LinearLayout(this);
        eqWrap.setGravity(Gravity.CENTER_VERTICAL);
        eqWrap.setPadding(0, dp(4), 0, dp(4));
        equipSlotsRow = new LinearLayout(this);
        equipSlotsRow.setGravity(Gravity.CENTER_VERTICAL);
        eqWrap.addView(equipSlotsRow);

        shopStatsStrip = new TextView(this);
        shopStatsStrip.setTextColor(0xFF7DD3FC);
        shopStatsStrip.setTextSize(9.5f);
        shopStatsStrip.setTypeface(null, Typeface.BOLD);
        shopStatsStrip.setPadding(dp(10), 0, 0, 0);
        eqWrap.addView(shopStatsStrip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(eqWrap);

        // Category Filter Tabs
        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        shopCatRow = new LinearLayout(this);
        shopCatRow.setPadding(0, dp(2), 0, dp(5));
        catScroll.addView(shopCatRow);
        card.addView(catScroll);

        // Scrollable 3-Column Item Grid
        ScrollView sv = new ScrollView(this);
        shopItemsContainer = new LinearLayout(this);
        shopItemsContainer.setOrientation(LinearLayout.VERTICAL);
        sv.addView(shopItemsContainer);
        card.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return backdrop;
    }

    private void refreshShopUi() {
        GameWorld.Hero p = world.player;
        if (p == null) return;
        shopGoldLabel.setText("🪙 " + (int) p.gold + "g");
        shopStatsStrip.setText("HP " + (int) p.maxHp + " · Phys " + (int) p.atk + " · Mag " + (int) p.mag
                + " · Arm " + (int) p.armor + " · MR " + (int) p.magicRes + " · Crit " + Math.round(p.crit * 100f) + "%");

        // 1) 6 Equipment Slots + 1 Dedicated Blessing Slot
        equipSlotsRow.removeAllViews();
        for (int i = 0; i < 6; i++) {
            FrameLayout slot = new FrameLayout(this);
            slot.setBackground(roundBox(0xFF070C16, 0x99EAB308, 7, 1));
            slot.setPadding(dp(2), dp(2), dp(2), dp(2));
            if (i < p.items.size()) {
                Bitmap ic = atlas.getItemIcon(p.items.get(i));
                if (ic != null) {
                    ImageView iv = new ImageView(this);
                    iv.setImageBitmap(ic);
                    slot.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                }
            } else {
                TextView dot = new TextView(this);
                dot.setText(String.valueOf(i + 1));
                dot.setTextColor(0xFF475569); dot.setTextSize(10); dot.setGravity(Gravity.CENTER);
                slot.addView(dot);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            equipSlotsRow.addView(slot, lp);
        }

        // 7th Blessing Badge Slot
        FrameLayout bSlot = new FrameLayout(this);
        bSlot.setBackground(roundBox(0xFF1A0F2E, 0xFFC084FC, 7, 1));
        bSlot.setPadding(dp(2), dp(2), dp(2), dp(2));
        if (p.blessingId != null && !p.blessingId.isEmpty()) {
            Bitmap bic = atlas.getItemIcon(p.blessingId);
            if (bic != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(bic);
                bSlot.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        } else {
            TextView bt = new TextView(this);
            bt.setText("BLS");
            bt.setTextColor(0xFFC084FC); bt.setTextSize(8.5f); bt.setTypeface(null, Typeface.BOLD); bt.setGravity(Gravity.CENTER);
            bSlot.addView(bt);
        }
        LinearLayout.LayoutParams blp0 = new LinearLayout.LayoutParams(dp(34), dp(34));
        blp0.setMargins(dp(6), 0, dp(2), 0);
        equipSlotsRow.addView(bSlot, blp0);

        // 2) Category Filter Pills
        shopCatRow.removeAllViews();
        for (String[] pair : SHOP_CATS) {
            boolean actv = pair[0].equals(activeShopCat);
            Button b = new Button(this);
            b.setText(pair[1]);
            b.setTextColor(actv ? 0xFF0F172A : 0xFFE2E8F0);
            b.setTextSize(10f); b.setTypeface(null, Typeface.BOLD);
            b.setPadding(dp(8), 0, dp(8), 0);
            b.setBackground(roundBox(actv ? 0xFFFACC15 : 0xFF15223C, actv ? 0xFFFFFFFF : 0x6638BDF8, 8, 1));
            b.setOnClickListener(v -> { activeShopCat = pair[0]; refreshShopUi(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28));
            lp.rightMargin = dp(6);
            shopCatRow.addView(b, lp);
        }

        // 3) Filtered Item Grid with Real Sliced 64x64 Icons & Unique Passive Details
        List<ItemData> list = db.getItemsByCategory(activeShopCat);
        shopItemsContainer.removeAllViews();
        LinearLayout row = null;
        for (int i = 0; i < list.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                shopItemsContainer.addView(row);
            }
            ItemData it = list.get(i);
            String reason = ShopSystem.getCannotBuyReason(p, it, db);
            boolean canBuy = (reason == null);
            boolean owned = "TERPASANG".equals(reason);
            int effPrice = ShopSystem.getEffectivePrice(p, it, db);
            boolean isBootUpgrade = it.isUpgradedBoot && p.hasItem("boots") && !owned;

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(7), dp(6), dp(7), dp(6));
            int border = owned ? 0xFF4ADE80 : (it.isBlessing ? 0xFFC084FC : (canBuy ? 0xAA38BDF8 : 0x4494A3B8));
            box.setBackground(roundBox(0xFF10182B, border, 9, owned ? 2 : 1));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            blp.setMargins(dp(3), dp(3), dp(3), dp(3));

            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            ImageView iconIv = new ImageView(this);
            Bitmap ic = atlas.getItemIcon(it.id);
            if (ic != null) iconIv.setImageBitmap(ic);
            top.addView(iconIv, new LinearLayout.LayoutParams(dp(38), dp(38)));

            LinearLayout meta = new LinearLayout(this);
            meta.setOrientation(LinearLayout.VERTICAL);
            meta.setPadding(dp(7), 0, 0, 0);
            TextView nm = new TextView(this);
            nm.setText(it.name); nm.setTextColor(0xFFFEF08A); nm.setTextSize(11f); nm.setTypeface(null, Typeface.BOLD);
            TextView st = new TextView(this);
            st.setText(it.stat); st.setTextColor(0xFF7DD3FC); st.setTextSize(9f);
            meta.addView(nm); meta.addView(st);
            top.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            box.addView(top);

            if (it.passiveDesc != null && !it.passiveDesc.isEmpty()) {
                TextView pv = new TextView(this);
                pv.setText(it.passiveDesc);
                pv.setTextColor(it.isBlessing ? 0xFFE9D5FF : 0xFFCBD5E1);
                pv.setTextSize(8.5f);
                pv.setPadding(0, dp(3), 0, dp(2));
                box.addView(pv);
            }

            Button buy = new Button(this);
            String btnText;
            if (owned) btnText = "TERPASANG ✓";
            else if (canBuy) btnText = (isBootUpgrade ? "Upgrade " : "Beli ") + effPrice + "g";
            else btnText = reason + " (" + effPrice + "g)";
            buy.setText(btnText);
            buy.setTextColor(Color.WHITE); buy.setTextSize(9.5f); buy.setTypeface(null, Typeface.BOLD);
            buy.setEnabled(canBuy);
            buy.setAlpha(canBuy ? 1f : (owned ? 0.85f : 0.48f));
            buy.setBackground(owned ? roundBox(0xFF15803D, 0xFF4ADE80, 8, 1) : gradBtn(0xFFB45309, 0xFF78350F, 0xFFFDE047));
            buy.setOnClickListener(v -> world.buyItemFor(p, it));
            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28));
            btnLp.topMargin = dp(3);
            box.addView(buy, btnLp);
            row.addView(box, blp);
        }
        if (row != null && list.size() % 3 != 0) {
            int rem = 3 - (list.size() % 3);
            for (int k = 0; k < rem; k++) {
                LinearLayout.LayoutParams pad = new LinearLayout.LayoutParams(0, 1, 1f);
                pad.setMargins(dp(3), 0, dp(3), 0);
                row.addView(new View(this), pad);
            }
        }
    }

    /* ==================== CALLBACKS ==================== */
    @Override
    public void onStartMatch(String heroId) {
        modalShop.setVisibility(View.GONE);
        world.startMatch(heroId);
    }

    @Override
    public void onAnnounce(String title, String sub, boolean isBlue) {
        runOnUiThread(() -> hudView.showBanner(title, sub, isBlue));
    }

    @Override
    public void onMatchEnd(boolean isVictory) {
        runOnUiThread(() -> {
            modalShop.setVisibility(View.GONE);
            lobbyUi.showPostMatchAnalysis(isVictory);
        });
    }

    @Override
    public void onShopChanged() {
        runOnUiThread(this::refreshShopUi);
    }

    @Override
    public void onOpenShop() {
        runOnUiThread(() -> { refreshShopUi(); modalShop.setVisibility(View.VISIBLE); });
    }

    @Override
    public void onOpenHeroMenu() {
        runOnUiThread(() -> lobbyUi.showHome());
    }

    /* ==================== HELPERS & LIFECYCLE ==================== */
    private GradientDrawable roundBox(int fill, int stroke, int radDp, int swDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill); d.setCornerRadius(dp(radDp)); d.setStroke(dp(swDp), stroke);
        return d;
    }

    private GradientDrawable gradBtn(int c1, int c2, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{c1, c2});
        d.setCornerRadius(dp(9)); d.setStroke(dp(1), stroke);
        return d;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void applyImmersiveFullscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController ctrl = getWindow().getInsetsController();
            if (ctrl != null) {
                ctrl.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                ctrl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            @SuppressWarnings("deprecation")
            int flags = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyImmersiveFullscreen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersiveFullscreen();
        if (glView != null) glView.onResume();
    }

    @Override
    protected void onPause() {
        if (glView != null) glView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (sound != null) sound.release();
        super.onDestroy();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (modalShop.getVisibility() == View.VISIBLE) { modalShop.setVisibility(View.GONE); return; }
        if (lobbyUi != null && lobbyUi.handleBack()) return;
        if (world.running) {
            long now = System.currentTimeMillis();
            if (now - lastBackMs < 2000L) lobbyUi.showHome();
            else {
                lastBackMs = now;
                Toast.makeText(this, "Tekan Back sekali lagi untuk kembali ke Home", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackMs < 2000L) super.onBackPressed();
        else {
            lastBackMs = now;
            Toast.makeText(this, "Tekan Back sekali lagi untuk keluar dari Dawn of Legends 3D", Toast.LENGTH_SHORT).show();
        }
    }
}
