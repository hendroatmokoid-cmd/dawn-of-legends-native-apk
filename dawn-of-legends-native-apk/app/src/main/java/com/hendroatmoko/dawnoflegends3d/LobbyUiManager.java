package com.hendroatmoko.dawnoflegends3d;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.hendroatmoko.dawnoflegends3d.core.SpriteAtlas;
import com.hendroatmoko.dawnoflegends3d.data.GameDatabase;
import com.hendroatmoko.dawnoflegends3d.data.HeroData;

import java.util.ArrayList;
import java.util.List;

/**
 * Complete Mobile Legends-Inspired Native UI Suite (v3.0.0):
 * - Modular Multi-Hero Gallery & Detail (supports 6 to 20+ heroes dynamically from heroes.json)
 * - Classic Lobby Hero Select Roster with Role & Base Stats Preview
 * - Home (with Live Animated Hero Showcase behind), Persiapan (Emblem & 3 Talents),
 *   Toko Skin, Profil, Reward Missions & Animated Post-Match 3v3 Analysis with Real Sliced Item Icons!
 */
public final class LobbyUiManager {

    public interface Callbacks {
        void onStartMatch(String heroId);
    }

    private final Activity act;
    private final GameWorld world;
    private final GameDatabase db;
    private final SpriteAtlas atlas;
    private final PlayerProfile profile;
    private final SoundEngine sound;
    private final Callbacks cb;

    public final FrameLayout homeScreen;
    public final FrameLayout subScreenOverlay;
    public final FrameLayout lobbyScreen;
    public final FrameLayout resultScreen;

    private TextView homeProfName, homeProfRank, homeBp, homeDia, homeDust, homeRewardBadge, homeFeatHero;
    private ImageView homeAvatarIv;

    private TextView subTitleTv, subCurTv;
    private LinearLayout subBody;
    private String activeHeroFilter = "Semua";
    private String detailHeroId = null;

    private LinearLayout lobbyHeroGrid;
    private TextView lobbyEmblemHint, lobbySelectedInfo;

    private LinearLayout resultCard, analysisContent;
    private TextView resBannerTitle, resScoreTv, resRewardStrip;
    private Button tabScoreBtn, tabDamageBtn;
    private boolean showDamageTab = false;

    public LobbyUiManager(Activity act, GameWorld world, GameDatabase db, SpriteAtlas atlas,
                          PlayerProfile profile, SoundEngine sound, Callbacks cb) {
        this.act = act;
        this.world = world;
        this.db = db;
        this.atlas = atlas;
        this.profile = profile;
        this.sound = sound;
        this.cb = cb;

        homeScreen = buildHomeScreen();
        subScreenOverlay = buildSubScreenOverlay();
        lobbyScreen = buildLobbyScreen();
        resultScreen = buildResultAnalysisScreen();

        subScreenOverlay.setVisibility(View.GONE);
        lobbyScreen.setVisibility(View.GONE);
        resultScreen.setVisibility(View.GONE);
        refreshHomeUi();
    }

    public void attachTo(FrameLayout root) {
        FrameLayout.LayoutParams full = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        root.addView(homeScreen, full);
        root.addView(subScreenOverlay, full);
        root.addView(lobbyScreen, full);
        root.addView(resultScreen, full);
    }

    public boolean handleBack() {
        if (subScreenOverlay.getVisibility() == View.VISIBLE) {
            if (detailHeroId != null) { detailHeroId = null; openHeroScreen(); return true; }
            subScreenOverlay.setVisibility(View.GONE);
            refreshHomeUi();
            return true;
        }
        if (lobbyScreen.getVisibility() == View.VISIBLE) {
            lobbyScreen.setVisibility(View.GONE);
            homeScreen.setVisibility(View.VISIBLE);
            refreshHomeUi();
            return true;
        }
        return false;
    }

    public void showHome() {
        world.running = false;
        world.ended = false;
        resultScreen.setVisibility(View.GONE);
        lobbyScreen.setVisibility(View.GONE);
        subScreenOverlay.setVisibility(View.GONE);
        homeScreen.setVisibility(View.VISIBLE);
        refreshHomeUi();
    }

    public void showLobby() {
        world.running = false;
        world.ended = false;
        resultScreen.setVisibility(View.GONE);
        homeScreen.setVisibility(View.GONE);
        subScreenOverlay.setVisibility(View.GONE);
        lobbyScreen.setVisibility(View.VISIBLE);
        refreshLobbyCards();
    }

    /* ==================== 1. HOME SCREEN (MLBB STYLE) ==================== */
    private FrameLayout buildHomeScreen() {
        FrameLayout f = new FrameLayout(act);
        f.setBackgroundColor(0x00000000);

        LinearLayout topBar = new LinearLayout(act);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(14), dp(10), dp(14), dp(6));

