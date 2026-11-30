package com.hendroatmoko.dawnoflegends3d;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Pure Native OpenGL ES 2.0 3D Renderer (AAA Stylized Rim+Specular Lighting):
 * - Live 3D Hero Pedestal Showcase on Home Screen
 * - Minimap Drag-to-Pan Camera System (just like Mobile Legends!)
 * - High-Detail Articulated 3D Heroes (Skin-Aware), Armored Minions, Buff Golems & Lord of Dawn
 */
public final class MobaRenderer implements GLSurfaceView.Renderer {

    private final GameWorld world;
    private final Runnable hudInvalidator;

    private Mesh3D.Shader3D shader;
    private Mesh3D mCube, mPlane, mDisc, mCyl, mTaper, mCone, mOcta, mSphere, mRing, mArc;

    private final float[] projM = new float[16];
    private final float[] viewM = new float[16];
    private final float[] vpM = new float[16];
    private final float[] modelM = new float[16];
    private final float[] mvpM = new float[16];
    private final float[] tmpV = new float[4];
    private final float[] resV = new float[4];

    private int viewW = 1280, viewH = 720;
    private float camX = -38f, camY = 20f, camZ = 56f;
    private float showcaseTime = 0f;
    private long lastNs = 0;

    private static final float[][] ZOOM_VALS = {{20f, 18f}, {26.5f, 22.5f}, {15.5f, 13.5f}};

    public MobaRenderer(GameWorld world, Runnable hudInvalidator) {
        this.world = world;
        this.hudInvalidator = hudInvalidator;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0.05f, 0.09f, 0.17f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);

        shader = new Mesh3D.Shader3D();
        mCube = Mesh3D.createCube();
        mPlane = Mesh3D.createPlane();
        mDisc = Mesh3D.createDisc(18);
        mCyl = Mesh3D.createCylinder(10, 1.0f);
        mTaper = Mesh3D.createCylinder(8, 0.72f);
        mCone = Mesh3D.createCone(8);
        mOcta = Mesh3D.createOctahedron();
        mSphere = Mesh3D.createSphere(8, 12);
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
        Matrix.perspectiveM(projM, 0, 44f, asp, 0.5f, 175f);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = (now - lastNs) / 1e9f;
        if (world.powerSaveMode && dt < 0.022f) {
            try { Thread.sleep((long) ((0.022f - dt) * 1000f)); } catch (InterruptedException ignored) {}
            now = System.nanoTime();
            dt = (now - lastNs) / 1e9f;
        }
        lastNs = now;
        dt = Math.min(0.045f, Math.max(0.001f, dt));
        showcaseTime += dt;

        synchronized (world) {
            if (!world.running && !world.ended) {
                drawHomeShowcase();
            } else {
                world.step(dt);

                // Camera Target: Minimap Drag-Pan overrides hero follow smoothly!
                float[] zv = ZOOM_VALS[world.zoomPreset % ZOOM_VALS.length];
                float tx, tz;
                if (world.mapPanActive) {
                    tx = world.mapPanX;
                    tz = world.mapPanZ;
                } else if (world.player != null) {
                    tx = world.player.alive ? world.player.x : GameDefs.BLUE_FOUNTAIN_X;
                    tz = world.player.alive ? world.player.z : GameDefs.BLUE_FOUNTAIN_Z;
                } else {
                    tx = 0; tz = 0;
                }
                float lerp = world.mapPanActive ? 0.30f : 0.14f;
                float shX = world.shake > 0.1f ? ((float) Math.random() - 0.5f) * world.shake * 0.18f : 0f;
                float shZ = world.shake > 0.1f ? ((float) Math.random() - 0.5f) * world.shake * 0.18f : 0f;
                camX += (tx - camX) * lerp + shX;
                camY += (zv[0] - camY) * lerp;
                camZ += ((tz + zv[1]) - camZ) * lerp + shZ;

                world.camFocusX = camX - shX;
                world.camFocusZ = camZ - zv[1] - shZ;

                Matrix.setLookAtM(viewM, 0, camX, camY, camZ, world.camFocusX, 0.6f, world.camFocusZ, 0f, 1f, 0f);
                Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0);

                GLES20.glClearColor(0.05f, 0.09f, 0.17f, 1f);
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
                shader.use(camX, camY, camZ);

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
        }

