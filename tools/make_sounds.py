"""Renders the alert sounds into android/app/src/main/res/raw (44.1 kHz stereo WAV). Needs numpy. Usage: python tools/make_sounds.py [demo.wav]
Every sound is modelled as a struck object: partials that each fade at their own speed, a soft mallet, a small stereo room."""
import sys, wave, pathlib, numpy as np
SR = 44100; rng = np.random.default_rng(4)
OUT = pathlib.Path(__file__).resolve().parent.parent / 'android/app/src/main/res/raw'
note = lambda n: 440 * 2 ** ((n - 69) / 12)
#        partials: ratio, level, seconds to fade by 60 dB. sub: weight an octave (or two) below, felt more than heard. mallet: the touch of the strike.
SILK = dict(p=[(1, 1, 2.0), (2, .30, 1.2), (3, .07, .6), (4.02, .05, .35)], attack=.014, mallet=.015, sub=(.5, .45, 1.2))                      # a felt-covered gong
SPORT = dict(p=[(1, 1, 1.1), (2, .55, .8), (2.99, .30, .5), (4.1, .16, .3), (5.4, .10, .2), (8.2, .04, .1)], attack=.003, mallet=.10, sub=(.5, .55, .5))   # crisp, tight, modern
BRASS = dict(p=[(1, 1, 2.4), (1.19, .28, 1.5), (1.5, .22, 1.2), (2, .62, 1.6), (2.52, .16, .8), (3.01, .20, .7), (4.17, .10, .4), (6.3, .04, .15)], attack=.002, mallet=.22, sub=(.5, .60, 2.0))   # a mantel clock: bell partials, wooden hammer
ROYAL = dict(p=[(n * (1 + .00012 * n * n), .95 / n ** 1.15 * (1.15 if n % 2 else .8), 2.4 / n ** .75) for n in range(1, 11)], attack=.0025, mallet=.05, sub=(.5, .25, 1.4))   # harp strings

def strike(buf, at, midi, vel, v, pan=0.):
    f = note(midi); n = len(buf) - int(at * SR); t = np.arange(n) / SR; i = int(at * SR)
    for ch, side in ((0, -1), (1, 1)):
        x = sum(a * vel ** (1 + .35 * k) * np.sin(2 * np.pi * f * r * (1 + side * .0009 * (k + 1)) * t + side * .3 * k) * np.exp(-6.91 * t / d) for k, (r, a, d) in enumerate(v['p']))
        m = rng.normal(size=n) * np.exp(-t / .004); m = np.convolve(m, np.hanning(24) / 12, 'same')
        r, a, d = v["sub"]; x += a * np.sin(2 * np.pi * f * r * t) * np.exp(-6.91 * t / d)
        buf[i:, ch] += (x + m * v['mallet'] * 3) * vel * np.minimum(1, t / v['attack']) * (1 - side * pan * -.35)

def room(x, wet, size=1.5):
    n = int(size * SR); t = np.arange(n) / SR; out = x.copy()
    for ch in (0, 1):
        ir = rng.normal(size=n) * np.exp(-6.91 * t / size) * np.minimum(1, t / .012)
        F = np.fft.rfft(ir); f = np.fft.rfftfreq(n, 1 / SR); ir = np.fft.irfft(F / (1 + (f / 4200) ** 2) * (f / (f + 260)), n); ir /= np.sqrt((ir ** 2).sum())
        m = len(x) + n; out[:, ch] += wet * np.fft.irfft(np.fft.rfft(x[:, ch], m) * np.fft.rfft(ir, m), m)[:len(x)]
    return out

def loud(x):
    """Loudest 150 ms, A-weighted: what the ear compares between two sounds."""
    f = np.fft.rfftfreq(len(x), 1 / SR); f2 = f ** 2
    a = 12194 ** 2 * f2 ** 2 / ((f2 + 20.6 ** 2) * np.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2)) * (f2 + 12194 ** 2)) * 1.259
    y = np.fft.irfft(np.fft.rfft(x.mean(1)) * a, len(x)); w = int(.15 * SR); c = np.cumsum(np.r_[0, y ** 2]); return np.sqrt((c[w:] - c[:-w]).max() / w)

