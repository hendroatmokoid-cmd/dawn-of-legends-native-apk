package com.hendroatmoko.dawnoflegends3d;

import com.hendroatmoko.dawnoflegends3d.core.DamageCalculator;
import com.hendroatmoko.dawnoflegends3d.core.ShopSystem;
import com.hendroatmoko.dawnoflegends3d.data.GameDatabase;
import com.hendroatmoko.dawnoflegends3d.data.HeroData;
import com.hendroatmoko.dawnoflegends3d.data.ItemData;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Modular 60 FPS MOBA Gameplay Core (v3.0.0):
 * - Driven by JSON GameDatabase (6 Heroes across all 6 Roles, 24 Items, Boots Upgrade & Blessings)
 * - Full DamageCalculator (Physical vs Armor, Magic vs MagicRes, Crit, True Damage, Item Unique Passives)
 * - Active Blessing Skills (Bloody/Flame Retribution & Roam Conceal Stealth!)
 * - 2-Pass Solid Collisions, Lethal Anti-Rush Turrets, Minimap Camera Panning & 3v3 Analytics
 */
public final class GameWorld {

    public interface MatchListener {
        void onAnnounce(String title, String sub, boolean isBlue);
        void onMatchEnd(boolean isVictory);
        void onShopChanged();
    }

    public static class Wall {
        public float x, z, hw, hd;
        public Wall(float x, float z, float hw, float hd) { this.x = x; this.z = z; this.hw = hw; this.hd = hd; }
    }

    public static class Obstacle {
        public float x, z, r;
        public boolean isTree;
        public Obstacle(float x, float z, float r, boolean isTree) { this.x = x; this.z = z; this.r = r; this.isTree = isTree; }
    }

    public static class Bush {
        public float x, z, r;
        public Bush(float x, float z, float r) { this.x = x; this.z = z; this.r = r; }
    }

    public static class Unit {
        public int uid;
        public String kind, team;
        public float x, z, rotY;
        public float hp, maxHp, armor, magicRes, atk, radius;
        public boolean alive = true;
        public float slowTimer, stunTimer, recallTimer, attackAnim;
        public float screenX, screenY;
        public boolean onScreen;
    }

    public static final class Hero extends Unit {
        public String heroId, name, role, archetype, lane;
        public boolean isPlayer;
        public int lvl = 1, skillPts = 1;
        public float exp = 0, maxExp = 180;
        public float mana, maxMana, mag, spd, range, atkSpd, lifesteal, crit = 0.08f, critDmgBonus = 0f;
        public float physPen = 0f, magPen = 0f, manaRegen = 14f;
        public float shieldHp = 0f, bloodWingsMaxShield = 0f;
        public float gold = 350f;
        public final List<String> items = new ArrayList<>();
        public String blessingId = "";
        public String blessingActiveSkill = "";
        public float blessingCd = 0f;

        // Item Unique Passive Timers & Stacks
        public int clockStacks = 0;
        public float clockTimer = 30f;
        public float doomTimer = 0f;
        public float deterTimer = 0f;
        public float athenaActiveTimer = 0f, athenaCd = 0f;
        public float immortalCd = 0f, direHitCd = 0f;
        public float endlessProcTimer = 0f, flameStealTimer = 0f, concealTimer = 0f;

        public int kills, deaths, assists, streak, multiKill;
        public float damageDealt, damageTaken, turretDamage, totalGoldEarnedHero = 350f;
        public float ratingScore = 6.5f;
        public String medalLabel = "SILVER";
        public boolean isMvp = false;
        public float multiTimer, respawnTimer;
        public float atkCd, regenTimer, regenCd, flickerCd, buffTimer, moonArrowTimer;
        public final float[] skCds = {0, 0, 0};
        public final int[] skLvls = {1, 1, 1};
        public float walkPhase, skillAnim;
        public int skillAnimIdx = -1;
        public boolean moving, inBush, facingLeft;
        public int wpIdx = 1;

        public boolean hasItem(String id) { return items.contains(id); }
    }

    public static final class Minion extends Unit {
        public String lane;
        public boolean isRanged, isSiege;
        public float[][] pts;
        public int wpIdx = 1;
        public float range, spd, cd;
    }

    public static final class Turret extends Unit {
        public String lane, tier;
        public boolean nexus;
        public float range, cd;
        public int heroLockId = -1, heroHits = 0;
        public Hero aggroHero = null;
        public float aggroTimer = 0;
    }

    public static final class JungleMob extends Unit {
        public String mobKind, name;
        public float homeX, homeZ;
        public int reward, expReward;
        public float cd, respawn;
    }

    public static final class Projectile {
        public Unit attacker, target;
        public float x, y, z, speed, dmg, stunDur, life = 2.2f;
        public int hexColor;
        public DamageCalculator.DamageType dmgType = DamageCalculator.DamageType.PHYSICAL;
        public boolean isOrb, canCrit;
    }

    public static final class Vfx {
        public String kind;
        public float x, y, z, x2, y2, z2, vx, vy, vz, rotY, maxR, scale, life, maxLife;
        public int hexColor;
    }

    public static final class FloatText {
        public float x, y, z, life, maxLife;
        public String text;
        public int color;
        public float sizeSp, screenX, screenY;
        public boolean onScreen;
    }

    public static final class PingMark {
        public float x, z, life;
        public int color;
    }

    public final SoundEngine sound;
    public final PlayerProfile profile;
    public final GameDatabase db;
    private final MatchListener listener;
    private int nextUid = 1;

    public volatile boolean running = false;
    public volatile boolean ended = false;
    public volatile boolean lastVictory = false;
    public int[] lastRewards = {0, 0, 0, 0};
    public String selectedHeroId = "valen";
    public float time = 0;
    public int blueScore = 0, redScore = 0;
    public boolean firstBlood = false;
    public int turretsDestroyed = 0;
    public float totalGoldEarned = 350f;
    public float shake = 0;
    public boolean playerTargetedByTurret = false;

    public Hero player;
    public final List<Hero> heroes = new ArrayList<>();
    public final List<Minion> minions = new ArrayList<>();
    public final List<Turret> turrets = new ArrayList<>();
    public final List<JungleMob> jungle = new ArrayList<>();
    public final List<Projectile> projectiles = new ArrayList<>();
    public final List<Vfx> vfxList = new ArrayList<>();
    public final List<FloatText> floats = new ArrayList<>();
    public final List<PingMark> pings = new ArrayList<>();
    public final List<Wall> walls = new ArrayList<>();
    public final List<Obstacle> obstacles = new ArrayList<>();
    public final List<Bush> bushes = new ArrayList<>();

    public float rallyX, rallyZ, rallyTimer;
    private float waveTimer = 2.5f;
    private float fountainCdBlue = 0, fountainCdRed = 0;

    // Multi-Touch Input & Minimap Camera Panning
    public volatile float joyX = 0, joyZ = 0;
    public volatile boolean atkHold = false;
    public volatile String targetPriority = "auto";
    public volatile boolean aimActive = false;
    public volatile int aimSkillIdx = -1;
    public volatile float aimRotY = 0;
    public volatile boolean aimDragged = false;
    public volatile boolean mapPanActive = false;
    public volatile float mapPanX = 0, mapPanZ = 0;
    public volatile float camFocusX = -38f, camFocusZ = 38f;
    public volatile int zoomPreset = 0;
    public volatile boolean powerSaveMode = false;

    public GameWorld(SoundEngine sound, PlayerProfile profile, GameDatabase db, MatchListener listener) {
        this.sound = sound;
        this.profile = profile;
        this.db = db;
        this.listener = listener;
        buildArenaStaticData();
    }

    public synchronized void buildArenaStaticData() {
        walls.clear(); obstacles.clear(); bushes.clear();
        float[][] wallCoords = {
                {-28, -2, 8, 5}, {-2, 28, 5, 8}, {28, 2, 8, 5}, {2, -28, 5, 8},
                {-22, -22, 7, 4}, {22, 22, 7, 4}, {-30, 14, 5, 5}, {14, -30, 5, 5},
                {-14, 30, 5, 5}, {30, -14, 5, 5}
        };
        for (float[] w : wallCoords) {
            walls.add(new Wall(w[0], w[1], w[2] * 0.5f, w[3] * 0.5f));
            obstacles.add(new Obstacle(w[0] + w[2] * 0.48f, w[1] + w[3] * 0.48f, 1.1f, true));
        }
        float[][] rockCoords = {
                {-34, 22, 1.6f}, {34, -22, 1.6f}, {-22, 34, 1.5f}, {22, -34, 1.5f},
                {-19, -4, 1.45f}, {19, 4, 1.45f}, {-4, -19, 1.45f}, {4, 19, 1.45f},
                {-35, -28, 1.75f}, {35, 28, 1.75f}, {-28, -35, 1.65f}, {28, 35, 1.65f}
        };
        for (float[] rk : rockCoords) obstacles.add(new Obstacle(rk[0], rk[1], rk[2] + 0.15f, false));
        float[][] bushCoords = {
                {-12, 4}, {12, -4}, {-4, 12}, {4, -12}, {-34, -14}, {34, 14}, {-14, 34}, {14, -34}
        };
        for (float[] b : bushCoords) bushes.add(new Bush(b[0], b[1], 2.3f));
    }

    public synchronized void startMatch(String heroId) {
        selectedHeroId = heroId;
        running = true; ended = false; time = 0;
        blueScore = 0; redScore = 0; firstBlood = false;
        turretsDestroyed = 0; totalGoldEarned = 350f;
        shake = 0; rallyTimer = 0; waveTimer = 2.5f;
        playerTargetedByTurret = false; mapPanActive = false;

        heroes.clear(); minions.clear(); turrets.clear(); jungle.clear();
        projectiles.clear(); vfxList.clear(); floats.clear(); pings.clear();

        List<String> pool = new ArrayList<>();
        for (String id : db.heroIds) if (!id.equals(heroId)) pool.add(id);
        player = createHero(heroId, "blue", true, "mid");
        heroes.add(player);
        heroes.add(createHero(pool.get(0 % pool.size()), "blue", false, "top"));
        heroes.add(createHero(pool.get(1 % pool.size()), "blue", false, "bot"));
        heroes.add(createHero(pool.get(2 % pool.size()), "red", false, "mid"));
        heroes.add(createHero(pool.get(3 % pool.size()), "red", false, "top"));
        heroes.add(createHero(pool.get(4 % pool.size()), "red", false, "bot"));

        spawnAllTurrets();
        spawnAllJungle();
        spawnMinionWave();

        sound.clearVoiceQueue();
        announce("WELCOME TO DAWN OF LEGENDS!", "3v3 Land of Dawn — 6 Role Hero & Full Item Passives!", true, "welcome");
        sound.enqueueVoice("deploy");
        sound.playSfx("fanfare", 0.5f, 100);
    }

