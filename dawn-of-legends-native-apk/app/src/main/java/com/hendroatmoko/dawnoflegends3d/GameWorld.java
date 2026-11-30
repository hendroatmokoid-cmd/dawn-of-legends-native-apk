package com.hendroatmoko.dawnoflegends3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Full 60 FPS Native MOBA Simulation Engine:
 * - 3v3 Heroes (4 Unique Heroes, 12 Skills), Minion Waves, Buff Golems, Lord of Dawn
 * - 2-Pass Solid Collisions (Walls, Trees, Rocks, Turrets, Base Nexus, Monsters, Heroes)
 * - Lethal Anti-Rush Turrets, Inner/Nexus Shields, Fountain Laser, Smart Turret-Respecting AI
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
        public String kind; // hero, minion, turret, jungle
        public String team; // blue, red, neutral
        public float x, z, rotY;
        public float hp, maxHp, armor, atk, radius;
        public boolean alive = true;
        public float slowTimer, stunTimer;
        public float recallTimer;
        public float attackAnim;
        public float screenX, screenY;
        public boolean onScreen;
    }

    public static final class Hero extends Unit {
        public String heroId, name, lane;
        public boolean isPlayer;
        public int lvl = 1, skillPts = 1;
        public float exp = 0, maxExp = 180;
        public float mana, maxMana, mag, spd, range, atkSpd, lifesteal, crit = 0.08f;
        public float gold = 300;
        public final List<String> items = new ArrayList<>();
        public int kills, deaths, assists, streak, multiKill;
        public float damageDealt, damageTaken, turretDamage, totalGoldEarnedHero = 300f;
        public float ratingScore = 6.5f;
        public String medalLabel = "SILVER";
        public boolean isMvp = false;
        public float multiTimer, respawnTimer;
        public float atkCd, regenTimer, regenCd, flickerCd, buffTimer, moonArrowTimer;
        public final float[] skCds = {0, 0, 0};
        public final int[] skLvls = {1, 1, 1};
        public float walkPhase, skillAnim;
        public int skillAnimIdx = -1;
        public boolean moving, inBush;
        public int wpIdx = 1;
    }

    public static final class Minion extends Unit {
        public String lane;
        public boolean isRanged;
        public float[][] pts;
        public int wpIdx = 1;
        public float range, spd, cd;
    }

    public static final class Turret extends Unit {
        public String lane, tier; // outer, inner, nexus
        public boolean nexus;
        public float range, cd;
        public int heroLockId = -1;
        public int heroHits = 0;
        public Hero aggroHero = null;
        public float aggroTimer = 0;
    }

    public static final class JungleMob extends Unit {
        public String mobKind, name; // bluebuff, redbuff, lord
        public float homeX, homeZ;
        public int reward, expReward;
        public float cd, respawn;
    }

    public static final class Projectile {
        public Unit attacker, target;
        public float x, y, z, speed, dmg, stunDur, life = 2.2f;
        public int hexColor;
        public boolean isMagic, isOrb, truePierce;
    }

    public static final class Vfx {
        public String kind; // ring, dome, slash, wave, pillar, implode, spike, laser, part, dash
        public float x, y, z, x2, y2, z2, vx, vy, vz, rotY, maxR, scale, life, maxLife;
        public int hexColor;
    }

    public static final class FloatText {
        public float x, y, z, life, maxLife;
        public String text;
        public int color;
        public float sizeSp;
        public float screenX, screenY;
        public boolean onScreen;
    }

    public static final class PingMark {
        public float x, z, life;
        public int color;
    }

    private final SoundEngine sound;
    private final MatchListener listener;
    public final PlayerProfile profile;
    private int nextUid = 1;

    public volatile boolean running = false;
    public volatile boolean ended = false;
    public volatile boolean lastVictory = false;
    public int[] lastRewards = {0, 0, 0, 0}; // bp, exp, dia, dust
    public String selectedHeroId = "valen";
    public float time = 0;
    public int blueScore = 0, redScore = 0;
    public boolean firstBlood = false;
    public int turretsDestroyed = 0;
    public float totalGoldEarned = 300;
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

    // Live Input & Minimap Camera Panning State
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
    public volatile int zoomPreset = 0; // 0 normal, 1 wide, 2 close
    public volatile boolean powerSaveMode = false; // false = 60fps, true = 45fps cool mode

    public GameWorld(SoundEngine sound, PlayerProfile profile, MatchListener listener) {
        this.sound = sound;
        this.profile = profile;
        this.listener = listener;
        buildArenaStaticData();
    }

    public synchronized void buildArenaStaticData() {
        walls.clear();
        obstacles.clear();
        bushes.clear();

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
        for (float[] rk : rockCoords) {
            obstacles.add(new Obstacle(rk[0], rk[1], rk[2] + 0.15f, false));
        }

        float[][] bushCoords = {
                {-12, 4}, {12, -4}, {-4, 12}, {4, -12}, {-34, -14}, {34, 14}, {-14, 34}, {14, -34}
        };
        for (float[] b : bushCoords) {
            bushes.add(new Bush(b[0], b[1], 2.3f));
        }
    }

    public synchronized void startMatch(String heroId) {
        selectedHeroId = heroId;
        running = true;
        ended = false;
        time = 0;
        blueScore = 0;
        redScore = 0;
        firstBlood = false;
        turretsDestroyed = 0;
        totalGoldEarned = 300;
        shake = 0;
        rallyTimer = 0;
        waveTimer = 2.5f;
        playerTargetedByTurret = false;

        heroes.clear();
        minions.clear();
        turrets.clear();
        jungle.clear();
        projectiles.clear();
        vfxList.clear();
        floats.clear();
        pings.clear();

        List<String> others = new ArrayList<>();
        for (String id : GameDefs.HERO_IDS) {
            if (!id.equals(heroId)) others.add(id);
        }
        player = createHero(heroId, "blue", true, "mid");
        heroes.add(player);
        heroes.add(createHero(others.get(0), "blue", false, "top"));
        heroes.add(createHero(others.get(1), "blue", false, "bot"));
        heroes.add(createHero(others.get(2), "red", false, "mid"));
        heroes.add(createHero(others.get(0), "red", false, "top"));
        heroes.add(createHero(others.get(1), "red", false, "bot"));

        spawnAllTurrets();
        spawnAllJungle();
        spawnMinionWave();

        sound.clearVoiceQueue();
        announce("WELCOME TO DAWN OF LEGENDS!", "Hancurkan Base Crystal Merah! 3v3 Land of Dawn", true, "welcome");
        sound.enqueueVoice("deploy");
        sound.playSfx("fanfare", 0.5f, 100);
    }

    private Hero createHero(String heroId, String team, boolean isPlayer, String lane) {
        GameDefs.HeroDef d = GameDefs.HEROES.get(heroId);
        Hero h = new Hero();
        h.uid = nextUid++;
        h.kind = "hero";
        h.heroId = heroId;
        h.name = d.name;
        h.team = team;
        h.isPlayer = isPlayer;
        h.lane = lane;
        boolean blue = "blue".equals(team);
        h.x = blue ? GameDefs.BLUE_FOUNTAIN_X + (isPlayer ? 2 : ("top".equals(lane) ? -2 : 4))
                : GameDefs.RED_FOUNTAIN_X - ("top".equals(lane) ? 4 : 2);
        h.z = blue ? GameDefs.BLUE_FOUNTAIN_Z - (isPlayer ? 2 : ("top".equals(lane) ? 4 : -1))
                : GameDefs.RED_FOUNTAIN_Z + ("bot".equals(lane) ? 4 : 2);
        h.rotY = blue ? (float) (Math.PI * 0.75) : (float) (-Math.PI * 0.25);
        h.hp = d.hp; h.maxHp = d.hp;
        h.mana = d.mana; h.maxMana = d.mana;
        h.atk = d.atk; h.mag = d.mag; h.armor = d.armor;
        h.spd = d.spd; h.range = d.range; h.atkSpd = d.atkSpd; h.lifesteal = d.lifesteal;
        h.radius = 0.72f;
        // Apply Player's Active Emblem & 3 Talents!
        if (isPlayer && profile != null) {
            GameDefs.EmblemDef em = profile.getActiveEmblem();
            if (em != null) {
                h.maxHp += em.hp; h.hp += em.hp; h.atk += em.atk; h.mag += em.mag;
                h.armor += em.armor; h.spd += em.spd; h.lifesteal += em.lifesteal; h.crit += em.crit;
            }
            String[] tids = {profile.talent0, profile.talent1, profile.talent2};
            for (String tid : tids) {
                GameDefs.TalentDef td = profile.getTalentById(tid);
                if (td != null) {
                    h.maxHp += td.hp; h.hp += td.hp; h.atk += td.atk; h.mag += td.mag;
                    h.armor += td.armor; h.spd += td.spd; h.lifesteal += td.lifesteal; h.crit += td.crit;
                }
            }
        }
        return h;
    }

    private void spawnAllTurrets() {
        Object[][] specs = {
                {"blue", "top", "outer", -42f, -14f, false},
                {"blue", "top", "inner", -42f, 14f, false},
                {"blue", "mid", "outer", -14f, 14f, false},
                {"blue", "mid", "inner", -27f, 27f, false},
                {"blue", "bot", "outer", 14f, 42f, false},
                {"blue", "bot", "inner", -14f, 42f, false},
                {"blue", "base", "nexus", GameDefs.BLUE_NEXUS_X, GameDefs.BLUE_NEXUS_Z, true},
                {"red", "top", "outer", -14f, -42f, false},
                {"red", "top", "inner", 14f, -42f, false},
                {"red", "mid", "outer", 14f, -14f, false},
                {"red", "mid", "inner", 27f, -27f, false},
                {"red", "bot", "outer", 42f, 14f, false},
                {"red", "bot", "inner", 42f, -14f, false},
                {"red", "base", "nexus", GameDefs.RED_NEXUS_X, GameDefs.RED_NEXUS_Z, true}
        };
        for (Object[] sp : specs) {
            Turret t = new Turret();
            t.uid = nextUid++;
            t.kind = "turret";
            t.team = (String) sp[0];
            t.lane = (String) sp[1];
            t.tier = (String) sp[2];
            t.x = (Float) sp[3];
            t.z = (Float) sp[4];
            t.nexus = (Boolean) sp[5];
            t.maxHp = t.nexus ? 4200 : 2100;
            t.hp = t.maxHp;
            t.range = t.nexus ? 12.2f : 10.8f;
            t.atk = t.nexus ? 300 : 240;
            t.radius = t.nexus ? 3.85f : 2.05f;
            turrets.add(t);
        }
    }

    private void spawnAllJungle() {
        Object[][] spots = {
                {"bluebuff", "Blue Buff", -24f, 8f, 900f, 120, 160},
                {"redbuff", "Red Buff", -8f, 24f, 900f, 120, 160},
                {"bluebuff", "Blue Buff", 24f, -8f, 900f, 120, 160},
                {"redbuff", "Red Buff", 8f, -24f, 900f, 120, 160},
                {"lord", "Lord of Dawn", -13f, -13f, 2200f, 280, 380}
        };
        for (Object[] s : spots) {
            JungleMob j = new JungleMob();
            j.uid = nextUid++;
            j.kind = "jungle";
            j.team = "neutral";
            j.mobKind = (String) s[0];
            j.name = (String) s[1];
            j.x = (Float) s[2]; j.z = (Float) s[3];
            j.homeX = j.x; j.homeZ = j.z;
            j.maxHp = (Float) s[4]; j.hp = j.maxHp;
            j.reward = (Integer) s[5];
            j.expReward = (Integer) s[6];
            boolean isLord = "lord".equals(j.mobKind);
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
                    m.uid = nextUid++;
                    m.kind = "minion";
                    m.team = tm;
                    m.lane = ln;
                    m.isRanged = (i == 2);
                    m.pts = pts;
                    float spread = (i - 1) * 1.35f;
                    float fwd = 5.0f + (m.isRanged ? -0.9f : 0.4f);
                    m.x = pts[0][0] + ux * fwd - uz * spread;
                    m.z = pts[0][1] + uz * fwd + ux * spread;
                    m.maxHp = (m.isRanged ? 290 : 420) + (float) Math.floor(time * 1.4f);
                    m.hp = m.maxHp;
                    m.atk = m.isRanged ? 34 : 24;
                    m.range = m.isRanged ? 5.2f : 1.9f;
                    m.spd = 4.5f;
                    m.radius = 0.55f;
                    minions.add(m);
                }
            }
        }
    }

    /* ==================== SHIELD & SOLID COLLISION ==================== */
    public boolean isNexusShielded(String team) {
        String[] lanes = {"top", "mid", "bot"};
        for (String ln : lanes) {
            boolean hasTurret = false;
            for (Turret t : turrets) {
                if (t.alive && t.team.equals(team) && t.lane.equals(ln)) { hasTurret = true; break; }
            }
            if (!hasTurret) return false;
        }
        return true;
    }

    public boolean isInnerTurretShielded(Turret turret) {
        if (turret == null || !"inner".equals(turret.tier)) return false;
        for (Turret t : turrets) {
            if (t.alive && t.team.equals(turret.team) && t.lane.equals(turret.lane) && "outer".equals(t.tier)) return true;
        }
        return false;
    }

    private void moveWithCollisions(Unit ent, float nx, float nz, float r) {
        for (int pass = 0; pass < 2; pass++) {
            nx = Math.max(-GameDefs.MAP_HALF + 2.2f, Math.min(GameDefs.MAP_HALF - 2.2f, nx));
            nz = Math.max(-GameDefs.MAP_HALF + 2.2f, Math.min(GameDefs.MAP_HALF - 2.2f, nz));

            // 1) Stone Cliff Walls
            for (Wall w : walls) {
                float hw = w.hw + r, hd = w.hd + r;
                if (Math.abs(nx - w.x) < hw && Math.abs(nz - w.z) < hd) {
                    float dx = Math.abs(nx - w.x) - hw;
                    float dz = Math.abs(nz - w.z) - hd;
                    if (dx > dz) nx = w.x + (nx > w.x ? hw : -hw);
                    else nz = w.z + (nz > w.z ? hd : -hd);
                }
            }
            // 2) Trees & Mossy Rocks
            for (Obstacle ob : obstacles) {
                float dx = nx - ob.x, dz = nz - ob.z;
                float d = (float) Math.hypot(dx, dz), minD = ob.r + r;
                if (d < minD) {
                    if (d < 0.001f) { nx = ob.x + minD; }
                    else { float p = (minD - d) / d; nx += dx * p; nz += dz * p; }
                }
            }
            // 3) Living Turrets & Base Nexus
            for (Turret t : turrets) {
                if (!t.alive) continue;
                float dx = nx - t.x, dz = nz - t.z;
                float d = (float) Math.hypot(dx, dz), minD = t.radius + r;
                if (d < minD) {
                    if (d < 0.001f) { nx = t.x + minD; }
                    else { float p = (minD - d) / d; nx += dx * p; nz += dz * p; }
                }
            }
            // 4) Living Jungle Golems & Lord of Dawn
            for (JungleMob j : jungle) {
                if (!j.alive) continue;
                float dx = nx - j.x, dz = nz - j.z;
                float d = (float) Math.hypot(dx, dz), minD = j.radius + r;
                if (d < minD) {
                    if (d < 0.001f) { nx = j.x + minD; }
                    else { float p = (minD - d) / d; nx += dx * p; nz += dz * p; }
                }
            }
            // 5) Hero-to-Hero Solid Separation
            if ("hero".equals(ent.kind)) {
                for (Hero oh : heroes) {
                    if (!oh.alive || oh == ent) continue;
                    float dx = nx - oh.x, dz = nz - oh.z;
                    float d = (float) Math.hypot(dx, dz), minD = oh.radius + r;
                    if (d < minD) {
                        if (d < 0.001f) { nx = oh.x + minD; }
                        else { float p = (minD - d) / d; nx += dx * p; nz += dz * p; }
                    }
                }
            }
        }
        ent.x = nx;
        ent.z = nz;
    }

    /* ==================== COMBAT, 12 SKILLS & VFX ==================== */
    private List<Unit> getEnemiesOf(String team, boolean includeJungle) {
        List<Unit> list = new ArrayList<>();
        for (Hero h : heroes) if (h.alive && !h.team.equals(team)) list.add(h);
        for (Minion m : minions) if (m.alive && !m.team.equals(team)) list.add(m);
        for (Turret t : turrets) if (t.alive && !t.team.equals(team)) list.add(t);
        if (includeJungle) {
            for (JungleMob j : jungle) if (j.alive) list.add(j);
        }
        return list;
    }

    private Unit findBestTarget(Unit attacker, float range, String pref) {
        List<Unit> enemies = getEnemiesOf(attacker.team, true);
        Unit best = null;
        int bestPrio = 99;
        float bestHp = Float.MAX_VALUE;
        for (Unit e : enemies) {
            if (Math.hypot(e.x - attacker.x, e.z - attacker.z) > range + e.radius) continue;
            int prio;
            if ("turret".equals(pref)) prio = "turret".equals(e.kind) ? 0 : 2;
            else if ("minion".equals(pref)) prio = ("minion".equals(e.kind) || "jungle".equals(e.kind)) ? 0 : 2;
            else prio = "hero".equals(e.kind) ? 0 : ("turret".equals(e.kind) ? 1 : 2);
            if (prio < bestPrio || (prio == bestPrio && e.hp < bestHp)) {
                best = e; bestPrio = prio; bestHp = e.hp;
            }
        }
        return best;
    }

    private void addVfx(String kind, float x, float y, float z, float rotY, float maxR, float dur, int color) {
        if (vfxList.size() > 130) vfxList.remove(0);
        Vfx v = new Vfx();
        v.kind = kind; v.x = x; v.y = y; v.z = z;
        v.rotY = rotY; v.maxR = maxR; v.life = dur; v.maxLife = dur; v.hexColor = color;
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
            Vfx v = new Vfx();
            v.kind = "part"; v.x = x; v.y = y; v.z = z;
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
        if (floats.size() > 36) floats.remove(0);
        FloatText f = new FloatText();
        f.x = x; f.y = y; f.z = z; f.text = txt; f.color = color; f.sizeSp = sizeSp;
        f.life = 0.9f; f.maxLife = 0.9f;
        floats.add(f);
    }

    private void fireProjectile(Unit atk, Unit tgt, float speed, float dmg, int color, boolean isMagic, float stunDur, boolean isOrb, boolean pierce) {
        Projectile p = new Projectile();
        p.attacker = atk; p.target = tgt;
        p.x = atk.x; p.y = "turret".equals(atk.kind) ? 4.2f : 1.35f; p.z = atk.z;
        p.speed = speed; p.dmg = dmg; p.hexColor = color;
        p.isMagic = isMagic; p.stunDur = stunDur; p.isOrb = isOrb; p.truePierce = pierce;
        projectiles.add(p);
    }

    public synchronized boolean performBasicAttack(Hero h, String pref) {
        if (h == null || !h.alive || h.stunTimer > 0 || h.atkCd > 0) return false;
        Unit tgt = findBestTarget(h, h.range, pref != null ? pref : "auto");
        if (tgt == null) return false;
        float buffMult = h.buffTimer > 0 ? 1.25f : 1f;
        h.rotY = (float) Math.atan2(tgt.x - h.x, tgt.z - h.z);
        h.atkCd = 1f / (h.atkSpd * (h.moonArrowTimer > 0 ? 1.45f : 1f) * buffMult);
        h.attackAnim = 0.28f;
        h.recallTimer = 0;

        if (h.range > 4f) {
            if (h.isPlayer) sound.playSfx("lyra".equals(h.heroId) ? "magic" : "arrow", 0.36f, 80);
            int col = "lyra".equals(h.heroId) ? 0xC084FC : 0x38BDF8;
            fireProjectile(h, tgt, 24, h.atk * buffMult, col, "lyra".equals(h.heroId), 0, false, false);
            if (h.moonArrowTimer > 0) {
                int extraCount = 0;
                for (Unit ex : getEnemiesOf(h.team, true)) {
                    if (ex != tgt && Math.hypot(ex.x - h.x, ex.z - h.z) <= h.range + 1f) {
                        fireProjectile(h, ex, 24, h.atk * 0.65f, 0xE0F2FE, false, 0, false, false);
                        if (++extraCount >= 2) break;
                    }
                }
            }
        } else {
            if (h.isPlayer) sound.playSfx("sword", 0.38f, 90);
            applyDamage(h, tgt, h.atk * buffMult, false, false);
            int col = "valen".equals(h.heroId) ? 0x38BDF8 : 0xFACC15;
            addVfx("slash", h.x, 1.15f, h.z, h.rotY, 2.4f, 0.22f, col);
            addVfx("ring", tgt.x, 0.22f, tgt.z, 0, 1.3f, 0.22f, col);
        }
        return true;
    }

    public synchronized boolean castSkill(Hero h, int idx, Float forcedRotY) {
        if (h == null || !h.alive || h.stunTimer > 0 || idx < 0 || idx > 2) return false;
        GameDefs.HeroDef def = GameDefs.HEROES.get(h.heroId);
        GameDefs.SkillDef sk = def.skills[idx];
        if (h.skCds[idx] > 0 || h.mana < sk.mana) return false;

        h.mana -= sk.mana;
        h.skCds[idx] = Math.max(2.5f, sk.cd - (h.skLvls[idx] - 1) * 0.6f);
        h.attackAnim = 0.42f;
        h.skillAnim = (idx == 2) ? 0.62f : 0.48f;
        h.skillAnimIdx = idx;
        h.recallTimer = 0;
        float scale = 1f + (h.skLvls[idx] - 1) * 0.22f;
        Unit tgt = findBestTarget(h, h.range + 4.5f, "auto");
        if (forcedRotY != null) h.rotY = forcedRotY;
        else if (tgt != null) h.rotY = (float) Math.atan2(tgt.x - h.x, tgt.z - h.z);
        float fx = (float) Math.sin(h.rotY), fz = (float) Math.cos(h.rotY);

        if (idx == 2 && (h.isPlayer || (player != null && Math.hypot(h.x - player.x, h.z - player.z) < 24))) {
            sound.playHeroUlt(h.heroId);
            if (h.isPlayer) shake = Math.max(shake, 8f);
        }

        if ("valen".equals(h.heroId)) {
            if (idx == 0) {
                float ox = h.x, oz = h.z;
                moveWithCollisions(h, h.x + fx * 5.6f, h.z + fz * 5.6f, h.radius);
                addDashTrail(ox, oz, h.x, h.z, 0x38BDF8, 5);
                sound.playSfx("sword", 0.55f, 60);
                addVfx("slash", h.x, 1.15f, h.z, h.rotY, 3.8f, 0.26f, 0x38BDF8);
                addVfx("dome", h.x, 0.1f, h.z, 0, 3.6f, 0.38f, 0x38BDF8);
                addVfx("ring", h.x, 0.22f, h.z, 0, 4.1f, 0.40f, 0x7DD3FC);
                addBurst(h.x, 0.9f, h.z, 0x7DD3FC, 8);
                if (h.isPlayer) shake = Math.max(shake, 4f);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 4.1f) applyDamage(h, e, (150 + h.atk * 1.1f) * scale, false, false);
            } else if (idx == 1) {
                sound.playSfx("hitMetal", 0.52f, 60);
                addVfx("slash", h.x, 1.15f, h.z, h.rotY, 4.5f, 0.30f, 0xFDE047);
                addVfx("slash", h.x, 1.15f, h.z, h.rotY + 3.14f, 4.5f, 0.30f, 0x38BDF8);
                addVfx("ring", h.x, 0.22f, h.z, 0, 4.7f, 0.36f, 0xFDE047);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 4.6f) applyDamage(h, e, (135 + h.atk * 1.0f) * scale, false, false);
            } else {
                sound.playSfx("explosion", 0.62f, 60);
                Vfx wv = new Vfx();
                wv.kind = "wave"; wv.x = h.x + fx * 1.2f; wv.y = 1.1f; wv.z = h.z + fz * 1.2f;
                wv.rotY = h.rotY; wv.vx = fx * 18f; wv.vz = fz * 18f;
                wv.maxR = 3.2f; wv.life = 0.48f; wv.maxLife = 0.48f; wv.hexColor = 0x38BDF8;
                vfxList.add(wv);
                addVfx("pillar", h.x + fx * 3.8f, 0, h.z + fz * 3.8f, 0, 2.0f, 0.45f, 0x38BDF8);
                addVfx("dome", h.x + fx * 3.8f, 0.1f, h.z + fz * 3.8f, 0, 5.4f, 0.48f, 0x38BDF8);
                addVfx("ring", h.x, 0.22f, h.z, 0, 3.0f, 0.44f, 0x4ADE80);
                h.hp = Math.min(h.maxHp, h.hp + 260);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - (h.x + fx * 3.8f), e.z - (h.z + fz * 3.8f)) <= 6.2f)
                        applyDamage(h, e, (265 + h.atk * 1.65f) * scale, false, false);
            }
        } else if ("sylva".equals(h.heroId)) {
            if (idx == 0) {
                h.moonArrowTimer = 5.5f;
                sound.playSfx("chime", 0.5f, 60);
                addVfx("ring", h.x, 0.22f, h.z, 0, 3.2f, 0.40f, 0x38BDF8);
                addVfx("dome", h.x, 0.1f, h.z, 0, 2.2f, 0.34f, 0xE0F2FE);
                if (h.isPlayer) addFloat(h.x, 2.9f, h.z, "MOON ARROW 3x!", 0xFF7DD3FC, 15);
            } else if (idx == 1) {
                float tx = (forcedRotY == null && tgt != null) ? tgt.x : h.x + fx * 6.8f;
                float tz = (forcedRotY == null && tgt != null) ? tgt.z : h.z + fz * 6.8f;
                sound.playSfx("arrow", 0.58f, 60);
                addVfx("pillar", tx, 0, tz, 0, 2.3f, 0.45f, 0x7DD3FC);
                addVfx("dome", tx, 0.1f, tz, 0, 4.4f, 0.45f, 0x38BDF8);
                addVfx("ring", tx, 0.22f, tz, 0, 4.6f, 0.50f, 0xE0F2FE);
                for (int i = 0; i < 16; i++) {
                    float a = (float) (Math.random() * 6.283), r = (float) Math.random() * 4.0f;
                    Vfx ar = new Vfx();
                    ar.kind = "arrow"; ar.x = tx + (float) Math.cos(a) * r; ar.y = 8.5f + (float) Math.random() * 4.5f;
                    ar.z = tz + (float) Math.sin(a) * r; ar.vy = -28f;
                    ar.life = 0.42f; ar.maxLife = 0.42f; ar.hexColor = 0x7DD3FC;
                    vfxList.add(ar);
                }
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - tx, e.z - tz) <= 4.6f) {
                        e.slowTimer = 2.4f;
                        applyDamage(h, e, (165 + h.atk * 1.15f) * scale, false, false);
                    }
            } else {
                h.buffTimer = 7.0f; h.moonArrowTimer = 7.0f;
                sound.playSfx("levelup", 0.6f, 60);
                addVfx("pillar", h.x, 0, h.z, 0, 1.6f, 0.46f, 0x38BDF8);
                addVfx("dome", h.x, 0.1f, h.z, 0, 4.0f, 0.46f, 0xE0F2FE);
                addVfx("ring", h.x, 0.22f, h.z, 0, 4.8f, 0.45f, 0xFDE047);
                if (h.isPlayer) addFloat(h.x, 3.1f, h.z, "MOONLIGHT OVERDRIVE!", 0xFFFDE047, 16);
            }
        } else if ("lyra".equals(h.heroId)) {
            if (idx == 0) {
                float tx = h.x + fx * 4.8f, tz = h.z + fz * 4.8f;
                sound.playSfx("thunder", 0.48f, 60);
                for (int i = 0; i < 5; i++) {
                    float a = h.rotY + ((i / 4f) - 0.5f) * 1.15f;
                    addLaser(h.x, 1.7f, h.z, h.x + (float) Math.sin(a) * 6.8f, 0.8f, h.z + (float) Math.cos(a) * 6.8f,
                            (i % 2 == 0) ? 0xC084FC : 0xFDE047, 0.28f);
                }
                addVfx("ring", tx, 0.22f, tz, 0, 4.8f, 0.38f, 0xC084FC);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - tx, e.z - tz) <= 5.0f) applyDamage(h, e, (180 + h.mag * 1.15f) * scale, true, false);
            } else if (idx == 1) {
                sound.playSfx("magic", 0.56f, 60);
                addVfx("ring", h.x, 0.22f, h.z, 0, 2.2f, 0.28f, 0xFDE047);
                if (tgt != null) fireProjectile(h, tgt, 21, (145 + h.mag * 0.95f) * scale, 0xFDE047, true, 1.65f, true, false);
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
                addVfx("ring", tx, 0.22f, tz, 0, 5.8f, 0.52f, 0xFDE047);
                addBurst(tx, 1.8f, tz, 0xFDE047, 14);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - tx, e.z - tz) <= 5.6f) applyDamage(h, e, (315 + h.mag * 1.75f) * scale, true, false);
            }
        } else { // Bastion Tank
            if (idx == 0) {
                sound.playSfx("explosion", 0.54f, 60);
                for (int i = 1; i <= 6; i++) {
                    float side = (i % 2 == 0 ? 1f : -1f) * 0.42f;
                    Vfx sp = new Vfx();
                    sp.kind = "spike";
                    sp.x = h.x + fx * (i * 1.05f) - fz * side; sp.y = 0.75f; sp.z = h.z + fz * (i * 1.05f) + fx * side;
                    sp.scale = 0.75f + i * 0.1f; sp.life = 0.52f; sp.maxLife = 0.52f; sp.hexColor = 0xF59E0B;
                    vfxList.add(sp);
                }
                addVfx("slash", h.x + fx * 1.6f, 1.15f, h.z + fz * 1.6f, h.rotY, 4.4f, 0.28f, 0xF59E0B);
                addVfx("ring", h.x + fx * 2.8f, 0.22f, h.z + fz * 2.8f, 0, 4.6f, 0.40f, 0xF59E0B);
                if (h.isPlayer) shake = Math.max(shake, 4.5f);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - (h.x + fx * 2.8f), e.z - (h.z + fz * 2.8f)) <= 4.7f) {
                        e.slowTimer = 2.2f;
                        applyDamage(h, e, (145 + h.atk * 1.0f) * scale, false, false);
                    }
            } else if (idx == 1) {
                float ox = h.x, oz = h.z;
                moveWithCollisions(h, h.x + fx * 6.2f, h.z + fz * 6.2f, h.radius);
                addDashTrail(ox, oz, h.x, h.z, 0xFACC15, 6);
                sound.playSfx("hitMetal", 0.58f, 60);
                addVfx("dome", h.x, 0.1f, h.z, 0, 3.6f, 0.36f, 0xFDE047);
                addVfx("ring", h.x, 0.22f, h.z, 0, 4.0f, 0.35f, 0xFDE047);
                if (h.isPlayer) shake = Math.max(shake, 5f);
                for (Unit e : getEnemiesOf(h.team, true))
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 4.0f) {
                        e.stunTimer = Math.max(e.stunTimer, 0.9f);
                        applyDamage(h, e, (130 + h.atk * 0.9f) * scale, false, false);
                    }
            } else {
                sound.playSfx("thunder", 0.68f, 60);
                for (int r = 0; r < 3; r++) addVfx("implode", h.x, 0.25f + r * 0.35f, h.z, 0, 6.2f, 0.46f + r * 0.08f, 0xFACC15);
                addVfx("pillar", h.x, 0, h.z, 0, 2.4f, 0.48f, 0xFACC15);
                addVfx("dome", h.x, 0.1f, h.z, 0, 6.0f, 0.55f, 0xF59E0B);
                addBurst(h.x, 1.6f, h.z, 0xFDE047, 14);
                for (Unit e : getEnemiesOf(h.team, true)) {
                    if (Math.hypot(e.x - h.x, e.z - h.z) <= 6.0f) {
                        if ("hero".equals(e.kind) || "minion".equals(e.kind)) {
                            moveWithCollisions(e, e.x + (h.x - e.x) * 0.55f, e.z + (h.z - e.z) * 0.55f, e.radius);
                        }
                        e.stunTimer = Math.max(e.stunTimer, 1.85f);
                        applyDamage(h, e, (230 + h.atk * 1.2f) * scale, false, false);
                    }
                }
            }
        }
        return true;
    }

    public synchronized void triggerRecall() {
        if (player == null || !player.alive || player.recallTimer > 0) return;
        player.recallTimer = 3.5f;
        sound.playSfx("magic", 0.38f, 100);
    }

    public synchronized void triggerRegen() {
        if (player == null || !player.alive || player.regenCd > 0) return;
        player.regenTimer = 5.0f;
        player.regenCd = 28f;
        sound.playSfx("chime", 0.42f, 100);
        addVfx("ring", player.x, 0.22f, player.z, 0, 2.2f, 0.35f, 0x4ADE80);
    }

    public synchronized void triggerFlicker() {
        if (player == null || !player.alive || player.flickerCd > 0) return;
        player.flickerCd = 25f;
        float ox = player.x, oz = player.z;
        addVfx("ring", ox, 0.22f, oz, 0, 2.2f, 0.30f, 0xFDE047);
        moveWithCollisions(player, player.x + (float) Math.sin(player.rotY) * 7.2f, player.z + (float) Math.cos(player.rotY) * 7.2f, player.radius);
        addDashTrail(ox, oz, player.x, player.z, 0xFDE047, 4);
        addVfx("pillar", player.x, 0, player.z, 0, 0.9f, 0.35f, 0xFDE047);
        sound.playSfx("magic", 0.45f, 80);
    }

    public synchronized void upgradeSkill(int idx) {
        if (player == null || idx < 0 || idx > 2) return;
        if (player.skillPts > 0 && player.skLvls[idx] < 4) {
            player.skillPts--;
            player.skLvls[idx]++;
            sound.playSfx("chime", 0.45f, 50);
        }
    }

    public synchronized void sendPing(String kind) {
        if (player == null || !running) return;
        sound.playSfx("bell", 0.44f, 120);
        int col = "attack".equals(kind) ? 0xFFEF4444 : ("retreat".equals(kind) ? 0xFFFACC15 : 0xFF38BDF8);
        String msg = "attack".equals(kind) ? "SERANG SEKARANG!" : ("retreat".equals(kind) ? "MUNDUR!" : "KUMPUL DI SINI!");
        addVfx("ring", player.x, 0.22f, player.z, 0, 5.0f, 0.70f, col & 0xFFFFFF);
        addFloat(player.x, 3.2f, player.z, msg, col, 15);
        PingMark pm = new PingMark();
        pm.x = player.x; pm.z = player.z; pm.color = col; pm.life = 3.5f;
        pings.add(pm);
        if ("gather".equals(kind) || "attack".equals(kind)) {
            rallyX = player.x; rallyZ = player.z; rallyTimer = 11f;
        } else {
            rallyTimer = 0;
        }
    }

    public synchronized GameDefs.EquipmentDef getRecommendedQuickBuy() {
        if (player == null || player.items.size() >= 6) return null;
        for (GameDefs.EquipmentDef it : GameDefs.EQUIPMENT) {
            if (!player.items.contains(it.id) && player.gold >= it.cost) return it;
        }
        return null;
    }

    public synchronized boolean buyEquipmentFor(Hero h, GameDefs.EquipmentDef it) {
        if (h == null || it == null || h.items.size() >= 6 || h.gold < it.cost || h.items.contains(it.id)) return false;
        h.gold -= it.cost;
        h.items.add(it.id);
        h.atk += it.atk; h.mag += it.mag;
        h.maxHp += it.maxHp; h.hp += it.maxHp;
        h.maxMana += it.maxMana; h.mana += it.maxMana;
        h.armor += it.armor; h.spd += it.spd; h.atkSpd += it.atkSpd;
        h.lifesteal += it.lifesteal; h.crit += it.crit;
        if (h.isPlayer) {
            sound.playSfx("coin", 0.45f, 60);
            addVfx("ring", h.x, 0.22f, h.z, 0, 2.2f, 0.30f, 0xFDE047);
            addFloat(h.x, 2.8f, h.z, "+ " + it.name, 0xFFFDE047, 14);
            if (listener != null) listener.onShopChanged();
        }
        return true;
    }

    private void grantExpGold(Hero h, float exp, float gold) {
        if (h == null) return;
        h.gold += gold;
        h.totalGoldEarnedHero += gold;
        if (h.isPlayer) totalGoldEarned += gold;
        h.exp += exp;
        while (h.exp >= h.maxExp && h.lvl < 15) {
            h.exp -= h.maxExp;
            h.lvl++;
            h.maxExp = Math.round(h.maxExp * 1.25f);
            h.skillPts++;
            h.maxHp += 120; h.hp = Math.min(h.maxHp, h.hp + 180);
            h.maxMana += 55; h.mana = Math.min(h.maxMana, h.mana + 100);
            h.atk += 10; h.mag += 10; h.armor += 2;
            if (h.isPlayer) {
                sound.playSfx("levelup", 0.48f, 100);
                addVfx("pillar", h.x, 0, h.z, 0, 0.9f, 0.42f, 0xFDE047);
                addFloat(h.x, 3.2f, h.z, "LEVEL UP! Lv." + h.lvl, 0xFFFDE047, 17);
            } else {
                int idx = h.lvl % 3;
                if (h.skLvls[idx] < 4) h.skLvls[idx]++;
            }
        }
        if (!h.isPlayer && h.items.size() < 6) {
            for (GameDefs.EquipmentDef it : GameDefs.EQUIPMENT) {
                if (!h.items.contains(it.id) && h.gold >= it.cost) {
                    buyEquipmentFor(h, it);
                    break;
                }
            }
        }
    }

    private void applyDamage(Unit attacker, Unit target, float rawDmg, boolean isMagic, boolean truePierce) {
        if (target == null || !target.alive || target.hp <= 0) return;
        float effArmor = truePierce ? target.armor * 0.32f : target.armor;
        float mult = isMagic ? (100f / (100f + effArmor * 0.5f)) : (100f / (100f + effArmor));
        boolean crit = false;
        float dmg = rawDmg * mult;

        if ("turret".equals(target.kind)) {
            Turret tt = (Turret) target;
            if (tt.nexus && isNexusShielded(tt.team)) {
                dmg *= 0.08f;
                if (attacker instanceof Hero && ((Hero) attacker).isPlayer)
                    addFloat(tt.x, 4.4f, tt.z, "HANCURKAN TURRET LANE DULU!", 0xFFFDE047, 13);
            } else if (isInnerTurretShielded(tt)) {
                dmg *= 0.32f;
                if (attacker instanceof Hero && ((Hero) attacker).isPlayer)
                    addFloat(tt.x, 4.2f, tt.z, "TURRET LUAR MASIH AKTIF!", 0xFFFBBF24, 12);
            } else if (attacker instanceof Hero) {
                boolean hasMinions = false;
                for (Minion m : minions) {
                    if (m.alive && m.team.equals(attacker.team) && Math.hypot(m.x - tt.x, m.z - tt.z) <= tt.range + 1.2f) {
                        hasMinions = true; break;
                    }
                }
                if (!hasMinions) dmg *= 0.45f;
            }
        }

        if (!isMagic && !truePierce && attacker instanceof Hero && Math.random() < ((Hero) attacker).crit) {
            dmg *= 1.65f; crit = true;
        }
        int finalDmg = Math.max(5, Math.round(dmg));
        target.hp -= finalDmg;

        // Track Match Analytics (Hero Damage, Damage Taken, Turret Damage!)
        if (attacker instanceof Hero) {
            Hero ah = (Hero) attacker;
            if ("turret".equals(target.kind)) ah.turretDamage += finalDmg;
            else ah.damageDealt += finalDmg;
        }
        if (target instanceof Hero) {
            ((Hero) target).damageTaken += finalDmg;
        }

        // Turret Aggro Switch on Hero-vs-Hero Damage inside Turret Range!
        if (attacker instanceof Hero && target instanceof Hero && !attacker.team.equals(target.team)) {
            for (Turret t : turrets) {
                if (t.alive && t.team.equals(target.team) && Math.hypot(attacker.x - t.x, attacker.z - t.z) <= t.range) {
                    t.aggroHero = (Hero) attacker;
                    t.aggroTimer = 3.5f;
                }
            }
        }

        if (target.recallTimer > 0) target.recallTimer = 0;

        if (attacker instanceof Hero && ((Hero) attacker).lifesteal > 0 && !"turret".equals(target.kind)) {
            Hero ah = (Hero) attacker;
            ah.hp = Math.min(ah.maxHp, ah.hp + Math.round(finalDmg * ah.lifesteal));
        }

        if ((attacker instanceof Hero && ((Hero) attacker).isPlayer) || (target instanceof Hero && ((Hero) target).isPlayer)) {
            int col = truePierce ? 0xFFF87171 : (crit ? 0xFFFDE047 : (isMagic ? 0xFFC084FC : 0xFFFFFFFF));
            addFloat(target.x, 2.2f, target.z, (crit ? "CRIT -" : "-") + finalDmg, col, crit || truePierce ? 15 : 13);
        }

        if (target.hp <= 0) handleKill(attacker, target);
    }

    private void handleKill(Unit killer, Unit victim) {
        victim.alive = false;
        victim.hp = 0;

        if ("minion".equals(victim.kind)) {
            if (killer instanceof Hero) {
                Hero kh = (Hero) killer;
                grantExpGold(kh, 45, 32);
                if (kh.isPlayer) {
                    sound.playSfx("coin", 0.30f, 80);
                    addFloat(victim.x, 1.8f, victim.z, "+32g", 0xFFFDE047, 13);
                }
            }
            addBurst(victim.x, 0.8f, victim.z, "blue".equals(victim.team) ? 0x38BDF8 : 0xF87171, 6);
        } else if ("jungle".equals(victim.kind)) {
            JungleMob jm = (JungleMob) victim;
            jm.respawn = "lord".equals(jm.mobKind) ? 45f : 32f;
            if (killer instanceof Hero) {
                Hero kh = (Hero) killer;
                grantExpGold(kh, jm.expReward, jm.reward);
                kh.buffTimer = 28f;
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
            shake = 12f;
            sound.playSfx("explosion", 0.65f, 100);
            addVfx("ring", tt.x, 0.25f, tt.z, 0, 6.5f, 0.5f, 0xFB923C);
            addBurst(tt.x, 2.5f, tt.z, 0xFB923C, 20);
            if (tt.nexus) {
                endMatch("red".equals(tt.team));
                return;
            }
            if ("red".equals(tt.team)) turretsDestroyed++;
            boolean killerBlue = "red".equals(tt.team);
            announce("TURRET DESTROYED!", "Turret " + (killerBlue ? "Tim Merah" : "Tim Biru") + " diruntuhkan!", killerBlue, "turret");
            for (Hero h : heroes) if (h.team.equals(killerBlue ? "blue" : "red")) grantExpGold(h, 120, 140);
        } else if ("hero".equals(victim.kind)) {
            Hero vh = (Hero) victim;
            vh.deaths++;
            vh.streak = 0;
            vh.respawnTimer = 6f + Math.min(10f, (float) Math.floor(vh.lvl * 0.8f));
            addBurst(vh.x, 1.4f, vh.z, "blue".equals(vh.team) ? 0x38BDF8 : 0xEF4444, 16);
            sound.playSfx("explosion", 0.48f, 80);
            if ("red".equals(vh.team)) blueScore++; else redScore++;

            if (killer instanceof Hero) {
                Hero kh = (Hero) killer;
                kh.kills++;
                kh.streak++;
                kh.multiKill = kh.multiTimer > 0 ? kh.multiKill + 1 : 1;
                kh.multiTimer = 9.0f;
                grantExpGold(kh, 160, 210);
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
            float dmgFactor = Math.min(4.0f, (h.damageDealt + h.turretDamage * 1.3f) / 3800f);
            float tankFactor = Math.min(2.0f, h.damageTaken / 4500f);
            float score = Math.min(14.5f, Math.max(3.8f, 4.8f + kda * 1.25f + dmgFactor + tankFactor));
            h.ratingScore = Math.round(score * 10f) / 10f;
            h.isMvp = false;
            h.medalLabel = score >= 8.8f ? "GOLD" : (score >= 6.4f ? "SILVER" : "BRONZE");
            if ("blue".equals(h.team)) {
                if (bestBlue == null || h.ratingScore > bestBlue.ratingScore) bestBlue = h;
            } else {
                if (bestRed == null || h.ratingScore > bestRed.ratingScore) bestRed = h;
            }
        }
        if (bestBlue != null) { bestBlue.isMvp = true; bestBlue.medalLabel = "MVP"; }
        if (bestRed != null) { bestRed.isMvp = true; bestRed.medalLabel = "MVP"; }
    }

    private void endMatch(boolean isVictory) {
        ended = true;
        running = false;
        lastVictory = isVictory;
        mapPanActive = false;
        computeMatchMedals();
        if (profile != null && player != null) {
            lastRewards = profile.recordMatchResult(isVictory, player.isMvp && isVictory, player.kills, turretsDestroyed);
        }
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
        while (pit.hasNext()) {
            PingMark pm = pit.next();
            pm.life -= dt;
            if (pm.life <= 0) pit.remove();
        }

        waveTimer -= dt;
        if (waveTimer <= 0) { waveTimer = 22f; spawnMinionWave(); }

        for (Hero h : heroes) {
            h.gold += dt * 4.5f;
            h.totalGoldEarnedHero += dt * 4.5f;
            if (h.isPlayer) totalGoldEarned += dt * 4.5f;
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

            if (h.atkCd > 0) h.atkCd -= dt;
            if (h.regenCd > 0) h.regenCd -= dt;
            if (h.flickerCd > 0) h.flickerCd -= dt;
            if (h.stunTimer > 0) h.stunTimer -= dt;
            if (h.slowTimer > 0) h.slowTimer -= dt;
            if (h.buffTimer > 0) h.buffTimer -= dt;
            if (h.moonArrowTimer > 0) h.moonArrowTimer -= dt;
            if (h.multiTimer > 0) h.multiTimer -= dt;
            if (h.attackAnim > 0) h.attackAnim = Math.max(0, h.attackAnim - dt);
            if (h.skillAnim > 0) h.skillAnim = Math.max(0, h.skillAnim - dt);
            for (int s = 0; s < 3; s++) if (h.skCds[s] > 0) h.skCds[s] = Math.max(0, h.skCds[s] - dt);

            h.mana = Math.min(h.maxMana, h.mana + 14f * dt);
            boolean blue = "blue".equals(h.team);
            float fxPos = blue ? GameDefs.BLUE_FOUNTAIN_X : GameDefs.RED_FOUNTAIN_X;
            float fzPos = blue ? GameDefs.BLUE_FOUNTAIN_Z : GameDefs.RED_FOUNTAIN_Z;
            if (Math.hypot(h.x - fxPos, h.z - fzPos) < 6.5f) {
                h.hp = Math.min(h.maxHp, h.hp + h.maxHp * 0.25f * dt);
                h.mana = Math.min(h.maxMana, h.mana + h.maxMana * 0.35f * dt);
            }
            if (h.regenTimer > 0) {
                h.regenTimer -= dt;
                h.hp = Math.min(h.maxHp, h.hp + 75f * dt);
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
                            for (Minion m : minions) {
                                if (m.alive && m.team.equals(h.team) && Math.hypot(m.x - t.x, m.z - t.z) <= t.range - 0.5f) {
                                    alliedMinion = true; break;
                                }
                            }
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
                                GameDefs.HeroDef hd = GameDefs.HEROES.get(h.heroId);
                                if (h.skCds[2] <= 0 && h.mana >= hd.skills[2].mana) castSkill(h, 2, null);
                                else if (h.skCds[0] <= 0 && Math.random() < 0.08) castSkill(h, 0, null);
                                else if (h.skCds[1] <= 0 && Math.random() < 0.08) castSkill(h, 1, null);
                            }
                            performBasicAttack(h, "auto");
                        } else {
                            float tx = h.x + ((enemyT.x - h.x) / dist) * 2.5f;
                            float tz = h.z + ((enemyT.z - h.z) / dist) * 2.5f;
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

            float spd = h.spd * (h.slowTimer > 0 ? 0.55f : 1f) * (h.buffTimer > 0 ? 1.25f : 1f);
            h.moving = Math.hypot(mvX, mvZ) > 0.08f;
            if (h.moving) {
                h.recallTimer = 0;
                moveWithCollisions(h, h.x + mvX * spd * dt, h.z + mvZ * spd * dt, h.radius);
                h.rotY = (float) Math.atan2(mvX, mvZ);
                h.walkPhase += dt * 11f;
            }
            h.inBush = false;
            for (Bush b : bushes) {
                if (Math.hypot(h.x - b.x, h.z - b.z) < b.r) { h.inBush = true; break; }
            }
        }

        // 2) Minions (Solid Collision!)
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
                        if (m.isRanged) fireProjectile(m, tgt, 16, m.atk, "blue".equals(m.team) ? 0x7DD3FC : 0xFCA5A5, false, 0, false, false);
                        else applyDamage(m, tgt, m.atk, false, false);
                    }
                } else {
                    moveWithCollisions(m, m.x + ((tgt.x - m.x) / dist) * m.spd * dt, m.z + ((tgt.z - m.z) / dist) * m.spd * dt, m.radius);
                }
            } else {
                float[] wp = m.pts[Math.min(m.pts.length - 1, m.wpIdx)];
                float dx = wp[0] - m.x, dz = wp[1] - m.z, d = (float) Math.hypot(dx, dz);
                if (d < 2.2f && m.wpIdx < m.pts.length - 1) m.wpIdx++;
                else if (d > 0.2f) {
                    m.rotY = (float) Math.atan2(dx, dz);
                    moveWithCollisions(m, m.x + (dx / d) * m.spd * dt, m.z + (dz / d) * m.spd * dt, m.radius);
                }
            }
        }

        // 3) Lethal Anti-Rush Turrets + Base Fountain Laser
        boolean pWarn = false;
        for (Turret t : turrets) {
            if (!t.alive) continue;
            if (t.cd > 0) t.cd -= dt;
            if (t.aggroTimer > 0) {
                t.aggroTimer -= dt;
                if (t.aggroTimer <= 0) t.aggroHero = null;
            }
            List<Unit> inRange = new ArrayList<>();
            boolean hasEnemyMinions = false;
            for (Unit e : getEnemiesOf(t.team, false)) {
                if (Math.hypot(e.x - t.x, e.z - t.z) <= t.range) {
                    inRange.add(e);
                    if ("minion".equals(e.kind)) hasEnemyMinions = true;
                }
            }
            Unit tgt = null;
            if (t.aggroHero != null && t.aggroHero.alive && Math.hypot(t.aggroHero.x - t.x, t.aggroHero.z - t.z) <= t.range) {
                tgt = t.aggroHero;
            } else {
                float bestD = Float.MAX_VALUE;
                int bestP = 99;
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
                boolean pierce = false;
                if ("hero".equals(tgt.kind)) {
                    if (t.heroLockId == tgt.uid) t.heroHits = Math.min(8, t.heroHits + 1);
                    else { t.heroLockId = tgt.uid; t.heroHits = 1; }
                    float escal = 1f + (t.heroHits - 1) * 0.58f;
                    float diveMult = hasEnemyMinions ? 1f : 1.48f;
                    shotDmg = t.atk * escal * diveMult;
                    pierce = true;
                    t.cd = hasEnemyMinions ? 0.92f : 0.72f;
                    if (!hasEnemyMinions) tgt.slowTimer = Math.max(tgt.slowTimer, 0.85f);
                    addLaser(t.x, t.nexus ? 3.5f : 4.35f, t.z, tgt.x, 1.3f, tgt.z, "blue".equals(t.team) ? 0x38BDF8 : 0xEF4444, 0.24f);
                } else {
                    t.cd = 1.05f;
                }
                fireProjectile(t, tgt, 27, shotDmg, "blue".equals(t.team) ? 0x38BDF8 : 0xEF4444, false, 0, false, pierce);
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
                    applyDamage(fake, h, 780, false, true);
                }
            }
        }

        // 4) Jungle Monsters & Lord of Dawn
        for (JungleMob j : jungle) {
            if (!j.alive) {
                j.respawn -= dt;
                if (j.respawn <= 0) { j.alive = true; j.hp = j.maxHp; j.x = j.homeX; j.z = j.homeZ; }
                continue;
            }
            if (j.cd > 0) j.cd -= dt;
            if (j.attackAnim > 0) j.attackAnim = Math.max(0, j.attackAnim - dt);
            Hero near = null;
            if (j.hp < j.maxHp) {
                for (Hero h : heroes) {
                    if (h.alive && Math.hypot(h.x - j.x, h.z - j.z) < 6.2f) { near = h; break; }
                }
            }
            if (near != null) {
                j.rotY = (float) Math.atan2(near.x - j.x, near.z - j.z);
                if (j.cd <= 0) {
                    boolean isLord = "lord".equals(j.mobKind);
                    j.cd = isLord ? 1.45f : 1.5f;
                    j.attackAnim = 0.38f;
                    applyDamage(j, near, j.atk, false, false);
                    if (isLord) {
                        addVfx("slash", j.x, 1.4f, j.z, j.rotY, 4.4f, 0.28f, 0xF97316);
                        addVfx("ring", near.x, 0.22f, near.z, 0, 2.8f, 0.35f, 0xF59E0B);
                        sound.playSfx("explosion", 0.35f, 180);
                    }
                }
            } else {
                j.rotY = (float) Math.sin(time * 0.7f + j.uid) * 0.45f + 0.785f;
            }
        }

        // 5) Projectiles
        Iterator<Projectile> prit = projectiles.iterator();
        while (prit.hasNext()) {
            Projectile p = prit.next();
            p.life -= dt;
            if (p.life <= 0 || p.target == null || !p.target.alive) { prit.remove(); continue; }
            float dx = p.target.x - p.x, dz = p.target.z - p.z;
            float dist = (float) Math.hypot(dx, dz), step = p.speed * dt;
            if (dist <= step + 0.55f) {
                if (p.stunDur > 0) {
                    p.target.stunTimer = Math.max(p.target.stunTimer, p.stunDur);
                    addVfx("dome", p.target.x, 0.1f, p.target.z, 0, 2.2f, 0.34f, 0xFDE047);
                }
                applyDamage(p.attacker, p.target, p.dmg, p.isMagic, p.truePierce);
                addBurst(p.target.x, 1.2f, p.target.z, p.hexColor, p.isOrb ? 10 : 4);
                prit.remove();
            } else {
                p.x += (dx / dist) * step;
                p.z += (dz / dist) * step;
            }
        }

        // 6) VFX & Floating Texts
        Iterator<Vfx> vit = vfxList.iterator();
        while (vit.hasNext()) {
            Vfx v = vit.next();
            v.life -= dt;
            if ("part".equals(v.kind) || "arrow".equals(v.kind)) {
                v.x += v.vx * dt; v.y += v.vy * dt; v.z += v.vz * dt;
                if ("part".equals(v.kind)) v.vy -= 12f * dt;
            } else if ("wave".equals(v.kind)) {
                v.x += v.vx * dt; v.z += v.vz * dt;
            }
            if (v.life <= 0) vit.remove();
        }

        Iterator<FloatText> fit = floats.iterator();
        while (fit.hasNext()) {
            FloatText f = fit.next();
            f.life -= dt;
            f.y += 1.6f * dt;
            if (f.life <= 0) fit.remove();
        }
    }
}
