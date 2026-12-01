package com.hendroatmoko.dawnoflegends3d;

import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import com.hendroatmoko.dawnoflegends3d.core.DamageCalculator;
import com.hendroatmoko.dawnoflegends3d.core.SpriteAtlas;
import com.hendroatmoko.dawnoflegends3d.data.HeroData;

import java.util.HashMap;
import java.util.Map;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Pure Native OpenGL ES 2.0 Hybrid 3D + Textured Frame-by-Frame Sprite Renderer (v3.0.0):
 * - Renders 6-Frame Animated Hero Spritesheets (Tank, Assassin, Mage, Marksman, Fighter, Support)
 * - Renders Sliced Turret & Minion Sprites on a Full 3D Arena with Rim+Specular Lighting
 * - Live Animated Hero Pedestal Showcase on Home Screen
 * - Minimap Drag-to-Pan Camera System (Mobile Legends style)
 */
public final class MobaRenderer implements GLSurfaceView.Renderer {

    private final GameWorld world;
    private final SpriteAtlas atlas;
    private final Runnable hudInvalidator;

    private Mesh3D.Shader3D shader;
    private Mesh3D.SpriteShader spriteShader;
    private Mesh3D mCube, mPlane, mDisc, mCyl, mTaper, mCone, mOcta, mSphere, mRing, mArc;

    private final Map<String, Integer> texMap = new HashMap<>();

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

    public MobaRenderer(GameWorld world, SpriteAtlas atlas, Runnable hudInvalidator) {
        this.world = world;
        this.atlas = atlas;
        this.hudInvalidator = hudInvalidator;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0.05f, 0.09f, 0.17f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);

        shader = new Mesh3D.Shader3D();
        spriteShader = new Mesh3D.SpriteShader();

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

        // Upload sliced spritesheets & UI sprites as GPU textures on GL thread
        texMap.clear();
        if (atlas != null) {
            for (Map.Entry<String, Bitmap> e : atlas.heroSheets.entrySet()) {
                texMap.put("hero_" + e.getKey(), Mesh3D.SpriteShader.uploadTexture(e.getValue()));
            }
            for (Map.Entry<String, Bitmap> e : atlas.uiSprites.entrySet()) {
                texMap.put("ui_" + e.getKey(), Mesh3D.SpriteShader.uploadTexture(e.getValue()));
            }
        }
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

                // PASS 1: 3D Arena, Ground Rings, Nexus, Jungle Bosses, Projectiles & VFX
                shader.use(camX, camY, camZ);
                drawArena();
                drawTurretBasesAndNexus();
                drawJungle();
                drawUnitGroundRings();
                drawAimIndicator();
                drawProjectiles();
                drawVfx();

                // PASS 2: Crisp Sliced Spritesheet Billboards (Turrets, Minions & 6 Animated Heroes!)
                spriteShader.use();
                drawTurretSprites();
                drawMinionSprites();
                drawHeroSprites();