    private Hero createHero(String heroId, String team, boolean isPlayer, String lane) {
        HeroData d = db.getHero(heroId);
        Hero h = new Hero();
        h.uid = nextUid++;
        h.kind = "hero";
        h.heroId = d.id;
        h.name = d.name;
        h.role = d.role;
        h.archetype = d.archetype;
        h.team = team;
        h.isPlayer = isPlayer;
        h.lane = lane;
        boolean blue = "blue".equals(team);
        h.x = blue ? GameDefs.BLUE_FOUNTAIN_X + (isPlayer ? 2 : ("top".equals(lane) ? -2 : 4))
                : GameDefs.RED_FOUNTAIN_X - ("top".equals(lane) ? 4 : 2);
        h.z = blue ? GameDefs.BLUE_FOUNTAIN_Z - (isPlayer ? 2 : ("top".equals(lane) ? 4 : -1))
                : GameDefs.RED_FOUNTAIN_Z + ("bot".equals(lane) ? 4 : 2);
        h.rotY = blue ? (float) (Math.PI * 0.75) : (float) (-Math.PI * 0.25);
        h.range = d.range;
        h.radius = 0.72f;
        ShopSystem.recalculateStats(h, db, profile, false);
        h.hp = h.maxHp;
        h.mana = h.maxMana;
        return h;
    }

    private void spawnAllTurrets() {
        Object[][] specs = {
                {"blue", "top", "outer", -42f, -14f, false}, {"blue", "top", "inner", -42f, 14f, false},
                {"blue", "mid", "outer", -14f, 14f, false}, {"blue", "mid", "inner", -27f, 27f, false},
                {"blue", "bot", "outer", 14f, 42f, false}, {"blue", "bot", "inner", -14f, 42f, false},
                {"blue", "base", "nexus", GameDefs.BLUE_NEXUS_X, GameDefs.BLUE_NEXUS_Z, true},
                {"red", "top", "outer", -14f, -42f, false}, {"red", "top", "inner", 14f, -42f, false},
                {"red", "mid", "outer", 14f, -14f, false}, {"red", "mid", "inner", 27f, -27f, false},
                {"red", "bot", "outer", 42f, 14f, false}, {"red", "bot", "inner", 42f, -14f, false},
                {"red", "base", "nexus", GameDefs.RED_NEXUS_X, GameDefs.RED_NEXUS_Z, true}
        };
        for (Object[] sp : specs) {
            Turret t = new Turret();
            t.uid = nextUid++; t.kind = "turret";
            t.team = (String) sp[0]; t.lane = (String) sp[1]; t.tier = (String) sp[2];
            t.x = (Float) sp[3]; t.z = (Float) sp[4]; t.nexus = (Boolean) sp[5];
            t.maxHp = t.nexus ? 4200 : 2100; t.hp = t.maxHp;
            t.armor = 30; t.magicRes = 30;
            t.range = t.nexus ? 12.2f : 10.8f;
            t.atk = t.nexus ? 300 : 240;
            t.radius = t.nexus ? 3.85f : 2.05f;
            turrets.add(t);
        }
    }

    private void spawnAllJungle() {
        Object[][] spots = {
                {"bluebuff", "Blue Buff", -24f, 8f, 950f, 130, 165},
                {"redbuff", "Red Buff", -8f, 24f, 950f, 130, 165},
                {"bluebuff", "Blue Buff", 24f, -8f, 950f, 130, 165},
                {"redbuff", "Red Buff", 8f, -24f, 950f, 130, 165},
                {"lord", "Lord of Dawn", -13f, -13f, 2300f, 300, 390}
        };
        for (Object[] s : spots) {
            JungleMob j = new JungleMob();
            j.uid = nextUid++; j.kind = "jungle"; j.team = "neutral";
            j.mobKind = (String) s[0]; j.name = (String) s[1];
            j.x = (Float) s[2]; j.z = (Float) s[3];
            j.homeX = j.x; j.homeZ = j.z;
            j.maxHp = (Float) s[4]; j.hp = j.maxHp;
            j.reward = (Integer) s[5]; j.expReward = (Integer) s[6];
            boolean isLord = "lord".equals(j.mobKind);
            j.armor = isLord ? 26 : 12; j.magicRes = isLord ? 22 : 12;
            j.atk = isLord ? 95 : 42;
            j.radius = isLord ? 2.25f : 1.35f;
            jungle.add(j);
        }
    }

    private void spawnMinionWave() {
        String[] lanes = {"top", "mid", "bot"};
        String[] teams = {"blue", "red"};
        for (String ln : lanes) {
            for (String tm : teams) {
                float[][] pts = GameDefs.getLaneWaypoints(ln, "blue".equals(tm));
                float dx = pts[1][0] - pts[0][0], dz = pts[1][1] - pts[0][1];
                float dl = Math.max(1f, (float) Math.hypot(dx, dz));
                float ux = dx / dl, uz = dz / dl;
                for (int i = 0; i < 3; i++) {
                    Minion m = new Minion();
                    m.uid = nextUid++; m.kind = "minion"; m.team = tm; m.lane = ln;
                    m.isRanged = (i == 2);
                    m.isSiege = (i == 1 && time > 45f);
                    m.pts = pts;
                    float spread = (i - 1) * 1.35f;
                    float fwd = 5.0f + (m.isRanged ? -0.9f : 0.4f);
                    m.x = pts[0][0] + ux * fwd - uz * spread;
                    m.z = pts[0][1] + uz * fwd + ux * spread;
                    m.maxHp = (m.isSiege ? 580 : (m.isRanged ? 290 : 420)) + (float) Math.floor(time * 1.4f);
                    m.hp = m.maxHp; m.armor = 10; m.magicRes = 8;
                    m.atk = m.isSiege ? 42 : (m.isRanged ? 34 : 24);
                    m.range = m.isRanged || m.isSiege ? 5.2f : 1.9f;
                    m.spd = 4.5f; m.radius = 0.55f;
                    minions.add(m);
                }
            }
        }
    }

    /* ==================== SHIELD & 2-PASS SOLID COLLISION ==================== */
    public boolean isNexusShielded(String team) {
        String[] lanes = {"top", "mid", "bot"};
        for (String ln : lanes) {
            boolean hasT = false;
            for (Turret t : turrets) if (t.alive && t.team.equals(team) && t.lane.equals(ln)) { hasT = true; break; }
            if (!hasT) return false;
        }
        return true;
    }

    public boolean isInnerTurretShielded(Turret turret) {
        if (turret == null || !"inner".equals(turret.tier)) return false;
        for (Turret t : turrets) if (t.alive && t.team.equals(turret.team) && t.lane.equals(turret.lane) && "outer".equals(t.tier)) return true;
        return false;
    }

    private void moveWithCollisions(Unit ent, float nx, float nz, float r) {
        for (int pass = 0; pass < 2; pass++) {
            nx = Math.max(-GameDefs.MAP_HALF + 2.2f, Math.min(GameDefs.MAP_HALF - 2.2f, nx));
            nz = Math.max(-GameDefs.MAP_HALF + 2.2f, Math.min(GameDefs.MAP_HALF - 2.2f, nz));
            for (Wall w : walls) {
                float hw = w.hw + r, hd = w.hd + r;
                if (Math.abs(nx - w.x) < hw && Math.abs(nz - w.z) < hd) {
                    float dx = Math.abs(nx - w.x) - hw, dz = Math.abs(nz - w.z) - hd;
                    if (dx > dz) nx = w.x + (nx > w.x ? hw : -hw);
                    else nz = w.z + (nz > w.z ? hd : -hd);
                }
            }
            for (Obstacle ob : obstacles) {
                float dx = nx - ob.x, dz = nz - ob.z, d = (float) Math.hypot(dx, dz), minD = ob.r + r;
                if (d < minD) { if (d < 0.001f) nx = ob.x + minD; else { float p = (minD - d) / d; nx += dx * p; nz += dz * p; } }
            }
            for (Turret t : turrets) {
                if (!t.alive) continue;
                float dx = nx - t.x, dz = nz - t.z, d = (float) Math.hypot(dx, dz), minD = t.radius + r;
                if (d < minD) { if (d < 0.001f) nx = t.x + minD; else { float p = (minD - d) / d; nx += dx * p; nz += dz * p; } }
            }
            for (JungleMob j : jungle) {
                if (!j.alive) continue;
                float dx = nx - j.x, dz = nz - j.z, d = (float) Math.hypot(dx, dz), minD = j.radius + r;
                if (d < minD) { if (d < 0.001f) nx = j.x + minD; else { float p = (minD - d) / d; nx += dx * p; nz += dz * p; } }
            }
            if ("hero".equals(ent.kind)) {
                for (Hero oh : heroes) {
                    if (!oh.alive || oh == ent) continue;
                    float dx = nx - oh.x, dz = nz - oh.z, d = (float) Math.hypot(dx, dz), minD = oh.radius + r;
                    if (d < minD) { if (d < 0.001f) nx = oh.x + minD; else { float p = (minD - d) / d; nx += dx * p; nz += dz * p; } }
                }
            }
        }
        ent.x = nx; ent.z = nz;
    }