        if (hudInvalidator != null) hudInvalidator.run();
    }

    /* ==================== HOME SCREEN 3D HERO PEDESTAL SHOWCASE ==================== */
    private void drawHomeShowcase() {
        float cX = 0.2f, cY = 2.55f, cZ = 5.4f;
        Matrix.setLookAtM(viewM, 0, cX, cY, cZ, 0.0f, 1.35f, 0f, 0f, 1f, 0f);
        Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0);

        GLES20.glClearColor(0.06f, 0.11f, 0.22f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        shader.use(cX, cY, cZ);

        // Glowing Celestial Pedestal & Orbiting Runes
        drawMesh(mPlane, 0, -0.35f, 0, 0, 0, 0, 32, 1, 32, 0x0C1A33, 1f, 0f);
        drawMesh(mCyl, 0, -0.15f, 0, 0, showcaseTime * 10f, 0, 3.6f, 0.3f, 3.6f, 0x1E3A5F, 1f, 0.1f);
        drawMesh(mCyl, 0, 0.03f, 0, 0, -showcaseTime * 14f, 0, 2.75f, 0.12f, 2.75f, 0x334155, 1f, 0.1f);
        drawMesh(mRing, 0, 0.10f, 0, 0, showcaseTime * 28f, 0, 1.65f, 1, 1.65f, 0x38BDF8, 0.85f, 0.95f);
        drawMesh(mRing, 0, 0.12f, 0, 0, -showcaseTime * 20f, 0, 2.25f, 1, 2.25f, 0xFACC15, 0.55f, 0.9f);

        // Orbiting Floating Crystals in Background
        for (int i = 0; i < 8; i++) {
            double a = showcaseTime * 0.45 + i * 0.785;
            float ox = (float) Math.cos(a) * 3.8f;
            float oz = (float) Math.sin(a) * 3.8f - 1.2f;
            float oy = 1.2f + (float) Math.sin(showcaseTime * 1.8 + i) * 0.55f;
            drawMesh(mOcta, ox, oy, oz, 0, showcaseTime * 90f, 0, 0.24f, 0.42f, 0.24f, (i % 2 == 0) ? 0x38BDF8 : 0xFDE047, 0.8f, 1f);
        }

        // Featured Hero rotating proudly on pedestal!
        GameWorld.Hero demo = new GameWorld.Hero();
        demo.heroId = world.selectedHeroId != null ? world.selectedHeroId : "valen";
        demo.team = "blue";
        demo.isPlayer = true;
        demo.x = 0; demo.z = 0;
        demo.rotY = (float) Math.sin(showcaseTime * 0.55f) * 0.55f;
        drawSingleHero(demo, true);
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
        drawMesh(mPlane, 0, 0, 0, 0, 0, 0, 118, 1, 118, 0x2A5532, 1f, 0f);
        float rip = 0.24f + 0.14f * (float) Math.sin(world.time * 2.5f);
        drawMesh(mPlane, 0, 0.04f, 0, 0, 45f, 0, 134, 1, 7.8f, 0x0EA5E9, 0.92f, rip);

        // Stone-Paved Lanes + Golden Curb Lines
        drawMesh(mPlane, 0, 0.07f, 0, 0, -45f, 0, 120, 1, 7.2f, 0x9C8B70, 1f, 0f);
        drawMesh(mPlane, -42, 0.07f, 0, 0, 90f, 0, 88, 1, 7.2f, 0x9C8B70, 1f, 0f);
        drawMesh(mPlane, 0, 0.07f, -42, 0, 0f, 0, 88, 1, 7.2f, 0x9C8B70, 1f, 0f);
        drawMesh(mPlane, 0, 0.07f, 42, 0, 0f, 0, 88, 1, 7.2f, 0x9C8B70, 1f, 0f);
        drawMesh(mPlane, 42, 0.07f, 0, 0, 90f, 0, 88, 1, 7.2f, 0x9C8B70, 1f, 0f);

        // Base Sanctuaries + Glowing Fountains
        drawMesh(mCyl, GameDefs.BLUE_NEXUS_X, 0.12f, GameDefs.BLUE_NEXUS_Z, 0, 0, 0, 23, 0.24f, 23, 0xCBD5E1, 1f, 0f);
        drawMesh(mRing, GameDefs.BLUE_FOUNTAIN_X, 0.28f, GameDefs.BLUE_FOUNTAIN_Z, 0, world.time * 35f, 0, 4.1f, 1, 4.1f, 0x38BDF8, 0.95f, 0.95f);
        drawMesh(mCyl, GameDefs.RED_NEXUS_X, 0.12f, GameDefs.RED_NEXUS_Z, 0, 0, 0, 23, 0.24f, 23, 0x64748B, 1f, 0f);
        drawMesh(mRing, GameDefs.RED_FOUNTAIN_X, 0.28f, GameDefs.RED_FOUNTAIN_Z, 0, -world.time * 35f, 0, 4.1f, 1, 4.1f, 0xF87171, 0.95f, 0.95f);

        // Lord Pit Rune Circle
        drawMesh(mRing, -13f, 0.10f, -13f, 0, world.time * 18f, 0, 4.9f, 1, 4.9f, 0xFACC15, 0.7f, 0.85f);

        for (GameWorld.Wall w : world.walls) {
            drawMesh(mCube, w.x, 1.25f, w.z, 0, 0, 0, w.hw * 2f, 2.5f, w.hd * 2f, 0x475569, 1f, 0f);
            drawMesh(mCube, w.x, 2.55f, w.z, 0, 0, 0, w.hw * 1.92f, 0.24f, w.hd * 1.92f, 0x2F6B38, 1f, 0f);
        }
        for (GameWorld.Obstacle ob : world.obstacles) {
            if (ob.isTree) {
                drawMesh(mDisc, ob.x, 0.08f, ob.z, 0, 0, 0, 1.5f, 1, 1.5f, 0x050A0E, 0.35f, 0f);
                drawMesh(mCyl, ob.x, 0.7f, ob.z, 0, 0, 0, 0.65f, 1.4f, 0.65f, 0x5C3A21, 1f, 0f);
                drawMesh(mCone, ob.x, 2.15f, ob.z, 0, 0, 0, 2.8f, 2.2f, 2.8f, 0x1E5C2B, 1f, 0f);
                drawMesh(mCone, ob.x, 3.35f, ob.z, 0, 0, 0, 2.0f, 1.8f, 2.0f, 0x2D7A39, 1f, 0f);
            } else {
                float r = ob.r;
                drawMesh(mDisc, ob.x, 0.08f, ob.z, 0, 0, 0, r * 1.15f, 1, r * 1.15f, 0x050A0E, 0.35f, 0f);
                drawMesh(mOcta, ob.x, r * 0.58f, ob.z, 12f, 25f, 0, r * 1.9f, r * 1.45f, r * 1.8f, 0x64748B, 1f, 0f);
                drawMesh(mOcta, ob.x, r * 1.15f, ob.z, 0, 15f, 0, r * 1.2f, r * 0.55f, r * 1.1f, 0x15803D, 1f, 0f);
            }
        }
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

            drawMesh(mDisc, t.x, 0.08f, t.z, 0, 0, 0, t.radius * 1.15f, 1, t.radius * 1.15f, 0x050A0E, 0.42f, 0f);
            if (t.nexus) {
                drawMesh(mCyl, t.x, 0.45f, t.z, 0, 0, 0, 7.2f, 0.9f, 7.2f, stoneHex, 1f, 0f);
                drawMesh(mRing, t.x, 1.0f, t.z, 0, spin * 0.4f, 0, 2.8f, 1, 2.8f, 0xFACC15, 1f, 0.5f);
                drawMesh(mOcta, t.x, 3.25f + bob, t.z, 0, spin, 0, 2.75f, 4.9f, 2.75f, teamHex, 1f, 0.88f);
                if (world.isNexusShielded(t.team)) {
                    drawMesh(mSphere, t.x, 2.2f, t.z, 0, world.time * 32f, 0, 8.2f, 6.2f, 8.2f, teamHex, 0.22f, 0.9f);
                }
            } else {
                drawMesh(mCyl, t.x, 0.34f, t.z, 0, 0, 0, 3.7f, 0.68f, 3.7f, stoneHex, 1f, 0f);
                drawMesh(mTaper, t.x, 2.0f, t.z, 0, 0, 0, 2.35f, 2.85f, 2.35f, stoneHex, 1f, 0f);
                drawMesh(mRing, t.x, 3.45f, t.z, 0, -spin * 0.5f, 0, 1.35f, 1, 1.35f, 0xFACC15, 1f, 0.45f);
                drawMesh(mOcta, t.x, 4.35f + bob, t.z, 0, spin, 0, 1.48f, 1.9f, 1.48f, teamHex, 1f, 0.88f);
            }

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

            drawMesh(mDisc, j.x, 0.08f, j.z, 0, 0, 0, j.radius * 1.15f, 1, j.radius * 1.15f, 0x050A0E, 0.45f, 0f);

            if ("lord".equals(j.mobKind)) {
                // Towering Detailed Lord of Dawn Boss!
                drawMesh(mRing, j.x, 0.12f, j.z, 0, world.time * 42f, 0, 2.8f, 1, 2.8f, 0xF59E0B, 0.72f, 0.95f);
                drawMesh(mRing, j.x, 0.13f, j.z, 0, -world.time * 28f, 0, 2.15f, 1, 2.15f, 0xEF4444, 0.55f, 0.95f);
                // Armored Legs + Knee Spikes + Boots
                drawMesh(mCyl, j.x - rx * 0.58f, 0.75f, j.z - rz * 0.58f, 0, deg, 0, 0.72f, 1.5f, 0.72f, 0x18181B, 1f, 0f);
                drawMesh(mCyl, j.x + rx * 0.58f, 0.75f, j.z + rz * 0.58f, 0, deg, 0, 0.72f, 1.5f, 0.72f, 0x18181B, 1f, 0f);
                drawMesh(mOcta, j.x - rx * 0.58f + fx * 0.34f, 0.92f, j.z - rz * 0.58f + fz * 0.34f, 0, deg, 0, 0.38f, 0.45f, 0.35f, 0xF59E0B, 1f, 0.35f);
                drawMesh(mOcta, j.x + rx * 0.58f + fx * 0.34f, 0.92f, j.z + rz * 0.58f + fz * 0.34f, 0, deg, 0, 0.38f, 0.45f, 0.35f, 0xF59E0B, 1f, 0.35f);
                // Waist Belt + Obsidian Chestplate + Glowing Molten Core
                drawMesh(mCyl, j.x, 1.52f + bob, j.z, 0, deg, 0, 1.82f, 0.32f, 1.38f, 0xF59E0B, 1f, 0.25f);
                drawMesh(mTaper, j.x, 2.30f + bob, j.z, swing * 16f, deg + swing * 24f, 0, 2.35f, 1.52f, 1.68f, 0x18181B, 1f, 0f);
                drawMesh(mOcta, j.x + fx * 0.78f, 2.34f + bob, j.z + fz * 0.78f, 0, deg, 0, 0.92f, 1.22f, 0.55f, 0xFF6B00, 1f, 1f);
                // Massive Spiked Obsidian-Gold Pauldrons
                drawMesh(mSphere, j.x - rx * 1.22f, 2.92f + bob, j.z - rz * 1.22f, 0, deg, 0, 1.18f, 1.05f, 1.18f, 0x27272A, 1f, 0f);
                drawMesh(mSphere, j.x + rx * 1.22f, 2.92f + bob, j.z + rz * 1.22f, 0, deg, 0, 1.18f, 1.05f, 1.18f, 0x27272A, 1f, 0f);
                drawMesh(mCone, j.x - rx * 1.48f, 3.48f + bob, j.z - rz * 1.48f, 0, deg, 30f, 0.34f, 0.85f, 0.34f, 0xF59E0B, 1f, 0.4f);
                drawMesh(mCone, j.x + rx * 1.48f, 3.48f + bob, j.z + rz * 1.48f, 0, deg, -30f, 0.34f, 0.85f, 0.34f, 0xF59E0B, 1f, 0.4f);
                // Multi-Strip Ragged Crimson Cape
                drawMesh(mCube, j.x - fx * 0.82f, 1.85f + bob, j.z - fz * 0.82f, 16f + swing * 14f, deg, 0, 1.85f, 2.4f, 0.1f, 0x7F1D1D, 1f, 0f);
                // Crowned Horned Helm + Fiery Glowing Eyes
                drawMesh(mCyl, j.x, 3.42f + bob, j.z, 0, deg, 0, 0.94f, 0.78f, 0.94f, 0x18181B, 1f, 0f);
                drawMesh(mRing, j.x, 3.80f + bob, j.z, 0, deg, 0, 0.52f, 1, 0.52f, 0xF59E0B, 1f, 0.55f);
                drawMesh(mCone, j.x - rx * 0.38f, 4.08f + bob, j.z - rz * 0.38f, 0, deg, 24f, 0.25f, 0.86f, 0.25f, 0xF59E0B, 1f, 0.45f);
                drawMesh(mCone, j.x + rx * 0.38f, 4.08f + bob, j.z + rz * 0.38f, 0, deg, -24f, 0.25f, 0.86f, 0.25f, 0xF59E0B, 1f, 0.45f);
                drawMesh(mCube, j.x - rx * 0.16f + fx * 0.45f, 3.46f + bob, j.z - rz * 0.16f + fz * 0.45f, 0, deg, 0, 0.16f, 0.08f, 0.1f, 0xFEF08A, 1f, 1f);
                drawMesh(mCube, j.x + rx * 0.16f + fx * 0.45f, 3.46f + bob, j.z + rz * 0.16f + fz * 0.45f, 0, deg, 0, 0.16f, 0.08f, 0.1f, 0xFEF08A, 1f, 1f);
                // Arms + Colossal Molten Greatsword with Crossguard
                drawMesh(mCyl, j.x - rx * 1.24f + fx * 0.22f, 2.2f + bob, j.z - rz * 1.24f + fz * 0.22f, -20f, deg, 0, 0.45f, 1.35f, 0.45f, 0x27272A, 1f, 0f);
                drawMesh(mCyl, j.x + rx * 1.24f + fx * 0.35f, 2.25f + bob, j.z + rz * 1.24f + fz * 0.35f, -35f, deg, 0, 0.45f, 1.35f, 0.45f, 0x27272A, 1f, 0f);
                float swPitch = atkP > 0 ? (-68f + (1f - atkP) * 150f) : 42f;
                float sx = j.x + rx * 1.28f + fx * (0.95f + swing * 0.65f);
                float sz = j.z + rz * 1.28f + fz * (0.95f + swing * 0.65f);
                drawMesh(mCube, sx, 2.40f + bob, sz, swPitch, deg, 0, 0.40f, 3.25f, 0.14f, 0xFF6B00, 1f, 1f);
                drawMesh(mCube, sx, 1.55f + bob, sz, swPitch, deg, 0, 1.05f, 0.22f, 0.26f, 0xF59E0B, 1f, 0.4f);
            } else {
                // Elemental Stone Buff Golem
                int col = "bluebuff".equals(j.mobKind) ? 0x38BDF8 : 0xEF4444;
                drawMesh(mRing, j.x, 0.12f, j.z, 0, world.time * 30f, 0, 1.55f, 1, 1.55f, col, 0.55f, 0.9f);
                drawMesh(mCube, j.x - rx * 0.42f, 0.38f, j.z - rz * 0.42f, 0, deg, 0, 0.42f, 0.76f, 0.44f, 0x334155, 1f, 0f);
                drawMesh(mCube, j.x + rx * 0.42f, 0.38f, j.z + rz * 0.42f, 0, deg, 0, 0.42f, 0.76f, 0.44f, 0x334155, 1f, 0f);
                drawMesh(mOcta, j.x, 1.42f + bob, j.z, 0, deg, 0, 1.95f, 1.8f, 1.65f, 0x334155, 1f, 0f);
                drawMesh(mOcta, j.x + fx * 0.68f, 1.45f + bob, j.z + fz * 0.68f, 0, deg, 0, 0.82f, 0.85f, 0.65f, col, 1f, 0.98f);
                drawMesh(mCube, j.x, 2.30f + bob, j.z, 0, deg, 0, 0.68f, 0.52f, 0.62f, 0x475569, 1f, 0f);
                drawMesh(mCube, j.x - rx * 0.14f + fx * 0.33f, 2.32f + bob, j.z - rz * 0.14f + fz * 0.33f, 0, deg, 0, 0.12f, 0.08f, 0.08f, col, 1f, 1f);
                drawMesh(mCube, j.x + rx * 0.14f + fx * 0.33f, 2.32f + bob, j.z + rz * 0.14f + fz * 0.33f, 0, deg, 0, 0.12f, 0.08f, 0.08f, col, 1f, 1f);
                drawMesh(mCone, j.x, 2.82f + bob, j.z, 0, deg, 0, 0.46f, 0.78f, 0.46f, col, 1f, 0.92f);
                drawMesh(mCube, j.x + rx * 1.1f, 1.25f + bob + swing * 0.45f, j.z + rz * 1.1f, -swing * 72f, deg, 0, 0.46f, 1.22f, 0.46f, 0x475569, 1f, 0f);
                drawMesh(mCube, j.x - rx * 1.1f, 1.25f + bob + swing * 0.45f, j.z - rz * 1.1f, -swing * 72f, deg, 0, 0.46f, 1.22f, 0.46f, 0x475569, 1f, 0f);
            }
        }
    }

    private void drawMinions() {
        for (GameWorld.Minion m : world.minions) {
            if (!m.alive) continue;
            boolean blue = "blue".equals(m.team);
            int col = blue ? 0x2563EB : 0xDC2626;
            int trim = blue ? 0x38BDF8 : 0xFCA5A5;
            float hop = Math.abs((float) Math.sin(world.time * 9f + m.uid)) * 0.09f;
            float deg = (float) Math.toDegrees(m.rotY);
            float fx = (float) Math.sin(m.rotY), fz = (float) Math.cos(m.rotY);
            float rx = fz, rz = -fx;

            drawMesh(mDisc, m.x, 0.08f, m.z, 0, 0, 0, 0.52f, 1, 0.52f, 0x050A0E, 0.36f, 0f);
            drawMesh(mTaper, m.x, 0.48f + hop, m.z, 0, deg, 0, 0.74f, 0.86f, 0.74f, col, 1f, 0f);
            drawMesh(mCube, m.x, 0.86f + hop, m.z, 0, deg, 0, 0.78f, 0.16f, 0.38f, 0xCBD5E1, 1f, 0.1f);
            drawMesh(mSphere, m.x, 1.08f + hop, m.z, 0, deg, 0, 0.46f, 0.46f, 0.46f, 0xCBD5E1, 1f, 0f);
            drawMesh(mCube, m.x + fx * 0.22f, 1.09f + hop, m.z + fz * 0.22f, 0, deg, 0, 0.22f, 0.07f, 0.08f, m.isRanged ? 0xFDE047 : trim, 1f, 1f);

            if (m.isRanged) {
                drawMesh(mCone, m.x, 1.44f + hop, m.z, 0, deg, 0, 0.52f, 0.44f, 0.52f, col, 1f, 0.1f);
                drawMesh(mCyl, m.x + rx * 0.38f + fx * 0.18f, 0.78f + hop, m.z + rz * 0.38f + fz * 0.18f, 0, deg, 0, 0.06f, 1.15f, 0.06f, 0xFACC15, 1f, 0.25f);
                drawMesh(mOcta, m.x + rx * 0.38f + fx * 0.18f, 1.40f + hop, m.z + rz * 0.38f + fz * 0.18f, 0, world.time * 180f, 0, 0.24f, 0.24f, 0.24f, 0xFDE047, 1f, 1f);
            } else {
                drawMesh(mCube, m.x - rx * 0.38f + fx * 0.24f, 0.68f + hop, m.z - rz * 0.38f + fz * 0.24f, 0, deg, 0, 0.44f, 0.58f, 0.1f, col, 1f, 0.1f);
                drawMesh(mCube, m.x + rx * 0.38f + fx * 0.28f, 0.84f + hop, m.z + rz * 0.38f + fz * 0.28f, 32f, deg, 0, 0.1f, 0.76f, 0.05f, 0xE2E8F0, 1f, 0.3f);
            }
        }
    }

    private void drawHeroes() {
        for (GameWorld.Hero h : world.heroes) {
            if (!h.alive) continue;
            drawSingleHero(h, false);
        }
    }

    private void drawSingleHero(GameWorld.Hero h, boolean isShowcase) {
        GameDefs.HeroDef def = GameDefs.HEROES.get(h.heroId);
        int mainColor = def.colorHex;
        int accentColor = def.accentHex;
        if (h.isPlayer && world.profile != null) {
            GameDefs.ShopSkinDef sk = world.profile.getEquippedSkinForHero(h.heroId);
            if (sk != null) { mainColor = sk.colorOverride; accentColor = sk.accentOverride; }
        }
        boolean blue = "blue".equals(h.team);
        boolean isTank = "bastion".equals(h.heroId);
        boolean isMage = "lyra".equals(h.heroId);
        boolean isArcher = "sylva".equals(h.heroId);

        float t = isShowcase ? showcaseTime : world.time;
        float sw = h.moving ? (float) Math.sin(h.walkPhase) : 0f;
        float breathe = (float) Math.sin(t * 3.2f + h.uid) * 0.035f;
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

        // Ground Shadow + Selection / Recall Ring
        drawMesh(mDisc, h.x, 0.085f, h.z, 0, 0, 0, isTank ? 0.92f : 0.74f, 1, isTank ? 0.92f : 0.74f, 0x04070D, 0.44f, 0f);
        if (!isShowcase) {
            int ringCol = h.isPlayer ? 0xFACC15 : (blue ? 0x38BDF8 : 0xF87171);
            drawMesh(mRing, h.x, 0.10f, h.z, 0, 0, 0, 1.12f, 1, 1.12f, ringCol, h.isPlayer ? 0.92f : 0.65f, 0.9f);
            if (h.recallTimer > 0) {
                drawMesh(mRing, h.x, 0.14f, h.z, 0, t * 180f, 0, 1.6f, 1, 1.6f, 0x38BDF8, 0.88f, 1f);
            }
        }

        // 1) Multi-Part Armored Legs (Thigh + Golden Knee Guard + Shin + Boot)
        float legOff = isTank ? 0.28f : 0.21f;
        float legW = isTank ? 0.27f : 0.21f;
        float[] lSigns = {-1f, 1f};
        for (int li = 0; li < 2; li++) {
            float sgn = lSigns[li];
            float stride = (li == 0 ? sw : -sw);
            float lx = h.x + rx * (legOff * sgn) + fx * (stride * 0.24f);
            float lz = h.z + rz * (legOff * sgn) + fz * (stride * 0.24f);
            drawMesh(mCyl, lx, baseY + 0.56f, lz, stride * 32f, deg, 0, legW, 0.40f, legW, 0x162033, alpha, 0f);
            drawMesh(mOcta, lx + fx * 0.10f, baseY + 0.39f, lz + fz * 0.10f, 0, deg, 0, legW * 0.95f, 0.18f, legW * 0.9f, accentColor, alpha, 0.2f);
            drawMesh(mCyl, lx - fx * (stride * 0.06f), baseY + 0.22f, lz - fz * (stride * 0.06f), stride * 24f, deg, 0, legW * 1.05f, 0.36f, legW * 1.05f, mainColor, alpha, 0.08f);
            drawMesh(mCube, lx + fx * 0.07f, baseY + 0.07f, lz + fz * 0.07f, 0, deg, 0, legW * 1.15f, 0.14f, legW * 1.55f, 0x0F172A, alpha, 0f);
        }

        // 2) Waist Belt + Battle Skirt / Armored Tassets + Sculpted V-Breastplate
        float torsoTilt = (h.moving ? 10f : 0f) + atkSwing * 14f + ((skP > 0 && isTank && h.skillAnimIdx == 1) ? 24f : 0f);
        drawMesh(mCyl, h.x, baseY + 0.80f, h.z, 0, deg, 0, isTank ? 0.88f : 0.66f, 0.16f, isTank ? 0.64f : 0.48f, accentColor, alpha, 0.2f);
        if (isMage || isArcher) {
            drawMesh(mTaper, h.x, baseY + 0.56f, h.z, 0, deg, 0, isMage ? 1.05f : 0.88f, 0.44f, isMage ? 0.92f : 0.74f, mainColor, alpha, 0.08f);
        } else {
            drawMesh(mCube, h.x + fx * (isTank ? 0.28f : 0.22f), baseY + 0.58f, h.z + fz * (isTank ? 0.28f : 0.22f), -8f, deg, 0, isTank ? 0.36f : 0.26f, 0.40f, 0.08f, mainColor, alpha, 0.1f);
        }
        drawMesh(mTaper, h.x, baseY + 1.20f, h.z, torsoTilt, deg, 0, isTank ? 1.12f : 0.84f, 0.74f, isTank ? 0.80f : 0.58f, mainColor, alpha, 0.12f);
        drawMesh(mOcta, h.x + fx * (isTank ? 0.43f : 0.32f), baseY + 1.26f, h.z + fz * (isTank ? 0.43f : 0.32f), 0, deg, 0, 0.26f, 0.36f, 0.18f, isMage ? 0xFEF08A : 0x7DD3FC, alpha, 0.98f);

        // 3) Layered Pauldrons + Spikes
        float sh = isTank ? 0.62f : 0.47f;
        int shCol = isArcher ? 0xE2E8F0 : accentColor;
        drawMesh(mSphere, h.x - rx * sh, baseY + 1.50f, h.z - rz * sh, 0, deg, 0, isTank ? 0.58f : 0.42f, isTank ? 0.48f : 0.36f, isTank ? 0.56f : 0.42f, shCol, alpha, 0.22f);
        drawMesh(mSphere, h.x + rx * sh, baseY + 1.50f, h.z + rz * sh, 0, deg, 0, isTank ? 0.58f : 0.42f, isTank ? 0.48f : 0.36f, isTank ? 0.56f : 0.42f, shCol, alpha, 0.22f);
        if (isTank || "valen".equals(h.heroId)) {
            drawMesh(mCone, h.x - rx * (sh + 0.14f), baseY + 1.72f, h.z - rz * (sh + 0.14f), 0, deg, 28f, 0.16f, isTank ? 0.38f : 0.24f, 0.16f, accentColor, alpha, 0.3f);
            drawMesh(mCone, h.x + rx * (sh + 0.14f), baseY + 1.72f, h.z + rz * (sh + 0.14f), 0, deg, -28f, 0.16f, isTank ? 0.38f : 0.24f, 0.16f, accentColor, alpha, 0.3f);
        }

        // 4) Flowing 2-Piece Hero Cape with Gold Trim
        int capeCol = isTank ? 0x991B1C : (isMage ? 0x4C1D95 : (isArcher ? 0x0E7490 : (blue ? 0x1D4ED8 : 0xB91C1C)));
        float capeFlap = 16f + (h.moving ? 20f : 0f) + Math.abs(sw) * 12f + (skP > 0 ? 18f : 0f);
        drawMesh(mCube, h.x - fx * 0.35f, baseY + 1.06f, h.z - fz * 0.35f, capeFlap, deg, 0, isTank ? 0.90f : 0.70f, 1.12f, 0.06f, capeCol, alpha, 0.05f);
        drawMesh(mCube, h.x - fx * 0.48f, baseY + 0.52f, h.z - fz * 0.48f, capeFlap + 8f, deg, 0, isTank ? 0.94f : 0.74f, 0.10f, 0.07f, accentColor, alpha, 0.35f);

        // 5) Heroic Head, Glowing Eyes & Detailed Hair/Helm/Crown
        drawMesh(mSphere, h.x, baseY + 1.84f, h.z, 0, deg, 0, 0.48f, 0.48f, 0.48f, isTank ? 0x1E293B : 0xFDE2C4, alpha, 0f);
        int eyeCol = isMage ? 0xFDE047 : (isTank ? 0x38BDF8 : 0x7DD3FC);
        drawMesh(mCube, h.x - rx * 0.09f + fx * 0.22f, baseY + 1.86f, h.z - rz * 0.09f + fz * 0.22f, 0, deg, 0, 0.08f, 0.04f, 0.06f, eyeCol, alpha, 1f);
        drawMesh(mCube, h.x + rx * 0.09f + fx * 0.22f, baseY + 1.86f, h.z + rz * 0.09f + fz * 0.22f, 0, deg, 0, 0.08f, 0.04f, 0.06f, eyeCol, alpha, 1f);

        if ("valen".equals(h.heroId)) {
            drawMesh(mSphere, h.x - fx * 0.03f, baseY + 1.94f, h.z - fz * 0.03f, 0, deg, 0, 0.52f, 0.42f, 0.52f, 0xE2E8F0, alpha, 0.1f);
            drawMesh(mCone, h.x, baseY + 2.18f, h.z, -14f, deg, 0, 0.42f, 0.36f, 0.42f, 0xE2E8F0, alpha, 0.12f);
            drawMesh(mCone, h.x - rx * 0.18f, baseY + 2.12f, h.z - rz * 0.18f, -8f, deg, 28f, 0.22f, 0.30f, 0.22f, 0xE2E8F0, alpha, 0.12f);
            drawMesh(mCone, h.x + rx * 0.18f, baseY + 2.12f, h.z + rz * 0.18f, -8f, deg, -28f, 0.22f, 0.30f, 0.22f, 0xE2E8F0, alpha, 0.12f);
            drawMesh(mRing, h.x, baseY + 1.98f, h.z, 0, deg, 0, 0.26f, 1, 0.26f, accentColor, alpha, 0.4f);
        } else if (isArcher) {
            drawMesh(mSphere, h.x - fx * 0.05f, baseY + 1.90f, h.z - fz * 0.05f, 0, deg, 0, 0.58f, 0.54f, 0.58f, mainColor, alpha, 0.12f);
            drawMesh(mCone, h.x - rx * 0.26f, baseY + 1.85f, h.z - rz * 0.26f, 0, deg, 72f, 0.08f, 0.22f, 0.08f, 0xFDE2C4, alpha, 0f);
            drawMesh(mCone, h.x + rx * 0.26f, baseY + 1.85f, h.z + rz * 0.26f, 0, deg, -72f, 0.08f, 0.22f, 0.08f, 0xFDE2C4, alpha, 0f);
            drawMesh(mCyl, h.x - rx * 0.22f - fx * 0.32f, baseY + 1.28f, h.z - rz * 0.22f - fz * 0.32f, 0, deg, 20f, 0.18f, 0.66f, 0.18f, 0x1E293B, alpha, 0f);
        } else if (isMage) {
            drawMesh(mSphere, h.x - fx * 0.03f, baseY + 1.90f, h.z - fz * 0.03f, 0, deg, 0, 0.52f, 0.48f, 0.52f, 0x3B0764, alpha, 0.08f);
            drawMesh(mCone, h.x + fx * 0.12f, baseY + 2.18f, h.z + fz * 0.12f, 0, deg, 0, 0.28f, 0.36f, 0.28f, 0xFDE047, alpha, 0.85f);
            drawMesh(mRing, h.x - fx * 0.38f, baseY + 1.66f, h.z - fz * 0.38f, 90f, deg, t * 120f, 0.72f, 1, 0.72f, 0xFEF08A, alpha, 0.95f);
            drawMesh(mRing, h.x - fx * 0.38f, baseY + 1.66f, h.z - fz * 0.38f, 90f, deg, -t * 85f, 0.52f, 1, 0.52f, 0xC084FC, alpha, 0.95f);
        } else {
            drawMesh(mCyl, h.x, baseY + 1.88f, h.z, 0, deg, 0, 0.56f, 0.46f, 0.56f, accentColor, alpha, 0.22f);
            drawMesh(mCube, h.x, baseY + 2.18f, h.z, 0, deg, 0, 0.12f, 0.28f, 0.46f, 0xDC2626, alpha, 0.15f);
            drawMesh(mCube, h.x - rx * 0.32f, baseY + 1.98f, h.z - rz * 0.32f, 0, deg, 28f, 0.18f, 0.26f, 0.06f, accentColor, alpha, 0.35f);
            drawMesh(mCube, h.x + rx * 0.32f, baseY + 1.98f, h.z + rz * 0.32f, 0, deg, -28f, 0.18f, 0.26f, 0.06f, accentColor, alpha, 0.35f);
        }

        // 6) Articulated Arms + Gauntlets + Detailed Signature Weapons
        float rArmX = h.x + rx * (sh + 0.06f) + fx * (0.16f + atkSwing * 0.22f);
        float rArmZ = h.z + rz * (sh + 0.06f) + fz * (0.16f + atkSwing * 0.22f);
        float lArmX = h.x - rx * (sh + 0.06f) + fx * (0.16f - sw * 0.14f);
        float lArmZ = h.z - rz * (sh + 0.06f) + fz * (0.16f - sw * 0.14f);
        drawMesh(mCyl, rArmX, baseY + 1.18f, rArmZ, -22f - atkSwing * 45f, deg, 0, 0.20f, 0.62f, 0.20f, accentColor, alpha, 0.12f);
        drawMesh(mCyl, lArmX, baseY + 1.18f, lArmZ, isArcher ? -62f : -18f, deg, 0, 0.20f, 0.62f, 0.20f, accentColor, alpha, 0.12f);

        float weapX = h.x + rx * (sh + 0.12f) + fx * (0.38f + atkSwing * 0.45f);
        float weapZ = h.z + rz * (sh + 0.12f) + fz * (0.38f + atkSwing * 0.45f);
        if ("valen".equals(h.heroId)) {
            float pitch = atkP > 0 ? (-65f + (1f - atkP) * 155f) : 42f;
            drawMesh(mCube, weapX, baseY + 1.40f, weapZ, pitch, deg, 0, 0.20f, 2.05f, 0.07f, 0x7DD3FC, alpha, 0.98f);
            drawMesh(mCube, weapX, baseY + 1.02f, weapZ, pitch, deg, 0, 0.56f, 0.11f, 0.14f, accentColor, alpha, 0.4f);
            drawMesh(mOcta, weapX, baseY + 0.72f, weapZ, 0, deg, 0, 0.16f, 0.16f, 0.16f, 0xFDE047, alpha, 0.95f);
        } else if (isArcher) {
            float bowX = h.x - rx * (sh + 0.1f) + fx * 0.56f;
            float bowZ = h.z - rz * (sh + 0.1f) + fz * 0.56f;
            drawMesh(mArc, bowX, baseY + 1.26f, bowZ, 90f, deg + 90f, 0, 0.68f, 1, 0.68f, 0x38BDF8, alpha, 0.95f);
            drawMesh(mCyl, bowX + fx * 0.15f, baseY + 1.26f, bowZ + fz * 0.15f, 90f, deg, 0, 0.05f, 0.95f, 0.05f, 0xE0F2FE, alpha, 1f);
        } else if (isMage) {
            float lift = (skP > 0 && h.skillAnimIdx == 2) ? 0.55f : atkSwing * 0.35f;
            drawMesh(mCyl, weapX, baseY + 1.28f + lift, weapZ, 18f, deg, 0, 0.09f, 2.1f, 0.09f, accentColor, alpha, 0.45f);
            drawMesh(mOcta, weapX + fx * 0.26f, baseY + 2.30f + lift, weapZ + fz * 0.26f, 0, t * 180f, 0, 0.44f, 0.44f, 0.44f, 0xFDE047, alpha, 1f);
            drawMesh(mOcta, lArmX + fx * 0.26f, baseY + 1.05f, lArmZ + fz * 0.26f, 0, -t * 160f, 0, 0.28f, 0.28f, 0.28f, 0x7DD3FC, alpha, 1f);
        } else {
            float pitch = atkP > 0 ? (-70f + (1f - atkP) * 155f) : 38f;
            drawMesh(mCyl, weapX, baseY + 1.25f, weapZ, pitch, deg, 0, 0.11f, 1.42f, 0.11f, 0x334155, alpha, 0f);
            drawMesh(mCube, weapX + fx * 0.36f, baseY + 1.68f - atkSwing * 0.45f, weapZ + fz * 0.36f, pitch, deg, 0, 0.50f, 0.48f, 0.76f, accentColor, alpha, 0.45f);
            float shX = h.x - rx * (sh + 0.08f) + fx * 0.50f;
            float shZ = h.z - rz * (sh + 0.08f) + fz * 0.50f;
            drawMesh(mCube, shX, baseY + 1.16f, shZ, 0, deg, 0, 0.90f, 1.28f, 0.14f, mainColor, alpha, 0.15f);
            drawMesh(mOcta, shX + fx * 0.12f, baseY + 1.18f, shZ + fz * 0.12f, 0, deg, 0, 0.34f, 0.44f, 0.18f, 0xFEF08A, alpha, 0.95f);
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
            if (p.isOrb) drawMesh(mRing, p.x, p.y, p.z, world.time * 200f, world.time * 180f, 0, 0.72f, 1, 0.72f, 0xC084FC, 0.9f, 1f);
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