                projectHudPoints();
            }
        }

        if (hudInvalidator != null) hudInvalidator.run();
    }

    /* ==================== HOME SCREEN 3D PEDESTAL + ANIMATED HERO SPRITE ==================== */
    private void drawHomeShowcase() {
        float cX = 0.0f, cY = 2.35f, cZ = 5.6f;
        Matrix.setLookAtM(viewM, 0, cX, cY, cZ, 0.0f, 1.45f, 0f, 0f, 1f, 0f);
        Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0);

        GLES20.glClearColor(0.05f, 0.10f, 0.21f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        shader.use(cX, cY, cZ);

        // Glowing Celestial Pedestal & Orbiting Runes
        HeroData hd = world.db.getHero(world.selectedHeroId);
        int auraCol = hd != null ? hd.colorHex : 0x38BDF8;
        int accentCol = hd != null ? hd.accentHex : 0xFACC15;
        if (world.profile != null && hd != null) {
            GameDefs.ShopSkinDef sk = world.profile.getEquippedSkinForHero(hd.id);
            if (sk != null) { auraCol = sk.colorOverride; accentCol = sk.accentOverride; }
        }

        drawMesh(mPlane, 0, -0.35f, 0, 0, 0, 0, 34, 1, 34, 0x0A152B, 1f, 0f);
        drawMesh(mCyl, 0, -0.15f, 0, 0, showcaseTime * 10f, 0, 3.8f, 0.3f, 3.8f, 0x1E3A5F, 1f, 0.1f);
        drawMesh(mCyl, 0, 0.03f, 0, 0, -showcaseTime * 14f, 0, 2.85f, 0.12f, 2.85f, 0x334155, 1f, 0.1f);
        drawMesh(mRing, 0, 0.10f, 0, 0, showcaseTime * 28f, 0, 1.70f, 1, 1.70f, auraCol, 0.90f, 0.95f);
        drawMesh(mRing, 0, 0.12f, 0, 0, -showcaseTime * 20f, 0, 2.35f, 1, 2.35f, accentCol, 0.65f, 0.92f);
        drawMesh(mDisc, 0, 0.095f, 0, 0, 0, 0, 1.15f, 1, 1.15f, 0x020617, 0.45f, 0f);

        // Orbiting Floating Crystals in Background
        for (int i = 0; i < 8; i++) {
            double a = showcaseTime * 0.45 + i * 0.785;
            float ox = (float) Math.cos(a) * 3.9f;
            float oz = (float) Math.sin(a) * 3.9f - 1.2f;
            float oy = 1.25f + (float) Math.sin(showcaseTime * 1.8 + i) * 0.55f;
            drawMesh(mOcta, ox, oy, oz, 0, showcaseTime * 90f, 0, 0.24f, 0.42f, 0.24f, (i % 2 == 0) ? auraCol : accentCol, 0.85f, 1f);
        }

        // Animated 6-Frame Hero Sprite standing proudly on pedestal!
        if (hd != null) {
            spriteShader.use();
            int texId = getTex("hero_" + hd.archetype);
            // Cycle Showcase Animation: Idle(0,1) -> Walk(2,3) -> Attack(4) -> Skill VFX(5)
            float cyc = showcaseTime % 4.8f;
            int frame;
            if (cyc < 1.8f) frame = ((int) (showcaseTime * 3f)) % 2;
            else if (cyc < 3.0f) frame = 2 + (((int) (showcaseTime * 5f)) % 2);
            else if (cyc < 3.9f) frame = 4;
            else frame = 5;

            float bob = (float) Math.sin(showcaseTime * 3.2f) * 0.05f;
            float[] tint = getSkinTint(hd.id, true, 1f);
            drawBillboard(texId, 0f, 0.10f + bob, 0f, 3.05f, 3.05f, frame, 6, false, cX, cZ, 0f, tint[0], tint[1], tint[2], 1f);
        }
    }

    private int getTex(String key) {
        Integer id = texMap.get(key);
        return id != null ? id : 0;
    }

    private float[] getSkinTint(String heroId, boolean isPlayer, float alpha) {
        if (isPlayer && world.profile != null) {
            GameDefs.ShopSkinDef sk = world.profile.getEquippedSkinForHero(heroId);
            if (sk != null) {
                float r = 0.72f + 0.28f * (((sk.colorOverride >> 16) & 0xFF) / 255f);
                float g = 0.72f + 0.28f * (((sk.colorOverride >> 8) & 0xFF) / 255f);
                float b = 0.72f + 0.28f * ((sk.colorOverride & 0xFF) / 255f);
                return new float[]{r, g, b, alpha};
            }
        }
        return new float[]{1f, 1f, 1f, alpha};
    }

    private void drawBillboard(int texId, float x, float y, float z, float w, float h,
                               int frameIdx, int totalFrames, boolean flipX,
                               float eyeX, float eyeZ, float tiltPitchDeg,
                               float tr, float tg, float tb, float ta) {
        if (texId == 0) return;
        float yawDeg = (float) Math.toDegrees(Math.atan2(eyeX - x, eyeZ - z));
        Matrix.setIdentityM(modelM, 0);
        Matrix.translateM(modelM, 0, x, y, z);
        Matrix.rotateM(modelM, 0, yawDeg, 0, 1, 0);
        if (tiltPitchDeg != 0f) Matrix.rotateM(modelM, 0, tiltPitchDeg, 1, 0, 0);
        Matrix.scaleM(modelM, 0, w, h, 1f);
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
        spriteShader.drawFrame(texId, mvpM, frameIdx, totalFrames, flipX, tr, tg, tb, ta);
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

    /* ==================== ARENA & 3D STRUCTURES ==================== */
    private void drawArena() {
        drawMesh(mPlane, 0, 0, 0, 0, 0, 0, 118, 1, 118, 0x2A5532, 1f, 0f);
        float rip = 0.24f + 0.14f * (float) Math.sin(world.time * 2.5f);
        drawMesh(mPlane, 0, 0.04f, 0, 0, 45f, 0, 134, 1, 7.8f, 0x0EA5E9, 0.92f, rip);

        // Stone-Paved Lanes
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

    private void drawTurretBasesAndNexus() {
        for (GameWorld.Turret t : world.turrets) {
            if (!t.alive) continue;
            boolean blue = "blue".equals(t.team);
            int teamHex = blue ? 0x38BDF8 : 0xF87171;
            int stoneHex = blue ? 0xCBD5E1 : 0x475569;
            float bob = (float) Math.sin(world.time * 3f) * 0.16f;
            float spin = world.time * 95f;

            drawMesh(mDisc, t.x, 0.08f, t.z, 0, 0, 0, t.radius * 1.18f, 1, t.radius * 1.18f, 0x050A0E, 0.44f, 0f);
            if (t.nexus) {
                drawMesh(mCyl, t.x, 0.45f, t.z, 0, 0, 0, 7.2f, 0.9f, 7.2f, stoneHex, 1f, 0f);
                drawMesh(mRing, t.x, 1.0f, t.z, 0, spin * 0.4f, 0, 2.8f, 1, 2.8f, 0xFACC15, 1f, 0.5f);
                drawMesh(mOcta, t.x, 3.25f + bob, t.z, 0, spin, 0, 2.75f, 4.9f, 2.75f, teamHex, 1f, 0.88f);
                if (world.isNexusShielded(t.team)) {
                    drawMesh(mSphere, t.x, 2.2f, t.z, 0, world.time * 32f, 0, 8.2f, 6.2f, 8.2f, teamHex, 0.22f, 0.9f);
                }
            } else {
                drawMesh(mCyl, t.x, 0.22f, t.z, 0, 0, 0, 3.4f, 0.44f, 3.4f, stoneHex, 1f, 0f);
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
                drawMesh(mRing, j.x, 0.12f, j.z, 0, world.time * 42f, 0, 2.8f, 1, 2.8f, 0xF59E0B, 0.72f, 0.95f);
                drawMesh(mRing, j.x, 0.13f, j.z, 0, -world.time * 28f, 0, 2.15f, 1, 2.15f, 0xEF4444, 0.55f, 0.95f);
                drawMesh(mCyl, j.x - rx * 0.58f, 0.75f, j.z - rz * 0.58f, 0, deg, 0, 0.72f, 1.5f, 0.72f, 0x18181B, 1f, 0f);
                drawMesh(mCyl, j.x + rx * 0.58f, 0.75f, j.z + rz * 0.58f, 0, deg, 0, 0.72f, 1.5f, 0.72f, 0x18181B, 1f, 0f);
                drawMesh(mCyl, j.x, 1.52f + bob, j.z, 0, deg, 0, 1.82f, 0.32f, 1.38f, 0xF59E0B, 1f, 0.25f);
                drawMesh(mTaper, j.x, 2.30f + bob, j.z, swing * 16f, deg + swing * 24f, 0, 2.35f, 1.52f, 1.68f, 0x18181B, 1f, 0f);
                drawMesh(mOcta, j.x + fx * 0.78f, 2.34f + bob, j.z + fz * 0.78f, 0, deg, 0, 0.92f, 1.22f, 0.55f, 0xFF6B00, 1f, 1f);
                drawMesh(mSphere, j.x - rx * 1.22f, 2.92f + bob, j.z - rz * 1.22f, 0, deg, 0, 1.18f, 1.05f, 1.18f, 0x27272A, 1f, 0f);
                drawMesh(mSphere, j.x + rx * 1.22f, 2.92f + bob, j.z + rz * 1.22f, 0, deg, 0, 1.18f, 1.05f, 1.18f, 0x27272A, 1f, 0f);
                drawMesh(mCone, j.x - rx * 1.48f, 3.48f + bob, j.z - rz * 1.48f, 0, deg, 30f, 0.34f, 0.85f, 0.34f, 0xF59E0B, 1f, 0.4f);
                drawMesh(mCone, j.x + rx * 1.48f, 3.48f + bob, j.z + rz * 1.48f, 0, deg, -30f, 0.34f, 0.85f, 0.34f, 0xF59E0B, 1f, 0.4f);
                drawMesh(mCube, j.x - fx * 0.82f, 1.85f + bob, j.z - fz * 0.82f, 16f + swing * 14f, deg, 0, 1.85f, 2.4f, 0.1f, 0x7F1D1D, 1f, 0f);
                drawMesh(mCyl, j.x, 3.42f + bob, j.z, 0, deg, 0, 0.94f, 0.78f, 0.94f, 0x18181B, 1f, 0f);
                drawMesh(mRing, j.x, 3.80f + bob, j.z, 0, deg, 0, 0.52f, 1, 0.52f, 0xF59E0B, 1f, 0.55f);
                drawMesh(mCone, j.x - rx * 0.38f, 4.08f + bob, j.z - rz * 0.38f, 0, deg, 24f, 0.25f, 0.86f, 0.25f, 0xF59E0B, 1f, 0.45f);
                drawMesh(mCone, j.x + rx * 0.38f, 4.08f + bob, j.z + rz * 0.38f, 0, deg, -24f, 0.25f, 0.86f, 0.25f, 0xF59E0B, 1f, 0.45f);
                drawMesh(mCube, j.x - rx * 0.16f + fx * 0.45f, 3.46f + bob, j.z - rz * 0.16f + fz * 0.45f, 0, deg, 0, 0.16f, 0.08f, 0.1f, 0xFEF08A, 1f, 1f);
                drawMesh(mCube, j.x + rx * 0.16f + fx * 0.45f, 3.46f + bob, j.z + rz * 0.16f + fz * 0.45f, 0, deg, 0, 0.16f, 0.08f, 0.1f, 0xFEF08A, 1f, 1f);
                float swPitch = atkP > 0 ? (-68f + (1f - atkP) * 150f) : 42f;
                float sx = j.x + rx * 1.28f + fx * (0.95f + swing * 0.65f);
                float sz = j.z + rz * 1.28f + fz * (0.95f + swing * 0.65f);
                drawMesh(mCube, sx, 2.40f + bob, sz, swPitch, deg, 0, 0.40f, 3.25f, 0.14f, 0xFF6B00, 1f, 1f);
                drawMesh(mCube, sx, 1.55f + bob, sz, swPitch, deg, 0, 1.05f, 0.22f, 0.26f, 0xF59E0B, 1f, 0.4f);
            } else {
                int col = "bluebuff".equals(j.mobKind) ? 0x38BDF8 : 0xEF4444;
                drawMesh(mRing, j.x, 0.12f, j.z, 0, world.time * 30f, 0, 1.55f, 1, 1.55f, col, 0.55f, 0.9f);
                drawMesh(mCube, j.x - rx * 0.42f, 0.38f, j.z - rz * 0.42f, 0, deg, 0, 0.42f, 0.76f, 0.44f, 0x334155, 1f, 0f);
                drawMesh(mCube, j.x + rx * 0.42f, 0.38f, j.z + rz * 0.42f, 0, deg, 0, 0.42f, 0.76f, 0.44f, 0x334155, 1f, 0f);
                drawMesh(mOcta, j.x, 1.42f + bob, j.z, 0, deg, 0, 1.95f, 1.8f, 1.65f, 0x334155, 1f, 0f);
                drawMesh(mOcta, j.x + fx * 0.68f, 1.45f + bob, j.z + fz * 0.68f, 0, deg, 0, 0.82f, 0.85f, 0.65f, col, 1f, 0.98f);
                drawMesh(mCube, j.x, 2.30f + bob, j.z, 0, deg, 0, 0.68f, 0.52f, 0.62f, 0x475569, 1f, 0f);
                drawMesh(mCone, j.x, 2.82f + bob, j.z, 0, deg, 0, 0.46f, 0.78f, 0.46f, col, 1f, 0.92f);
                drawMesh(mCube, j.x + rx * 1.1f, 1.25f + bob + swing * 0.45f, j.z + rz * 1.1f, -swing * 72f, deg, 0, 0.46f, 1.22f, 0.46f, 0x475569, 1f, 0f);
                drawMesh(mCube, j.x - rx * 1.1f, 1.25f + bob + swing * 0.45f, j.z - rz * 1.1f, -swing * 72f, deg, 0, 0.46f, 1.22f, 0.46f, 0x475569, 1f, 0f);
            }
        }
    }

    private void drawUnitGroundRings() {
        for (GameWorld.Minion m : world.minions) {
            if (!m.alive) continue;
            drawMesh(mDisc, m.x, 0.08f, m.z, 0, 0, 0, m.isSiege ? 0.72f : 0.52f, 1, m.isSiege ? 0.72f : 0.52f, 0x050A0E, 0.36f, 0f);
        }
        for (GameWorld.Hero h : world.heroes) {
            if (!h.alive) continue;
            boolean blue = "blue".equals(h.team);
            boolean tank = "tank".equals(h.archetype);
            drawMesh(mDisc, h.x, 0.085f, h.z, 0, 0, 0, tank ? 0.96f : 0.80f, 1, tank ? 0.96f : 0.80f, 0x04070D, 0.45f, 0f);
            int ringCol = h.isPlayer ? 0xFACC15 : (blue ? 0x38BDF8 : 0xF87171);
            drawMesh(mRing, h.x, 0.10f, h.z, 0, 0, 0, 1.18f, 1, 1.18f, ringCol, h.isPlayer ? 0.94f : 0.68f, 0.9f);
            if (h.shieldHp > 1f) {
                drawMesh(mRing, h.x, 0.13f, h.z, 0, world.time * 75f, 0, 1.45f, 1, 1.45f, 0x7DD3FC, 0.75f, 1f);
            }
            if (h.concealTimer > 0f) {
                drawMesh(mRing, h.x, 0.14f, h.z, 0, -world.time * 95f, 0, 1.55f, 1, 1.55f, 0xA855F7, 0.82f, 1f);
            }
            if (h.recallTimer > 0f) {
                drawMesh(mRing, h.x, 0.15f, h.z, 0, world.time * 180f, 0, 1.72f, 1, 1.72f, 0x38BDF8, 0.90f, 1f);
            }
        }
    }

    /* ==================== PASS 2: TEXTURED SPRITE BILLBOARDS ==================== */
    private void drawTurretSprites() {
        int blueTex = getTex("ui_turret_blue");
        int redTex = getTex("ui_turret_red");
        for (GameWorld.Turret t : world.turrets) {
            if (!t.alive || t.nexus) continue;
            int tex = "blue".equals(t.team) ? blueTex : redTex;
            float bob = (float) Math.sin(world.time * 2.2f + t.uid) * 0.05f;
            drawBillboard(tex, t.x, 0.35f + bob, t.z, 3.8f, 4.9f, 0, 1, false, camX, camZ, -18f, 1f, 1f, 1f, 1f);
        }
    }

    private void drawMinionSprites() {
        int mBlue = getTex("ui_minion_blue");
        int mRed = getTex("ui_minion_red");
        int mSiege = getTex("ui_minion_siege");
        int mArcher = getTex("ui_minion_archer");
        for (GameWorld.Minion m : world.minions) {
            if (!m.alive) continue;
            boolean blue = "blue".equals(m.team);
            int tex;
            float sz;
            if (m.isSiege) { tex = mSiege; sz = 2.05f; }
            else if (m.isRanged) { tex = mArcher; sz = 1.65f; }
            else { tex = blue ? mBlue : mRed; sz = 1.62f; }

            float hop = Math.abs((float) Math.sin(world.time * 9f + m.uid)) * 0.12f;
            boolean flip = Math.sin(m.rotY) < -0.05;
            // Subtle team tint on shared siege/archer sprites so ally vs enemy is unmistakable
            float tr = (m.isSiege || m.isRanged) ? (blue ? 0.78f : 1.0f) : 1f;
            float tg = (m.isSiege || m.isRanged) ? (blue ? 0.92f : 0.74f) : 1f;
            float tb = (m.isSiege || m.isRanged) ? (blue ? 1.0f : 0.74f) : 1f;
            drawBillboard(tex, m.x, 0.08f + hop, m.z, sz, sz, 0, 1, flip, camX, camZ, -22f, tr, tg, tb, 1f);
        }
    }

    private void drawHeroSprites() {
        for (GameWorld.Hero h : world.heroes) {
            if (!h.alive) continue;
            // Concealed enemy heroes turn faint ghost-like if far from player
            float alpha = 1f;
            if (h.concealTimer > 0f) {
                if ("red".equals(h.team) && world.player != null && Math.hypot(h.x - world.player.x, h.z - world.player.z) > 7.5f) {
                    continue; // Truly stealthed!
                }
                alpha = 0.48f;
            } else if (h.inBush && h.isPlayer) {
                alpha = 0.65f;
            }

            int texId = getTex("hero_" + (h.archetype != null ? h.archetype : "fighter"));
            int frame;
            if (h.skillAnim > 0f) frame = 5;
            else if (h.attackAnim > 0f) frame = 4;
            else if (h.moving) frame = 2 + (((int) (h.walkPhase * 1.4f)) & 1);
            else frame = ((int) (world.time * 2.5f + h.uid)) & 1;

            float hop = h.moving ? Math.abs((float) Math.sin(h.walkPhase)) * 0.14f : (float) Math.sin(world.time * 3f + h.uid) * 0.04f;
            float jump = (h.skillAnim > 0f && h.skillAnimIdx == 2) ? (float) Math.sin(Math.min(1f, h.skillAnim / 0.55f) * Math.PI) * 0.85f : 0f;
            float sz = "tank".equals(h.archetype) ? 2.95f : 2.65f;
            float[] tint = getSkinTint(h.heroId, h.isPlayer, alpha);
            if (h.concealTimer > 0f) { tint[0] *= 0.82f; tint[1] *= 0.76f; tint[2] = 1f; }
            if (h.stunTimer > 0f) { tint[0] = 1f; tint[1] *= 0.88f; tint[2] *= 0.55f; }

            drawBillboard(texId, h.x, 0.09f + hop + jump, h.z, sz, sz, frame, 6, h.facingLeft, camX, camZ, -22f, tint[0], tint[1], tint[2], tint[3]);
        }
    }

    /* ==================== AIM, PROJECTILES & VFX ==================== */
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
            boolean isTrue = p.dmgType == DamageCalculator.DamageType.TRUE;
            float sz = p.isOrb ? 0.95f : (isTrue ? 0.85f : 0.52f);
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
            projectPoint(h.x, "tank".equals(h.archetype) ? 3.25f : 2.95f, h.z, pt);
            h.screenX = pt[0]; h.screenY = pt[1]; h.onScreen = pt[2] > 0.5f;
        }
        for (GameWorld.Minion m : world.minions) {
            if (!m.alive) { m.onScreen = false; continue; }
            projectPoint(m.x, m.isSiege ? 2.15f : 1.85f, m.z, pt);
            m.screenX = pt[0]; m.screenY = pt[1]; m.onScreen = pt[2] > 0.5f;
        }
        for (GameWorld.Turret t : world.turrets) {
            if (!t.alive) { t.onScreen = false; continue; }
            projectPoint(t.x, t.nexus ? 6.2f : 5.45f, t.z, pt);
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
