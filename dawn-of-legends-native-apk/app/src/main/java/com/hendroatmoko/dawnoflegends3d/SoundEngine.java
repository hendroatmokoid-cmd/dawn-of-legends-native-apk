package com.hendroatmoko.dawnoflegends3d;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Map;
import java.util.Queue;

/**
 * Native Android Offline Audio Engine:
 * - Queued 17 Embedded TTS Voice MP3s (assets/voice/*.mp3)
 * - Dedicated Hero Ultimate Voice Channel
 * - Zero-Latency Synthesized Combat SFX via SoundPool
 */
public final class SoundEngine {

    private final Context ctx;
    private final SoundPool soundPool;
    private final Map<String, Integer> sfxIds = new HashMap<>();
    private final Map<String, Long> lastPlay = new HashMap<>();
    private final Queue<String> voiceQueue = new LinkedList<>();
    private MediaPlayer annPlayer;
    private MediaPlayer heroPlayer;
    private boolean voiceBusy = false;

    public volatile boolean sfxOn = true;
    public volatile boolean bgmOn = true;
    private Thread bgmThread;
    private volatile boolean running = true;

    private static final Map<String, String> VOICE_MAP = new HashMap<>();
    static {
        VOICE_MAP.put("welcome", "voice/ann_welcome.mp3");
        VOICE_MAP.put("deploy", "voice/ann_deploy.mp3");
        VOICE_MAP.put("firstblood", "voice/ann_firstblood.mp3");
        VOICE_MAP.put("slain", "voice/ann_slain.mp3");
        VOICE_MAP.put("ally_slain", "voice/ann_ally_slain.mp3");
        VOICE_MAP.put("double", "voice/ann_double.mp3");
        VOICE_MAP.put("triple", "voice/ann_triple.mp3");
        VOICE_MAP.put("maniac", "voice/ann_maniac.mp3");
        VOICE_MAP.put("savage", "voice/ann_savage.mp3");
        VOICE_MAP.put("turret", "voice/ann_turret.mp3");
        VOICE_MAP.put("lord", "voice/ann_lord.mp3");
        VOICE_MAP.put("victory", "voice/ann_victory.mp3");
        VOICE_MAP.put("defeat", "voice/ann_defeat.mp3");
        VOICE_MAP.put("valen_ult", "voice/valen_ult.mp3");
        VOICE_MAP.put("sylva_ult", "voice/sylva_ult.mp3");
        VOICE_MAP.put("lyra_ult", "voice/lyra_ult.mp3");
        VOICE_MAP.put("bastion_ult", "voice/bastion_ult.mp3");
    }

