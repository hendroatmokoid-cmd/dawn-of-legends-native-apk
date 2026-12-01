package com.hendroatmoko.dawnoflegends3d;

import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLUtils;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Ultra-Lightweight OpenGL ES 2.0 3D Mesh + Textured Frame-by-Frame Sprite Billboard Engine.
 * Zero per-frame allocations -> cool phone & rock-solid 60 FPS!
 */
public final class Mesh3D {

    public final FloatBuffer vertexBuf;
    public final FloatBuffer normalBuf;
    public final int vertexCount;

    public Mesh3D(float[] verts, float[] norms) {
        this.vertexCount = verts.length / 3;
        ByteBuffer vb = ByteBuffer.allocateDirect(verts.length * 4).order(ByteOrder.nativeOrder());
        this.vertexBuf = vb.asFloatBuffer();
        this.vertexBuf.put(verts).position(0);

        ByteBuffer nb = ByteBuffer.allocateDirect(norms.length * 4).order(ByteOrder.nativeOrder());
        this.normalBuf = nb.asFloatBuffer();
        this.normalBuf.put(norms).position(0);
    }

    /* ==================== 1) STYLIZED 3D RIM + SPECULAR SHADER ==================== */
    public static final class Shader3D {
        private static final String VS =
                "uniform mat4 uMVP;" +
                "uniform mat4 uModel;" +
                "attribute vec3 aPos;" +
                "attribute vec3 aNorm;" +
                "varying vec3 vNorm;" +
                "varying vec3 vWorldPos;" +
                "void main(){" +
                "  vec4 wp = uModel * vec4(aPos, 1.0);" +
                "  vWorldPos = wp.xyz;" +
                "  vNorm = normalize(mat3(uModel) * aNorm);" +
                "  gl_Position = uMVP * vec4(aPos, 1.0);" +
                "}";

        private static final String FS =
                "precision mediump float;" +
                "uniform vec4 uColor;" +
                "uniform float uEmissive;" +
                "uniform vec3 uCamPos;" +
                "varying vec3 vNorm;" +
                "varying vec3 vWorldPos;" +
                "void main(){" +
                "  vec3 N = normalize(vNorm);" +
                "  vec3 L = normalize(vec3(0.45, 0.86, 0.42));" +
                "  vec3 V = normalize(uCamPos - vWorldPos);" +
                "  vec3 H = normalize(L + V);" +
                "  float ndl = max(dot(N, L), 0.0);" +
                "  float hemi = 0.44 + 0.56 * (N.y * 0.5 + 0.5);" +
                "  float spec = pow(max(dot(N, H), 0.0), 18.0) * 0.28;" +
                "  float rim = pow(1.0 - max(dot(N, V), 0.0), 2.6) * 0.26;" +
                "  vec3 lit = uColor.rgb * (0.40 * hemi + 0.74 * ndl) + vec3(spec) + mix(uColor.rgb, vec3(0.75, 0.90, 1.0), 0.5) * rim;" +
                "  vec3 finalRgb = mix(lit, uColor.rgb * 1.22, uEmissive);" +
                "  gl_FragColor = vec4(finalRgb, uColor.a);" +
                "}";

        public final int program;
        public final int hMVP, hModel, hPos, hNorm, hColor, hEmissive, hCamPos;

        public Shader3D() {
            int vs = compile(GLES20.GL_VERTEX_SHADER, VS);
            int fs = compile(GLES20.GL_FRAGMENT_SHADER, FS);
            program = GLES20.glCreateProgram();
            GLES20.glAttachShader(program, vs);
            GLES20.glAttachShader(program, fs);
            GLES20.glLinkProgram(program);
            hMVP = GLES20.glGetUniformLocation(program, "uMVP");
            hModel = GLES20.glGetUniformLocation(program, "uModel");
            hColor = GLES20.glGetUniformLocation(program, "uColor");
            hEmissive = GLES20.glGetUniformLocation(program, "uEmissive");
            hCamPos = GLES20.glGetUniformLocation(program, "uCamPos");
            hPos = GLES20.glGetAttribLocation(program, "aPos");
            hNorm = GLES20.glGetAttribLocation(program, "aNorm");
        }