def render(v, notes, dur, wet, level):
    x = np.zeros((int(dur * SR), 2))
    for at, midi, vel, pan in notes: strike(x, at, midi, vel, v, pan)
    x = room(x, wet); n = len(x); fade = np.minimum(1, (n - np.arange(n)) / (.25 * SR)) ** 2; x *= fade[:, None]
    x *= level / loud(x); return np.tanh(x * 1.0) if np.abs(x).max() > .95 else x        # the rare peak is rounded, never clipped

L = .17
# camera: calm and open, it only asks you to look up. over: the same voice, insistent: repeated and falling. notice: a chord that blooms.
# Open fourths and fifths throughout: they sound grand and never sad, and stay clear over road noise.
def roll(notes, start=0., step=.085, vel=.8): return [(start + i * step, n, vel + .03 * i, -.6 + 1.2 * i / max(1, len(notes) - 1)) for i, n in enumerate(notes)]
SOUNDS = {
    'silk_camera': (SILK, [(0, 69, .9, -.4), (.24, 74, 1, .4)], 2.1, .34, L), 'silk_over': (SILK, [(0, 81, 1, -.4), (.16, 76, .95, .4), (.46, 81, 1, -.4), (.62, 76, .95, .4)], 1.9, .22, L * 1.25),
    'silk_notice': (SILK, roll([62, 69, 74, 78], step=.12, vel=.7), 2.4, .5, L * .85),
    'sport_camera': (SPORT, [(0, 74, 1, -.5), (.035, 81, .95, .5), (.0, 62, .5, 0.)], 1.5, .24, L * 1.1), 'sport_over': (SPORT, [(b + o, n, 1, q) for b in (0, .19, .38) for o, n, q in ((0, 81, -.5), (.012, 86, .5))], 1.4, .14, L * 1.4),
    'sport_notice': (SPORT, [(0, 69, .8, -.5), (.12, 74, .9, .5)], 1.6, .34, L * .85),
    'brass_camera': (BRASS, [(0, 69, .95, -.3), (.34, 74, 1, .3)], 2.3, .3, L), 'brass_over': (BRASS, [(0, 81, 1, -.3), (.2, 81, .95, .3), (.4, 76, 1, 0.)], 1.9, .2, L * 1.25),
    'brass_notice': (BRASS, [(0, 62, .9, 0.)], 2.4, .42, L * .85),
    'royal_camera': (ROYAL, roll([62, 69, 74, 81], step=.075), 2.3, .42, L), 'royal_over': (ROYAL, roll([74, 81, 86], step=.03, vel=.95) + roll([74, 81, 86], .26, .03, .95) + roll([69, 76, 81], .56, .03, 1.), 2.0, .24, L * 1.25),
    'royal_notice': (ROYAL, roll([50, 57, 62, 66, 69, 74, 78], step=.09, vel=.65), 2.6, .55, L * .9),
}
def save(path, x):
    with wave.open(str(path), 'wb') as w: w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.clip(x, -1, 1) * 32767).astype('<i2').tobytes())
if __name__ == '__main__':
    OUT.mkdir(parents=True, exist_ok=True); demo = []
    for name, a in SOUNDS.items():
        x = render(*a); save(OUT / f'{name}.wav', x); demo += [x, np.zeros((int(SR * (.9 if name.endswith('notice') else .35)), 2))]
        print(f'{name:15} {len(x) / SR:.1f}s peak {np.abs(x).max():.2f} loud {loud(x):.3f} start {np.abs(x[0]).max():.3f} end {np.abs(x[-1]).max():.4f}')
    if len(sys.argv) > 1: save(sys.argv[1], np.concatenate(demo))