    /* ==================== COMBAT, 6-HERO SKILL ENGINE & BLESSINGS ==================== */
    private List<Unit> getEnemiesOf(String team, boolean includeJungle) {
        List<Unit> list = new ArrayList<>();
        for (Hero h : heroes) if (h.alive && !h.team.equals(team) && h.concealTimer <= 0) list.add(h);
        for (Minion m : minions) if (m.alive && !m.team.equals(team)) list.add(m);
        for (Turret t : turrets) if (t.alive && !t.team.equals(team)) list.add(t);
        if (includeJungle) for (JungleMob j : jungle) if (j.alive) list.add(j);
        return list;
    }

    private Unit findBestTarget(Unit attacker, float range, String pref) {
        List<Unit> enemies = getEnemiesOf(attacker.team, true);
        Unit best = null; int bestPrio = 99; float bestHp = Float.MAX_VALUE;
        for (Unit e : enemies) {
            if (Math.hypot(e.x - attacker.x, e.z - attacker.z) > range + e.radius) continue;
            int prio;
            if ("turret".equals(pref)) prio = "turret".equals(e.kind) ? 0 : 2;
            else if ("minion".equals(pref)) prio = ("minion".equals(e.kind) || "jungle".equals(e.kind)) ? 0 : 2;
            else if ("jungle".equals(pref)) prio = "jungle".equals(e.kind) ? 0 : ("hero".equals(e.kind) ? 1 : 2);
            else prio = "hero".equals(e.kind) ? 0 : ("turret".equals(e.kind) ? 1 : 2);
            if (prio < bestPrio || (prio == bestPrio && e.hp < bestHp)) { best = e; bestPrio = prio; bestHp = e.hp; }
        }
        return best;
    }

    private void addVfx(String kind, float x, float y, float z, float rotY, float maxR, float dur, int color) {
        if (vfxList.size() > 140) vfxList.remove(0);
        Vfx v = new Vfx();
        v.kind = kind; v.x = x; v.y = y; v.z = z; v.rotY = rotY; v.maxR = maxR;
        v.life = dur; v.maxLife = dur; v.hexColor = color;
        vfxList.add(v);
    }

    private void addLaser(float x1, float y1, float z1, float x2, float y2, float z2, int color, float dur) {
        Vfx v = new Vfx();
        v.kind = "laser"; v.x = x1; v.y = y1; v.z = z1; v.x2 = x2; v.y2 = y2; v.z2 = z2;
        v.life = dur; v.maxLife = dur; v.hexColor = color;
        vfxList.add(v);
    }

    private void addBurst(float x, float y, float z, int color, int count) {
        for (int i = 0; i < count; i++) {
            Vfx v = new Vfx(); v.kind = "part"; v.x = x; v.y = y; v.z = z;
            float a = (float) (Math.random() * 6.283), sp = 2.5f + (float) Math.random() * 5f;
            v.vx = (float) Math.cos(a) * sp; v.vy = 2.6f + (float) Math.random() * 4f; v.vz = (float) Math.sin(a) * sp;
            v.life = 0.42f; v.maxLife = 0.42f; v.hexColor = color;
            vfxList.add(v);
        }
    }

    private void addDashTrail(float x1, float z1, float x2, float z2, int color, int steps) {
        for (int i = 0; i < steps; i++) {
            float f = (float) i / steps;
            addVfx("dash", x1 + (x2 - x1) * f, 1.0f, z1 + (z2 - z1) * f, 0, 0.5f, 0.30f, color);
        }
    }

    private void addFloat(float x, float y, float z, String txt, int color, float sizeSp) {
        if (floats.size() > 38) floats.remove(0);
        FloatText f = new FloatText();
        f.x = x; f.y = y; f.z = z; f.text = txt; f.color = color; f.sizeSp = sizeSp;
        f.life = 0.9f; f.maxLife = 0.9f;
        floats.add(f);
    }

    private void fireProjectile(Unit atk, Unit tgt, float speed, float dmg, int color,
                                DamageCalculator.DamageType type, float stunDur, boolean isOrb, boolean canCrit) {
        Projectile p = new Projectile();
        p.attacker = atk; p.target = tgt;
        p.x = atk.x; p.y = "turret".equals(atk.kind) ? 4.2f : 1.35f; p.z = atk.z;
        p.speed = speed; p.dmg = dmg; p.hexColor = color;
        p.dmgType = type; p.stunDur = stunDur; p.isOrb = isOrb; p.canCrit = canCrit;
        projectiles.add(p);
    }

    public synchronized boolean performBasicAttack(Hero h, String pref) {
        if (h == null || !h.alive || h.stunTimer > 0 || h.atkCd > 0) return false;
        Unit tgt = findBestTarget(h, h.range, pref != null ? pref : "auto");
        if (tgt == null) return false;
        float buffMult = h.buffTimer > 0 ? 1.25f : 1f;
        h.rotY = (float) Math.atan2(tgt.x - h.x, tgt.z - h.z);
        h.facingLeft = Math.sin(h.rotY) < 0;
        h.atkCd = 1f / (h.atkSpd * (h.moonArrowTimer > 0 ? 1.45f : 1f) * buffMult);
        h.attackAnim = 0.30f;
        h.recallTimer = 0;
        h.concealTimer = 0; // Attacking breaks stealth!

        boolean magicBasic = "mage".equals(h.archetype) || "support".equals(h.archetype);
        if (h.range > 4f) {
            if (h.isPlayer) sound.playSfx(magicBasic ? "magic" : "arrow", 0.36f, 80);
            int col = "support".equals(h.archetype) ? 0xFEF08A : ("mage".equals(h.archetype) ? 0xC084FC : 0x38BDF8);
            fireProjectile(h, tgt, 24, (magicBasic ? (h.atk + h.mag * 0.25f) : h.atk) * buffMult, col,
                    magicBasic ? DamageCalculator.DamageType.MAGIC : DamageCalculator.DamageType.PHYSICAL, 0, false, !magicBasic);
            if (h.moonArrowTimer > 0) {
                int extra = 0;
                for (Unit ex : getEnemiesOf(h.team, true)) {
                    if (ex != tgt && Math.hypot(ex.x - h.x, ex.z - h.z) <= h.range + 1f) {
                        fireProjectile(h, ex, 24, h.atk * 0.65f, 0xE0F2FE, DamageCalculator.DamageType.PHYSICAL, 0, false, true);
                        if (++extra >= 2) break;
                    }
                }
            }
        } else {
            if (h.isPlayer) sound.playSfx("sword", 0.38f, 90);
            applyDamage(h, tgt, h.atk * buffMult, DamageCalculator.DamageType.PHYSICAL, true);
            int col = "assassin".equals(h.archetype) ? 0xC084FC : ("fighter".equals(h.archetype) ? 0xFB923C : 0xFACC15);
            addVfx("slash", h.x, 1.15f, h.z, h.rotY, 2.5f, 0.22f, col);
            addVfx("ring", tgt.x, 0.22f, tgt.z, 0, 1.3f, 0.22f, col);
        }

        // Windtalker Typhoon Spark passive
        if (h.hasItem("windtalker") && Math.random() < 0.32) {
            applyDamage(h, tgt, 85 + h.lvl * 10, DamageCalculator.DamageType.MAGIC, false);
            addLaser(h.x, 1.4f, h.z, tgt.x, 1.2f, tgt.z, 0x7DD3FC, 0.16f);
        }
        return true;
    }

    /** Active Blessing Skill Button: Bloody Retribution, Flame Retribution, or Roam Conceal! */
    public synchronized boolean triggerBlessingSkill() {
        Hero h = player;
        if (h == null || !h.alive || h.blessingActiveSkill == null || h.blessingActiveSkill.isEmpty() || h.blessingCd > 0) return false;

        if ("conceal".equals(h.blessingActiveSkill)) {
            h.blessingCd = 28f;
            sound.playSfx("magic", 0.55f, 60);
            addVfx("dome", h.x, 0.1f, h.z, 0, 5.2f, 0.55f, 0x38BDF8);
            addVfx("ring", h.x, 0.25f, h.z, 0, 5.5f, 0.50f, 0x7DD3FC);
            for (Hero ally : heroes) {
                if (ally.alive && ally.team.equals(h.team) && Math.hypot(ally.x - h.x, ally.z - h.z) <= 8.5f) {
                    ally.concealTimer = 4.5f;
                    addFloat(ally.x, 2.8f, ally.z, "CONCEAL STEALTH!", 0xFF7DD3FC, 14);
                }
            }
            return true;
        }

        // Jungle Retribution (Bloody or Flame)
        Unit tgt = findBestTarget(h, 8.8f, "jungle");
        if (tgt == null) {
            addFloat(h.x, 2.6f, h.z, "Tidak ada target Retribution!", 0xFFFCA5A5, 12);
            return false;
        }
        h.blessingCd = 22f;
        boolean isJungle = "jungle".equals(tgt.kind);
        float trueDmg = (340f + h.lvl * 45f) * (isJungle ? 2.2f : 1.0f);
        int col = "bloody_retri".equals(h.blessingActiveSkill) ? 0xEF4444 : 0xF97316;

        sound.playSfx("thunder", 0.62f, 60);
        addLaser(h.x, 1.8f, h.z, tgt.x, 1.4f, tgt.z, col, 0.32f);
        addVfx("pillar", tgt.x, 0, tgt.z, 0, 1.4f, 0.36f, col);
        applyDamage(h, tgt, trueDmg, DamageCalculator.DamageType.TRUE, false);

        if ("bloody_retri".equals(h.blessingActiveSkill)) {
            float heal = Math.min(h.maxHp * 0.25f, trueDmg * 0.35f);
            h.hp = Math.min(h.maxHp, h.hp + heal);
            addFloat(h.x, 2.8f, h.z, "BLOODY RETRI +" + (int) heal + " HP!", 0xFF4ADE80, 14);
        } else {
            h.flameStealTimer = 4.5f;
            addFloat(h.x, 2.8f, h.z, "FLAME RETRI +ATK!", 0xFFFB923C, 14);
        }
        return true;
    }

