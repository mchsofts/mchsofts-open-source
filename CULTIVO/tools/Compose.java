import java.io.*;
import java.util.Random;
import javax.sound.sampled.*;
import static java.lang.Math.*;

/**
 * Generates broadcast-grade stereo quiz studio background music (studio.wav)
 * and crisp UI/game sound effects into app/src/main/assets/.
 * Run from repository root: java tools/Compose.java
 */
class Compose {
    static final int MUSIC_RATE = 22050;
    static final int SFX_RATE = 22050;

    static double midi(double note) {
        return 440.0 * pow(2.0, (note - 69.0) / 12.0);
    }

    static double softClip(double x) {
        return tanh(x);
    }

    static void writeStereoWav(String name, int rate, double[] left, double[] right) throws Exception {
        int n = left.length;
        double peak = 1e-6;
        for (int i = 0; i < n; i++) {
            peak = max(peak, max(abs(left[i]), abs(right[i])));
        }
        double norm = 0.88 / peak;
        byte[] pcm = new byte[n * 4];
        for (int i = 0; i < n; i++) {
            int l = (int) round(max(-1.0, min(1.0, left[i] * norm)) * 32767.0);
            int r = (int) round(max(-1.0, min(1.0, right[i] * norm)) * 32767.0);
            int o = i * 4;
            pcm[o] = (byte) l;
            pcm[o + 1] = (byte) (l >> 8);
            pcm[o + 2] = (byte) r;
            pcm[o + 3] = (byte) (r >> 8);
        }
        AudioFormat fmt = new AudioFormat(rate, 16, 2, true, false);
        AudioSystem.write(
            new AudioInputStream(new ByteArrayInputStream(pcm), fmt, n),
            AudioFileFormat.Type.WAVE,
            new File("app/src/main/assets/" + name + ".wav")
        );
    }

