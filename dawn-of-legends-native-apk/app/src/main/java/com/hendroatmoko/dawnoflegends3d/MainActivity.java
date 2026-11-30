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
public final class MainActivity extends Activity implements GameWorld.MatchListener, HudView.HudActions, LobbyUiManager.Callbacks {

    private GLSurfaceView glView;
    private HudView hudView;
    private SoundEngine sound;
    private PlayerProfile profile;
    private GameWorld world;
    private LobbyUiManager lobbyUi;

    private FrameLayout modalShop;
    private LinearLayout shopItemsContainer, equipSlotsRow;
    private TextView shopGoldLabel;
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

        profile = new PlayerProfile(this);
        sound = new SoundEngine(this);
        world = new GameWorld(sound, profile, this);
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

        // 2) Complete MLBB-style Home, Hero, Emblem, Toko, Profil, Reward, Lobby & Post-Match Analysis UI
        lobbyUi = new LobbyUiManager(this, world, profile, sound, heroBitmaps, this);
        lobbyUi.attachTo(root);

        // 3) In-Match Equipment Shop Modal
        modalShop = buildInMatchShopModal();
        modalShop.setVisibility(View.GONE);
        root.addView(modalShop, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        applyImmersiveFullscreen();
    }

    private void loadHeroBitmaps() {
        for (String id : GameDefs.HERO_IDS) {
            try (InputStream is = getAssets().open("portraits/" + id + ".jpg")) {
                Bitmap raw = BitmapFactory.decodeStream(is);
                if (raw != null) {
                    int crop = Math.min(raw.getWidth(), (int) (raw.getHeight() * 0.70f));
                    Bitmap sq = Bitmap.createBitmap(raw, (raw.getWidth() - crop) / 2, (int) (raw.getHeight() * 0.03f), crop, crop);
                    heroBitmaps.put(id, Bitmap.createScaledBitmap(sq, 240, 240, true));
                    raw.recycle();
                }
            } catch (Exception ignored) {
            }
        }
    }

    /* ==================== IN-MATCH EQUIPMENT SHOP MODAL ==================== */
    private FrameLayout buildInMatchShopModal() {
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