        LinearLayout profCard = new LinearLayout(act);
        profCard.setGravity(Gravity.CENTER_VERTICAL);
        profCard.setPadding(dp(6), dp(5), dp(14), dp(5));
        profCard.setBackground(roundBox(0xCC0D182E, 0xFFEAB308, 12, 1));
        homeAvatarIv = new ImageView(act);
        homeAvatarIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        profCard.addView(homeAvatarIv, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout pTxt = new LinearLayout(act);
        pTxt.setOrientation(LinearLayout.VERTICAL);
        pTxt.setPadding(dp(8), 0, 0, 0);
        homeProfName = mkText("", 13, 0xFFFEF08A, true);
        homeProfRank = mkText("", 10, 0xFF7DD3FC, true);
        pTxt.addView(homeProfName);
        pTxt.addView(homeProfRank);
        profCard.addView(pTxt);
        profCard.setOnClickListener(v -> openProfileScreen());

        topBar.addView(profCard);
        topBar.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));

        LinearLayout curRow = new LinearLayout(act);
        curRow.setGravity(Gravity.CENTER_VERTICAL);
        homeDust = addCurrencyPill(curRow, 0xFFC084FC);
        homeBp = addCurrencyPill(curRow, 0xFFFDE047);
        homeDia = addCurrencyPill(curRow, 0xFF38BDF8);
        topBar.addView(curRow);

        f.addView(topBar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        // Left Sidebar Icons (Toko & Reward/Event)
        LinearLayout leftSide = new LinearLayout(act);
        leftSide.setOrientation(LinearLayout.VERTICAL);
        leftSide.setPadding(dp(14), dp(68), 0, 0);

        Button btnToko = mkSideBtn("🛒\nToko", 0xFF38BDF8);
        btnToko.setOnClickListener(v -> openShopScreen());
        leftSide.addView(btnToko, marginLp(dp(62), dp(52), 0, 0, 0, dp(8)));

        FrameLayout rewWrap = new FrameLayout(act);
        Button btnRew = mkSideBtn("🎁\nReward", 0xFFFACC15);
        btnRew.setOnClickListener(v -> openRewardScreen());
        rewWrap.addView(btnRew, new FrameLayout.LayoutParams(dp(62), dp(52)));
        homeRewardBadge = mkText("1", 9.5f, Color.WHITE, true);
        homeRewardBadge.setGravity(Gravity.CENTER);
        homeRewardBadge.setBackground(roundBox(0xFFEF4444, Color.WHITE, 10, 1));
        rewWrap.addView(homeRewardBadge, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP | Gravity.END));
        leftSide.addView(rewWrap, new LinearLayout.LayoutParams(dp(66), dp(56)));

        f.addView(leftSide, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START | Gravity.TOP));

        // Right Floating Featured Hero / Quick-Switch Panel (cycles all 6+ heroes!)
        LinearLayout rightPanel = new LinearLayout(act);
        rightPanel.setOrientation(LinearLayout.VERTICAL);
        rightPanel.setPadding(dp(10), dp(10), dp(10), dp(10));
        rightPanel.setBackground(roundBox(0xBF0B1426, 0x9938BDF8, 12, 1));
        TextView rHead = mkText("HERO AKTIF (" + db.heroIds.size() + " ROLE)", 9.5f, 0xFF7DD3FC, true);
        homeFeatHero = mkText("Valen · Fighter", 13, 0xFFFEF08A, true);
        TextView rSub = mkText("by Hendro Atmoko · v3.0", 9.5f, 0xFF94A3B8, false);
        Button swBtn = new Button(act);
        swBtn.setText("Ganti Hero Showcase");
        swBtn.setTextColor(Color.WHITE); swBtn.setTextSize(10); swBtn.setTypeface(null, Typeface.BOLD);
        swBtn.setBackground(roundBox(0xFF1D4ED8, 0xFF7DD3FC, 8, 1));
        swBtn.setOnClickListener(v -> {
            if (!db.heroIds.isEmpty()) {
                int cur = db.heroIds.indexOf(world.selectedHeroId);
                world.selectedHeroId = db.heroIds.get((cur + 1) % db.heroIds.size());
                refreshHomeUi();
            }
        });
        rightPanel.addView(rHead); rightPanel.addView(homeFeatHero); rightPanel.addView(rSub);
        rightPanel.addView(swBtn, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, dp(30), 0, dp(8), 0, 0));
        FrameLayout.LayoutParams rpLp = new FrameLayout.LayoutParams(dp(166), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END | Gravity.CENTER_VERTICAL);
        rpLp.rightMargin = dp(14);
        f.addView(rightPanel, rpLp);

        // Bottom Navigation Bar + Big Gold CLASSIC CTA
        LinearLayout botBar = new LinearLayout(act);
        botBar.setGravity(Gravity.CENTER_VERTICAL);
        botBar.setPadding(dp(14), dp(6), dp(14), dp(8));
        botBar.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xF2081020, 0xAA0D1B36}));

        addBottomNavTab(botBar, "⚡ Persiapan", () -> openEmblemScreen());
        addBottomNavTab(botBar, "🛡 Hero (" + db.heroIds.size() + ")", () -> { detailHeroId = null; openHeroScreen(); });
        addBottomNavTab(botBar, "🏆 Profil", () -> openProfileScreen());
        addBottomNavTab(botBar, "🎁 Reward", () -> openRewardScreen());
        botBar.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));

        Button classicBtn = new Button(act);
        classicBtn.setText("⚔  CLASSIC");
        classicBtn.setTextColor(0xFF1E1B4B);
        classicBtn.setTextSize(16);
        classicBtn.setTypeface(Typeface.SERIF, Typeface.BOLD);
        classicBtn.setBackground(gradBtn(0xFFFEF08A, 0xFFEAB308, 0xFFFFFFFF));
        classicBtn.setOnClickListener(v -> showLobby());
        botBar.addView(classicBtn, new LinearLayout.LayoutParams(dp(158), dp(44)));

        f.addView(botBar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        return f;
    }

    private TextView addCurrencyPill(LinearLayout row, int color) {
        TextView tv = mkText("", 11, color, true);
        tv.setPadding(dp(10), dp(4), dp(10), dp(4));
        tv.setBackground(roundBox(0xCC0A1324, 0x6694A3B8, 12, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(6);
        row.addView(tv, lp);
        return tv;
    }

    private Button mkSideBtn(String text, int rim) {
        Button b = new Button(act);
        b.setText(text); b.setTextColor(Color.WHITE); b.setTextSize(10.5f); b.setTypeface(null, Typeface.BOLD);
        b.setPadding(dp(4), dp(4), dp(4), dp(4));
        b.setBackground(roundBox(0xCC0D182E, rim, 12, 1));
        return b;
    }

    private void addBottomNavTab(LinearLayout row, String label, Runnable onClick) {
        Button b = new Button(act);
        b.setText(label); b.setTextColor(0xFFE2E8F0); b.setTextSize(11.5f); b.setTypeface(null, Typeface.BOLD);
        b.setBackground(roundBox(0x99162747, 0x667DD3FC, 10, 1));
        b.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(98), dp(38));
        lp.rightMargin = dp(8);
        row.addView(b, lp);
    }

    public void refreshHomeUi() {
        homeProfName.setText(profile.playerName + "  ·  Lv." + profile.accountLevel);
        homeProfRank.setText(PlayerProfile.getRankName(profile.rankStars) + " ★" + profile.rankStars);
        homeDust.setText("💎 Dust: " + profile.magicDust);
        homeBp.setText("🪙 BP: " + profile.bp);
        homeDia.setText("💠 Dia: " + profile.diamonds);

        Bitmap av = atlas.getHeroPortrait(world.selectedHeroId);
        if (av != null) homeAvatarIv.setImageBitmap(av);

        HeroData hd = db.getHero(world.selectedHeroId);
        if (hd != null) homeFeatHero.setText(hd.name + " · " + hd.role);

        int claimable = profile.countClaimableRewards();
        homeRewardBadge.setVisibility(claimable > 0 ? View.VISIBLE : View.GONE);
        homeRewardBadge.setText(String.valueOf(claimable));
    }

    /* ==================== 2. SHARED FULLSCREEN SUB-SCREEN SHELL ==================== */
    private FrameLayout buildSubScreenOverlay() {
        FrameLayout wrap = new FrameLayout(act);
        wrap.setBackgroundColor(0xF5091224);
        wrap.setClickable(true);

        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(12), dp(8), dp(14), dp(8));
        head.setBackgroundColor(0xFF101D38);

        Button backBtn = new Button(act);
        backBtn.setText("← Kembali");
        backBtn.setTextColor(Color.WHITE); backBtn.setTextSize(11.5f); backBtn.setTypeface(null, Typeface.BOLD);
        backBtn.setBackground(roundBox(0xFF1E3A5F, 0xFF38BDF8, 8, 1));
        backBtn.setOnClickListener(v -> handleBack());
        head.addView(backBtn, new LinearLayout.LayoutParams(dp(88), dp(32)));

        subTitleTv = mkText("MENU", 16, 0xFFFEF08A, true);
        subTitleTv.setPadding(dp(12), 0, 0, 0);
        head.addView(subTitleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        subCurTv = mkText("", 11, 0xFF7DD3FC, true);
        head.addView(subCurTv);
        col.addView(head);

        ScrollView sv = new ScrollView(act);
        subBody = new LinearLayout(act);
        subBody.setOrientation(LinearLayout.VERTICAL);
        subBody.setPadding(dp(14), dp(10), dp(14), dp(14));
        sv.addView(subBody);
        col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        wrap.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return wrap;
    }

    private void showSubScreen(String title) {
        subTitleTv.setText(title);
        subCurTv.setText("💎 " + profile.magicDust + "   🪙 " + profile.bp + "   💠 " + profile.diamonds);
        subBody.removeAllViews();
        subScreenOverlay.setVisibility(View.VISIBLE);
    }

    /* ==================== 3. MODULAR MULTI-HERO GALLERY & DETAIL ==================== */
    private void openHeroScreen() {
        showSubScreen(detailHeroId == null ? "DAFTAR HERO (" + db.heroIds.size() + " ROLE)" : "DETAIL HERO & SKILL");
        if (detailHeroId != null) {
            renderHeroDetailView(db.getHero(detailHeroId));
            return;
        }

        // Scrollable Role Filter Row (all 6 roles!)
        HorizontalScrollView hsv = new HorizontalScrollView(act);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout filterRow = new LinearLayout(act);
        String[] roles = {"Semua", "Tank", "Assassin", "Mage", "Marksman", "Fighter", "Support"};
        for (String r : roles) {
            boolean actv = r.equals(activeHeroFilter);
            Button b = new Button(act);
            b.setText(r); b.setTextColor(actv ? 0xFF0F172A : 0xFFE2E8F0); b.setTextSize(10.5f); b.setTypeface(null, Typeface.BOLD);
            b.setBackground(roundBox(actv ? 0xFF38BDF8 : 0xFF162440, 0xFF38BDF8, 8, 1));
            b.setOnClickListener(v -> { activeHeroFilter = r; openHeroScreen(); });
            filterRow.addView(b, marginLp(dp(84), dp(32), 0, 0, dp(6), dp(8)));
        }
        hsv.addView(filterRow);
        subBody.addView(hsv);

        List<HeroData> filtered = new ArrayList<>();
        for (String id : db.heroIds) {
            HeroData h = db.getHero(id);
            if (h != null && ("Semua".equals(activeHeroFilter) || h.role.equalsIgnoreCase(activeHeroFilter))) {
                filtered.add(h);
            }
        }

        // 3-Column Responsive Grid (scales smoothly for 6..20+ heroes!)
        LinearLayout row = null;
        for (int i = 0; i < filtered.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(act);
                row.setOrientation(LinearLayout.HORIZONTAL);
                subBody.addView(row, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(10)));
            }
            HeroData h = filtered.get(i);
            boolean isSel = h.id.equals(world.selectedHeroId);

            LinearLayout card = new LinearLayout(act);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(8), dp(8), dp(8), dp(8));
            card.setBackground(roundBox(isSel ? 0xFF1D355E : 0xFF111C33, isSel ? 0xFFFEF08A : 0x667DD3FC, 12, isSel ? 2 : 1));

            ImageView iv = new ImageView(act);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Bitmap bm = atlas.getHeroPortrait(h.id);
            if (bm != null) iv.setImageBitmap(bm);
            card.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(106)));

            TextView nm = mkText(h.icon + " " + h.name, 13.5f, 0xFFFEF08A, true); nm.setPadding(0, dp(5), 0, 0);
            TextView rl = mkText(h.role + (profile.getEquippedSkinForHero(h.id) != null ? " · SKIN" : ""), 10.5f, 0xFF7DD3FC, true);
            String offStat = h.magAtk > h.physAtk ? ("Mag " + (int) h.magAtk) : ("Atk " + (int) h.physAtk);
            TextView st = mkText("HP " + (int) h.hp + " · " + offStat + " · Arm " + (int) h.armor, 9.5f, 0xFFCBD5E1, false);
            card.addView(nm); card.addView(rl); card.addView(st);
            card.setOnClickListener(v -> { detailHeroId = h.id; openHeroScreen(); });

            LinearLayout.LayoutParams lp = marginLp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, dp(8), 0);
            lp.weight = 1f;
            row.addView(card, lp);
        }
        // Pad incomplete final row so cards keep uniform width
        if (row != null && filtered.size() % 3 != 0) {
            int rem = 3 - (filtered.size() % 3);
            for (int p = 0; p < rem; p++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 1);
                lp.weight = 1f;
                row.addView(new View(act), lp);
            }
        }
    }

    private void renderHeroDetailView(HeroData h) {
        if (h == null) return;
        LinearLayout split = new LinearLayout(act);

        LinearLayout left = new LinearLayout(act);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(dp(10), dp(10), dp(10), dp(10));
        left.setBackground(roundBox(0xFF111D36, 0xFFEAB308, 12, 1));
        ImageView iv = new ImageView(act);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap bm = atlas.getHeroPortrait(h.id);
        if (bm != null) iv.setImageBitmap(bm);
        left.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(142)));
        TextView nm = mkText(h.icon + " " + h.name + " — " + h.role, 15, 0xFFFEF08A, true); nm.setPadding(0, dp(6), 0, dp(2));
        TextView lr = mkText(h.lore, 10, 0xFFCBD5E1, false);
        TextView baseStats = mkText(
                "HP: " + (int) h.hp + "  ·  Mana: " + (int) h.mana + "\n" +
                "Phys: " + (int) h.physAtk + "  ·  Magic: " + (int) h.magAtk + "\n" +
                "Armor: " + (int) h.armor + "  ·  M.Res: " + (int) h.magicRes + "\n" +
                "Speed: " + h.moveSpd + "  ·  Range: " + h.range,
                9.5f, 0xFF7DD3FC, true);
        baseStats.setPadding(0, dp(6), 0, dp(4));
        left.addView(nm); left.addView(lr); left.addView(baseStats);

        Button useBtn = new Button(act);
        useBtn.setText("JADIKAN HERO UTAMA");
        useBtn.setTextColor(Color.WHITE); useBtn.setTextSize(11.5f); useBtn.setTypeface(null, Typeface.BOLD);
        useBtn.setBackground(gradBtn(0xFF0284C7, 0xFF1E3A8A, 0xFFFEF08A));
        useBtn.setOnClickListener(v -> {
            world.selectedHeroId = h.id;
            sound.playSfx("chime", 0.45f, 60);
            Toast.makeText(act, h.name + " dipilih sebagai Hero Utama!", Toast.LENGTH_SHORT).show();
            refreshHomeUi();
        });
        left.addView(useBtn, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, dp(36), 0, dp(6), 0, 0));
        split.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));

        // Right: Stat Bars + Passive Card + 3 Active Skill Cards
        LinearLayout right = new LinearLayout(act);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setPadding(dp(12), 0, 0, 0);

        addStatBar(right, "Ketahanan (Durability)", h.statDurability, 0xFF4ADE80);
        addStatBar(right, "Serangan (Offense)", h.statOffense, 0xFFF87171);
        addStatBar(right, "Efek Skill (Control)", h.statControl, 0xFF38BDF8);
        addStatBar(right, "Kesulitan", h.statDifficulty, 0xFFFACC15);

        TextView skHead = mkText("PASIF & KEMAMPUAN SKILL", 12, 0xFFFEF08A, true);
        skHead.setPadding(0, dp(6), 0, dp(4));
        right.addView(skHead);

        // Passive Skill Card
        if (h.passiveName != null && !h.passiveName.isEmpty()) {
            LinearLayout pc = new LinearLayout(act);
            pc.setOrientation(LinearLayout.VERTICAL);
            pc.setPadding(dp(8), dp(5), dp(8), dp(5));
            pc.setBackground(roundBox(0xFF1A1638, 0xFFC084FC, 9, 1));
            pc.addView(mkText("✦ PASIF · " + h.passiveName, 10.5f, 0xFFE9D5FF, true));
            pc.addView(mkText(h.passiveDesc, 9.5f, 0xFFCBD5E1, false));
            right.addView(pc, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(5)));
        }

        for (int i = 0; i < 3; i++) {
            HeroData.SkillData sk = h.skills[i];
            if (sk == null) continue;
            LinearLayout sc = new LinearLayout(act);
            sc.setOrientation(LinearLayout.VERTICAL);
            sc.setPadding(dp(8), dp(5), dp(8), dp(5));
            sc.setBackground(roundBox(0xFF101A30, i == 2 ? 0xFFFACC15 : 0x6638BDF8, 9, 1));
            sc.addView(mkText((i == 2 ? "ULTIMATE · " : "SKILL " + (i + 1) + " · ") + sk.icon + " " + sk.name + "  (CD " + (int) sk.cd + "s · Mana " + (int) sk.mana + ")", 10.5f, 0xFFFEF08A, true));
            sc.addView(mkText(sk.desc, 9.5f, 0xFFCBD5E1, false));
            right.addView(sc, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(5)));
        }
        split.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        subBody.addView(split);
    }

    private void addStatBar(LinearLayout parent, String label, int pct, int color) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView lb = mkText(label, 10, 0xFFCBD5E1, true);
        row.addView(lb, new LinearLayout.LayoutParams(dp(130), ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout track = new FrameLayout(act);
        track.setBackground(roundBox(0xFF1E293B, 0x33FFFFFF, 5, 1));
        View fill = new View(act);
        fill.setBackground(roundBox(color, color, 5, 0));
        track.addView(fill, new FrameLayout.LayoutParams(dp((int) (pct * 1.8f)), dp(9)));
        row.addView(track, new LinearLayout.LayoutParams(dp(180), dp(9)));
        TextView vl = mkText(String.valueOf(pct), 10, color, true);
        vl.setPadding(dp(6), 0, 0, 0);
        row.addView(vl);
        parent.addView(row, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(4)));
    }

    /* ==================== 4. PERSIAPAN: EMBLEM & 3 TALENT ==================== */
    private void openEmblemScreen() {
        showSubScreen("PERSIAPAN — EMBLEM & TALENT (AKTIF DI GAME!)");
        LinearLayout embTabs = new LinearLayout(act);
        for (GameDefs.EmblemDef e : GameDefs.EMBLEMS) {
            boolean sel = e.id.equals(profile.selectedEmblemId);
            Button b = new Button(act);
            b.setText(e.icon + " " + e.name.replace(" Emblem", ""));
            b.setTextColor(sel ? 0xFF0F172A : Color.WHITE); b.setTextSize(11); b.setTypeface(null, Typeface.BOLD);
            b.setBackground(roundBox(sel ? 0xFFFACC15 : 0xFF162440, 0xFFEAB308, 9, 1));
            b.setOnClickListener(v -> { profile.selectedEmblemId = e.id; profile.save(); sound.playSfx("chime", 0.35f, 50); openEmblemScreen(); });
            embTabs.addView(b, marginLp(0, dp(34), 0, 0, dp(6), dp(10)));
            ((LinearLayout.LayoutParams) b.getLayoutParams()).weight = 1f;
        }
        subBody.addView(embTabs);

        GameDefs.EmblemDef curE = profile.getActiveEmblem();
        LinearLayout infoBox = new LinearLayout(act);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setPadding(dp(10), dp(8), dp(10), dp(8));
        infoBox.setBackground(roundBox(0xFF10203E, 0xFF38BDF8, 10, 1));
        infoBox.addView(mkText("Lv.60 MAX · " + curE.name + "  (" + curE.bonusText + ")", 12.5f, 0xFFFEF08A, true));
        GameDefs.TalentDef t0 = profile.getTalentById(profile.talent0);
        GameDefs.TalentDef t1 = profile.getTalentById(profile.talent1);
        GameDefs.TalentDef t2 = profile.getTalentById(profile.talent2);
        infoBox.addView(mkText("Talent Aktif: " + (t0 != null ? t0.name : "-") + " · " + (t1 != null ? t1.name : "-") + " · " + (t2 != null ? t2.name : "-"), 10.5f, 0xFF7DD3FC, true));
        subBody.addView(infoBox, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(10)));

        String[] tierNames = {"Slot 1 — Atribut Dasar", "Slot 2 — Talent Menengah", "Slot 3 — Talent Utama"};
        for (int tier = 0; tier < 3; tier++) {
            final int fTier = tier;
            subBody.addView(mkText(tierNames[tier], 11, 0xFFCBD5E1, true));
            LinearLayout row = new LinearLayout(act);
            String activeId = tier == 0 ? profile.talent0 : (tier == 1 ? profile.talent1 : profile.talent2);
            for (GameDefs.TalentDef td : GameDefs.TALENTS) {
                if (td.tier != tier) continue;
                boolean sel = td.id.equals(activeId);
                LinearLayout card = new LinearLayout(act);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(8), dp(6), dp(8), dp(6));
                card.setBackground(roundBox(sel ? 0xFF1F3B6D : 0xFF111B30, sel ? 0xFFFDE047 : 0x5594A3B8, 9, sel ? 2 : 1));
                card.addView(mkText(td.icon + " " + td.name + (sel ? " ✓" : ""), 11, sel ? 0xFFFEF08A : Color.WHITE, true));
                card.addView(mkText(td.desc, 9.5f, 0xFF7DD3FC, false));
                card.setOnClickListener(v -> {
                    if (fTier == 0) profile.talent0 = td.id;
                    else if (fTier == 1) profile.talent1 = td.id;
                    else profile.talent2 = td.id;
                    profile.save();
                    sound.playSfx("chime", 0.35f, 50);
                    openEmblemScreen();
                });
                LinearLayout.LayoutParams lp = marginLp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(4), dp(6), dp(8));
                lp.weight = 1f;
                row.addView(card, lp);
            }
            subBody.addView(row);
        }
    }

    /* ==================== 5. TOKO SKIN & EFEK ==================== */
    private void openShopScreen() {
        showSubScreen("TOKO — SKIN HERO EKSKLUSIF");
        LinearLayout banner = new LinearLayout(act);
        banner.setPadding(dp(12), dp(8), dp(12), dp(8));
        banner.setBackground(gradBtn(0xFF1D4ED8, 0xFF4C1D95, 0xFFFDE047));
        banner.addView(mkText("✨ Koleksi Skin Eksklusif Dawn of Legends — Beli dengan BP atau Diamond dari hasil pertandingan!", 11.5f, 0xFFFEF08A, true));
        subBody.addView(banner, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(10)));

        LinearLayout row = null;
        for (int i = 0; i < GameDefs.SHOP_SKINS.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(act);
                subBody.addView(row, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(10)));
            }
            GameDefs.ShopSkinDef sk = GameDefs.SHOP_SKINS[i];
            boolean owned = profile.ownedSkins.contains(sk.id);
            boolean eq = profile.equippedSkins.contains(sk.id);
            LinearLayout card = new LinearLayout(act);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(8), dp(8), dp(8), dp(8));
            card.setBackground(roundBox(0xFF101A31, eq ? 0xFF4ADE80 : 0xFFEAB308, 12, eq ? 2 : 1));

            ImageView iv = new ImageView(act);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Bitmap bm = atlas.getHeroPortrait(sk.heroId);
            if (bm != null) iv.setImageBitmap(bm);
            card.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(90)));

            card.addView(mkText("[" + sk.tag + "] " + sk.name, 11, 0xFFFEF08A, true));
            card.addView(mkText(sk.desc, 9.5f, 0xFFCBD5E1, false));

            Button buy = new Button(act);
            String price = sk.costBp > 0 ? ("🪙 " + sk.costBp + " BP") : ("💠 " + sk.costDiamond + " Dia");
            buy.setText(eq ? "TERPASANG ✓" : (owned ? "PASANG SKIN" : "BELI " + price));
            buy.setTextColor(Color.WHITE); buy.setTextSize(10.5f); buy.setTypeface(null, Typeface.BOLD);
            buy.setBackground(eq ? roundBox(0xFF15803D, 0xFF4ADE80, 8, 1) : gradBtn(0xFFB45309, 0xFF78350F, 0xFFFDE047));
            buy.setOnClickListener(v -> {
                if (profile.buyOrEquipSkin(sk)) {
                    world.selectedHeroId = sk.heroId;
                    sound.playSfx("coin", 0.5f, 60);
                    Toast.makeText(act, sk.name + " berhasil dipasang!", Toast.LENGTH_SHORT).show();
                    openShopScreen();
                    refreshHomeUi();
                } else {
                    Toast.makeText(act, "BP / Diamond belum cukup — main Classic atau klaim Reward!", Toast.LENGTH_SHORT).show();
                }
            });
            card.addView(buy, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, dp(32), 0, dp(6), 0, 0));

            LinearLayout.LayoutParams lp = marginLp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, dp(8), 0);
            lp.weight = 1f;
            row.addView(card, lp);
        }
    }

    /* ==================== 6. PROFIL PEMAIN ==================== */
    private void openProfileScreen() {
        showSubScreen("PROFIL & STATISTIK BATTLEFIELD");
        LinearLayout top = new LinearLayout(act);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(12), dp(10), dp(12), dp(10));
        top.setBackground(roundBox(0xFF101D38, 0xFFEAB308, 12, 1));

        ImageView av = new ImageView(act);
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap bm = atlas.getHeroPortrait(world.selectedHeroId);
        if (bm != null) av.setImageBitmap(bm);
        top.addView(av, new LinearLayout.LayoutParams(dp(64), dp(64)));

        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(12), 0, 0, 0);
        info.addView(mkText(profile.playerName + "   (Lv." + profile.accountLevel + ")", 16, 0xFFFEF08A, true));
        info.addView(mkText("ID: " + profile.playerId + "   ·   👍 Like: " + profile.likes, 11, 0xFF7DD3FC, true));
        info.addView(mkText("EXP Akun: " + profile.accountExp + " / 200   ·   Pencipta Dawn of Legends 3D", 10.5f, 0xFFCBD5E1, false));
        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        subBody.addView(top, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(10)));

        LinearLayout statsRow1 = new LinearLayout(act);
        addProfileStat(statsRow1, "RANK SAAT INI", PlayerProfile.getRankName(profile.rankStars) + " ★" + profile.rankStars, 0xFFFACC15);
        addProfileStat(statsRow1, "RANK TERTINGGI", PlayerProfile.getRankName(profile.highestStars) + " ★" + profile.highestStars, 0xFFC084FC);
        addProfileStat(statsRow1, "WIN RATE", profile.getWinRatePct() + "%", 0xFF4ADE80);
        subBody.addView(statsRow1, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(8)));

        LinearLayout statsRow2 = new LinearLayout(act);
        addProfileStat(statsRow2, "TOTAL PERTANDINGAN", String.valueOf(profile.totalMatches), 0xFF38BDF8);
        addProfileStat(statsRow2, "TOTAL MVP", String.valueOf(profile.totalMvps), 0xFFFDE047);
        addProfileStat(statsRow2, "TOTAL KILL / TURRET", profile.totalKills + " / " + profile.totalTurrets, 0xFFF87171);
        subBody.addView(statsRow2);
    }

    private void addProfileStat(LinearLayout row, String title, String value, int col) {
        LinearLayout b = new LinearLayout(act);
        b.setOrientation(LinearLayout.VERTICAL); b.setGravity(Gravity.CENTER);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        b.setBackground(roundBox(0xFF0E182D, 0x5594A3B8, 10, 1));
        b.addView(mkText(title, 9.5f, 0xFF94A3B8, true));
        TextView v = mkText(value, 16, col, true); v.setPadding(0, dp(4), 0, 0);
        b.addView(v);
        LinearLayout.LayoutParams lp = marginLp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, dp(8), 0);
        lp.weight = 1f;
        row.addView(b, lp);
    }

    /* ==================== 7. REWARD & MISI HARIAN ==================== */
    private void openRewardScreen() {
        showSubScreen("REWARD & PENCAPAIAN HADIAH");
        for (GameDefs.RewardMissionDef m : GameDefs.REWARD_MISSIONS) {
            int prog = Math.min(m.targetVal, profile.getMissionProgress(m.id));
            boolean claimed = profile.claimedRewards.contains(m.id);
            boolean ready = profile.isMissionReadyToClaim(m);

            LinearLayout row = new LinearLayout(act);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(8), dp(12), dp(8));
            row.setBackground(roundBox(0xFF101C34, ready ? 0xFFFDE047 : 0x5594A3B8, 10, ready ? 2 : 1));

            LinearLayout left = new LinearLayout(act);
            left.setOrientation(LinearLayout.VERTICAL);
            left.addView(mkText(m.icon + " " + m.title + "  (" + prog + "/" + m.targetVal + ")", 12.5f, 0xFFFEF08A, true));
            left.addView(mkText(m.desc, 10, 0xFFCBD5E1, false));
            left.addView(mkText("Hadiah: 🪙 +" + m.bpReward + " BP · 💠 +" + m.diamondReward + " Dia · 💎 +" + m.dustReward + " Dust", 10, 0xFF7DD3FC, true));
            row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button btn = new Button(act);
            btn.setText(claimed ? "DIKLAIM ✓" : (ready ? "KLAIM" : "PROSES"));
            btn.setTextColor(ready ? 0xFF0F172A : Color.WHITE);
            btn.setTextSize(11); btn.setTypeface(null, Typeface.BOLD);
            btn.setEnabled(ready);
            btn.setAlpha(ready ? 1f : 0.55f);
            btn.setBackground(ready ? gradBtn(0xFFFEF08A, 0xFFEAB308, Color.WHITE) : roundBox(0xFF1E293B, 0xFF64748B, 8, 1));
            btn.setOnClickListener(v -> {
                if (profile.claimMission(m)) {
                    sound.playSfx("levelup", 0.55f, 60);
                    Toast.makeText(act, "Hadiah " + m.title + " berhasil diklaim!", Toast.LENGTH_SHORT).show();
                    openRewardScreen();
                    refreshHomeUi();
                }
            });
            row.addView(btn, new LinearLayout.LayoutParams(dp(92), dp(34)));
            subBody.addView(row, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(8)));
        }
    }

    /* ==================== 8. CLASSIC LOBBY — HERO SELECT ROSTER ==================== */
    private FrameLayout buildLobbyScreen() {
        FrameLayout backdrop = new FrameLayout(act);
        backdrop.setBackgroundColor(0xEB070C18);
        backdrop.setClickable(true);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        card.setBackground(roundBox(0xFF0E182D, 0xFFEAB308, 14, 2));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        clp.setMargins(dp(16), dp(10), dp(16), dp(10));
        backdrop.addView(card, clp);

        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        Button backHome = new Button(act);
        backHome.setText("← Home"); backHome.setTextColor(Color.WHITE); backHome.setTextSize(11); backHome.setTypeface(null, Typeface.BOLD);
        backHome.setBackground(roundBox(0xFF1E3A5F, 0xFF38BDF8, 8, 1));
        backHome.setOnClickListener(v -> showHome());
        head.addView(backHome, new LinearLayout.LayoutParams(dp(78), dp(30)));

        TextView title = mkText("HERO SELECT ROSTER — PILIH HERO (" + db.heroIds.size() + ")", 15, 0xFFFEF08A, true);
        title.setPadding(dp(12), 0, 0, 0);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        lobbyEmblemHint = mkText("", 10.5f, 0xFF7DD3FC, true);
        head.addView(lobbyEmblemHint);
        card.addView(head);

        ScrollView sv = new ScrollView(act);
        lobbyHeroGrid = new LinearLayout(act);
        lobbyHeroGrid.setOrientation(LinearLayout.VERTICAL);
        lobbyHeroGrid.setPadding(0, dp(6), 0, dp(6));
        sv.addView(lobbyHeroGrid);
        card.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        lobbySelectedInfo = mkText("", 10.5f, 0xFFBAE6FD, true);
        lobbySelectedInfo.setPadding(dp(4), dp(4), dp(4), dp(6));
        card.addView(lobbySelectedInfo);

        Button playBtn = new Button(act);
        playBtn.setText("⚔  MULAI PERTEMPURAN 3v3");
        playBtn.setTextColor(Color.WHITE); playBtn.setTextSize(15); playBtn.setTypeface(Typeface.SERIF, Typeface.BOLD);
        playBtn.setBackground(gradBtn(0xFF0284C7, 0xFF1E3A8A, 0xFFFEF08A));
        playBtn.setOnClickListener(v -> {
            lobbyScreen.setVisibility(View.GONE);
            cb.onStartMatch(world.selectedHeroId);
        });
        card.addView(playBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        return backdrop;
    }

    private void refreshLobbyCards() {
        lobbyEmblemHint.setText("Emblem: " + profile.getActiveEmblem().name);
        HeroData selH = db.getHero(world.selectedHeroId);
        if (selH != null) {
            lobbySelectedInfo.setText("Hero Terpilih: " + selH.icon + " " + selH.name + " [" + selH.role + "]  ·  HP "
                    + (int) selH.hp + " · Phys " + (int) selH.physAtk + " · Mag " + (int) selH.magAtk
                    + " · Pasif: " + selH.passiveName);
        }

        lobbyHeroGrid.removeAllViews();
        LinearLayout row = null;
        for (int i = 0; i < db.heroIds.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(act);
                row.setOrientation(LinearLayout.HORIZONTAL);
                lobbyHeroGrid.addView(row, marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, dp(6)));
            }
            String id = db.heroIds.get(i);
            HeroData h = db.getHero(id);
            if (h == null) continue;
            boolean sel = id.equals(world.selectedHeroId);

            LinearLayout item = new LinearLayout(act);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(7), dp(6), dp(7), dp(6));
            item.setBackground(roundBox(sel ? 0xFF1F345C : 0xFF111B30, sel ? 0xFFFEF08A : 0x6694A3B8, 10, sel ? 2 : 1));

            ImageView iv = new ImageView(act);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Bitmap bm = atlas.getHeroPortrait(id);
            if (bm != null) iv.setImageBitmap(bm);
            item.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(56)));

            LinearLayout info = new LinearLayout(act);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setPadding(dp(8), 0, 0, 0);
            info.addView(mkText(h.icon + " " + h.name + " [" + h.role + "]", 11.5f, 0xFFFEF08A, true));
            String dmgStat = h.magAtk > h.physAtk ? ("Mag " + (int) h.magAtk) : ("Atk " + (int) h.physAtk);
            info.addView(mkText("HP " + (int) h.hp + " · " + dmgStat + " · Arm " + (int) h.armor, 9.5f, 0xFF7DD3FC, true));
            info.addView(mkText("Ult: " + (h.skills[2] != null ? h.skills[2].name : "-"), 9f, 0xFFCBD5E1, false));
            item.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            item.setOnClickListener(v -> { world.selectedHeroId = id; refreshLobbyCards(); });

            LinearLayout.LayoutParams lp = marginLp(0, ViewGroup.LayoutParams.WRAP_CONTENT, dp(3), 0, dp(3), 0);
            lp.weight = 1f;
            row.addView(item, lp);
        }
    }

    /* ==================== 9. ANIMATED POST-MATCH VICTORY / DEFEAT & 3v3 ANALISIS ==================== */
    private FrameLayout buildResultAnalysisScreen() {
        FrameLayout backdrop = new FrameLayout(act);
        backdrop.setBackgroundColor(0xF0050A14);
        backdrop.setClickable(true);

        resultCard = new LinearLayout(act);
        resultCard.setOrientation(LinearLayout.VERTICAL);
        resultCard.setPadding(dp(14), dp(10), dp(14), dp(10));
        resultCard.setBackground(roundBox(0xFF0E1A33, 0xFFFEF08A, 14, 2));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        clp.setMargins(dp(14), dp(10), dp(14), dp(10));
        backdrop.addView(resultCard, clp);

        LinearLayout topRow = new LinearLayout(act);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        resBannerTitle = mkText("VICTORY!", 26, 0xFFFEF08A, true);
        resBannerTitle.setTypeface(Typeface.SERIF, Typeface.BOLD);
        topRow.addView(resBannerTitle);

        resScoreTv = mkText("0  VS  0", 16, Color.WHITE, true);
        resScoreTv.setPadding(dp(14), 0, dp(14), 0);
        topRow.addView(resScoreTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tabScoreBtn = new Button(act);
        tabScoreBtn.setText("Skor 3v3"); tabScoreBtn.setTextSize(10.5f); tabScoreBtn.setTypeface(null, Typeface.BOLD);
        tabScoreBtn.setOnClickListener(v -> { showDamageTab = false; renderAnalysisBody(); });
        tabDamageBtn = new Button(act);
        tabDamageBtn.setText("Analisis Damage"); tabDamageBtn.setTextSize(10.5f); tabDamageBtn.setTypeface(null, Typeface.BOLD);
        tabDamageBtn.setOnClickListener(v -> { showDamageTab = true; renderAnalysisBody(); });
        topRow.addView(tabScoreBtn, marginLp(dp(86), dp(30), 0, 0, dp(6), 0));
        topRow.addView(tabDamageBtn, new LinearLayout.LayoutParams(dp(118), dp(30)));
        resultCard.addView(topRow);

        resRewardStrip = mkText("", 11, 0xFF7DD3FC, true);
        resRewardStrip.setPadding(dp(8), dp(4), dp(8), dp(6));
        resultCard.addView(resRewardStrip);

        ScrollView sv = new ScrollView(act);
        analysisContent = new LinearLayout(act);
        analysisContent.setOrientation(LinearLayout.VERTICAL);
        sv.addView(analysisContent);
        resultCard.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Exact 2 Buttons in Bottom-Right Corner: [Home] & [Kembali ke Lobby]
        LinearLayout botRow = new LinearLayout(act);
        botRow.setGravity(Gravity.CENTER_VERTICAL);
        botRow.setPadding(0, dp(8), 0, 0);
        TextView hint = mkText("Hadiah & Rank otomatis tersimpan ke Profil Anda.", 10, 0xFF94A3B8, false);
        botRow.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnHome = new Button(act);
        btnHome.setText("🏠  Home");
        btnHome.setTextColor(Color.WHITE); btnHome.setTextSize(12); btnHome.setTypeface(null, Typeface.BOLD);
        btnHome.setBackground(roundBox(0xFF1E293B, 0xFF38BDF8, 10, 1));
        btnHome.setOnClickListener(v -> showHome());

        Button btnLobby = new Button(act);
        btnLobby.setText("⚔  Kembali ke Lobby");
        btnLobby.setTextColor(0xFF0F172A); btnLobby.setTextSize(12); btnLobby.setTypeface(Typeface.SERIF, Typeface.BOLD);
        btnLobby.setBackground(gradBtn(0xFFFEF08A, 0xFFEAB308, Color.WHITE));
        btnLobby.setOnClickListener(v -> showLobby());

        botRow.addView(btnHome, marginLp(dp(106), dp(38), 0, 0, dp(8), 0));
        botRow.addView(btnLobby, new LinearLayout.LayoutParams(dp(156), dp(38)));
        resultCard.addView(botRow);
        return backdrop;
    }

    public void showPostMatchAnalysis(boolean isVictory) {
        showDamageTab = false;
        resBannerTitle.setText(isVictory ? "VICTORY!" : "DEFEAT");
        resBannerTitle.setTextColor(isVictory ? 0xFFFEF08A : 0xFFF87171);
        resScoreTv.setText("Tim Biru  " + world.blueScore + "  —  " + world.redScore + "  Tim Merah");

        renderAnalysisBody();
        resultScreen.setVisibility(View.VISIBLE);

        resultCard.setScaleX(0.86f);
        resultCard.setScaleY(0.86f);
        resultCard.setAlpha(0f);
        resultCard.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(420)
                .setInterpolator(new OvershootInterpolator(1.1f)).start();

        final int bpG = world.lastRewards[0], expG = world.lastRewards[1], diaG = world.lastRewards[2], dustG = world.lastRewards[3];
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(900);
        va.setInterpolator(new DecelerateInterpolator());
        va.addUpdateListener(a -> {
            float f = (Float) a.getAnimatedValue();
            resRewardStrip.setText("REWARD:   🪙 +" + Math.round(bpG * f) + " BP   ·   ⭐ +" + Math.round(expG * f)
                    + " EXP   ·   💠 +" + Math.round(diaG * f) + " Dia   ·   💎 +" + Math.round(dustG * f)
                    + " Dust   ·   Rank: " + PlayerProfile.getRankName(profile.rankStars) + " ★" + profile.rankStars);
        });
        va.start();
    }

    private void renderAnalysisBody() {
        tabScoreBtn.setTextColor(!showDamageTab ? 0xFF0F172A : Color.WHITE);
        tabScoreBtn.setBackground(roundBox(!showDamageTab ? 0xFFFACC15 : 0xFF1E293B, 0xFFEAB308, 8, 1));
        tabDamageBtn.setTextColor(showDamageTab ? 0xFF0F172A : Color.WHITE);
        tabDamageBtn.setBackground(roundBox(showDamageTab ? 0xFF38BDF8 : 0xFF1E293B, 0xFF38BDF8, 8, 1));

        analysisContent.removeAllViews();
        List<GameWorld.Hero> blues = new ArrayList<>(), reds = new ArrayList<>();
        float maxDmg = 1000f, maxTank = 1000f, maxTur = 500f;
        for (GameWorld.Hero h : world.heroes) {
            if ("blue".equals(h.team)) blues.add(h); else reds.add(h);
            maxDmg = Math.max(maxDmg, h.damageDealt);
            maxTank = Math.max(maxTank, h.damageTaken);
            maxTur = Math.max(maxTur, h.turretDamage);
        }

        LinearLayout cols = new LinearLayout(act);
        LinearLayout leftCol = new LinearLayout(act); leftCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout rightCol = new LinearLayout(act); rightCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.addView(mkText("TIM BIRU (ANDA)", 11, 0xFF38BDF8, true));
        rightCol.addView(mkText("TIM MERAH (MUSUH)", 11, 0xFFF87171, true));

        for (GameWorld.Hero h : blues) leftCol.addView(buildHeroAnalysisRow(h, true, maxDmg, maxTank, maxTur));
        for (GameWorld.Hero h : reds) rightCol.addView(buildHeroAnalysisRow(h, false, maxDmg, maxTank, maxTur));

        LinearLayout.LayoutParams lpL = marginLp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, dp(6), 0); lpL.weight = 1f;
        LinearLayout.LayoutParams lpR = marginLp(0, ViewGroup.LayoutParams.WRAP_CONTENT, dp(6), 0, 0, 0); lpR.weight = 1f;
        cols.addView(leftCol, lpL); cols.addView(rightCol, lpR);
        analysisContent.addView(cols);
    }

    private View buildHeroAnalysisRow(GameWorld.Hero h, boolean isBlue, float maxDmg, float maxTank, float maxTur) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(7), dp(5), dp(7), dp(5));
        int fill = h.isPlayer ? 0xFF1A3359 : (isBlue ? 0xFF10203B : 0xFF281320);
        row.setBackground(roundBox(fill, h.isMvp ? 0xFFFACC15 : (isBlue ? 0x5538BDF8 : 0x55F87171), 9, h.isMvp ? 2 : 1));

        ImageView iv = new ImageView(act);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap bm = atlas.getHeroPortrait(h.heroId);
        if (bm != null) iv.setImageBitmap(bm);
        row.addView(iv, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout mid = new LinearLayout(act);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(8), 0, dp(6), 0);
        mid.addView(mkText(h.name + (h.isPlayer ? " (Anda)" : "") + "  Lv." + h.lvl + " [" + h.role + "]", 10.5f, 0xFFFEF08A, true));

        if (!showDamageTab) {
            mid.addView(mkText("K/D/A: " + h.kills + "/" + h.deaths + "/" + h.assists + "  ·  🪙 " + (int) h.totalGoldEarnedHero, 9.5f, 0xFFE2E8F0, false));
            // Real Sliced Item Icons Row!
            LinearLayout icRow = new LinearLayout(act);
            icRow.setPadding(0, dp(2), 0, 0);
            for (String iid : h.items) {
                Bitmap ic = atlas.getItemIcon(iid);
                if (ic != null) {
                    ImageView im = new ImageView(act);
                    im.setImageBitmap(ic);
                    icRow.addView(im, marginLp(dp(18), dp(18), 0, 0, dp(3), 0));
                }
            }
            if (h.blessingId != null && !h.blessingId.isEmpty()) {
                Bitmap bic = atlas.getItemIcon(h.blessingId);
                if (bic != null) {
                    ImageView im = new ImageView(act);
                    im.setImageBitmap(bic);
                    im.setBackground(roundBox(0xFF3B0764, 0xFFFACC15, 3, 1));
                    icRow.addView(im, marginLp(dp(18), dp(18), dp(2), 0, 0, 0));
                }
            }
            mid.addView(icRow);
        } else {
            mid.addView(mkText("⚔ Dmg: " + (int) h.damageDealt + "  ·  🛡 Tank: " + (int) h.damageTaken + "  ·  🏰 Turret: " + (int) h.turretDamage, 9f, 0xFFCBD5E1, false));
            addMiniBar(mid, h.damageDealt / maxDmg, 0xFFF87171);
            addMiniBar(mid, h.damageTaken / maxTank, 0xFF4ADE80);
            addMiniBar(mid, h.turretDamage / maxTur, 0xFFFACC15);
        }
        row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout medal = new LinearLayout(act);
        medal.setOrientation(LinearLayout.VERTICAL); medal.setGravity(Gravity.CENTER);
        medal.setPadding(dp(6), dp(3), dp(6), dp(3));
        int mCol = h.isMvp ? 0xFFFACC15 : ("GOLD".equals(h.medalLabel) ? 0xFFF59E0B : 0xFF94A3B8);
        medal.setBackground(roundBox(mCol, Color.WHITE, 7, 1));
        medal.addView(mkText(String.valueOf(h.ratingScore), 11.5f, 0xFF0F172A, true));
        medal.addView(mkText(h.medalLabel, 8.5f, 0xFF0F172A, true));
        row.addView(medal, new LinearLayout.LayoutParams(dp(46), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams rlp = marginLp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(4), 0, 0);
        row.setLayoutParams(rlp);
        return row;
    }

    private void addMiniBar(LinearLayout parent, float frac, int col) {
        FrameLayout tr = new FrameLayout(act);
        tr.setBackgroundColor(0xFF1E293B);
        View f = new View(act); f.setBackgroundColor(col);
        tr.addView(f, new FrameLayout.LayoutParams(Math.max(dp(4), (int) (dp(120) * Math.min(1f, frac))), dp(4)));
        parent.addView(tr, marginLp(dp(120), dp(4), 0, dp(2), 0, 0));
    }

    /* ==================== UI HELPERS ==================== */
    private TextView mkText(String s, float sp, int col, boolean bold) {
        TextView tv = new TextView(act);
        tv.setText(s); tv.setTextSize(sp); tv.setTextColor(col);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    private GradientDrawable roundBox(int fill, int stroke, int radDp, int swDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill); d.setCornerRadius(dp(radDp));
        if (swDp > 0) d.setStroke(dp(swDp), stroke);
        return d;
    }

    private GradientDrawable gradBtn(int c1, int c2, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{c1, c2});
        d.setCornerRadius(dp(10)); d.setStroke(dp(2), stroke);
        return d;
    }

    private LinearLayout.LayoutParams marginLp(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.setMargins(l, t, r, b);
        return lp;
    }

    private int dp(int v) {
        return Math.round(v * act.getResources().getDisplayMetrics().density);
    }
}