        public void use(float cx, float cy, float cz) {
            GLES20.glUseProgram(program);
            GLES20.glUniform3f(hCamPos, cx, cy, cz);
            GLES20.glEnableVertexAttribArray(hPos);
            GLES20.glEnableVertexAttribArray(hNorm);
        }

        public void draw(Mesh3D mesh, float[] mvp, float[] model, float r, float g, float b, float a, float emissive) {
            GLES20.glUniformMatrix4fv(hMVP, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(hModel, 1, false, model, 0);
            GLES20.glUniform4f(hColor, r, g, b, a);
            GLES20.glUniform1f(hEmissive, emissive);
            GLES20.glVertexAttribPointer(hPos, 3, GLES20.GL_FLOAT, false, 0, mesh.vertexBuf);
            GLES20.glVertexAttribPointer(hNorm, 3, GLES20.GL_FLOAT, false, 0, mesh.normalBuf);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount);
        }
    }

    /* ==================== 2) TEXTURED FRAME-BY-FRAME SPRITE BILLBOARD SHADER ==================== */
    public static final class SpriteShader {
        private static final String VS =
                "uniform mat4 uMVP;" +
                "uniform vec4 uUvRect;" + // x=u0, y=uWidth, z=flipX (0 or 1), w=unused
                "attribute vec3 aPos;" +
                "attribute vec2 aUv;" +
                "varying vec2 vUv;" +
                "void main(){" +
                "  float uLocal = mix(aUv.x, 1.0 - aUv.x, uUvRect.z);" +
                "  vUv = vec2(uUvRect.x + uLocal * uUvRect.y, aUv.y);" +
                "  gl_Position = uMVP * vec4(aPos, 1.0);" +
                "}";

        private static final String FS =
                "precision mediump float;" +
                "uniform sampler2D uTex;" +
                "uniform vec4 uTint;" +
                "varying vec2 vUv;" +
                "void main(){" +
                "  vec4 tex = texture2D(uTex, vUv);" +
                "  if (tex.a < 0.14) discard;" +
                "  gl_FragColor = vec4(tex.rgb * uTint.rgb, tex.a * uTint.a);" +
                "}";

        public final int program;
        public final int hMVP, hUvRect, hTex, hTint, hPos, hUv;
        private final FloatBuffer quadPos, quadUv;

