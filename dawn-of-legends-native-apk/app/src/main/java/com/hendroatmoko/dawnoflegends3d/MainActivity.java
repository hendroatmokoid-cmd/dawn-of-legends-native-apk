package com.hendroatmoko.dawnoflegends3d;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Dawn of Legends 3D — 100% Native Android OpenGL ES 3D MOBA (Zero WebView!)
 * Created by Hendro Atmoko
 */
public final class MainActivity extends Activity implements GameWorld.MatchListener, HudView.HudActions {

    private GLSurfaceView glView;
    private HudView hudView;
    private SoundEngine sound;
    private GameWorld world;

    private FrameLayout modalHero, modalShop, modalResult;
    private LinearLayout heroCardRow, shopItemsContainer, equipSlotsRow;
    private TextView shopGoldLabel, resTitle, resMvp, resSub, resKda, resTurrets, resGold;
    private final Map<String, Bitmap> heroBitmaps = new HashMap<>();
    private long lastBackMs = 0L;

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

        sound = new SoundEngine(this);
        world = new GameWorld(sound, this);
        loadHeroBitmaps();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#070B14"));

        // 1) Pure Native OpenGL ES 2.0 3D Surface
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        glView.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        hudView = new HudView(this, world, sound, this);
        glView.setRenderer(new MobaRenderer(world, () -> hudView.postInvalidate()));
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);

        root.addView(glView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(hudView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 2) Native Modals: Hero Select, Equipment Shop, Victory/Defeat
        modalHero = buildHeroSelectModal();
        modalShop = buildShopModal();
        modalResult = buildResultModal();
        modalShop.setVisibility(View.GONE);
        modalResult.setVisibility(View.GONE);

        root.addView(modalHero, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(modalShop, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(modalResult, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        applyImmersiveFullscreen();
        refreshHeroCards();
    }

    private void loadHeroBitmaps() {
        for (String id : GameDefs.HERO_IDS) {
            try (InputStream is = getAssets().open("portraits/" + id + ".jpg")) {
                Bitmap raw = BitmapFactory.decodeStream(is);
                if (raw != null) {
                    int crop = Math.min(raw.getWidth(), (int) (raw.getHeight() * 0.70f));
                    Bitmap sq = Bitmap.createBitmap(raw, (raw.getWidth() - crop) / 2, (int) (raw.getHeight() * 0.03f), crop, crop);
                    heroBitmaps.put(id, Bitmap.createScaledBitmap(sq, 220, 220, true));
                    raw.recycle();
                }
            } catch (Exception ignored) {
            }
        }
    }

    /* ==================== HERO SELECT MODAL ==================== */
    private FrameLayout buildHeroSelectModal() {
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(0xE8060B16);
        backdrop.setClickable(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        card.setBackground(roundBox(0xFF0E182D, 0xFFEAB308, 14, 2));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        clp.setMargins(dp(18), dp(12), dp(18), dp(12));
        backdrop.addView(card, clp);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("DAWN OF LEGENDS 3D — Pilih Hero");
        title.setTextColor(0xFFFEF08A); title.setTextSize(17); title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        TextView credit = new TextView(this);
        credit.setText("by Hendro Atmoko  ·  Native 3D Engine");
        credit.setTextColor(0xFF7DD3FC); credit.setTextSize(11); credit.setTypeface(null, Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(credit);
        card.addView(head);

        ScrollView sv = new ScrollView(this);
        heroCardRow = new LinearLayout(this);
        heroCardRow.setOrientation(LinearLayout.HORIZONTAL);
        heroCardRow.setPadding(0, dp(8), 0, dp(8));
        sv.addView(heroCardRow);
        card.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button playBtn = new Button(this);
        playBtn.setText("MASUK KE LAND OF DAWN");
        playBtn.setTextColor(Color.WHITE);
        playBtn.setTextSize(15);
        playBtn.setTypeface(Typeface.SERIF, Typeface.BOLD);
        playBtn.setBackground(gradBtn(0xFF0284C7, 0xFF1E3A8A, 0xFFFEF08A));
        playBtn.setOnClickListener(v -> {
            modalHero.setVisibility(View.GONE);
            modalResult.setVisibility(View.GONE);
            world.startMatch(world.selectedHeroId);
        });
        card.addView(playBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        return backdrop;
    }

    private void refreshHeroCards() {
        heroCardRow.removeAllViews();
        for (String id : GameDefs.HERO_IDS) {
            GameDefs.HeroDef h = GameDefs.HEROES.get(id);
            boolean sel = id.equals(world.selectedHeroId);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(7), dp(7), dp(7), dp(7));
            item.setBackground(roundBox(sel ? 0xFF1F345C : 0xFF111B30, sel ? 0xFFFEF08A : 0x6694A3B8, 10, sel ? 2 : 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Bitmap bm = heroBitmaps.get(id);
            if (bm != null) iv.setImageBitmap(bm);
            item.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(84)));

            TextView nm = new TextView(this);
            nm.setText(h.name + "  [" + h.role + "]");
            nm.setTextColor(0xFFFEF08A); nm.setTextSize(12); nm.setTypeface(Typeface.SERIF, Typeface.BOLD);
            nm.setPadding(0, dp(5), 0, dp(2));
            item.addView(nm);

            TextView sk = new TextView(this);
            sk.setText("S1: " + h.skills[0].name + "\nS2: " + h.skills[1].name + "\nUlt: " + h.skills[2].name);
            sk.setTextColor(0xFFCBD5E1); sk.setTextSize(9.5f);
            item.addView(sk);

            item.setOnClickListener(v -> { world.selectedHeroId = id; refreshHeroCards(); });
            heroCardRow.addView(item, lp);
        }
    }

    /* ==================== EQUIPMENT SHOP MODAL ==================== */
    private FrameLayout buildShopModal() {
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(0xE0060B16);
        backdrop.setClickable(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        card.setBackground(roundBox(0xFF0E182D, 0xFFEAB308, 14, 2));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        clp.setMargins(dp(22), dp(14), dp(22), dp(14));
        backdrop.addView(card, clp);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("Toko Equipment Build (Maks 6 Slot)");
        title.setTextColor(0xFFFEF08A); title.setTextSize(15); title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        shopGoldLabel = new TextView(this);
        shopGoldLabel.setTextColor(0xFFFEF08A); shopGoldLabel.setTextSize(14); shopGoldLabel.setTypeface(null, Typeface.BOLD);
        shopGoldLabel.setPadding(0, 0, dp(12), 0);
        Button closeBtn = new Button(this);
        closeBtn.setText("Tutup"); closeBtn.setTextColor(Color.WHITE); closeBtn.setTextSize(11);
        closeBtn.setBackground(roundBox(0xFF1E293B, 0xFF94A3B8, 8, 1));
        closeBtn.setOnClickListener(v -> modalShop.setVisibility(View.GONE));
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(shopGoldLabel);
        head.addView(closeBtn, new LinearLayout.LayoutParams(dp(64), dp(32)));
        card.addView(head);

        equipSlotsRow = new LinearLayout(this);
        equipSlotsRow.setGravity(Gravity.CENTER);
        equipSlotsRow.setPadding(0, dp(6), 0, dp(8));
        card.addView(equipSlotsRow);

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
        shopGoldLabel.setText("Emas: " + (int) p.gold + "g");
        equipSlotsRow.removeAllViews();
        for (int i = 0; i < 6; i++) {
            TextView sl = new TextView(this);
            sl.setGravity(Gravity.CENTER);
            sl.setTextSize(16);
            sl.setTextColor(Color.WHITE);
            sl.setBackground(roundBox(0xFF070C16, 0x99EAB308, 8, 1));
            String txt = "·";
            if (i < p.items.size()) {
                String iid = p.items.get(i);
                for (GameDefs.EquipmentDef e : GameDefs.EQUIPMENT) if (e.id.equals(iid)) { txt = e.icon; break; }
            }
            sl.setText(txt);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(38), dp(38));
            lp.setMargins(dp(4), 0, dp(4), 0);
            equipSlotsRow.addView(sl, lp);
        }

        shopItemsContainer.removeAllViews();
        LinearLayout row = null;
        for (int i = 0; i < GameDefs.EQUIPMENT.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                shopItemsContainer.addView(row);
            }
            GameDefs.EquipmentDef it = GameDefs.EQUIPMENT[i];
            boolean owned = p.items.contains(it.id);
            boolean canBuy = !owned && p.items.size() < 6 && p.gold >= it.cost;

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(8), dp(6), dp(8), dp(6));
            box.setBackground(roundBox(0xFF10182B, owned ? 0xFF4ADE80 : 0x5594A3B8, 9, 1));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            blp.setMargins(dp(4), dp(4), dp(4), dp(4));

            TextView nm = new TextView(this);
            nm.setText(it.icon + " " + it.name); nm.setTextColor(0xFFFEF08A); nm.setTextSize(11.5f); nm.setTypeface(null, Typeface.BOLD);
            TextView st = new TextView(this);
            st.setText(it.stat); st.setTextColor(0xFF7DD3FC); st.setTextSize(9.5f);
            Button buy = new Button(this);
            buy.setText(owned ? "TERPASANG" : ("Beli " + it.cost + "g"));
            buy.setTextColor(Color.WHITE); buy.setTextSize(10.5f); buy.setTypeface(null, Typeface.BOLD);
            buy.setEnabled(canBuy);
            buy.setAlpha(canBuy ? 1f : 0.45f);
            buy.setBackground(gradBtn(0xFFB45309, 0xFF78350F, 0xFFFDE047));
            buy.setOnClickListener(v -> world.buyEquipmentFor(p, it));
            box.addView(nm); box.addView(st);
            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(30));
            btnLp.topMargin = dp(4);
            box.addView(buy, btnLp);
            row.addView(box, blp);
        }
    }

    /* ==================== VICTORY / DEFEAT MODAL ==================== */
    private FrameLayout buildResultModal() {
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(0xEA060B16);
        backdrop.setClickable(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(20), dp(16), dp(20), dp(16));
        card.setBackground(roundBox(0xFF121F3B, 0xFFFEF08A, 16, 2));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(420), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        backdrop.addView(card, clp);

        resTitle = new TextView(this);
        resTitle.setTextSize(30); resTitle.setTypeface(Typeface.SERIF, Typeface.BOLD);
        resMvp = new TextView(this);
        resMvp.setText("MVP PERTANDINGAN"); resMvp.setTextColor(0xFF0F172A); resMvp.setTextSize(11); resMvp.setTypeface(null, Typeface.BOLD);
        resMvp.setBackground(roundBox(0xFFFACC15, 0xFFFEF08A, 12, 1));
        resMvp.setPadding(dp(12), dp(3), dp(12), dp(3));
        resSub = new TextView(this);
        resSub.setTextColor(0xFFCBD5E1); resSub.setTextSize(12); resSub.setGravity(Gravity.CENTER);
        resSub.setPadding(0, dp(8), 0, dp(10));

        LinearLayout stats = new LinearLayout(this);
        resKda = makeStatBox(stats, "K / D / A");
        resTurrets = makeStatBox(stats, "Turret Hancur");
        resGold = makeStatBox(stats, "Total Emas");

        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(12), 0, 0);
        Button rematch = new Button(this);
        rematch.setText("MAIN LAGI"); rematch.setTextColor(Color.WHITE); rematch.setTypeface(Typeface.SERIF, Typeface.BOLD);
        rematch.setBackground(gradBtn(0xFF0284C7, 0xFF1E3A8A, 0xFFFEF08A));
        rematch.setOnClickListener(v -> { modalResult.setVisibility(View.GONE); world.startMatch(world.selectedHeroId); });

        Button chHero = new Button(this);
        chHero.setText("GANTI HERO"); chHero.setTextColor(Color.WHITE); chHero.setTypeface(null, Typeface.BOLD);
        chHero.setBackground(roundBox(0xFF1E293B, 0xFFEAB308, 10, 1));
        chHero.setOnClickListener(v -> { modalResult.setVisibility(View.GONE); refreshHeroCards(); modalHero.setVisibility(View.VISIBLE); });

        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, dp(40), 1.3f); b1.rightMargin = dp(8);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        btns.addView(rematch, b1); btns.addView(chHero, b2);

        card.addView(resTitle); card.addView(resMvp); card.addView(resSub);
        card.addView(stats, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(btns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return backdrop;
    }

    private TextView makeStatBox(LinearLayout parent, String label) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER);
        box.setPadding(dp(6), dp(6), dp(6), dp(6));
        box.setBackground(roundBox(0xFF070C16, 0x66EAB308, 9, 1));
        TextView lb = new TextView(this); lb.setText(label); lb.setTextColor(0xFF94A3B8); lb.setTextSize(9.5f);
        TextView val = new TextView(this); val.setTextColor(0xFFFEF08A); val.setTextSize(17); val.setTypeface(Typeface.SERIF, Typeface.BOLD);
        box.addView(lb); box.addView(val);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(4), 0, dp(4), 0);
        parent.addView(box, lp);
        return val;
    }

    /* ==================== CALLBACKS ==================== */
    @Override
    public void onAnnounce(String title, String sub, boolean isBlue) {
        runOnUiThread(() -> hudView.showBanner(title, sub, isBlue));
    }

    @Override
    public void onMatchEnd(boolean isVictory) {
        runOnUiThread(() -> {
            resTitle.setText(isVictory ? "VICTORY!" : "DEFEAT");
            resTitle.setTextColor(isVictory ? 0xFFFEF08A : 0xFFF87171);
            resMvp.setVisibility(isVictory ? View.VISIBLE : View.GONE);
            resSub.setText(isVictory ? "Base Crystal Merah hancur! Tim Biru menguasai Land of Dawn!"
                    : "Base Crystal Biru runtuh. Susun build baru & balas kekalahan!");
            if (world.player != null) {
                resKda.setText(world.player.kills + " / " + world.player.deaths + " / " + world.player.assists);
            }
            resTurrets.setText(String.valueOf(world.turretsDestroyed));
            resGold.setText(String.valueOf((int) world.totalGoldEarned));
            modalShop.setVisibility(View.GONE);
            modalResult.setVisibility(View.VISIBLE);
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
        runOnUiThread(() -> { refreshHeroCards(); modalHero.setVisibility(View.VISIBLE); });
    }

    /* ==================== HELPERS & LIFECYCLE ==================== */
    private GradientDrawable roundBox(int fill, int stroke, int radDp, int swDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill); d.setCornerRadius(dp(radDp)); d.setStroke(dp(swDp), stroke);
        return d;
    }

    private GradientDrawable gradBtn(int c1, int c2, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{c1, c2});
        d.setCornerRadius(dp(10)); d.setStroke(dp(2), stroke);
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
        if (world.running && modalHero.getVisibility() == View.VISIBLE) { modalHero.setVisibility(View.GONE); return; }
        long now = System.currentTimeMillis();
        if (now - lastBackMs < 2000L) super.onBackPressed();
        else {
            lastBackMs = now;
            Toast.makeText(this, "Tekan Back sekali lagi untuk keluar dari Dawn of Legends 3D", Toast.LENGTH_SHORT).show();
        }
    }
}