    public SoundEngine(Context context) {
        this.ctx = context.getApplicationContext();
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        this.soundPool = new SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attrs)
                .build();
        buildSynthesizedSfx();
        startAmbientPulse();
    }

    private void buildSynthesizedSfx() {
        // Generate compact crisp 16-bit PCM WAV SFX files in app cache once for zero-latency SoundPool playback!
        loadSynth("sword", 620, 180, 0.12f, 0.45f, 1);
        loadSynth("hitMetal", 880, 320, 0.14f, 0.50f, 2);
        loadSynth("arrow", 1200, 520, 0.10f, 0.35f, 0);
        loadSynth("magic", 480, 960, 0.22f, 0.42f, 0);
        loadSynth("thunder", 180, 42, 0.32f, 0.65f, 2);
        loadSynth("explosion", 150, 36, 0.30f, 0.62f, 2);
        loadSynth("coin", 988, 1318, 0.14f, 0.38f, 0);
        loadSynth("levelup", 523, 1046, 0.30f, 0.45f, 0);
        loadSynth("chime", 660, 880, 0.18f, 0.38f, 0);
        loadSynth("bell", 820, 620, 0.20f, 0.40f, 0);
        loadSynth("fanfare", 440, 660, 0.35f, 0.48f, 0);
        loadSynth("victory", 523, 1046, 0.45f, 0.55f, 0);
        loadSynth("bgmNote", 220, 218, 0.30f, 0.16f, 0);
    }

    private void loadSynth(String key, float f1, float f2, float durSec, float amp, int waveMode) {
        try {
            File f = new File(ctx.getCacheDir(), "sfx_" + key + ".wav");
            if (!f.exists() || f.length() < 100) {
                int sr = 16000;
                int samples = Math.max(200, (int) (sr * durSec));
                byte[] pcm = new byte[samples * 2];
                double phase = 0.0;
                long seed = key.hashCode();
                for (int i = 0; i < samples; i++) {
                    float t = (float) i / samples;
                    float freq = f1 + (f2 - f1) * t;
                    phase += (2.0 * Math.PI * freq) / sr;
                    float env = (1f - t) * (i < 80 ? (i / 80f) : 1f);
                    double s;
                    if (waveMode == 1) {
                        seed = (seed * 1103515245L + 12345L) & 0x7fffffffL;
                        double noise = ((seed / (double) 0x7fffffffL) * 2.0 - 1.0);
                        s = Math.sin(phase) * 0.55 + noise * 0.45;
                    } else if (waveMode == 2) {
                        seed = (seed * 1103515245L + 12345L) & 0x7fffffffL;
                        double noise = ((seed / (double) 0x7fffffffL) * 2.0 - 1.0);
                        s = Math.sin(phase) * 0.45 + Math.sin(phase * 0.5) * 0.25 + noise * 0.55;
                    } else {
                        s = Math.sin(phase) * 0.75 + Math.sin(phase * 2.0) * 0.25;
                    }
                    short v = (short) Math.max(-32767, Math.min(32767, s * env * amp * 32767.0));
                    pcm[i * 2] = (byte) (v & 0xff);
                    pcm[i * 2 + 1] = (byte) ((v >> 8) & 0xff);
                }
                writeWav(f, sr, pcm);
            }
            int sid = soundPool.load(f.getAbsolutePath(), 1);
            sfxIds.put(key, sid);
        } catch (Exception ignored) {
        }
    }

    private void writeWav(File file, int sampleRate, byte[] pcm) throws Exception {
        int totalDataLen = pcm.length + 36;
        int byteRate = sampleRate * 2;
        byte[] h = new byte[44];
        h[0] = 'R'; h[1] = 'I'; h[2] = 'F'; h[3] = 'F';
        putInt(h, 4, totalDataLen);
        h[8] = 'W'; h[9] = 'A'; h[10] = 'V'; h[11] = 'E';
        h[12] = 'f'; h[13] = 'm'; h[14] = 't'; h[15] = ' ';
        putInt(h, 16, 16);
        h[20] = 1; h[21] = 0; // PCM
        h[22] = 1; h[23] = 0; // Mono
        putInt(h, 24, sampleRate);
        putInt(h, 28, byteRate);
        h[32] = 2; h[33] = 0;
        h[34] = 16; h[35] = 0;
        h[36] = 'd'; h[37] = 'a'; h[38] = 't'; h[39] = 'a';
        putInt(h, 40, pcm.length);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(h);
            fos.write(pcm);
        }
    }

    private static void putInt(byte[] b, int off, int val) {
        b[off] = (byte) (val & 0xff);
        b[off + 1] = (byte) ((val >> 8) & 0xff);
        b[off + 2] = (byte) ((val >> 16) & 0xff);
        b[off + 3] = (byte) ((val >> 24) & 0xff);
    }

    private void startAmbientPulse() {
        final float[] rates = {1.0f, 1.18f, 1.33f, 1.5f, 1.33f, 1.18f, 1.0f, 0.89f};
        bgmThread = new Thread(() -> {
            int step = 0;
            while (running) {
                try {
                    Thread.sleep(460);
                    if (!bgmOn || voiceBusy) continue;
                    Integer sid = sfxIds.get("bgmNote");
                    if (sid != null) {
                        soundPool.play(sid, 0.16f, 0.16f, 0, 0, rates[step % rates.length]);
                    }
                    step++;
                } catch (InterruptedException ignored) {
                    break;
                } catch (Exception ignored) {
                }
            }
        }, "DawnBgmThread");
        bgmThread.setDaemon(true);
        bgmThread.start();
    }

    public void playSfx(String key, float vol, long minGapMs) {
        if (!sfxOn) return;
        long now = System.currentTimeMillis();
        Long prev = lastPlay.get(key);
        if (prev != null && (now - prev) < minGapMs) return;
        lastPlay.put(key, now);
        Integer sid = sfxIds.get(key);
        if (sid != null) {
            float rate = 0.94f + (float) (Math.random() * 0.12);
            soundPool.play(sid, vol, vol, 1, 0, rate);
        }
    }

    public synchronized void clearVoiceQueue() {
        voiceQueue.clear();
        stopPlayer(annPlayer);
        annPlayer = null;
        voiceBusy = false;
    }

    public synchronized void enqueueVoice(String key) {
        if (!sfxOn || key == null || !VOICE_MAP.containsKey(key)) return;
        if (voiceQueue.size() > 4) voiceQueue.poll();
        voiceQueue.offer(key);
        if (!voiceBusy) pumpVoiceQueue();
    }

    private synchronized void pumpVoiceQueue() {
        if (!sfxOn || voiceQueue.isEmpty()) {
            voiceBusy = false;
            return;
        }
        String key = voiceQueue.poll();
        String assetPath = VOICE_MAP.get(key);
        if (assetPath == null) {
            pumpVoiceQueue();
            return;
        }
        voiceBusy = true;
        try {
            stopPlayer(annPlayer);
            annPlayer = new MediaPlayer();
            AssetFileDescriptor afd = ctx.getAssets().openFd(assetPath);
            annPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            annPlayer.setVolume(0.95f, 0.95f);
            annPlayer.setOnCompletionListener(mp -> {
                synchronized (SoundEngine.this) {
                    stopPlayer(mp);
                    annPlayer = null;
                    pumpVoiceQueue();
                }
            });
            annPlayer.setOnErrorListener((mp, what, extra) -> {
                synchronized (SoundEngine.this) {
                    stopPlayer(mp);
                    annPlayer = null;
                    pumpVoiceQueue();
                }
                return true;
            });
            annPlayer.prepare();
            annPlayer.start();
        } catch (Exception e) {
            voiceBusy = false;
        }
    }

    public synchronized void playHeroUlt(String heroId) {
        if (!sfxOn) return;
        String assetPath = VOICE_MAP.get(heroId + "_ult");
        if (assetPath == null) return;
        try {
            stopPlayer(heroPlayer);
            heroPlayer = new MediaPlayer();
            AssetFileDescriptor afd = ctx.getAssets().openFd(assetPath);
            heroPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            heroPlayer.setVolume(0.95f, 0.95f);
            heroPlayer.setOnCompletionListener(mp -> stopPlayer(mp));
            heroPlayer.prepare();
            heroPlayer.start();
        } catch (Exception ignored) {
        }
    }

    private void stopPlayer(MediaPlayer mp) {
        if (mp == null) return;
        try {
            if (mp.isPlaying()) mp.stop();
        } catch (Exception ignored) {
        }
        try {
            mp.release();
        } catch (Exception ignored) {
        }
    }

    public void release() {
        running = false;
        if (bgmThread != null) bgmThread.interrupt();
        clearVoiceQueue();
        stopPlayer(heroPlayer);
        heroPlayer = null;
        try {
            soundPool.release();
        } catch (Exception ignored) {
        }
    }
}