    public synchronized boolean castSkill(Hero h, int idx, Float forcedRotY) {
        if (h == null || !h.alive || h.stunTimer > 0 || idx < 0 || idx > 2) return false;
        HeroData def = db.getHero(h.heroId);
        if (def == null || def.skills[idx] == null) return false;
        HeroData.SkillData sk = def.skills[idx];
        if (h.skCds[idx] > 0 || h.mana < sk.mana) return false;

        h.mana -= sk.mana;
        h.skCds[idx] = Math.max(2.5f, sk.cd - (h.skLvls[idx] - 1) * 0.6f);
        h.attackAnim = 0.44f;
        h.skillAnim = (idx == 2) ? 0.65f : 0.48f;
        h.skillAnimIdx = idx;
        h.recallTimer = 0;
        h.concealTimer = 0;
        if (h.hasItem("endless_battle")) h.endlessProcTimer = 3.5f;

        float lvlScale = 1f + (h.skLvls[idx] - 1) * 0.22f;
        float formulaDmg = (sk.baseDmg + h.atk * sk.physRatio + h.mag * sk.magRatio) * lvlScale;
        DamageCalculator.DamageType dType = sk.magRatio > 0 ? DamageCalculator.DamageType.MAGIC : DamageCalculator.DamageType.PHYSICAL;

        Unit tgt = findBestTarget(h, h.range + 4.8f, "auto");
        if (forcedRotY != null) h.rotY = forcedRotY;
        else if (tgt != null) h.rotY = (float) Math.atan2(tgt.x - h.x, tgt.z - h.z);
        h.facingLeft = Math.sin(h.rotY) < 0;
        float fx = (float) Math.sin(h.rotY), fz = (float) Math.cos(h.rotY);

        if (idx == 2 && (h.isPlayer || (player != null && Math.hypot(h.x - player.x, h.z - player.z) < 24))) {
            sound.playHeroUlt(h.heroId);
            if (h.isPlayer) shake = Math.max(shake, 8f);
        }

        String arch = h.archetype;
        if ("tank".equals(arch)) {
            if (idx == 0) {
                sound.playSfx("explosion", 0.54f, 60);
                for (int i = 1; i <= 6; i++) {
                    float side = (i % 2 == 0 ? 1f : -1f) * 0.42f;
                    Vfx sp = new Vfx(); sp.kind = "spike";
                    sp.x = h.x + fx * (i * 1.05f) - fz * side; sp.y = 0.75f; sp.z = h.z + fz * (i * 1.05f) + fx * side;
                    sp.scale = 0.75f + i * 0.1f; sp.life = 0.52f; sp.maxLife = 0.52f; sp.hexColor = 0xF59E0B;
                    vfxList.add(sp);
                }
                addVfx("slash", h.x + fx * 1.6f, 1.15f, h.z + fz * 1.6f, h.rotY, 4.4f, 0.28f, 0xF59E0B);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - (h.x + fx * 2.8f), e.z - (h.z + fz * 2.8f)) <= 4.7f) {
                        e.slowTimer = 2.2f; applyDamage(h, e, formulaDmg, dType, false);
                    }
            } else if (idx == 1) {
                float ox = h.x, oz = h.z;
                moveWithCollisions(h, h.x + fx * 6.2f, h.z + fz * 6.2f, h.radius);
                addDashTrail(ox, oz, h.x, h.z, 0xFACC15, 6);
                sound.playSfx("hitMetal", 0.58f, 60);
                addVfx("dome", h.x, 0.1f, h.z, 0, 3.6f, 0.36f, 0xFDE047);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 4.0f) { e.stunTimer = Math.max(e.stunTimer, 0.9f); applyDamage(h, e, formulaDmg, dType, false); }
            } else {
                sound.playSfx("thunder", 0.68f, 60);
                for (int r = 0; r < 3; r++) addVfx("implode", h.x, 0.25f + r * 0.35f, h.z, 0, 6.2f, 0.46f + r * 0.08f, 0xFACC15);
                addVfx("pillar", h.x, 0, h.z, 0, 2.4f, 0.48f, 0xFACC15);
                addVfx("dome", h.x, 0.1f, h.z, 0, 6.0f, 0.55f, 0xF59E0B);
                for (Unit e : getEnemiesOf(h.team, true)) {
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 6.0f) {
                        if ("hero".equals(e.kind) || "minion".equals(e.kind))
                            moveWithCollisions(e, e.x + (h.x - e.x) * 0.55f, e.z + (h.z - e.z) * 0.55f, e.radius);
                        e.stunTimer = Math.max(e.stunTimer, 1.85f);
                        applyDamage(h, e, formulaDmg, dType, false);
                    }
                }
            }
        } else if ("assassin".equals(arch)) {
            if (idx == 0) { // Phantom Dash
                float ox = h.x, oz = h.z;
                moveWithCollisions(h, h.x + fx * 6.8f, h.z + fz * 6.8f, h.radius);
                addDashTrail(ox, oz, h.x, h.z, 0x9333EA, 6);
                sound.playSfx("sword", 0.55f, 60);
                addVfx("slash", h.x, 1.15f, h.z, h.rotY, 3.8f, 0.25f, 0xC084FC);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 4.0f) applyDamage(h, e, formulaDmg, dType, true);
            } else if (idx == 1) { // Shadow Slash 360
                sound.playSfx("hitMetal", 0.54f, 60);
                addVfx("slash", h.x, 1.15f, h.z, h.rotY, 4.4f, 0.28f, 0xC084FC);
                addVfx("slash", h.x, 1.15f, h.z, h.rotY + 3.14f, 4.4f, 0.28f, 0x6D28D9);
                addVfx("ring", h.x, 0.22f, h.z, 0, 4.5f, 0.34f, 0xC084FC);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 4.6f) { e.slowTimer = 2.0f; applyDamage(h, e, formulaDmg, dType, true); }
            } else { // Eclipse Execution (Blink to target + massive shadow explosion!)
                float ox = h.x, oz = h.z;
                float tx = (tgt != null) ? tgt.x - fx * 1.4f : h.x + fx * 7.2f;
                float tz = (tgt != null) ? tgt.z - fz * 1.4f : h.z + fz * 7.2f;
                moveWithCollisions(h, tx, tz, h.radius);
                addDashTrail(ox, oz, h.x, h.z, 0xA855F7, 6);
                sound.playSfx("explosion", 0.66f, 60);
                addVfx("pillar", h.x, 0, h.z, 0, 2.2f, 0.46f, 0x9333EA);
                addVfx("dome", h.x, 0.1f, h.z, 0, 5.2f, 0.48f, 0xC084FC);
                addBurst(h.x, 1.4f, h.z, 0xC084FC, 16);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 5.2f) applyDamage(h, e, formulaDmg, dType, true);
            }
        } else if ("mage".equals(arch)) {
            if (idx == 0) {
                float tx = h.x + fx * 4.8f, tz = h.z + fz * 4.8f;
                sound.playSfx("thunder", 0.48f, 60);
                for (int i = 0; i < 5; i++) {
                    float a = h.rotY + ((i / 4f) - 0.5f) * 1.15f;
                    addLaser(h.x, 1.7f, h.z, h.x + (float) Math.sin(a) * 6.8f, 0.8f, h.z + (float) Math.cos(a) * 6.8f, (i % 2 == 0) ? 0xC084FC : 0xF97316, 0.28f);
                }
                addVfx("ring", tx, 0.22f, tz, 0, 4.8f, 0.38f, 0xC084FC);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - tx, e.z - tz) <= 5.0f) applyDamage(h, e, formulaDmg, dType, false);
            } else if (idx == 1) {
                sound.playSfx("magic", 0.56f, 60);
                addVfx("ring", h.x, 0.22f, h.z, 0, 2.2f, 0.28f, 0xFDE047);
                if (tgt != null) fireProjectile(h, tgt, 21, formulaDmg, 0xFDE047, dType, 1.65f, true, false);
            } else {
                float tx = (forcedRotY == null && tgt != null) ? tgt.x : h.x + fx * 6.8f;
                float tz = (forcedRotY == null && tgt != null) ? tgt.z : h.z + fz * 6.8f;
                sound.playSfx("thunder", 0.72f, 60);
                for (int b = 0; b < 5; b++) {
                    float ox = (b == 0) ? 0 : ((float) Math.random() - 0.5f) * 3.4f;
                    float oz = (b == 0) ? 0 : ((float) Math.random() - 0.5f) * 3.4f;
                    addLaser(tx + ox * 1.4f, 16f, tz + oz * 1.4f, tx + ox, 0.3f, tz + oz, (b % 2 == 0) ? 0xFDE047 : 0xC084FC, 0.34f);
                }
                addVfx("pillar", tx, 0, tz, 0, 2.5f, 0.48f, 0xFDE047);
                addVfx("dome", tx, 0.1f, tz, 0, 5.4f, 0.52f, 0xC084FC);
                addBurst(tx, 1.8f, tz, 0xFDE047, 14);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - tx, e.z - tz) <= 5.6f) applyDamage(h, e, formulaDmg, dType, false);
            }
        } else if ("marksman".equals(arch)) {
            if (idx == 0) {
                h.moonArrowTimer = 5.5f;
                sound.playSfx("chime", 0.5f, 60);
                addVfx("ring", h.x, 0.22f, h.z, 0, 3.2f, 0.40f, 0x38BDF8);
                if (h.isPlayer) addFloat(h.x, 2.9f, h.z, "MULTI-ARROW 3x!", 0xFF7DD3FC, 15);
            } else if (idx == 1) {
                float tx = (forcedRotY == null && tgt != null) ? tgt.x : h.x + fx * 6.8f;
                float tz = (forcedRotY == null && tgt != null) ? tgt.z : h.z + fz * 6.8f;
                sound.playSfx("arrow", 0.58f, 60);
                addVfx("dome", tx, 0.1f, tz, 0, 4.4f, 0.45f, 0x38BDF8);
                addVfx("ring", tx, 0.22f, tz, 0, 4.6f, 0.50f, 0xE0F2FE);
                for (int i = 0; i < 16; i++) {
                    float a = (float) (Math.random() * 6.283), r = (float) Math.random() * 4.0f;
                    Vfx ar = new Vfx(); ar.kind = "arrow";
                    ar.x = tx + (float) Math.cos(a) * r; ar.y = 8.5f + (float) Math.random() * 4.5f;
                    ar.z = tz + (float) Math.sin(a) * r; ar.vy = -28f;
                    ar.life = 0.42f; ar.maxLife = 0.42f; ar.hexColor = 0x7DD3FC;
                    vfxList.add(ar);
                }
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - tx, e.z - tz) <= 4.6f) { e.slowTimer = 2.4f; applyDamage(h, e, formulaDmg, dType, false); }
            } else {
                h.buffTimer = 7.0f; h.moonArrowTimer = 7.0f;
                sound.playSfx("levelup", 0.6f, 60);
                addVfx("pillar", h.x, 0, h.z, 0, 1.6f, 0.46f, 0x38BDF8);
                addVfx("dome", h.x, 0.1f, h.z, 0, 4.0f, 0.46f, 0xE0F2FE);
                if (h.isPlayer) addFloat(h.x, 3.1f, h.z, "MOONLIGHT OVERDRIVE!", 0xFFFDE047, 16);
            }
        } else if ("support".equals(arch)) {
            if (idx == 0) { // Light Smite
                float tx = (forcedRotY == null && tgt != null) ? tgt.x : h.x + fx * 5.8f;
                float tz = (forcedRotY == null && tgt != null) ? tgt.z : h.z + fz * 5.8f;
                sound.playSfx("magic", 0.52f, 60);
                addVfx("pillar", tx, 0, tz, 0, 1.6f, 0.40f, 0xFEF08A);
                addVfx("ring", tx, 0.22f, tz, 0, 4.2f, 0.38f, 0xFDE047);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - tx, e.z - tz) <= 4.4f) { e.slowTimer = 2.2f; applyDamage(h, e, formulaDmg, dType, false); }
            } else if (idx == 1) { // Sanctuary Team Heal!
                sound.playSfx("chime", 0.58f, 60);
                addVfx("dome", h.x, 0.1f, h.z, 0, 6.2f, 0.52f, 0x4ADE80);
                addVfx("ring", h.x, 0.22f, h.z, 0, 6.4f, 0.50f, 0x86EFAC);
                float healAmt = (240f + h.mag * 1.4f) * lvlScale * (h.hasItem("oracle") ? 1.3f : 1f);
                for (Hero ally : heroes) {
                    if (ally.alive && ally.team.equals(h.team) && Math.hypot(ally.x - h.x, ally.z - h.z) <= 8.0f) {
                        ally.hp = Math.min(ally.maxHp, ally.hp + healAmt);
                        ally.buffTimer = Math.max(ally.buffTimer, 3.0f);
                        addFloat(ally.x, 2.7f, ally.z, "+" + (int) healAmt + " HEAL!", 0xFF4ADE80, 14);
                    }
                }
            } else { // Divine Aegis Ultimate: Team Shield + Heal + Enemy Stun!
                sound.playSfx("levelup", 0.68f, 60);
                addVfx("pillar", h.x, 0, h.z, 0, 2.8f, 0.55f, 0xFEF08A);
                addVfx("dome", h.x, 0.1f, h.z, 0, 7.2f, 0.62f, 0x7DD3FC);
                float shAmt = (380f + h.mag * 1.6f) * lvlScale * (h.hasItem("oracle") ? 1.3f : 1f);
                for (Hero ally : heroes) {
                    if (ally.alive && ally.team.equals(h.team) && Math.hypot(ally.x - h.x, ally.z - h.z) <= 9.0f) {
                        ally.shieldHp = Math.max(ally.shieldHp, shAmt);
                        ally.hp = Math.min(ally.maxHp, ally.hp + shAmt * 0.5f);
                        addFloat(ally.x, 2.9f, ally.z, "DIVINE SHIELD +" + (int) shAmt, 0xFFFEF08A, 15);
                    }
                }
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 6.2f) { e.stunTimer = Math.max(e.stunTimer, 1.5f); applyDamage(h, e, formulaDmg, dType, false); }
            }
        } else { // Fighter (Valen Fiery Gauntlets)
            if (idx == 0) {
                float ox = h.x, oz = h.z;
                moveWithCollisions(h, h.x + fx * 5.6f, h.z + fz * 5.6f, h.radius);
                addDashTrail(ox, oz, h.x, h.z, 0xFB923C, 5);
                sound.playSfx("sword", 0.55f, 60);
                addVfx("slash", h.x, 1.15f, h.z, h.rotY, 3.8f, 0.26f, 0xFB923C);
                addVfx("dome", h.x, 0.1f, h.z, 0, 3.6f, 0.38f, 0xF97316);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 4.1f) applyDamage(h, e, formulaDmg, dType, false);
            } else if (idx == 1) {
                sound.playSfx("hitMetal", 0.52f, 60);
                addVfx("slash", h.x, 1.15f, h.z, h.rotY, 4.5f, 0.30f, 0xFDE047);
                addVfx("slash", h.x, 1.15f, h.z, h.rotY + 3.14f, 4.5f, 0.30f, 0xF97316);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 4.6f) applyDamage(h, e, formulaDmg, dType, false);
            } else {
                sound.playSfx("explosion", 0.62f, 60);
                Vfx wv = new Vfx(); wv.kind = "wave"; wv.x = h.x + fx * 1.2f; wv.y = 1.1f; wv.z = h.z + fz * 1.2f;
                wv.rotY = h.rotY; wv.vx = fx * 18f; wv.vz = fz * 18f;
                wv.maxR = 3.2f; wv.life = 0.48f; wv.maxLife = 0.48f; wv.hexColor = 0xF97316;
                vfxList.add(wv);
                addVfx("pillar", h.x + fx * 3.8f, 0, h.z + fz * 3.8f, 0, 2.0f, 0.45f, 0xF97316);
                addVfx("dome", h.x + fx * 3.8f, 0.1f, h.z + fz * 3.8f, 0, 5.4f, 0.48f, 0xFACC15);
                h.hp = Math.min(h.maxHp, h.hp + 280f * (h.hasItem("oracle") ? 1.3f : 1f));
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - (h.x + fx * 3.8f), e.z - (h.z + fz * 3.8f)) <= 6.2f) applyDamage(h, e, formulaDmg, dType, false);
            }
        }
        return true;
    }

    public synchronized void triggerRecall() {
        if (player == null || !player.alive || player.recallTimer > 0) return;
        player.recallTimer = 3.5f; sound.playSfx("magic", 0.38f, 100);
    }

    public synchronized void triggerRegen() {
        if (player == null || !player.alive || player.regenCd > 0) return;
        player.regenTimer = 5.0f; player.regenCd = 28f;
        sound.playSfx("chime", 0.42f, 100);
        addVfx("ring", player.x, 0.22f, player.z, 0, 2.2f, 0.35f, 0x4ADE80);
    }

    public synchronized void triggerFlicker() {
        if (player == null || !player.alive || player.flickerCd > 0) return;
        player.flickerCd = 25f;
        float ox = player.x, oz = player.z;
        moveWithCollisions(player, player.x + (float) Math.sin(player.rotY) * 7.2f, player.z + (float) Math.cos(player.rotY) * 7.2f, player.radius);
        addDashTrail(ox, oz, player.x, player.z, 0xFDE047, 4);
        addVfx("pillar", player.x, 0, player.z, 0, 0.9f, 0.35f, 0xFDE047);
        sound.playSfx("magic", 0.45f, 80);
    }

    public synchronized void upgradeSkill(int idx) {
        if (player == null || idx < 0 || idx > 2) return;
        if (player.skillPts > 0 && player.skLvls[idx] < 4) { player.skillPts--; player.skLvls[idx]++; sound.playSfx("chime", 0.45f, 50); }
    }

    public synchronized void sendPing(String kind) {
        if (player == null || !running) return;
        sound.playSfx("bell", 0.44f, 120);
        int col = "attack".equals(kind) ? 0xFFEF4444 : ("retreat".equals(kind) ? 0xFFFACC15 : 0xFF38BDF8);
        String msg = "attack".equals(kind) ? "SERANG!" : ("retreat".equals(kind) ? "MUNDUR!" : "KUMPUL!");
        addVfx("ring", player.x, 0.22f, player.z, 0, 5.0f, 0.70f, col & 0xFFFFFF);
        addFloat(player.x, 3.2f, player.z, msg, col, 15);
        PingMark pm = new PingMark(); pm.x = player.x; pm.z = player.z; pm.color = col; pm.life = 3.5f;
        pings.add(pm);
        if ("gather".equals(kind) || "attack".equals(kind)) { rallyX = player.x; rallyZ = player.z; rallyTimer = 11f; }
        else rallyTimer = 0;
    }

    public synchronized ItemData getRecommendedQuickBuy() {
        return ShopSystem.getRecommendedItem(player, db);
    }

    public synchronized boolean buyItemFor(Hero h, ItemData it) {
        if (!ShopSystem.buyItem(h, it, db, profile)) return false;
        if (h.isPlayer) {
            sound.playSfx("coin", 0.48f, 60);
            addVfx("ring", h.x, 0.22f, h.z, 0, 2.2f, 0.30f, 0xFDE047);
            addFloat(h.x, 2.8f, h.z, "+ " + it.name, 0xFFFDE047, 14);
            if (listener != null) listener.onShopChanged();
        }
        return true;
    }

    private void grantExpGold(Hero h, float exp, float gold) {
        if (h == null) return;
        h.gold += gold; h.totalGoldEarnedHero += gold;
        if (h.isPlayer) totalGoldEarned += gold;
        h.exp += exp;
        while (h.exp >= h.maxExp && h.lvl < 15) {
            h.exp -= h.maxExp; h.lvl++; h.maxExp = Math.round(h.maxExp * 1.25f);
            h.skillPts++;
            ShopSystem.recalculateStats(h, db, profile, true);
            if (h.isPlayer) {
                sound.playSfx("levelup", 0.48f, 100);
                addVfx("pillar", h.x, 0, h.z, 0, 0.9f, 0.42f, 0xFDE047);
                addFloat(h.x, 3.2f, h.z, "LEVEL UP! Lv." + h.lvl, 0xFFFDE047, 17);
            } else {
                int idx = h.lvl % 3;
                if (h.skLvls[idx] < 4) h.skLvls[idx]++;
            }
        }
        if (!h.isPlayer) {
            ItemData rec = ShopSystem.getRecommendedItem(h, db);
            if (rec != null) buyItemFor(h, rec);
        }
    }

    private void applyDamage(Unit attacker, Unit target, float rawDmg, DamageCalculator.DamageType type, boolean canCrit) {
        if (target == null || !target.alive || target.hp <= 0) return;

        // Anti-Backdoor Turret & Base Nexus Shields
        if ("turret".equals(target.kind)) {
            Turret tt = (Turret) target;
            if (tt.nexus && isNexusShielded(tt.team)) {
                rawDmg *= 0.08f;
                if (attacker instanceof Hero && ((Hero) attacker).isPlayer)
                    addFloat(tt.x, 4.4f, tt.z, "HANCURKAN TURRET LANE DULU!", 0xFFFDE047, 13);
            } else if (isInnerTurretShielded(tt)) {
                rawDmg *= 0.32f;
                if (attacker instanceof Hero && ((Hero) attacker).isPlayer)
                    addFloat(tt.x, 4.2f, tt.z, "TURRET LUAR MASIH AKTIF!", 0xFFFBBF24, 12);
            } else if (attacker instanceof Hero) {
                boolean hasMinions = false;
                for (Minion m : minions) if (m.alive && m.team.equals(attacker.team) && Math.hypot(m.x - tt.x, m.z - tt.z) <= tt.range + 1.2f) { hasMinions = true; break; }
                if (!hasMinions) rawDmg *= 0.45f;
            }
        }

        DamageCalculator.Result res = DamageCalculator.compute(attacker, target, rawDmg, type, canCrit);
        int dealt = res.finalDamage;
        target.hp -= dealt;

        // Track Match Analytics
        if (attacker instanceof Hero) {
            Hero ah = (Hero) attacker;
            if ("turret".equals(target.kind)) ah.turretDamage += (dealt + res.shieldAbsorbed);
            else ah.damageDealt += (dealt + res.shieldAbsorbed);
        }
        if (target instanceof Hero) ((Hero) target).damageTaken += (dealt + res.shieldAbsorbed);

        // Turret Aggro Switch on Hero-vs-Hero damage inside turret range
        if (attacker instanceof Hero && target instanceof Hero && !attacker.team.equals(target.team)) {
            for (Turret t : turrets) {
                if (t.alive && t.team.equals(target.team) && Math.hypot(attacker.x - t.x, attacker.z - t.z) <= t.range) {
                    t.aggroHero = (Hero) attacker; t.aggroTimer = 3.5f;
                }
            }
        }

        if (target.recallTimer > 0) target.recallTimer = 0;

        if (attacker instanceof Hero && ((Hero) attacker).lifesteal > 0 && !"turret".equals(target.kind)) {
            Hero ah = (Hero) attacker;
            float lsBoost = ah.hasItem("oracle") ? 1.3f : 1f;
            ah.hp = Math.min(ah.maxHp, ah.hp + Math.round(dealt * ah.lifesteal * lsBoost));
        }

        if ((attacker instanceof Hero && ((Hero) attacker).isPlayer) || (target instanceof Hero && ((Hero) target).isPlayer)) {
            if (res.triggeredAthena) addFloat(target.x, 2.8f, target.z, "ATHENA SHIELD!", 0xFF38BDF8, 12);
            if (res.triggeredDireHit) addFloat(target.x, 2.7f, target.z, "DIRE HIT!", 0xFFF97316, 13);
            int col = type == DamageCalculator.DamageType.TRUE ? 0xFFFFFFFF
                    : (res.isCrit ? 0xFFFDE047 : (type == DamageCalculator.DamageType.MAGIC ? 0xFFC084FC : 0xFFF8FAFC));
            addFloat(target.x, 2.2f, target.z, (res.isCrit ? "CRIT -" : "-") + (dealt + res.shieldAbsorbed), col, res.isCrit ? 15 : 13);
        }

        // Immortality Unique Passive: Revive once every 90s!
        if (target.hp <= 0 && target instanceof Hero) {
            Hero th = (Hero) target;
            if (th.hasItem("immortality") && th.immortalCd <= 0) {
                th.immortalCd = 90f;
                th.hp = th.maxHp * 0.32f;
                th.shieldHp = Math.max(th.shieldHp, 360f);
                addVfx("pillar", th.x, 0, th.z, 0, 1.8f, 0.55f, 0xFDE047);
                addFloat(th.x, 3.0f, th.z, "IMMORTALITY REVIVE!", 0xFFFDE047, 16);
                sound.playSfx("levelup", 0.6f, 60);
                return;
            }
        }

        if (target.hp <= 0) handleKill(attacker, target);
    }

    private void handleKill(Unit killer, Unit victim) {
        victim.alive = false; victim.hp = 0;
        if ("minion".equals(victim.kind)) {
            if (killer instanceof Hero) {
                Hero kh = (Hero) killer; grantExpGold(kh, 45, 34);
                if (kh.isPlayer) { sound.playSfx("coin", 0.30f, 80); addFloat(victim.x, 1.8f, victim.z, "+34g", 0xFFFDE047, 13); }
            }
            addBurst(victim.x, 0.8f, victim.z, "blue".equals(victim.team) ? 0x38BDF8 : 0xF87171, 6);
        } else if ("jungle".equals(victim.kind)) {
            JungleMob jm = (JungleMob) victim;
            jm.respawn = "lord".equals(jm.mobKind) ? 45f : 32f;
            if (killer instanceof Hero) {
                Hero kh = (Hero) killer; grantExpGold(kh, jm.expReward, jm.reward); kh.buffTimer = 28f;
                if ("lord".equals(jm.mobKind)) {
                    shake = 10f;
                    announce("LORD SLAIN!", kh.name + " mendapatkan Buff Lord untuk seluruh tim!", "blue".equals(kh.team), "lord");
                    for (Hero ally : heroes) if (ally.team.equals(kh.team)) { ally.buffTimer = 30f; grantExpGold(ally, 150, 150); }
                    sound.playSfx("bell", 0.55f, 100);
                } else if (kh.isPlayer) {
                    sound.playSfx("coin", 0.45f, 80);
                    addFloat(jm.x, 2.4f, jm.z, "+" + jm.reward + "g BUFF!", 0xFF7DD3FC, 15);
                }
            }
            addBurst(jm.x, 1.4f, jm.z, 0xFACC15, 14);
        } else if ("turret".equals(victim.kind)) {
            Turret tt = (Turret) victim;
            shake = 12f; sound.playSfx("explosion", 0.65f, 100);
            addVfx("ring", tt.x, 0.25f, tt.z, 0, 6.5f, 0.5f, 0xFB923C);
            addBurst(tt.x, 2.5f, tt.z, 0xFB923C, 20);
            if (tt.nexus) { endMatch("red".equals(tt.team)); return; }
            if ("red".equals(tt.team)) turretsDestroyed++;
            boolean kBlue = "red".equals(tt.team);
            announce("TURRET DESTROYED!", "Turret " + (kBlue ? "Tim Merah" : "Tim Biru") + " diruntuhkan!", kBlue, "turret");
            for (Hero h : heroes) if (h.team.equals(kBlue ? "blue" : "red")) grantExpGold(h, 120, 145);
        } else if ("hero".equals(victim.kind)) {
            Hero vh = (Hero) victim;
            vh.deaths++; vh.streak = 0; vh.respawnTimer = 6f + Math.min(10f, (float) Math.floor(vh.lvl * 0.8f));
            addBurst(vh.x, 1.4f, vh.z, "blue".equals(vh.team) ? 0x38BDF8 : 0xEF4444, 16);
            sound.playSfx("explosion", 0.48f, 80);
            if ("red".equals(vh.team)) blueScore++; else redScore++;
            if (killer instanceof Hero) {
                Hero kh = (Hero) killer; kh.kills++; kh.streak++;
                kh.multiKill = kh.multiTimer > 0 ? kh.multiKill + 1 : 1; kh.multiTimer = 9.0f;
                grantExpGold(kh, 165, 220);
                if (kh.isPlayer) sound.playSfx("chime", 0.5f, 80);
                String title = "ENEMY SLAIN!", vKey = "slain";
                if (!firstBlood) { firstBlood = true; title = "FIRST BLOOD!"; vKey = "firstblood"; }
                else if (kh.multiKill == 2) { title = "DOUBLE KILL!"; vKey = "double"; }
                else if (kh.multiKill == 3) { title = "TRIPLE KILL!"; vKey = "triple"; }
                else if (kh.multiKill == 4) { title = "MANIAC!"; vKey = "maniac"; }
                else if (kh.multiKill >= 5) { title = "SAVAGE!"; vKey = "savage"; }
                else if (vh.isPlayer) { title = "YOU HAVE BEEN SLAIN"; vKey = "ally_slain"; }
                announce(title, kh.name + " mengeliminasi " + vh.name + "!", "blue".equals(kh.team), vKey);
            }
        }
    }

    private void announce(String title, String sub, boolean isBlue, String voiceKey) {
        if (voiceKey != null) sound.enqueueVoice(voiceKey);
        if (listener != null) listener.onAnnounce(title, sub, isBlue);
    }

    private void computeMatchMedals() {
        Hero bestBlue = null, bestRed = null;
        for (Hero h : heroes) {
            float kda = (h.kills * 2.2f + h.assists * 1.1f) / Math.max(1f, h.deaths + 0.6f);
            float dmgF = Math.min(4.0f, (h.damageDealt + h.turretDamage * 1.3f) / 3800f);
            float tankF = Math.min(2.0f, h.damageTaken / 4500f);
            float score = Math.min(14.5f, Math.max(3.8f, 4.8f + kda * 1.25f + dmgF + tankF));
            h.ratingScore = Math.round(score * 10f) / 10f;
            h.isMvp = false;
            h.medalLabel = score >= 8.8f ? "GOLD" : (score >= 6.4f ? "SILVER" : "BRONZE");
            if ("blue".equals(h.team)) { if (bestBlue == null || h.ratingScore > bestBlue.ratingScore) bestBlue = h; }
            else { if (bestRed == null || h.ratingScore > bestRed.ratingScore) bestRed = h; }
        }
        if (bestBlue != null) { bestBlue.isMvp = true; bestBlue.medalLabel = "MVP"; }
        if (bestRed != null) { bestRed.isMvp = true; bestRed.medalLabel = "MVP"; }
    }

    private void endMatch(boolean isVictory) {
        ended = true; running = false; lastVictory = isVictory; mapPanActive = false;
        computeMatchMedals();
        if (profile != null && player != null) lastRewards = profile.recordMatchResult(isVictory, player.isMvp && isVictory, player.kills, turretsDestroyed);
        sound.clearVoiceQueue();
        sound.playSfx(isVictory ? "victory" : "explosion", 0.65f, 50);
        sound.enqueueVoice(isVictory ? "victory" : "defeat");
        if (listener != null) listener.onMatchEnd(isVictory);
    }

    /* ==================== MAIN 60 FPS STEP ==================== */
    public synchronized void step(float dt) {
        if (!running || ended) return;
        time += dt;
        if (shake > 0) shake = Math.max(0, shake - dt * 24f);
        if (rallyTimer > 0) rallyTimer = Math.max(0, rallyTimer - dt);

        Iterator<PingMark> pit = pings.iterator();
        while (pit.hasNext()) { PingMark pm = pit.next(); pm.life -= dt; if (pm.life <= 0) pit.remove(); }

        waveTimer -= dt;
        if (waveTimer <= 0) { waveTimer = 22f; spawnMinionWave(); }

        for (Hero h : heroes) {
            h.gold += dt * 5.0f; h.totalGoldEarnedHero += dt * 5.0f;
            if (h.isPlayer) totalGoldEarned += dt * 5.0f;
        }

        // 1) Heroes
        for (Hero h : heroes) {
            if (!h.alive) {
                h.respawnTimer -= dt;
                if (h.respawnTimer <= 0) {
                    boolean blue = "blue".equals(h.team);
                    h.x = blue ? GameDefs.BLUE_FOUNTAIN_X : GameDefs.RED_FOUNTAIN_X;
                    h.z = blue ? GameDefs.BLUE_FOUNTAIN_Z : GameDefs.RED_FOUNTAIN_Z;
                    h.hp = h.maxHp; h.mana = h.maxMana; h.alive = true; h.wpIdx = 1;
                    addVfx("pillar", h.x, 0, h.z, 0, 1.1f, 0.42f, blue ? 0x38BDF8 : 0xF87171);
                }
                continue;
            }

            // Timers & Item Passives
            if (h.atkCd > 0) h.atkCd -= dt;
            if (h.regenCd > 0) h.regenCd -= dt;
            if (h.flickerCd > 0) h.flickerCd -= dt;
            if (h.blessingCd > 0) h.blessingCd -= dt;
            if (h.stunTimer > 0) h.stunTimer -= dt;
            if (h.slowTimer > 0) h.slowTimer -= dt;
            if (h.buffTimer > 0) h.buffTimer -= dt;
            if (h.moonArrowTimer > 0) h.moonArrowTimer -= dt;
            if (h.multiTimer > 0) h.multiTimer -= dt;
            if (h.doomTimer > 0) h.doomTimer -= dt;
            if (h.deterTimer > 0) h.deterTimer -= dt;
            if (h.athenaActiveTimer > 0) h.athenaActiveTimer -= dt;
            if (h.athenaCd > 0) h.athenaCd -= dt;
            if (h.immortalCd > 0) h.immortalCd -= dt;
            if (h.direHitCd > 0) h.direHitCd -= dt;
            if (h.endlessProcTimer > 0) h.endlessProcTimer -= dt;
            if (h.flameStealTimer > 0) h.flameStealTimer -= dt;
            if (h.concealTimer > 0) h.concealTimer -= dt;
            if (h.attackAnim > 0) h.attackAnim = Math.max(0, h.attackAnim - dt);
            if (h.skillAnim > 0) h.skillAnim = Math.max(0, h.skillAnim - dt);
            for (int s = 0; s < 3; s++) if (h.skCds[s] > 0) h.skCds[s] = Math.max(0, h.skCds[s] - dt);

            // Clock of Destiny Passive Stacking (+1 stack every 30s, max 10)
            if (h.hasItem("clock_of_destiny") && h.clockStacks < 10) {
                h.clockTimer -= dt;
                if (h.clockTimer <= 0) {
                    h.clockTimer = 30f; h.clockStacks++;
                    ShopSystem.recalculateStats(h, db, profile, true);
                    if (h.isPlayer) addFloat(h.x, 2.7f, h.z, "CLOCK STACK " + h.clockStacks + "/10", 0xFFFDE047, 12);
                }
            }
            // Blood Wings Shield Regeneration
            if (h.bloodWingsMaxShield > 0 && h.shieldHp < h.bloodWingsMaxShield) {
                h.shieldHp = Math.min(h.bloodWingsMaxShield, h.shieldHp + 22f * dt);
            }

            h.mana = Math.min(h.maxMana, h.mana + h.manaRegen * dt);
            boolean blue = "blue".equals(h.team);
            float fxPos = blue ? GameDefs.BLUE_FOUNTAIN_X : GameDefs.RED_FOUNTAIN_X;
            float fzPos = blue ? GameDefs.BLUE_FOUNTAIN_Z : GameDefs.RED_FOUNTAIN_Z;
            if (Math.hypot(h.x - fxPos, h.z - fzPos) < 6.5f) {
                h.hp = Math.min(h.maxHp, h.hp + h.maxHp * 0.25f * dt);
                h.mana = Math.min(h.maxMana, h.mana + h.maxMana * 0.35f * dt);
            }
            if (h.regenTimer > 0) {
                h.regenTimer -= dt;
                float rBoost = h.hasItem("oracle") ? 1.3f : 1f;
                h.hp = Math.min(h.maxHp, h.hp + 75f * rBoost * dt);
                h.mana = Math.min(h.maxMana, h.mana + 45f * dt);
            }
            if (h.recallTimer > 0) {
                h.recallTimer -= dt;
                if (h.recallTimer <= 0) {
                    h.x = fxPos; h.z = fzPos;
                    addVfx("pillar", h.x, 0, h.z, 0, 1.3f, 0.45f, 0x38BDF8);
                    if (h.isPlayer) sound.playSfx("chime", 0.45f, 50);
                }
            }

            float mvX = 0, mvZ = 0;
            if (h.stunTimer <= 0) {
                if (h.isPlayer) {
                    if (Math.hypot(joyX, joyZ) > 0.08f) { mvX = joyX; mvZ = joyZ; }
                    if (atkHold) performBasicAttack(h, targetPriority);
                } else {
                    boolean needHeal = h.hp < h.maxHp * 0.28f;
                    Turret dangerTurret = null;
                    for (Turret t : turrets) {
                        if (!t.alive || t.team.equals(h.team)) continue;
                        if (Math.hypot(t.x - h.x, t.z - h.z) <= t.range + 2.2f) {
                            boolean alliedMinion = false;
                            for (Minion m : minions) if (m.alive && m.team.equals(h.team) && Math.hypot(m.x - t.x, m.z - t.z) <= t.range - 0.5f) { alliedMinion = true; break; }
                            if (!alliedMinion || t.heroLockId == h.uid || t.aggroHero == h) { dangerTurret = t; break; }
                        }
                    }
                    Unit enemyT = findBestTarget(h, 11.5f, "auto");
                    if (needHeal) {
                        float dx = fxPos - h.x, dz = fzPos - h.z, d = (float) Math.hypot(dx, dz);
                        if (d > 2f) { mvX = dx / d; mvZ = dz / d; }
                    } else if (dangerTurret != null) {
                        float dx = h.x - dangerTurret.x, dz = h.z - dangerTurret.z, d = Math.max(0.01f, (float) Math.hypot(dx, dz));
                        mvX = dx / d; mvZ = dz / d;
                    } else if (enemyT != null) {
                        float dist = (float) Math.hypot(enemyT.x - h.x, enemyT.z - h.z);
                        if (dist <= h.range + enemyT.radius) {
                            if ("hero".equals(enemyT.kind)) {
                                HeroData hd = db.getHero(h.heroId);
                                if (hd != null && h.skCds[2] <= 0 && h.mana >= hd.skills[2].mana) castSkill(h, 2, null);
                                else if (h.skCds[0] <= 0 && Math.random() < 0.08) castSkill(h, 0, null);
                                else if (h.skCds[1] <= 0 && Math.random() < 0.08) castSkill(h, 1, null);
                            }
                            performBasicAttack(h, "auto");
                        } else {
                            float tx = h.x + ((enemyT.x - h.x) / dist) * 2.5f, tz = h.z + ((enemyT.z - h.z) / dist) * 2.5f;
                            boolean wouldDive = false;
                            for (Turret t : turrets) {
                                if (t.alive && !t.team.equals(h.team) && Math.hypot(t.x - tx, t.z - tz) < t.range) {
                                    boolean hasM = false;
                                    for (Minion m : minions) if (m.alive && m.team.equals(h.team) && Math.hypot(m.x - t.x, m.z - t.z) <= t.range) { hasM = true; break; }
                                    if (!hasM) { wouldDive = true; break; }
                                }
                            }
                            if (!wouldDive) { mvX = (enemyT.x - h.x) / dist; mvZ = (enemyT.z - h.z) / dist; }
                        }
                    } else if (blue && rallyTimer > 0 && Math.hypot(rallyX - h.x, rallyZ - h.z) > 4.5f) {
                        float dx = rallyX - h.x, dz = rallyZ - h.z, d = (float) Math.hypot(dx, dz);
                        mvX = dx / d; mvZ = dz / d;
                    } else {
                        float[][] pts = GameDefs.getLaneWaypoints(h.lane, blue);
                        float[] wp = pts[Math.min(pts.length - 1, h.wpIdx)];
                        float dx = wp[0] - h.x, dz = wp[1] - h.z, d = (float) Math.hypot(dx, dz);
                        if (d < 3.5f && h.wpIdx < pts.length - 1) h.wpIdx++;
                        else if (d > 0.5f) { mvX = dx / d; mvZ = dz / d; }
                    }
                }
            }

            float spd = h.spd * (h.slowTimer > 0 ? 0.55f : 1f) * (h.buffTimer > 0 ? 1.25f : 1f) * (h.concealTimer > 0 ? 1.35f : 1f);
            h.moving = Math.hypot(mvX, mvZ) > 0.08f;
            if (h.moving) {
                h.recallTimer = 0;
                moveWithCollisions(h, h.x + mvX * spd * dt, h.z + mvZ * spd * dt, h.radius);
                h.rotY = (float) Math.atan2(mvX, mvZ);
                if (Math.abs(mvX) > 0.08f) h.facingLeft = mvX < 0;
                h.walkPhase += dt * 11f;
            }
            h.inBush = false;
            for (Bush b : bushes) if (Math.hypot(h.x - b.x, h.z - b.z) < b.r) { h.inBush = true; break; }
        }

        // 2) Minions
        Iterator<Minion> mit = minions.iterator();
        while (mit.hasNext()) {
            Minion m = mit.next();
            if (!m.alive) { mit.remove(); continue; }
            if (m.cd > 0) m.cd -= dt;
            Unit tgt = findBestTarget(m, 7.8f, "auto");
            if (tgt != null) {
                float dist = (float) Math.hypot(tgt.x - m.x, tgt.z - m.z);
                m.rotY = (float) Math.atan2(tgt.x - m.x, tgt.z - m.z);
                if (dist <= m.range + tgt.radius) {
                    if (m.cd <= 0) {
                        m.cd = 1.25f;
                        if (m.isRanged || m.isSiege) fireProjectile(m, tgt, 16, m.atk, "blue".equals(m.team) ? 0x7DD3FC : 0xFCA5A5, DamageCalculator.DamageType.PHYSICAL, 0, false, false);
                        else applyDamage(m, tgt, m.atk, DamageCalculator.DamageType.PHYSICAL, false);
                    }
                } else {
                    moveWithCollisions(m, m.x + ((tgt.x - m.x) / dist) * m.spd * dt, m.z + ((tgt.z - m.z) / dist) * m.spd * dt, m.radius);
                }
            } else {
                float[] wp = m.pts[Math.min(m.pts.length - 1, m.wpIdx)];
                float dx = wp[0] - m.x, dz = wp[1] - m.z, d = (float) Math.hypot(dx, dz);
                if (d < 2.2f && m.wpIdx < m.pts.length - 1) m.wpIdx++;
                else if (d > 0.2f) { m.rotY = (float) Math.atan2(dx, dz); moveWithCollisions(m, m.x + (dx / d) * m.spd * dt, m.z + (dz / d) * m.spd * dt, m.radius); }
            }
        }

        // 3) Lethal Anti-Rush Turrets + Base Fountain Laser
        boolean pWarn = false;
        for (Turret t : turrets) {
            if (!t.alive) continue;
            if (t.cd > 0) t.cd -= dt;
            if (t.aggroTimer > 0) { t.aggroTimer -= dt; if (t.aggroTimer <= 0) t.aggroHero = null; }
            List<Unit> inRange = new ArrayList<>();
            boolean hasMinions = false;
            for (Unit e : getEnemiesOf(t.team, false)) {
                if (Math.hypot(e.x - t.x, e.z - t.z) <= t.range) { inRange.add(e); if ("minion".equals(e.kind)) hasMinions = true; }
            }
            Unit tgt = null;
            if (t.aggroHero != null && t.aggroHero.alive && Math.hypot(t.aggroHero.x - t.x, t.aggroHero.z - t.z) <= t.range) tgt = t.aggroHero;
            else {
                float bestD = Float.MAX_VALUE; int bestP = 99;
                for (Unit e : inRange) {
                    int p = "minion".equals(e.kind) ? 0 : 1;
                    float d = (float) Math.hypot(e.x - t.x, e.z - t.z);
                    if (p < bestP || (p == bestP && d < bestD)) { bestP = p; bestD = d; tgt = e; }
                }
            }
            if (tgt == null || !"hero".equals(tgt.kind)) { t.heroLockId = -1; t.heroHits = 0; }
            if (tgt == player && "red".equals(t.team)) pWarn = true;

            if (tgt != null && t.cd <= 0) {
                float shotDmg = t.atk;
                DamageCalculator.DamageType dtShot = DamageCalculator.DamageType.PHYSICAL;
                if ("hero".equals(tgt.kind)) {
                    if (t.heroLockId == tgt.uid) t.heroHits = Math.min(8, t.heroHits + 1);
                    else { t.heroLockId = tgt.uid; t.heroHits = 1; }
                    shotDmg = t.atk * (1f + (t.heroHits - 1) * 0.58f) * (hasMinions ? 1f : 1.48f);
                    dtShot = DamageCalculator.DamageType.TRUE;
                    t.cd = hasMinions ? 0.92f : 0.72f;
                    if (!hasMinions) tgt.slowTimer = Math.max(tgt.slowTimer, 0.85f);
                    addLaser(t.x, t.nexus ? 3.5f : 4.35f, t.z, tgt.x, 1.3f, tgt.z, "blue".equals(t.team) ? 0x38BDF8 : 0xEF4444, 0.24f);
                } else t.cd = 1.05f;
                fireProjectile(t, tgt, 27, shotDmg, "blue".equals(t.team) ? 0x38BDF8 : 0xEF4444, dtShot, 0, false, false);
            }
        }
        playerTargetedByTurret = pWarn;

        if (fountainCdBlue > 0) fountainCdBlue -= dt;
        if (fountainCdRed > 0) fountainCdRed -= dt;
        for (Hero h : heroes) {
            if (!h.alive) continue;
            boolean isBlueH = "blue".equals(h.team);
            float efX = isBlueH ? GameDefs.RED_FOUNTAIN_X : GameDefs.BLUE_FOUNTAIN_X;
            float efZ = isBlueH ? GameDefs.RED_FOUNTAIN_Z : GameDefs.BLUE_FOUNTAIN_Z;
            if (Math.hypot(h.x - efX, h.z - efZ) < 9.0f) {
                if ((isBlueH && fountainCdRed <= 0) || (!isBlueH && fountainCdBlue <= 0)) {
                    if (isBlueH) fountainCdRed = 0.45f; else fountainCdBlue = 0.45f;
                    addLaser(efX, 7.5f, efZ, h.x, 1.2f, h.z, isBlueH ? 0xEF4444 : 0x38BDF8, 0.25f);
                    Unit fake = new Unit(); fake.kind = "turret"; fake.team = isBlueH ? "red" : "blue";
                    applyDamage(fake, h, 780, DamageCalculator.DamageType.TRUE, false);
                }
            }
        }

        // 4) Jungle & Lord
        for (JungleMob j : jungle) {
            if (!j.alive) { j.respawn -= dt; if (j.respawn <= 0) { j.alive = true; j.hp = j.maxHp; j.x = j.homeX; j.z = j.homeZ; } continue; }
            if (j.cd > 0) j.cd -= dt;
            if (j.attackAnim > 0) j.attackAnim = Math.max(0, j.attackAnim - dt);
            Hero near = null;
            if (j.hp < j.maxHp) for (Hero h : heroes) if (h.alive && Math.hypot(h.x - j.x, h.z - j.z) < 6.2f) { near = h; break; }
            if (near != null) {
                j.rotY = (float) Math.atan2(near.x - j.x, near.z - j.z);
                if (j.cd <= 0) {
                    boolean isLord = "lord".equals(j.mobKind);
                    j.cd = isLord ? 1.45f : 1.5f; j.attackAnim = 0.38f;
                    applyDamage(j, near, j.atk, DamageCalculator.DamageType.PHYSICAL, false);
                    if (isLord) { addVfx("slash", j.x, 1.4f, j.z, j.rotY, 4.4f, 0.28f, 0xF97316); addVfx("ring", near.x, 0.22f, near.z, 0, 2.8f, 0.35f, 0xF59E0B); sound.playSfx("explosion", 0.35f, 180); }
                }
            } else j.rotY = (float) Math.sin(time * 0.7f + j.uid) * 0.45f + 0.785f;
        }

        // 5) Projectiles
        Iterator<Projectile> prit = projectiles.iterator();
        while (prit.hasNext()) {
            Projectile p = prit.next(); p.life -= dt;
            if (p.life <= 0 || p.target == null || !p.target.alive) { prit.remove(); continue; }
            float dx = p.target.x - p.x, dz = p.target.z - p.z;
            float dist = (float) Math.hypot(dx, dz), step = p.speed * dt;
            if (dist <= step + 0.55f) {
                if (p.stunDur > 0) { p.target.stunTimer = Math.max(p.target.stunTimer, p.stunDur); addVfx("dome", p.target.x, 0.1f, p.target.z, 0, 2.2f, 0.34f, 0xFDE047); }
                applyDamage(p.attacker, p.target, p.dmg, p.dmgType, p.canCrit);
                addBurst(p.target.x, 1.2f, p.target.z, p.hexColor, p.isOrb ? 10 : 4);
                prit.remove();
            } else { p.x += (dx / dist) * step; p.z += (dz / dist) * step; }
        }

        // 6) VFX & Floats
        Iterator<Vfx> vit = vfxList.iterator();
        while (vit.hasNext()) {
            Vfx v = vit.next(); v.life -= dt;
            if ("part".equals(v.kind) || "arrow".equals(v.kind)) { v.x += v.vx * dt; v.y += v.vy * dt; v.z += v.vz * dt; if ("part".equals(v.kind)) v.vy -= 12f * dt; }
            else if ("wave".equals(v.kind)) { v.x += v.vx * dt; v.z += v.vz * dt; }
            if (v.life <= 0) vit.remove();
        }
        Iterator<FloatText> fit = floats.iterator();
        while (fit.hasNext()) { FloatText f = fit.next(); f.life -= dt; f.y += 1.6f * dt; if (f.life <= 0) fit.remove(); }
    }
}