        public SpriteShader() {
            int vs = compile(GLES20.GL_VERTEX_SHADER, VS);
            int fs = compile(GLES20.GL_FRAGMENT_SHADER, FS);
            program = GLES20.glCreateProgram();
            GLES20.glAttachShader(program, vs);
            GLES20.glAttachShader(program, fs);
            GLES20.glLinkProgram(program);
            hMVP = GLES20.glGetUniformLocation(program, "uMVP");
            hUvRect = GLES20.glGetUniformLocation(program, "uUvRect");
            hTex = GLES20.glGetUniformLocation(program, "uTex");
            hTint = GLES20.glGetUniformLocation(program, "uTint");
            hPos = GLES20.glGetAttribLocation(program, "aPos");
            hUv = GLES20.glGetAttribLocation(program, "aUv");

            // Upright billboard quad anchored at bottom-center (y: 0..1, x: -0.5..0.5)
            float[] pos = {
                    -0.5f, 0f, 0f,  0.5f, 0f, 0f,  0.5f, 1f, 0f,
                    -0.5f, 0f, 0f,  0.5f, 1f, 0f, -0.5f, 1f, 0f
            };
            float[] uv = {
                    0f, 1f,  1f, 1f,  1f, 0f,
                    0f, 1f,  1f, 0f,  0f, 0f
            };
            quadPos = ByteBuffer.allocateDirect(pos.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            quadPos.put(pos).position(0);
            quadUv = ByteBuffer.allocateDirect(uv.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            quadUv.put(uv).position(0);
        }

        public static int uploadTexture(Bitmap bmp) {
            if (bmp == null) return 0;
            int[] ids = new int[1];
            GLES20.glGenTextures(1, ids, 0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0]);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
            return ids[0];
        }

        public void use() {
            GLES20.glUseProgram(program);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glUniform1i(hTex, 0);
            GLES20.glEnableVertexAttribArray(hPos);
            GLES20.glEnableVertexAttribArray(hUv);
        }

        public void drawFrame(int texId, float[] mvp, int frameIdx, int totalFrames, boolean flipX,
                              float tr, float tg, float tb, float ta) {
            if (texId == 0) return;
            float uW = 1f / Math.max(1, totalFrames);
            float u0 = (frameIdx % Math.max(1, totalFrames)) * uW;
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId);
            GLES20.glUniformMatrix4fv(hMVP, 1, false, mvp, 0);
            GLES20.glUniform4f(hUvRect, u0, uW, flipX ? 1f : 0f, 0f);
            GLES20.glUniform4f(hTint, tr, tg, tb, ta);
            GLES20.glVertexAttribPointer(hPos, 3, GLES20.GL_FLOAT, false, 0, quadPos);
            GLES20.glVertexAttribPointer(hUv, 2, GLES20.GL_FLOAT, false, 0, quadUv);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6);
        }
    }

    private static int compile(int type, String src) {
        int sh = GLES20.glCreateShader(type);
        GLES20.glShaderSource(sh, src);
        GLES20.glCompileShader(sh);
        return sh;
    }

    /* ==================== PROCEDURAL 3D PRIMITIVES ==================== */
    private static void addTri(List<Float> v, List<Float> n,
                               float x1, float y1, float z1,
                               float x2, float y2, float z2,
                               float x3, float y3, float z3) {
        float ux = x2 - x1, uy = y2 - y1, uz = z2 - z1;
        float vx = x3 - x1, vy = y3 - y1, vz = z3 - z1;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-5f) { nx = 0; ny = 1; nz = 0; } else { nx /= l; ny /= l; nz /= l; }
        v.add(x1); v.add(y1); v.add(z1);
        v.add(x2); v.add(y2); v.add(z2);
        v.add(x3); v.add(y3); v.add(z3);
        for (int i = 0; i < 3; i++) { n.add(nx); n.add(ny); n.add(nz); }
    }

    private static void addQuad(List<Float> v, List<Float> n,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                float x4, float y4, float z4) {
        addTri(v, n, x1, y1, z1, x2, y2, z2, x3, y3, z3);
        addTri(v, n, x1, y1, z1, x3, y3, z3, x4, y4, z4);
    }

    private static Mesh3D finish(List<Float> v, List<Float> n) {
        float[] va = new float[v.size()];
        float[] na = new float[n.size()];
        for (int i = 0; i < va.length; i++) { va[i] = v.get(i); na[i] = n.get(i); }
        return new Mesh3D(va, na);
    }

    public static Mesh3D createCube() {
        List<Float> v = new ArrayList<>(), n = new ArrayList<>();
        float s = 0.5f;
        addQuad(v, n, -s, -s, s, s, -s, s, s, s, s, -s, s, s);
        addQuad(v, n, s, -s, -s, -s, -s, -s, -s, s, -s, s, s, -s);
        addQuad(v, n, -s, -s, -s, -s, -s, s, -s, s, s, -s, s, -s);
        addQuad(v, n, s, -s, s, s, -s, -s, s, s, -s, s, s, s);
        addQuad(v, n, -s, s, s, s, s, s, s, s, -s, -s, s, -s);
        addQuad(v, n, -s, -s, -s, s, -s, -s, s, -s, s, -s, -s, s);
        return finish(v, n);
    }

    public static Mesh3D createPlane() {
        List<Float> v = new ArrayList<>(), n = new ArrayList<>();
        float s = 0.5f;
        addQuad(v, n, -s, 0, s, s, 0, s, s, 0, -s, -s, 0, -s);
        return finish(v, n);
    }

    public static Mesh3D createDisc(int segs) {
        List<Float> v = new ArrayList<>(), n = new ArrayList<>();
        for (int i = 0; i < segs; i++) {
            double a0 = (i * 2.0 * Math.PI) / segs;
            double a1 = ((i + 1) * 2.0 * Math.PI) / segs;
            addTri(v, n, 0, 0, 0, (float) Math.cos(a1), 0, (float) Math.sin(a1), (float) Math.cos(a0), 0, (float) Math.sin(a0));
        }
        return finish(v, n);
    }

    public static Mesh3D createCylinder(int segs, float topRatio) {
        List<Float> v = new ArrayList<>(), n = new ArrayList<>();
        float rBot = 0.5f, rTop = 0.5f * topRatio;
        for (int i = 0; i < segs; i++) {
            double a0 = (i * 2.0 * Math.PI) / segs;
            double a1 = ((i + 1) * 2.0 * Math.PI) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            addQuad(v, n,
                    c0 * rBot, -0.5f, s0 * rBot,
                    c1 * rBot, -0.5f, s1 * rBot,
                    c1 * rTop, 0.5f, s1 * rTop,
                    c0 * rTop, 0.5f, s0 * rTop);
            if (rTop > 0.01f) addTri(v, n, 0, 0.5f, 0, c1 * rTop, 0.5f, s1 * rTop, c0 * rTop, 0.5f, s0 * rTop);
            addTri(v, n, 0, -0.5f, 0, c0 * rBot, -0.5f, s0 * rBot, c1 * rBot, -0.5f, s1 * rBot);
        }
        return finish(v, n);
    }

    public static Mesh3D createCone(int segs) {
        List<Float> v = new ArrayList<>(), n = new ArrayList<>();
        float r = 0.5f;
        for (int i = 0; i < segs; i++) {
            double a0 = (i * 2.0 * Math.PI) / segs;
            double a1 = ((i + 1) * 2.0 * Math.PI) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            addTri(v, n, c0 * r, -0.5f, s0 * r, c1 * r, -0.5f, s1 * r, 0, 0.5f, 0);
            addTri(v, n, 0, -0.5f, 0, c0 * r, -0.5f, s0 * r, c1 * r, -0.5f, s1 * r);
        }
        return finish(v, n);
    }

    public static Mesh3D createOctahedron() {
        List<Float> v = new ArrayList<>(), n = new ArrayList<>();
        float r = 0.5f;
        float[][] pts = {{r, 0, 0}, {0, 0, r}, {-r, 0, 0}, {0, 0, -r}};
        for (int i = 0; i < 4; i++) {
            float[] a = pts[i], b = pts[(i + 1) % 4];
            addTri(v, n, a[0], a[1], a[2], b[0], b[1], b[2], 0, r, 0);
            addTri(v, n, b[0], b[1], b[2], a[0], a[1], a[2], 0, -r, 0);
        }
        return finish(v, n);
    }

    public static Mesh3D createSphere(int stacks, int slices) {
        List<Float> v = new ArrayList<>(), n = new ArrayList<>();
        float r = 0.5f;
        for (int i = 0; i < stacks; i++) {
            double p0 = Math.PI * (-0.5 + (double) i / stacks);
            double p1 = Math.PI * (-0.5 + (double) (i + 1) / stacks);
            float y0 = (float) Math.sin(p0) * r, r0 = (float) Math.cos(p0) * r;
            float y1 = (float) Math.sin(p1) * r, r1 = (float) Math.cos(p1) * r;
            for (int j = 0; j < slices; j++) {
                double t0 = 2.0 * Math.PI * j / slices;
                double t1 = 2.0 * Math.PI * (j + 1) / slices;
                float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0);
                float c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
                addQuad(v, n, c0 * r0, y0, s0 * r0, c1 * r0, y0, s1 * r0, c1 * r1, y1, s1 * r1, c0 * r1, y1, s0 * r1);
            }
        }
        return finish(v, n);
    }

    public static Mesh3D createRing(int segs, float innerR, float startAngle, float sweepAngle) {
        List<Float> v = new ArrayList<>(), n = new ArrayList<>();
        for (int i = 0; i < segs; i++) {
            double a0 = startAngle + (sweepAngle * i) / segs;
            double a1 = startAngle + (sweepAngle * (i + 1)) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            addQuad(v, n, c0 * innerR, 0, s0 * innerR, c0, 0, s0, c1, 0, s1, c1 * innerR, 0, s1 * innerR);
        }
        return finish(v, n);
    }
}
