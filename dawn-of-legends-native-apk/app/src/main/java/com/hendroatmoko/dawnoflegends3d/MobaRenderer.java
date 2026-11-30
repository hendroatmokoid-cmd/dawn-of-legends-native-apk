package com.hendroatmoko.dawnoflegends3d;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Pure Native OpenGL ES 2.0 3D Renderer for Dawn of Legends 3D.
 * Zero WebView, Zero Shadow-Map Stall, Pre-allocated Matrices -> Silky 60 FPS & Cool Phone!
 */
public final class MobaRenderer implements GLSurfaceView.Renderer {

    private final GameWorld world;
    private final Runnable hudInvalidator;

    private Mesh3D.Shader3D shader;
    private Mesh3D mCube, mPlane, mCyl, mTaper, mCone, mOcta, mSphere, mRing, mArc;

    private final float[] projM = new float[16];
    private final float[] viewM = new float[16];
    private final float[] vpM = new float[16];
    private final float[] modelM = new float[16];
    private final float[] mvpM = new float[16];
    private final float[] tmpV = new float[4];
    private final float[] resV = new float[4];

    private int viewW = 1280, viewH = 720;
    private float camX = -38f, camY = 20f, camZ = 56f;
    private long lastNs = 0;

    private static final float[][] ZOOM_VALS = {{20f, 18f}, {26.5f, 22.5f}, {15.5f, 13.5f}};

    public MobaRenderer(GameWorld world, Runnable hudInvalidator) {
        this.world = world;
        this.hudInvalidator = hudInvalidator;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0.05f, 0.10f, 0.17f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);

        shader = new Mesh3D.Shader3D();
        mCube = Mesh3D.createCube();
        mPlane = Mesh3D.createPlane();
        mCyl = Mesh3D.createCylinder(10, 1.0f);
        mTaper = Mesh3D.createCylinder(8, 0.75f);
        mCone = Mesh3D.createCone(8);
        mOcta = Mesh3D.createOctahedron();
        mSphere = Mesh3D.createSphere(7, 10);
        mRing = Mesh3D.createRing(28, 0.84f, 0f, (float) (Math.PI * 2));
        mArc = Mesh3D.createRing(16, 0.56f, (float) (-Math.PI * 0.45), (float) (Math.PI * 0.90));
        lastNs = System.nanoTime();
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        viewW = Math.max(1, width);
        viewH = Math.max(1, height);
        GLES20.glViewport(0, 0, viewW, viewH);
        float asp = (float) viewW / viewH;
        Matrix.perspectiveM(projM, 0, 44f, asp, 0.8f, 175f);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = (now - lastNs) / 1e9f;
        // Optional Power-Save 45 FPS cap keeps battery & temperature super low!
        if (world.powerSaveMode && dt < 0.022f) {
            try { Thread.sleep((long) ((0.022f - dt) * 1000f)); } catch (InterruptedException ignored) {}
            now = System.nanoTime();
            dt = (now - lastNs) / 1e9f;
        }
        lastNs = now;
        dt = Math.min(0.045f, Math.max(0.001f, dt));

        synchronized (world) {
            world.step(dt);

            // Smooth Follow Camera
            float[] zv = ZOOM_VALS[world.zoomPreset % ZOOM_VALS.length];
            float tx, tz;
            if (world.running && world.player != null) {
                tx = world.player.alive ? world.player.x : GameDefs.BLUE_FOUNTAIN_X;
                tz = world.player.alive ? world.player.z : GameDefs.BLUE_FOUNTAIN_Z;
            } else {
                tx = 0; tz = 0;
            }
            float shX = world.shake > 0.1f ? ((float) Math.random() - 0.5f) * world.shake * 0.18f : 0f;
            float shZ = world.shake > 0.1f ? ((float) Math.random() - 0.5f) * world.shake * 0.18f : 0f;
            float targetY = world.running ? zv[0] : 38f;
            float targetZ = tz + (world.running ? zv[1] : 34f);
            camX += (tx - camX) * 0.14f + shX;
            camY += (targetY - camY) * 0.14f;
            camZ += (targetZ - camZ) * 0.14f + shZ;
            Matrix.setLookAtM(viewM, 0, camX, camY, camZ, camX - shX, 0.6f, camZ - (world.running ? zv[1] : 34f) - shZ, 0f, 1f, 0f);
            Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0);

            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            shader.use();