    static void writeMonoWav(String name, int rate, double[] mono) throws Exception {
        int n = mono.length;
        double peak = 1e-6;
        for (double v : mono) peak = max(peak, abs(v));
        double norm = 0.86 / peak;
        byte[] pcm = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            int s = (int) round(max(-1.0, min(1.0, mono[i] * norm)) * 32767.0);
            pcm[i * 2] = (byte) s;
            pcm[i * 2 + 1] = (byte) (s >> 8);
        }
        AudioFormat fmt = new AudioFormat(rate, 16, 1, true, false);
        AudioSystem.write(
            new AudioInputStream(new ByteArrayInputStream(pcm), fmt, n),
            AudioFileFormat.Type.WAVE,
            new File("app/src/main/assets/" + name + ".wav")
        );
    }

    // Add a stereo plucked felt-piano / harp / celesta note with cyclic wrap for seamless looping
    static void addPluck(double[] L, double[] R, int rate, double startSec, double durSec,
                         int midiNote, double vel, double pan, boolean bright) {
        int n = L.length;
        int start = (int) round(startSec * rate);
        int len = (int) round(durSec * rate);
        double f = midi(midiNote);
        double gL = cos((pan + 1.0) * PI * 0.25) * vel;
        double gR = sin((pan + 1.0) * PI * 0.25) * vel;
        double decay = bright ? 2.6 : 1.9;
        for (int i = 0; i < len; i++) {
            double t = i / (double) rate;
            double attack = min(1.0, t / 0.008);
            double env = attack * exp(-decay * t) * min(1.0, (durSec - t) / 0.06);
            double w = 2.0 * PI * f * t;
            double s = sin(w)
                + (bright ? 0.36 : 0.26) * sin(2.0 * w + 0.1) * exp(-1.4 * t)
                + (bright ? 0.18 : 0.11) * sin(3.0 * w) * exp(-3.0 * t)
                + (bright ? 0.10 : 0.05) * sin(4.0 * w) * exp(-5.2 * t)
                + (bright ? 0.06 : 0.02) * sin(6.0 * w) * exp(-8.5 * t);
            // Soft hammer transient
            double strike = sin(2.0 * PI * f * 2.75 * t) * exp(-42.0 * t) * (bright ? 0.22 : 0.12);
            double sample = (s + strike) * env * 0.55;
            int idx = ((start + i) % n + n) % n;
            L[idx] += sample * gL;
            R[idx] += sample * gR;
        }
    }

    // Expressive warm bell-flute/horn lead note with gentle vibrato
    static void addLead(double[] L, double[] R, int rate, double startSec, double durSec,
                        int midiNote, double vel, double pan) {
        int n = L.length;
        int start = (int) round(startSec * rate);
        int len = (int) round((durSec + 0.45) * rate);
        double f = midi(midiNote);
        double gL = cos((pan + 1.0) * PI * 0.25) * vel;
        double gR = sin((pan + 1.0) * PI * 0.25) * vel;
        double phase = 0;
        for (int i = 0; i < len; i++) {
            double t = i / (double) rate;
            double env;
            if (t < 0.045) env = t / 0.045;
            else if (t < durSec) env = 1.0 - 0.22 * ((t - 0.045) / max(0.05, durSec));
            else env = 0.78 * exp(-(t - durSec) * 6.5);
            double vibDepth = min(1.0, max(0.0, (t - 0.16) / 0.35)) * 0.0042;
            double instF = f * (1.0 + vibDepth * sin(2.0 * PI * 5.2 * t));
            phase += 2.0 * PI * instF / rate;
            double s = 0.72 * sin(phase)
                + 0.24 * sin(2.0 * phase) * (0.65 + 0.35 * exp(-2.0 * t))
                + 0.11 * sin(3.0 * phase) * exp(-1.8 * t)
                + 0.05 * sin(4.0 * phase) * exp(-3.5 * t);
            // Bell shimmer at attack
            s += 0.16 * sin(3.01 * phase) * exp(-12.0 * t);
            double sample = s * env * 0.55;
            int idx = ((start + i) % n + n) % n;
            L[idx] += sample * gL;
            R[idx] += sample * gR;
        }
    }

    // Lush stereo detuned string ensemble chord with smooth crossfades
    static void addPadChord(double[] L, double[] R, int rate, double startSec, double durSec,
                            int[] notes, double vel) {
        int n = L.length;
        double fade = 0.42;
        int start = (int) round((startSec - fade * 0.35) * rate);
        int len = (int) round((durSec + fade) * rate);
        double[] detune = {-0.0032, 0.0, 0.0034};
        double[] panL = {0.82, 0.70, 0.32};
        double[] panR = {0.32, 0.70, 0.82};
        double scale = vel / max(1, notes.length);

        for (int ni = 0; ni < notes.length; ni++) {
            double baseF = midi(notes[ni]);
            for (int v = 0; v < 3; v++) {
                double f = baseF * (1.0 + detune[v]);
                double p0 = (ni * 1.37 + v * 2.13);
                double pL = panL[v] * scale;
                double pR = panR[v] * scale;
                for (int i = 0; i < len; i++) {
                    double t = i / (double) rate;
                    double inEnv = min(1.0, t / fade);
                    double outEnv = min(1.0, (durSec + fade - t) / (fade * 1.15));
                    double env = sin(inEnv * PI * 0.5) * sin(max(0.0, outEnv) * PI * 0.5);
                    // Gentle orchestral swell
                    double swell = 0.86 + 0.14 * sin(2.0 * PI * 0.35 * t + ni);
                    double w = 2.0 * PI * f * t + p0;
                    // Band-limited warm string harmonics (saw-like rolloff)
                    double s = sin(w)
                        + 0.48 * sin(2.0 * w)
                        + 0.27 * sin(3.0 * w)
                        + 0.15 * sin(4.0 * w)
                        + 0.08 * sin(5.0 * w)
                        + 0.04 * sin(6.0 * w);
                    double sample = s * env * swell * 0.34;
                    int idx = ((start + i) % n + n) % n;
                    L[idx] += sample * pL;
                    R[idx] += sample * pR;
                }
            }
        }
    }

    // Deep warm studio pulse bass note
    static void addBass(double[] L, double[] R, int rate, double startSec, double durSec,
                        int midiNote, double vel) {
        int n = L.length;
        int start = (int) round(startSec * rate);
        int len = (int) round(durSec * rate);
        double f = midi(midiNote);
        for (int i = 0; i < len; i++) {
            double t = i / (double) rate;
            double attack = min(1.0, t / 0.015);
            double release = min(1.0, (durSec - t) / 0.07);
            double env = attack * max(0.0, release) * (0.45 + 0.55 * exp(-2.2 * t));
            double w = 2.0 * PI * f * t;
            // Warm sub + gentle low-passed harmonic body
            double s = 0.78 * sin(w)
                + 0.28 * sin(2.0 * w) * (0.4 + 0.6 * exp(-3.5 * t))
                + 0.11 * sin(3.0 * w) * exp(-6.0 * t);
            double sample = s * env * vel;
            int idx = ((start + i) % n + n) % n;
            L[idx] += sample;
            R[idx] += sample;
        }
    }

    // Soft muffled studio timpani / kick heartbeat
    static void addTimpani(double[] L, double[] R, int rate, double startSec, int midiNote, double vel) {
        int n = L.length;
        int start = (int) round(startSec * rate);
        int len = (int) round(0.85 * rate);
        double f0 = midi(midiNote);
        double phase = 0;
        for (int i = 0; i < len; i++) {
            double t = i / (double) rate;
            double f = f0 * (1.0 + 0.55 * exp(-26.0 * t));
            phase += 2.0 * PI * f / rate;
            double env = min(1.0, t / 0.008) * exp(-4.8 * t);
            double s = (sin(phase) + 0.25 * sin(1.5 * phase) * exp(-10.0 * t)) * env * vel;
            int idx = ((start + i) % n + n) % n;
            L[idx] += s;
            R[idx] += s;
        }
    }

    // Subtle brushed studio shaker/tick pulse
    static void addShaker(double[] L, double[] R, int rate, double startSec, double vel, double pan, Random rng) {
        int n = L.length;
        int start = (int) round(startSec * rate);
        int len = (int) round(0.055 * rate);
        double gL = cos((pan + 1.0) * PI * 0.25) * vel;
        double gR = sin((pan + 1.0) * PI * 0.25) * vel;
        double prev = 0, hp = 0;
        for (int i = 0; i < len; i++) {
            double t = i / (double) rate;
            double noise = rng.nextDouble() * 2.0 - 1.0;
            // High-pass then smooth for airy brushed feel
            hp = 0.72 * (hp + noise - prev);
            prev = noise;
            double env = min(1.0, t / 0.006) * exp(-55.0 * t);
            double s = hp * env;
            int idx = ((start + i) % n + n) % n;
            L[idx] += s * gL;
            R[idx] += s * gR;
        }
    }

    // Airy reverse shimmer swell into major section transitions
    static void addSwell(double[] L, double[] R, int rate, double peakSec, double durSec, double vel, Random rng) {
        int n = L.length;
        int start = (int) round((peakSec - durSec) * rate);
        int len = (int) round((durSec + 0.4) * rate);
        double lpL = 0, lpR = 0;
        for (int i = 0; i < len; i++) {
            double t = i / (double) rate;
            double env = t < durSec ? pow(t / durSec, 2.6) : exp(-(t - durSec) * 9.0);
            double alpha = 0.04 + 0.28 * env;
            lpL += alpha * ((rng.nextDouble() * 2.0 - 1.0) - lpL);
            lpR += alpha * ((rng.nextDouble() * 2.0 - 1.0) - lpR);
            int idx = ((start + i) % n + n) % n;
            L[idx] += lpL * env * vel;
            R[idx] += lpR * env * vel;
        }
    }

    // True stereo cyclic algorithmic reverb + dotted-eighth ping-pong delay (zero loop seam!)
    static void applyStudioSpace(double[] L, double[] R, int rate, double beatSec) {
        int n = L.length;
        // 1) Subtle dotted-eighth stereo ping-pong echo on melodic shimmer
        int dL = (int) round(beatSec * 0.75 * rate);
        int dR = (int) round(beatSec * 1.50 * rate);
        double[] echoL = new double[n];
        double[] echoR = new double[n];
        for (int i = 0; i < n; i++) {
            echoL[i] = L[((i - dL) % n + n) % n] * 0.16 + R[((i - dR) % n + n) % n] * 0.08;
            echoR[i] = R[((i - dL) % n + n) % n] * 0.16 + L[((i - dR) % n + n) % n] * 0.08;
        }
        // Low-pass the echo slightly for warmth
        double eL = 0, eR = 0;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                eL += 0.26 * (echoL[i] - eL);
                eR += 0.26 * (echoR[i] - eR);
                if (pass == 1) {
                    L[i] += eL;
                    R[i] += eR;
                }
            }
        }

        // 2) Cyclic 4-comb stereo Freeverb-style studio hall reverb (2 passes so tail wraps cleanly!)
        int[] combL = {1116, 1188, 1277, 1356};
        int[] combR = {1139, 1211, 1300, 1379};
        double[] g = {0.79, 0.77, 0.76, 0.74};
        double damp = 0.32;
        double[] wetL = new double[n];
        double[] wetR = new double[n];

        for (int c = 0; c < 4; c++) {
            int lenL = (int) round(combL[c] * (rate / 44100.0));
            int lenR = (int) round(combR[c] * (rate / 44100.0));
            double[] bufL = new double[lenL];
            double[] bufR = new double[lenR];
            double fL = 0, fR = 0;
            int idxL = 0, idxR = 0;
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < n; i++) {
                    double inL = L[i] * 0.7 + R[i] * 0.3;
                    double inR = R[i] * 0.7 + L[i] * 0.3;
                    double outL = bufL[idxL];
                    double outR = bufR[idxR];
                    fL = outL * (1.0 - damp) + fL * damp;
                    fR = outR * (1.0 - damp) + fR * damp;
                    bufL[idxL] = inL + fL * g[c];
                    bufR[idxR] = inR + fR * g[c];
                    idxL = (idxL + 1) % lenL;
                    idxR = (idxR + 1) % lenR;
                    if (pass == 1) {
                        wetL[i] += outL * 0.25;
                        wetR[i] += outR * 0.25;
                    }
                }
            }
        }

        // Mix dry + studio hall wet + gentle warm saturation
        for (int i = 0; i < n; i++) {
            L[i] = softClip((L[i] * 0.78 + wetL[i] * 0.32) * 0.92);
            R[i] = softClip((R[i] * 0.78 + wetR[i] * 0.32) * 0.92);
        }
    }

    static void composeStudioMusic() throws Exception {
        // 16 bars at 100 BPM = 64 beats = 38.400 seconds seamless broadcast loop
        double bpm = 100.0;
        double beat = 60.0 / bpm; // 0.6s
        int totalBeats = 64;
        int n = (int) round(totalBeats * beat * MUSIC_RATE);
        double[] L = new double[n];
        double[] R = new double[n];
        Random rng = new Random(202607);

        // Harmonic progression in D minor / F major (2-beat slots = 32 half-bars)
        // Rich studio voicings (9ths, Maj7s, sus4s)
        int[][] chords = {
            // Bars 1-4: Dm9 -> BbMaj7 -> Gm9 -> A7sus4 -> A7
            {50, 53, 57, 60, 64}, {50, 53, 57, 60, 64},
            {46, 53, 57, 62},     {46, 53, 57, 62},
            {43, 50, 53, 57, 58}, {43, 50, 53, 57, 58},
            {45, 52, 55, 57, 62}, {45, 52, 55, 57, 61},
            // Bars 5-8: Dm9 -> Fmaj7/C -> Gm7 / C9 -> Fmaj7 / A7
            {50, 53, 57, 60, 64}, {50, 53, 57, 60, 64},
            {48, 52, 53, 57, 60}, {48, 52, 53, 57, 60},
            {43, 50, 53, 58},     {48, 52, 55, 58, 62},
            {41, 48, 52, 57, 60}, {45, 52, 55, 61},
            // Bars 9-12: BbMaj7 -> C6/9 -> Dm9 -> Fmaj7/A (Uplifting cinematic lift)
            {46, 53, 57, 60, 62}, {46, 53, 57, 60, 62},
            {48, 55, 57, 60, 62}, {48, 55, 57, 60, 62},
            {50, 57, 60, 64, 65}, {50, 57, 60, 64, 65},
            {45, 53, 57, 60, 64}, {45, 53, 57, 60, 64},
            // Bars 13-16: Gm9 -> Dm7/F -> Em7b5 / A7b9 -> Dm(add9)
            {43, 50, 53, 57, 58}, {43, 50, 53, 57, 58},
            {41, 50, 53, 57, 60}, {41, 50, 53, 57, 60},
            {40, 50, 55, 58},     {45, 52, 55, 58, 61},
            {50, 53, 57, 62, 64}, {50, 53, 57, 62, 64}
        };
        int[] bassRoots = {
            38, 38,  34, 34,  31, 31,  33, 33,
            38, 38,  36, 36,  31, 36,  29, 33,
            34, 34,  36, 36,  38, 38,  33, 33,
            31, 31,  29, 29,  28, 33,  38, 38
        };

        // 1. Lush Stereo String Ensemble Pads
        for (int slot = 0; slot < 32; slot++) {
            // Merge adjacent identical chords for extra-smooth legato sustain
            int span = 1;
            if (slot % 2 == 0 && java.util.Arrays.equals(chords[slot], chords[slot + 1])) {
                span = 2;
            } else if (slot % 2 == 1 && java.util.Arrays.equals(chords[slot], chords[slot - 1])) {
                continue;
            }
            double vel = (slot >= 16 && slot < 24) ? 0.34 : 0.27;
            addPadChord(L, R, MUSIC_RATE, slot * 2.0 * beat, span * 2.0 * beat, chords[slot], vel);
        }

        // 2. Deep Cinematic Pulse Bass + Heartbeat Timpani
        for (int slot = 0; slot < 32; slot++) {
            double t0 = slot * 2.0 * beat;
            int root = bassRoots[slot];
            int fifth = root + 7;
            // Game-show subtle rhythmic pulse: beat 1, & of 1, beat 2 (half-bar pattern)
            addBass(L, R, MUSIC_RATE, t0, 0.72 * beat, root, 0.38);
            addBass(L, R, MUSIC_RATE, t0 + 0.75 * beat, 0.55 * beat, root, 0.22);
            addBass(L, R, MUSIC_RATE, t0 + 1.50 * beat, 0.45 * beat, (slot % 4 == 3) ? fifth : root + 12, 0.16);
            // Warm studio timpani on bar downbeats (every 4 beats)
            if (slot % 2 == 0) {
                double tVel = (slot % 8 == 0) ? 0.30 : 0.18;
                addTimpani(L, R, MUSIC_RATE, t0, root + 12, tVel);
            }
        }

        // 3. Sparkling Stereo Harp / Felt Rhodes Arpeggio (flowing 8th notes with gentle dynamics)
        int[] arpOrder = {0, 2, 3, 1, 4, 2, 3, 1};
        for (int slot = 0; slot < 32; slot++) {
            int[] ch = chords[slot];
            double t0 = slot * 2.0 * beat;
            boolean brightSection = slot >= 8 && slot < 26;
            for (int step = 0; step < 4; step++) {
                int idx = arpOrder[(slot * 4 + step) % arpOrder.length] % ch.length;
                int note = ch[idx] + 12;
                double accent = (step == 0) ? 0.23 : (step == 2 ? 0.18 : 0.14);
                if (slot < 4) accent *= 0.85;
                double pan = ((step % 2 == 0) ? -0.45 : 0.45) * (0.7 + 0.3 * sin(slot * 0.7));
                addPluck(L, R, MUSIC_RATE, t0 + step * 0.5 * beat, 1.35 * beat, note, accent, pan, brightSection);
            }
            // Delicate high celesta sparkle on off-beats in Section B & C
            if (slot >= 8 && slot < 28 && slot % 2 == 1) {
                int highNote = ch[ch.length - 1] + 24;
                addPluck(L, R, MUSIC_RATE, t0 + 1.0 * beat, 1.8 * beat, highNote, 0.11, (slot % 4 == 1) ? 0.55 : -0.55, true);
            }
        }

        // 4. Expressive Studio Theme Melody (Bars 5-16: noble, warm, memorable)
        // Format: {startBeat, durationBeats, midiNote, velocity}
        double[][] melody = {
            // Section A gentle introductory motif (Bars 3-4)
            {8.0,  1.5, 69, 0.15}, {9.5,  0.5, 67, 0.13}, {10.0, 2.0, 65, 0.15},
            {12.0, 2.0, 64, 0.16}, {14.0, 1.5, 69, 0.15},
            // Section B (Bars 5-8): Noble rising theme
            {16.0, 1.5, 69, 0.24}, {17.5, 0.5, 67, 0.20}, {18.0, 1.0, 65, 0.22}, {19.0, 1.0, 64, 0.21},
            {20.0, 1.5, 65, 0.23}, {21.5, 0.5, 67, 0.21}, {22.0, 2.0, 69, 0.25},
            {24.0, 1.5, 70, 0.24}, {25.5, 0.5, 69, 0.21}, {26.0, 1.0, 67, 0.22}, {27.0, 1.0, 72, 0.25},
            {28.0, 2.0, 69, 0.24}, {30.0, 1.5, 67, 0.21}, {31.5, 0.5, 69, 0.20},
            // Section C (Bars 9-12): Emotional soaring chorus
            {32.0, 1.5, 74, 0.28}, {33.5, 0.5, 72, 0.24}, {34.0, 1.5, 69, 0.25}, {35.5, 0.5, 67, 0.22},
            {36.0, 1.5, 69, 0.26}, {37.5, 0.5, 72, 0.24}, {38.0, 2.0, 74, 0.28},
            {40.0, 1.5, 76, 0.29}, {41.5, 0.5, 74, 0.25}, {42.0, 1.0, 72, 0.26}, {43.0, 1.0, 74, 0.27},
            {44.0, 2.5, 72, 0.26}, {46.5, 1.5, 69, 0.22},
            // Section D (Bars 13-16): Graceful studio resolution
            {48.0, 1.5, 70, 0.24}, {49.5, 0.5, 69, 0.21}, {50.0, 1.5, 67, 0.22}, {51.5, 0.5, 65, 0.20},
            {52.0, 2.0, 69, 0.23}, {54.0, 1.5, 65, 0.20}, {55.5, 0.5, 64, 0.19},
            {56.0, 1.5, 67, 0.22}, {57.5, 0.5, 65, 0.19}, {58.0, 2.0, 64, 0.21},
            {60.0, 3.2, 62, 0.22}
        };
        for (double[] m : melody) {
            double pan = 0.16 * sin(m[0] * 0.25);
            addLead(L, R, MUSIC_RATE, m[0] * beat, m[1] * beat, (int) m[2], m[3], pan);
        }

        // 5. Subtle Studio Percussion Pulse & Phrase Swells
        for (int b = 0; b < totalBeats * 2; b++) {
            double t = b * 0.5 * beat;
            double v = (b % 4 == 2) ? 0.055 : (b % 2 == 1 ? 0.032 : 0.022);
            if (b < 16) v *= 0.65;
            double pan = (b % 2 == 0) ? -0.35 : 0.35;
            addShaker(L, R, MUSIC_RATE, t, v, pan, rng);
        }
        addSwell(L, R, MUSIC_RATE, 16.0 * beat, 2.2 * beat, 0.09, rng);
        addSwell(L, R, MUSIC_RATE, 32.0 * beat, 2.4 * beat, 0.12, rng);
        addSwell(L, R, MUSIC_RATE, 64.0 * beat, 2.2 * beat, 0.09, rng);

        // 6. Studio Hall Stereo Reverb & Subtle Ping-Pong Shimmer
        applyStudioSpace(L, R, MUSIC_RATE, beat);

        writeStereoWav("studio", MUSIC_RATE, L, R);
    }

    // Polished, warm UI & Game SFX (mono WAV for fast SoundPool playback)
    static double[] synthChime(double totalSec, double[][] notes) {
        int n = (int) round(totalSec * SFX_RATE);
        double[] out = new double[n];
        for (double[] note : notes) {
            double start = note[0], dur = note[1], f = midi(note[2]), vel = note[3];
            int s0 = (int) round(start * SFX_RATE);
            int len = (int) round(dur * SFX_RATE);
            for (int i = 0; i < len && s0 + i < n; i++) {
                double t = i / (double) SFX_RATE;
                double env = min(1.0, t / 0.005) * exp(-3.4 * t / max(0.08, dur)) * min(1.0, (dur - t) / 0.02);
                double w = 2.0 * PI * f * t;
                double s = sin(w) + 0.34 * sin(2.0 * w) * exp(-2.5 * t) + 0.14 * sin(3.0 * w) * exp(-5.0 * t);
                out[s0 + i] += s * env * vel;
            }
        }
        // Subtle short room tail
        int d1 = (int) (0.045 * SFX_RATE), d2 = (int) (0.085 * SFX_RATE);
        for (int i = d2; i < n; i++) {
            out[i] += out[i - d1] * 0.22 + out[i - d2] * 0.12;
        }
        for (int i = 0; i < n; i++) out[i] = softClip(out[i]);
        return out;
    }

    static void composeSfx() throws Exception {
        // Crisp studio button click
        writeMonoWav("click", SFX_RATE, synthChime(0.08, new double[][]{
            {0.0, 0.06, 74, 0.7}, {0.01, 0.05, 86, 0.35}
        }));
        // Countdown tick (taut studio woodblock/bell tick)
        writeMonoWav("tick", SFX_RATE, synthChime(0.09, new double[][]{
            {0.0, 0.07, 81, 0.75}, {0.0, 0.03, 93, 0.3}
        }));
        // Round start fanfare (D minor -> F -> A -> D sparkle)
        writeMonoWav("start", SFX_RATE, synthChime(0.85, new double[][]{
            {0.00, 0.35, 62, 0.55}, {0.11, 0.35, 65, 0.60},
            {0.22, 0.40, 69, 0.68}, {0.33, 0.50, 74, 0.78},
            {0.33, 0.50, 62, 0.35}
        }));
        // Lifeline help shimmer
        writeMonoWav("help", SFX_RATE, synthChime(0.52, new double[][]{
            {0.00, 0.22, 74, 0.55}, {0.08, 0.25, 79, 0.62}, {0.16, 0.34, 86, 0.70}
        }));
        // Right chime (backup)
        writeMonoWav("right", SFX_RATE, synthChime(0.75, new double[][]{
            {0.00, 0.30, 69, 0.55}, {0.10, 0.32, 74, 0.62}, {0.20, 0.45, 81, 0.75}
        }));
        // Timeout / wrong dramatic low chord
        writeMonoWav("wrong", SFX_RATE, synthChime(0.95, new double[][]{
            {0.00, 0.40, 50, 0.65}, {0.18, 0.45, 47, 0.65}, {0.36, 0.55, 41, 0.75}, {0.36, 0.55, 48, 0.40}
        }));
        // Grand victory fanfare
        writeMonoWav("win", SFX_RATE, synthChime(2.1, new double[][]{
            {0.00, 0.32, 62, 0.55}, {0.12, 0.32, 66, 0.58}, {0.24, 0.35, 69, 0.62},
            {0.36, 0.40, 74, 0.72}, {0.52, 0.35, 78, 0.72}, {0.66, 0.45, 81, 0.76},
            {0.82, 1.20, 86, 0.85}, {0.82, 1.20, 74, 0.55}, {0.82, 1.20, 78, 0.45}, {0.82, 1.20, 81, 0.45}
        }));
        // Achievement unlocked sparkling chime
        writeMonoWav("unlock", SFX_RATE, synthChime(0.90, new double[][]{
            {0.00, 0.28, 72, 0.55}, {0.09, 0.30, 76, 0.60},
            {0.18, 0.35, 79, 0.65}, {0.28, 0.58, 84, 0.78}, {0.28, 0.58, 72, 0.35}
        }));
        // New question studio reveal (cinematic low hit + airy swoosh + warm Dm9 sparkle)
        writeMonoWav("q_new", SFX_RATE, synthQuestionReveal(false));
        // High-stakes milestone question reveal (Q5, Q10, Q15: deeper timpani + resonant chord)
        writeMonoWav("q_epic", SFX_RATE, synthQuestionReveal(true));
        // Cascading answer choice chime (silky glass marimba + soft micro-whoosh in D5)
        writeMonoWav("opt", SFX_RATE, synthChoicePop());
        // Sad, classy TV-studio end-of-round transition cadence in D minor
        writeMonoWav("loss", SFX_RATE, synthSadLoss());
    }

    static double[] synthSadLoss() {
        double dur = 2.05;
        int n = (int) round(dur * SFX_RATE);
        double[] out = new double[n];

        // 1. Sombre warm low cello/string pad: BbMaj7/G -> Asus4 -> Dm (deep, gentle, sympathetic)
        int[][] padChords = {
            {43, 50, 53, 58}, // Gm7
            {45, 52, 55, 57}, // A7sus4
            {38, 45, 50, 53}  // Dm
        };
        double[] chordStart = {0.00, 0.48, 0.96};
        double[] chordDur   = {0.58, 0.58, 1.05};
        for (int c = 0; c < padChords.length; c++) {
            int s0 = (int) round(chordStart[c] * SFX_RATE);
            int len = (int) round(chordDur[c] * SFX_RATE);
            double scale = 0.24 / padChords[c].length;
            for (int note : padChords[c]) {
                double f = midi(note);
                for (int i = 0; i < len && s0 + i < n; i++) {
                    double t = i / (double) SFX_RATE;
                    double env = min(1.0, t / 0.14) * min(1.0, (chordDur[c] - t) / 0.34);
                    double w = 2.0 * PI * f * t;
                    double s = sin(w) + 0.42 * sin(2.0 * w) + 0.18 * sin(3.0 * w) + 0.08 * sin(4.0 * w);
                    out[s0 + i] += s * env * scale;
                }
            }
        }

        // 2. Soft low studio dim-lights timpani pulse at transition start
        double pTim = 0;
        double fTim = midi(38); // D2
        for (int i = 0; i < (int) (0.75 * SFX_RATE) && i < n; i++) {
            double t = i / (double) SFX_RATE;
            double f = fTim * (1.0 + 0.35 * exp(-18.0 * t));
            pTim += 2.0 * PI * f / SFX_RATE;
            double env = min(1.0, t / 0.02) * exp(-4.5 * t);
            out[i] += sin(pTim) * env * 0.42;
        }

        // 3. Expressive melancholic descending melody (A4 -> G4 -> F4 -> E4 -> D4 with gentle vibrato & sigh)
        double[][] notes = {
            {0.04, 0.34, 69, 0.46}, // A4
            {0.34, 0.34, 67, 0.48}, // G4
            {0.64, 0.36, 65, 0.50}, // F4
            {0.96, 0.34, 64, 0.46}, // E4
            {1.24, 0.78, 62, 0.52}  // D4 (warm sorrowful resolution)
        };
        for (int k = 0; k < notes.length; k++) {
            double start = notes[k][0], nd = notes[k][1], f0 = midi(notes[k][2]), vel = notes[k][3];
            int s0 = (int) round(start * SFX_RATE);
            int len = (int) round(nd * SFX_RATE);
            double ph = 0;
            boolean isLast = (k == notes.length - 1);
            for (int i = 0; i < len && s0 + i < n; i++) {
                double t = i / (double) SFX_RATE;
                double vib = min(1.0, max(0.0, (t - 0.08) / 0.22)) * 0.0045 * sin(2.0 * PI * 4.8 * t);
                // Very subtle downward sigh on final resolving note
                double sigh = isLast ? (-0.008 * min(1.0, t / nd)) : 0.0;
                ph += 2.0 * PI * f0 * (1.0 + vib + sigh) / SFX_RATE;
                double attack = min(1.0, t / 0.028);
                double decay = exp(-(isLast ? 2.4 : 3.2) * t);
                double rel = min(1.0, (nd - t) / 0.08);
                double env = attack * decay * max(0.0, rel);
                // Warm felt piano / muted French horn tone
                double tone = 0.74 * sin(ph) + 0.24 * sin(2.0 * ph) * exp(-1.6 * t) + 0.09 * sin(3.0 * ph) * exp(-3.5 * t);
                out[s0 + i] += tone * env * vel;
            }
        }

        // 4. Warm studio hall reverb tail
        int[] delays = {1120, 1790, 2650, 3490};
        double[] gains = {0.24, 0.19, 0.15, 0.11};
        double[] wet = new double[n];
        for (int d = 0; d < delays.length; d++) {
            int dl = delays[d];
            double lp = 0;
            for (int i = dl; i < n; i++) {
                lp += 0.28 * (out[i - dl] - lp);
                wet[i] += lp * gains[d];
            }
        }
        for (int i = 0; i < n; i++) {
            double fadeOut = min(1.0, (n - 1 - i) / (0.12 * SFX_RATE));
            out[i] = softClip((out[i] * 0.80 + wet[i] * 0.45) * fadeOut);
        }
        return out;
    }

    static double[] synthQuestionReveal(boolean epic) {
        double dur = epic ? 0.92 : 0.62;
        int n = (int) round(dur * SFX_RATE);
        double[] out = new double[n];
        Random rng = new Random(epic ? 9091 : 4041);

        // 1. Soft rising studio air swoosh leading into the impact
        double lp = 0;
        double peakT = epic ? 0.14 : 0.09;
        for (int i = 0; i < n; i++) {
            double t = i / (double) SFX_RATE;
            double env = (t < peakT) ? pow(t / peakT, 2.0) : exp(-(t - peakT) * (epic ? 6.5 : 9.5));
            double alpha = 0.06 + 0.28 * env;
            lp += alpha * ((rng.nextDouble() * 2.0 - 1.0) - lp);
            out[i] += lp * env * (epic ? 0.34 : 0.26);
        }

        // 2. Deep cinematic studio sub-timpani hit at peakT (D2 = 73.4 Hz)
        double phase = 0;
        double baseF = epic ? midi(38) : midi(45); // D2 for epic, A2 for standard
        int hitStart = (int) round(peakT * 0.6 * SFX_RATE);
        for (int i = hitStart; i < n; i++) {
            double t = (i - hitStart) / (double) SFX_RATE;
            double f = baseF * (1.0 + 0.75 * exp(-30.0 * t));
            phase += 2.0 * PI * f / SFX_RATE;
            double env = min(1.0, t / 0.008) * exp(-(epic ? 4.2 : 6.2) * t);
            out[i] += (sin(phase) + 0.25 * sin(2.0 * phase) * exp(-12.0 * t)) * env * (epic ? 0.78 : 0.58);
        }

        // 3. Shimmering studio bell chord in D minor (harmonizes with studio.wav!)
        double[][] chord = epic
            ? new double[][]{
                {0.08, 0.75, 62, 0.42}, {0.11, 0.72, 69, 0.45},
                {0.15, 0.70, 74, 0.50}, {0.19, 0.68, 77, 0.42}, {0.23, 0.64, 81, 0.38}
            }
            : new double[][]{
                {0.06, 0.46, 62, 0.36}, {0.09, 0.44, 69, 0.40}, {0.12, 0.42, 76, 0.34}
            };
        double[] chime = synthChime(dur, chord);
        for (int i = 0; i < n; i++) {
            out[i] = softClip(out[i] + chime[i] * 0.62);
        }
        return out;
    }

    static double[] synthChoicePop() {
        double dur = 0.20;
        int n = (int) round(dur * SFX_RATE);
        double[] out = new double[n];
        Random rng = new Random(7712);
        double f = midi(74); // D5 — pitched dynamically to D5, F5, G5, A5 in-game!
        double lp = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) SFX_RATE;
            // Silky micro air-glide transient
            lp += 0.30 * ((rng.nextDouble() * 2.0 - 1.0) - lp);
            double air = lp * min(1.0, t / 0.008) * exp(-42.0 * t) * 0.16;
            // Warm glassy marimba / celesta pluck with tiny upward pitch settle
            double fInst = f * (1.0 - 0.018 * exp(-65.0 * t));
            double w = 2.0 * PI * fInst * t;
            double env = min(1.0, t / 0.005) * exp(-16.5 * t) * min(1.0, (dur - t) / 0.02);
            double tone = (sin(w) + 0.32 * sin(2.0 * w) * exp(-18.0 * t) + 0.12 * sin(3.0 * w) * exp(-34.0 * t)) * env;
            out[i] = softClip(tone * 0.88 + air);
        }
        return out;
    }

    public static void main(String[] args) throws Exception {
        composeStudioMusic();
        composeSfx();
        System.out.println("Composed studio.wav and SFX successfully.");
    }
}