            drawArena();
            drawTurrets();
            drawJungle();
            drawMinions();
            drawHeroes();
            drawAimIndicator();
            drawProjectiles();
            drawVfx();
            projectHudPoints();
        }

        if (hudInvalidator != null) hudInvalidator.run();
    }

    private void drawMesh(Mesh3D mesh, float x, float y, float z, float rx, float ry, float rz,
                          float sx, float sy, float sz, int hex, float alpha, float emissive) {
        Matrix.setIdentityM(modelM, 0);
        Matrix.translateM(modelM, 0, x, y, z);
        if (ry != 0) Matrix.rotateM(modelM, 0, ry, 0, 1, 0);
        if (rx != 0) Matrix.rotateM(modelM, 0, rx, 1, 0, 0);
        if (rz != 0) Matrix.rotateM(modelM, 0, rz, 0, 0, 1);
        Matrix.scaleM(modelM, 0, sx, sy, sz);
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
        float r = ((hex >> 16) & 0xFF) / 255f;
        float g = ((hex >> 8) & 0xFF) / 255f;
        float b = (hex & 0xFF) / 255f;
        shader.draw(mesh, mvpM, modelM, r, g, b, alpha, emissive);
    }

    private void drawArena() {
        // Lush Emerald Land of Dawn Turf
        drawMesh(mPlane, 0, 0, 0, 0, 0, 0, 118, 1, 118, 0x2D5A34, 1f, 0f);

        // Sparkling Animated Diagonal River
        float rip = 0.20f + 0.12f * (float) Math.sin(world.time * 2.5f);
        drawMesh(mPlane, 0, 0.04f, 0, 0, 45f, 0, 134, 1, 7.8f, 0x0EA5E9, 0.92f, rip);

        // 3 Stone-Paved MOBA Lanes
        drawMesh(mPlane, 0, 0.07f, 0, 0, -45f, 0, 120, 1, 7.2f, 0x9C8B70, 1f, 0f);   // Mid
        drawMesh(mPlane, -42, 0.07f, 0, 0, 90f, 0, 88, 1, 7.2f, 0x9C8B70, 1f, 0f);   // Top left
        drawMesh(mPlane, 0, 0.07f, -42, 0, 0f, 0, 88, 1, 7.2f, 0x9C8B70, 1f, 0f);    // Top right
        drawMesh(mPlane, 0, 0.07f, 42, 0, 0f, 0, 88, 1, 7.2f, 0x9C8B70, 1f, 0f);     // Bot left
        drawMesh(mPlane, 42, 0.07f, 0, 0, 90f, 0, 88, 1, 7.2f, 0x9C8B70, 1f, 0f);    // Bot right

        // Blue & Red Base Sanctuaries + Fountain Rings
        drawMesh(mCyl, GameDefs.BLUE_NEXUS_X, 0.12f, GameDefs.BLUE_NEXUS_Z, 0, 0, 0, 23, 0.24f, 23, 0xCBD5E1, 1f, 0f);
        drawMesh(mRing, GameDefs.BLUE_FOUNTAIN_X, 0.28f, GameDefs.BLUE_FOUNTAIN_Z, 0, 0, 0, 4.1f, 1, 4.1f, 0x38BDF8, 0.95f, 0.9f);
        drawMesh(mCyl, GameDefs.RED_NEXUS_X, 0.12f, GameDefs.RED_NEXUS_Z, 0, 0, 0, 23, 0.24f, 23, 0x64748B, 1f, 0f);
        drawMesh(mRing, GameDefs.RED_FOUNTAIN_X, 0.28f, GameDefs.RED_FOUNTAIN_Z, 0, 0, 0, 4.1f, 1, 4.1f, 0xF87171, 0.95f, 0.9f);

        // Lord Pit Ring
        drawMesh(mRing, -13f, 0.10f, -13f, 0, world.time * 18f, 0, 4.8f, 1, 4.8f, 0xFACC15, 0.65f, 0.8f);

        // Stone Cliff Walls
        for (GameWorld.Wall w : world.walls) {
            drawMesh(mCube, w.x, 1.25f, w.z, 0, 0, 0, w.hw * 2f, 2.5f, w.hd * 2f, 0x475569, 1f, 0f);
            drawMesh(mCube, w.x, 2.55f, w.z, 0, 0, 0, w.hw * 1.92f, 0.22f, w.hd * 1.92f, 0x33663B, 1f, 0f);
        }

        // Solid Pine Trees & Mossy Boulders
        for (GameWorld.Obstacle ob : world.obstacles) {
            if (ob.isTree) {
                drawMesh(mCyl, ob.x, 0.7f, ob.z, 0, 0, 0, 0.65f, 1.4f, 0.65f, 0x5C3A21, 1f, 0f);
                drawMesh(mCone, ob.x, 2.2f, ob.z, 0, 0, 0, 2.8f, 2.2f, 2.8f, 0x1E5C2B, 1f, 0f);
                drawMesh(mCone, ob.x, 3.4f, ob.z, 0, 0, 0, 2.0f, 1.8f, 2.0f, 0x2D7A39, 1f, 0f);
            } else {
                float r = ob.r;
                drawMesh(mOcta, ob.x, r * 0.58f, ob.z, 12f, 25f, 0, r * 1.9f, r * 1.45f, r * 1.8f, 0x64748B, 1f, 0f);
                drawMesh(mOcta, ob.x, r * 1.15f, ob.z, 0, 15f, 0, r * 1.2f, r * 0.55f, r * 1.1f, 0x15803D, 1f, 0f);
            }
        }

        // Stealth Bushes
        for (GameWorld.Bush b : world.bushes) {
            drawMesh(mSphere, b.x - 0.7f, 0.52f, b.z, 0, 0, 0, 1.6f, 1.2f, 1.5f, 0x22C55E, 0.92f, 0f);
            drawMesh(mSphere, b.x + 0.7f, 0.52f, b.z + 0.25f, 0, 0, 0, 1.55f, 1.15f, 1.5f, 0x16A34A, 0.92f, 0f);
        }
    }

    private void drawTurrets() {
        for (GameWorld.Turret t : world.turrets) {
            if (!t.alive) continue;
            boolean blue = "blue".equals(t.team);
            int teamHex = blue ? 0x38BDF8 : 0xF87171;
            int stoneHex = blue ? 0xCBD5E1 : 0x475569;
            float bob = (float) Math.sin(world.time * 3f) * 0.16f;
            float spin = world.time * 95f;

            if (t.nexus) {
                drawMesh(mCyl, t.x, 0.42f, t.z, 0, 0, 0, 7.2f, 0.85f, 7.2f, stoneHex, 1f, 0f);
                drawMesh(mRing, t.x, 0.96f, t.z, 0, 0, 0, 2.7f, 1, 2.7f, 0xFACC15, 1f, 0.4f);
                drawMesh(mOcta, t.x, 3.2f + bob, t.z, 0, spin, 0, 2.7f, 4.8f, 2.7f, teamHex, 1f, 0.85f);
                if (world.isNexusShielded(t.team)) {
                    drawMesh(mSphere, t.x, 2.2f, t.z, 0, world.time * 32f, 0, 8.2f, 6.2f, 8.2f, teamHex, 0.22f, 0.9f);
                }
            } else {
                drawMesh(mCyl, t.x, 0.32f, t.z, 0, 0, 0, 3.6f, 0.65f, 3.6f, stoneHex, 1f, 0f);
                drawMesh(mTaper, t.x, 2.0f, t.z, 0, 0, 0, 2.3f, 2.8f, 2.3f, stoneHex, 1f, 0f);
                drawMesh(mRing, t.x, 3.45f, t.z, 0, 0, 0, 1.3f, 1, 1.3f, 0xFACC15, 1f, 0.4f);
                drawMesh(mOcta, t.x, 4.35f + bob, t.z, 0, spin, 0, 1.45f, 1.85f, 1.45f, teamHex, 1f, 0.85f);
            }

            // Ground Range Ring
            float ringAlpha = 0.16f;
            int ringCol = teamHex;
            if (!blue && world.player != null && Math.hypot(world.player.x - t.x, world.player.z - t.z) < t.range + 4.5f) {
                boolean locked = (t.heroLockId == world.player.uid);
                ringAlpha = locked ? 0.88f : 0.42f;
                ringCol = locked ? 0xEF4444 : 0xFACC15;
            }
            drawMesh(mRing, t.x, 0.11f, t.z, 0, 0, 0, t.range, 1, t.range, ringCol, ringAlpha, 0.9f);
        }
    }

    private void drawJungle() {
        for (GameWorld.JungleMob j : world.jungle) {
            if (!j.alive) continue;
            float deg = (float) Math.toDegrees(j.rotY);
            float fx = (float) Math.sin(j.rotY), fz = (float) Math.cos(j.rotY);
            float rx = fz, rz = -fx;
            float atkP = j.attackAnim > 0 ? Math.min(1f, j.attackAnim / 0.38f) : 0f;
            float swing = (float) Math.sin(atkP * Math.PI);
            float bob = (float) Math.sin(world.time * 2.4f + j.uid) * 0.08f;

            if ("lord".equals(j.mobKind)) {
                // Articulated Lord of Dawn Boss!
                drawMesh(mRing, j.x, 0.12f, j.z, 0, world.time * 42f, 0, 2.6f, 1, 2.6f, 0xF59E0B, 0.65f, 0.9f);
                drawMesh(mCyl, j.x - rx * 0.55f, 0.72f, j.z - rz * 0.55f, 0, deg, 0, 0.72f, 1.45f, 0.72f, 0x18181B, 1f, 0f);
                drawMesh(mCyl, j.x + rx * 0.55f, 0.72f, j.z + rz * 0.55f, 0, deg, 0, 0.72f, 1.45f, 0.72f, 0x18181B, 1f, 0f);
                drawMesh(mTaper, j.x, 2.25f + bob, j.z, swing * 16f, deg + swing * 25f, 0, 2.2f, 1.5f, 1.6f, 0x18181B, 1f, 0f);
                drawMesh(mOcta, j.x + fx * 0.75f, 2.3f + bob, j.z + fz * 0.75f, 0, deg, 0, 0.85f, 1.15f, 0.55f, 0xFF6B00, 1f, 1f);
                drawMesh(mSphere, j.x - rx * 1.15f, 2.85f + bob, j.z - rz * 1.15f, 0, deg, 0, 1.1f, 1.0f, 1.1f, 0x27272A, 1f, 0f);
                drawMesh(mSphere, j.x + rx * 1.15f, 2.85f + bob, j.z + rz * 1.15f, 0, deg, 0, 1.1f, 1.0f, 1.1f, 0x27272A, 1f, 0f);
                drawMesh(mCube, j.x - fx * 0.78f, 1.8f + bob, j.z - fz * 0.78f, 14f, deg, 0, 1.75f, 2.3f, 0.1f, 0x7F1D1D, 1f, 0f);
                drawMesh(mCyl, j.x, 3.35f + bob, j.z, 0, deg, 0, 0.92f, 0.75f, 0.92f, 0x18181B, 1f, 0f);
                drawMesh(mCone, j.x - rx * 0.35f, 3.95f + bob, j.z - rz * 0.35f, 0, deg, 24f, 0.25f, 0.8f, 0.25f, 0xF59E0B, 1f, 0.4f);
                drawMesh(mCone, j.x + rx * 0.35f, 3.95f + bob, j.z + rz * 0.35f, 0, deg, -24f, 0.25f, 0.8f, 0.25f, 0xF59E0B, 1f, 0.4f);
                // Colossal Molten Greatsword!
                float swPitch = atkP > 0 ? (-65f + (1f - atkP) * 145f) : 45f;
                drawMesh(mCube, j.x + rx * 1.25f + fx * 0.85f, 2.35f + bob, j.z + rz * 1.25f + fz * 0.85f, swPitch, deg, 0, 0.38f, 3.1f, 0.14f, 0xFF6B00, 1f, 1f);
            } else {
                // Elemental Stone Buff Golem
                int col = "bluebuff".equals(j.mobKind) ? 0x38BDF8 : 0xEF4444;
                drawMesh(mOcta, j.x, 1.35f + bob, j.z, 0, deg, 0, 1.9f, 1.75f, 1.65f, 0x334155, 1f, 0f);
                drawMesh(mOcta, j.x + fx * 0.65f, 1.4f + bob, j.z + fz * 0.65f, 0, deg, 0, 0.8f, 0.8f, 0.65f, col, 1f, 0.95f);
                drawMesh(mCube, j.x, 2.25f + bob, j.z, 0, deg, 0, 0.65f, 0.5f, 0.6f, 0x475569, 1f, 0f);
                drawMesh(mCone, j.x, 2.75f + bob, j.z, 0, deg, 0, 0.45f, 0.72f, 0.45f, col, 1f, 0.9f);
                drawMesh(mCube, j.x + rx * 1.05f, 1.25f + bob + swing * 0.4f, j.z + rz * 1.05f, -swing * 70f, deg, 0, 0.44f, 1.15f, 0.44f, 0x475569, 1f, 0f);
                drawMesh(mCube, j.x - rx * 1.05f, 1.25f + bob + swing * 0.4f, j.z - rz * 1.05f, -swing * 70f, deg, 0, 0.44f, 1.15f, 0.44f, 0x475569, 1f, 0f);
            }
        }
    }

    private void drawMinions() {
        for (GameWorld.Minion m : world.minions) {
            if (!m.alive) continue;
            boolean blue = "blue".equals(m.team);
            int col = blue ? 0x2563EB : 0xDC2626;
            float hop = Math.abs((float) Math.sin(world.time * 9f + m.uid)) * 0.08f;
            float deg = (float) Math.toDegrees(m.rotY);
            drawMesh(mTaper, m.x, 0.46f + hop, m.z, 0, deg, 0, 0.72f, 0.82f, 0.72f, col, 1f, 0f);
            drawMesh(mSphere, m.x, 1.05f + hop, m.z, 0, deg, 0, 0.46f, 0.46f, 0.46f, m.isRanged ? 0xFDE047 : 0xCBD5E1, 1f, m.isRanged ? 0.5f : 0f);
        }
    }

    private void drawHeroes() {
        for (GameWorld.Hero h : world.heroes) {
            if (!h.alive) continue;
            GameDefs.HeroDef def = GameDefs.HEROES.get(h.heroId);
            boolean blue = "blue".equals(h.team);
            boolean isTank = "bastion".equals(h.heroId);
            boolean isMage = "lyra".equals(h.heroId);
            boolean isArcher = "sylva".equals(h.heroId);

            float sw = h.moving ? (float) Math.sin(h.walkPhase) : 0f;
            float breathe = (float) Math.sin(world.time * 3.4f + h.uid) * 0.035f;
            float atkP = h.attackAnim > 0 ? Math.min(1f, h.attackAnim / 0.34f) : 0f;
            float atkSwing = (float) Math.sin(atkP * Math.PI);
            float skMax = (h.skillAnimIdx == 2) ? 0.62f : 0.48f;
            float skP = h.skillAnim > 0 ? Math.min(1f, h.skillAnim / skMax) : 0f;
            float skArc = (float) Math.sin(skP * Math.PI);

            float jumpH = 0f, spinAdd = 0f;
            if (skP > 0) {
                if ("valen".equals(h.heroId) && h.skillAnimIdx == 0) jumpH = skArc * 1.65f;
                else if ("valen".equals(h.heroId) && h.skillAnimIdx == 1) spinAdd = (1f - skP) * 720f;
                else if (isMage && h.skillAnimIdx == 2) jumpH = skArc * 1.15f;
                else if (isTank && h.skillAnimIdx == 2) jumpH = skArc * 1.45f;
            }

            float deg = (float) Math.toDegrees(h.rotY) + spinAdd;
            float rad = (float) Math.toRadians(deg);
            float fx = (float) Math.sin(rad), fz = (float) Math.cos(rad);
            float rx = fz, rz = -fx;
            float baseY = 0.08f + Math.abs(sw) * 0.11f + (h.moving ? 0 : breathe) + jumpH;
            float alpha = (h.inBush && h.isPlayer) ? 0.62f : 1f;

            // Ground Foot Ring & Recall Ring
            int ringCol = h.isPlayer ? 0xFACC15 : (blue ? 0x38BDF8 : 0xF87171);
            drawMesh(mRing, h.x, 0.10f, h.z, 0, 0, 0, 1.12f, 1, 1.12f, ringCol, h.isPlayer ? 0.92f : 0.65f, 0.9f);
            if (h.recallTimer > 0) {
                drawMesh(mRing, h.x, 0.14f, h.z, 0, world.time * 180f, 0, 1.6f, 1, 1.6f, 0x38BDF8, 0.88f, 1f);
            }

            // Articulated Legs
            float legOff = isTank ? 0.28f : 0.21f;
            float legW = isTank ? 0.28f : 0.22f;
            drawMesh(mCyl, h.x - rx * legOff + fx * (sw * 0.22f), baseY + 0.38f, h.z - rz * legOff + fz * (sw * 0.22f), sw * 38f, deg, 0, legW, 0.76f, legW, 0x162033, alpha, 0f);
            drawMesh(mCyl, h.x + rx * legOff - fx * (sw * 0.22f), baseY + 0.38f, h.z + rz * legOff - fz * (sw * 0.22f), -sw * 38f, deg, 0, legW, 0.76f, legW, 0x162033, alpha, 0f);

            // Heroic Sculpted Torso + Glowing Chest Emblem
            float torsoTilt = (h.moving ? 10f : 0f) + atkSwing * 14f + ((skP > 0 && isTank && h.skillAnimIdx == 1) ? 22f : 0f);
            drawMesh(mTaper, h.x, baseY + 1.16f, h.z, torsoTilt, deg, 0, isTank ? 1.08f : 0.82f, 0.76f, isTank ? 0.78f : 0.56f, def.colorHex, alpha, 0.1f);
            drawMesh(mOcta, h.x + fx * (isTank ? 0.42f : 0.31f), baseY + 1.22f, h.z + fz * (isTank ? 0.42f : 0.31f), 0, deg, 0, 0.24f, 0.34f, 0.18f, isMage ? 0xFEF08A : 0x7DD3FC, alpha, 0.95f);

            // Layered Golden / Silver Shoulder Pauldrons
            float sh = isTank ? 0.60f : 0.46f;
            int shCol = isArcher ? 0xE2E8F0 : 0xFACC15;
            drawMesh(mSphere, h.x - rx * sh, baseY + 1.48f, h.z - rz * sh, 0, deg, 0, isTank ? 0.54f : 0.40f, isTank ? 0.48f : 0.36f, isTank ? 0.52f : 0.40f, shCol, alpha, 0.15f);
            drawMesh(mSphere, h.x + rx * sh, baseY + 1.48f, h.z + rz * sh, 0, deg, 0, isTank ? 0.54f : 0.40f, isTank ? 0.48f : 0.36f, isTank ? 0.52f : 0.40f, shCol, alpha, 0.15f);

            // Flowing Hero Cape
            int capeCol = isTank ? 0x991B1C : (isMage ? 0x4C1D95 : (isArcher ? 0x0E7490 : (blue ? 0x1D4ED8 : 0xB91C1C)));
            float capeFlap = 16f + (h.moving ? 20f : 0f) + Math.abs(sw) * 12f;
            drawMesh(mCube, h.x - fx * 0.34f, baseY + 1.02f, h.z - fz * 0.34f, capeFlap, deg, 0, isTank ? 0.88f : 0.68f, 1.15f, 0.06f, capeCol, alpha, 0f);

            // Head & Signature Hair / Helm / Halo
            drawMesh(mSphere, h.x, baseY + 1.82f, h.z, 0, deg, 0, 0.48f, 0.48f, 0.48f, isTank ? 0xFACC15 : 0xFDE2C4, alpha, 0f);
            if ("valen".equals(h.heroId)) {
                drawMesh(mCone, h.x, baseY + 2.12f, h.z, -12f, deg, 0, 0.52f, 0.34f, 0.52f, 0xE2E8F0, alpha, 0.1f);
            } else if (isArcher) {
                drawMesh(mSphere, h.x - fx * 0.04f, baseY + 1.88f, h.z - fz * 0.04f, 0, deg, 0, 0.56f, 0.52f, 0.56f, 0x06B6D4, alpha, 0.1f);
            } else if (isMage) {
                drawMesh(mCone, h.x, baseY + 2.15f, h.z, 0, deg, 0, 0.36f, 0.44f, 0.36f, 0xFACC15, alpha, 0.7f);
                // Spinning Golden Arcane Halo behind Lyra!
                drawMesh(mRing, h.x - fx * 0.36f, baseY + 1.68f, h.z - fz * 0.36f, 90f, deg, world.time * 120f, 0.66f, 1, 0.66f, 0xFEF08A, alpha, 0.95f);
            } else {
                drawMesh(mCube, h.x, baseY + 2.14f, h.z, 0, deg, 0, 0.12f, 0.28f, 0.44f, 0xDC2626, alpha, 0.15f);
            }

            // Signature 3D Weapon & Combat Animation!
            float weapX = h.x + rx * (sh + 0.12f) + fx * (0.35f + atkSwing * 0.45f);
            float weapZ = h.z + rz * (sh + 0.12f) + fz * (0.35f + atkSwing * 0.45f);
            if ("valen".equals(h.heroId)) {
                float pitch = atkP > 0 ? (-65f + (1f - atkP) * 155f) : 42f;
                drawMesh(mCube, weapX, baseY + 1.35f, weapZ, pitch, deg, 0, 0.18f, 1.95f, 0.07f, 0x7DD3FC, alpha, 0.95f);
                drawMesh(mCube, weapX, baseY + 1.05f, weapZ, pitch, deg, 0, 0.52f, 0.10f, 0.14f, 0xFACC15, alpha, 0.35f);
            } else if (isArcher) {
                float bowX = h.x - rx * (sh + 0.1f) + fx * 0.52f;
                float bowZ = h.z - rz * (sh + 0.1f) + fz * 0.52f;
                drawMesh(mArc, bowX, baseY + 1.25f, bowZ, 90f, deg + 90f, 0, 0.65f, 1, 0.65f, 0x38BDF8, alpha, 0.9f);
            } else if (isMage) {
                float lift = (skP > 0 && h.skillAnimIdx == 2) ? 0.55f : atkSwing * 0.35f;
                drawMesh(mCyl, weapX, baseY + 1.25f + lift, weapZ, 18f, deg, 0, 0.09f, 2.0f, 0.09f, 0xFACC15, alpha, 0.4f);
                drawMesh(mOcta, weapX + fx * 0.25f, baseY + 2.25f + lift, weapZ + fz * 0.25f, 0, world.time * 160f, 0, 0.42f, 0.42f, 0.42f, 0xFDE047, alpha, 1f);
            } else {
                // Bastion Sun War Hammer + Imperial Tower Shield!
                float pitch = atkP > 0 ? (-70f + (1f - atkP) * 155f) : 38f;
                drawMesh(mCyl, weapX, baseY + 1.25f, weapZ, pitch, deg, 0, 0.11f, 1.35f, 0.11f, 0x334155, alpha, 0f);
                drawMesh(mCube, weapX + fx * 0.35f, baseY + 1.65f - atkSwing * 0.45f, weapZ + fz * 0.35f, pitch, deg, 0, 0.48f, 0.46f, 0.72f, 0xFACC15, alpha, 0.45f);
                float shX = h.x - rx * (sh + 0.08f) + fx * 0.48f;
                float shZ = h.z - rz * (sh + 0.08f) + fz * 0.48f;
                drawMesh(mCube, shX, baseY + 1.15f, shZ, 0, deg, 0, 0.88f, 1.24f, 0.14f, 0xD97706, alpha, 0.15f);
                drawMesh(mOcta, shX + fx * 0.12f, baseY + 1.18f, shZ + fz * 0.12f, 0, deg, 0, 0.32f, 0.42f, 0.18f, 0xFEF08A, alpha, 0.9f);
            }
        }
    }

    private void drawAimIndicator() {
        if (!world.aimActive || world.player == null || !world.player.alive) return;
        GameWorld.Hero p = world.player;
        float rng = p.range + 3.2f;
        float rot = world.aimDragged ? world.aimRotY : p.rotY;
        float deg = (float) Math.toDegrees(rot);
        float fx = (float) Math.sin(rot), fz = (float) Math.cos(rot);
        drawMesh(mRing, p.x, 0.16f, p.z, 0, 0, 0, rng, 1, rng, 0x38BDF8, 0.65f, 1f);
        drawMesh(mPlane, p.x + fx * 2.8f, 0.18f, p.z + fz * 2.8f, 0, deg, 0, 1.1f, 1, 5.2f, 0x38BDF8, 0.42f, 1f);
        drawMesh(mRing, p.x + fx * 5.2f, 0.19f, p.z + fz * 5.2f, 0, 0, 0, 3.6f, 1, 3.6f, 0xC084FC, 0.45f, 1f);
    }

    private void drawProjectiles() {
        for (GameWorld.Projectile p : world.projectiles) {
            float sz = p.isOrb ? 0.95f : (p.truePierce ? 0.85f : 0.52f);
            drawMesh(p.isOrb ? mOcta : mSphere, p.x, p.y, p.z, 0, world.time * 280f, 0, sz, sz, sz, p.hexColor, 1f, 1f);
            if (p.isOrb) {
                drawMesh(mRing, p.x, p.y, p.z, world.time * 200f, world.time * 180f, 0, 0.72f, 1, 0.72f, 0xC084FC, 0.9f, 1f);
            }
        }
    }

    private void drawVfx() {
        for (GameWorld.Vfx v : world.vfxList) {
            float p = 1f - Math.max(0f, v.life / v.maxLife);
            float a = Math.max(0f, 1f - p);
            if ("ring".equals(v.kind)) {
                float s = Math.max(0.2f, p * v.maxR);
                drawMesh(mRing, v.x, v.y, v.z, 0, 0, 0, s, 1, s, v.hexColor, a * 0.9f, 1f);
            } else if ("implode".equals(v.kind)) {
                float s = Math.max(0.2f, (1f - p) * v.maxR);
                drawMesh(mRing, v.x, v.y, v.z, 0, p * 220f, 0, s, 1, s, v.hexColor, 0.85f * (1f - p * 0.6f), 1f);
            } else if ("dome".equals(v.kind)) {
                float s = Math.max(0.3f, p * v.maxR * 2f);
                drawMesh(mSphere, v.x, v.y, v.z, 0, 0, 0, s, s * 0.7f, s, v.hexColor, a * 0.45f, 1f);
            } else if ("slash".equals(v.kind)) {
                float deg = (float) Math.toDegrees(v.rotY) + p * 120f;
                drawMesh(mArc, v.x, v.y, v.z, 0, deg - 90f, 0, v.maxR, 1, v.maxR, v.hexColor, a * 0.95f, 1f);
            } else if ("wave".equals(v.kind)) {
                float deg = (float) Math.toDegrees(v.rotY);
                float s = v.maxR * (1f + p * 0.65f);
                drawMesh(mArc, v.x, v.y, v.z, 0, deg - 90f, 0, s, 1, s, v.hexColor, a, 1f);
            } else if ("pillar".equals(v.kind)) {
                float r = v.maxR * (1f - p * 0.45f) * 2f;
                drawMesh(mCyl, v.x, 6.2f, v.z, 0, 0, 0, r, 12.4f, r, v.hexColor, a * 0.75f, 1f);
            } else if ("spike".equals(v.kind)) {
                drawMesh(mCone, v.x, v.y, v.z, 0, 0, 0, v.scale * 0.9f, v.scale * 1.9f, v.scale * 0.9f, v.hexColor, a, 0.75f);
            } else if ("dash".equals(v.kind)) {
                drawMesh(mCyl, v.x, v.y, v.z, 0, 0, 0, 0.95f, 1.85f, 0.95f, v.hexColor, a * 0.45f, 0.9f);
            } else if ("arrow".equals(v.kind)) {
                drawMesh(mCyl, v.x, v.y, v.z, 0, 0, 0, 0.12f, 1.55f, 0.12f, v.hexColor, a, 1f);
            } else if ("laser".equals(v.kind)) {
                float mx = (v.x + v.x2) * 0.5f, my = (v.y + v.y2) * 0.5f, mz = (v.z + v.z2) * 0.5f;
                float dx = v.x2 - v.x, dy = v.y2 - v.y, dz = v.z2 - v.z;
                float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                float yaw = (float) Math.toDegrees(Math.atan2(dx, dz));
                float horiz = (float) Math.hypot(dx, dz);
                float pitch = (float) Math.toDegrees(Math.atan2(horiz, dy));
                drawMesh(mCyl, mx, my, mz, pitch, yaw, 0, 0.24f, len, 0.24f, v.hexColor, a * 0.95f, 1f);
            } else {
                float s = Math.max(0.05f, (1f - p) * 0.34f);
                drawMesh(mCube, v.x, v.y, v.z, 0, 0, 0, s, s, s, v.hexColor, a, 1f);
            }
        }
    }

    private void projectPoint(float x, float y, float z, float[] outXY) {
        tmpV[0] = x; tmpV[1] = y; tmpV[2] = z; tmpV[3] = 1f;
        Matrix.multiplyMV(resV, 0, vpM, 0, tmpV, 0);
        if (resV[3] <= 0.1f) { outXY[2] = 0; return; }
        float nx = resV[0] / resV[3], ny = resV[1] / resV[3], nz = resV[2] / resV[3];
        outXY[0] = (nx * 0.5f + 0.5f) * viewW;
        outXY[1] = (-ny * 0.5f + 0.5f) * viewH;
        outXY[2] = (nz <= 1f && nx >= -1.2f && nx <= 1.2f && ny >= -1.2f && ny <= 1.2f) ? 1f : 0f;
    }

    private void projectHudPoints() {
        float[] pt = new float[3];
        for (GameWorld.Hero h : world.heroes) {
            if (!h.alive) { h.onScreen = false; continue; }
            projectPoint(h.x, "bastion".equals(h.heroId) ? 3.1f : 2.85f, h.z, pt);
            h.screenX = pt[0]; h.screenY = pt[1]; h.onScreen = pt[2] > 0.5f;
        }
        for (GameWorld.Minion m : world.minions) {
            if (!m.alive) { m.onScreen = false; continue; }
            projectPoint(m.x, 1.75f, m.z, pt);
            m.screenX = pt[0]; m.screenY = pt[1]; m.onScreen = pt[2] > 0.5f;
        }
        for (GameWorld.Turret t : world.turrets) {
            if (!t.alive) { t.onScreen = false; continue; }
            projectPoint(t.x, t.nexus ? 6.2f : 5.4f, t.z, pt);
            t.screenX = pt[0]; t.screenY = pt[1]; t.onScreen = pt[2] > 0.5f;
        }
        for (GameWorld.JungleMob j : world.jungle) {
            if (!j.alive) { j.onScreen = false; continue; }
            projectPoint(j.x, "lord".equals(j.mobKind) ? 4.9f : 3.2f, j.z, pt);
            j.screenX = pt[0]; j.screenY = pt[1]; j.onScreen = pt[2] > 0.5f;
        }
        for (GameWorld.FloatText f : world.floats) {
            projectPoint(f.x, f.y, f.z, pt);
            f.screenX = pt[0]; f.screenY = pt[1]; f.onScreen = pt[2] > 0.5f;
        }
    }
}
