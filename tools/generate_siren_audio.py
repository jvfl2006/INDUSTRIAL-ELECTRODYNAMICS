"""Original procedural industrial & nuclear alarm audio (20 distinct sounds)."""
import array
import math
import pathlib
import random
import subprocess
import sys
import tempfile
import wave

out = pathlib.Path(sys.argv[1]) / "assets/industrialelectrodynamics/sounds"
out.mkdir(parents=True, exist_ok=True)
RATE = 44100


def env_pulse(t, period, duty, attack=0.012, release=0.025):
    p = (t % period) / period
    dur = duty
    if p >= dur:
        return 0.0
    local_t = p * period
    end_t = dur * period
    a = min(1.0, local_t / attack) if attack > 0 else 1.0
    r = min(1.0, (end_t - local_t) / release) if release > 0 else 1.0
    return a * r


def write_ogg(name, duration, sample_fn):
    n = int(RATE * duration)
    samples = array.array("h")
    phase = 0.0
    for i in range(n):
        t = i / RATE
        v, phase = sample_fn(t, phase)
        fade = min(1.0, i / 440.0, (n - 1 - i) / 440.0)
        val = max(-1.0, min(1.0, v * fade))
        samples.append(int(val * 32767))
    if sys.byteorder != "little":
        samples.byteswap()
    with tempfile.TemporaryDirectory() as d:
        wav = pathlib.Path(d) / "sample.wav"
        with wave.open(str(wav), "wb") as f:
            f.setnchannels(1)
            f.setsampwidth(2)
            f.setframerate(RATE)
            f.writeframes(samples.tobytes())
        subprocess.run(
            ["ffmpeg", "-v", "error", "-y", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "4", str(out / f"{name}.ogg")],
            check=True,
        )


def nuclear_whoop(t, ph):
    cycle = t % 1.0
    freq = 360.0 + 620.0 * (cycle ** 1.4)
    ph += 2.0 * math.pi * freq / RATE
    v = 0.45 * math.sin(ph) + 0.18 * math.sin(2 * ph) + 0.08 * math.sin(3 * ph)
    return v * env_pulse(t, 1.0, 0.88, 0.02, 0.06), ph


def air_raid(t, ph):
    freq = 540.0 + 240.0 * math.sin(2.0 * math.pi * t / 2.5 - math.pi / 2)
    ph += 2.0 * math.pi * freq / RATE
    v = 0.48 * math.sin(ph) + 0.16 * math.sin(2 * ph) + 0.08 * math.sin(3 * ph)
    return v, ph


def klaxon_horn(t, ph):
    e = env_pulse(t, 0.65, 0.62, 0.015, 0.04)
    v = (0.28 * math.sin(2 * math.pi * 220 * t)
         + 0.24 * math.sin(2 * math.pi * 277.18 * t)
         + 0.15 * math.sin(2 * math.pi * 440 * t)
         + 0.09 * math.sin(2 * math.pi * 660 * t))
    return v * e, ph


def scram_bell(t, ph):
    local = t % 0.125
    decay = math.exp(-local * 18.0)
    v = 0.35 * (math.sin(2 * math.pi * 1380 * t) + 0.6 * math.sin(2 * math.pi * 2190 * t) + 0.3 * math.sin(2 * math.pi * 3140 * t))
    return v * decay, ph


def warn_beep(t, ph):
    e = env_pulse(t, 0.5, 0.32, 0.008, 0.02)
    v = 0.42 * math.sin(2 * math.pi * 880 * t) + 0.10 * math.sin(2 * math.pi * 1760 * t)
    return v * e, ph


rng_geiger = random.Random(9001)
geiger_times = sorted(rng_geiger.uniform(0.02, 1.95) for _ in range(34))


def geiger_burst(t, ph):
    v = 0.0
    for gt in geiger_times:
        dt = t - gt
        if 0.0 <= dt < 0.015:
            v += 0.65 * math.exp(-dt * 320.0) * math.sin(2 * math.pi * 2600 * dt)
    return max(-0.8, min(0.8, v)), ph


def steam_whistle(t, ph):
    noise = rng_geiger.uniform(-0.08, 0.08)
    e = env_pulse(t, 2.0, 0.85, 0.04, 0.08)
    v = 0.32 * math.sin(2 * math.pi * 1174.66 * t) + 0.16 * math.sin(2 * math.pi * 1760 * t) + noise
    return v * e, ph


def chime_info(t, ph):
    if t < 0.35:
        d = math.exp(-t * 5.0)
        return (0.40 * math.sin(2 * math.pi * 523.25 * t) + 0.12 * math.sin(2 * math.pi * 1046.5 * t)) * d, ph
    dt = t - 0.35
    d = math.exp(-dt * 3.5)
    return (0.40 * math.sin(2 * math.pi * 659.25 * dt) + 0.12 * math.sin(2 * math.pi * 1318.5 * dt)) * d, ph


def containment_breach(t, ph):
    freq = 920.0 if (int(t * 4.0) % 2 == 0) else 640.0
    ph += 2.0 * math.pi * freq / RATE
    return (0.42 * math.sin(ph) + 0.15 * math.sin(2 * ph)), ph


def reactor_trip(t, ph):
    e = env_pulse(t, 0.5, 0.72, 0.015, 0.04)
    v = 0.35 * math.sin(2 * math.pi * 185 * t) + 0.22 * math.sin(2 * math.pi * 370 * t) + 0.12 * math.sin(2 * math.pi * 555 * t)
    return v * e, ph


def coolant_low(t, ph):
    e = env_pulse(t, 1.0, 0.55, 0.03, 0.08)
    v = 0.38 * math.sin(2 * math.pi * 415 * t) + 0.18 * math.sin(2 * math.pi * 622 * t)
    return v * e, ph


def overtemp_pulse(t, ph):
    step = int(t / 0.333) % 3
    freq = [740.0, 880.0, 1046.5][step]
    e = env_pulse(t, 0.333, 0.65, 0.01, 0.025)
    return (0.40 * math.sin(2 * math.pi * freq * t) + 0.12 * math.sin(4 * math.pi * freq * t)) * e, ph


def grid_fault(t, ph):
    hum = 0.18 * math.sin(2 * math.pi * 120 * t) + 0.10 * math.sin(2 * math.pi * 240 * t)
    beep = 0.36 * math.sin(2 * math.pi * 1320 * t) * env_pulse(t, 0.5, 0.25, 0.008, 0.02)
    return hum + beep, ph


def overspeed(t, ph):
    freq = 500.0 + 550.0 * (t / 2.0) + 35.0 * math.sin(2 * math.pi * 9 * t)
    ph += 2.0 * math.pi * freq / RATE
    return (0.42 * math.sin(ph) + 0.14 * math.sin(2 * ph)), ph


def evacuate(t, ph):
    e = env_pulse(t, 0.66, 0.52, 0.015, 0.04)
    v = 0.30 * math.sin(2 * math.pi * 320 * t) + 0.22 * math.sin(2 * math.pi * 480 * t) + 0.12 * math.sin(2 * math.pi * 640 * t)
    return v * e, ph


def all_clear(t, ph):
    notes = [(0.0, 523.25), (0.28, 659.25), (0.56, 783.99)]
    v = 0.0
    for start, f in notes:
        if t >= start:
            dt = t - start
            v += 0.34 * math.sin(2 * math.pi * f * dt) * math.exp(-dt * 4.0)
    return v, ph


def buzzer_relay(t, ph):
    e = env_pulse(t, 0.5, 0.70, 0.008, 0.02)
    v = 0.0
    for k in (1, 3, 5, 7):
        v += (0.32 / k) * math.sin(2 * math.pi * 120 * k * t)
    return v * e, ph


def sonar_ping(t, ph):
    dt = t % 1.5
    d = math.exp(-dt * 4.2)
    return (0.46 * math.sin(2 * math.pi * 1318.5 * dt) + 0.10 * math.sin(2 * math.pi * 2637 * dt)) * d, ph


def arc_alarm(t, ph):
    cycle = t % 0.4
    freq = 2200.0 - 1300.0 * (cycle / 0.4)
    ph += 2.0 * math.pi * freq / RATE
    return 0.40 * math.sin(ph) * env_pulse(t, 0.4, 0.75, 0.006, 0.02), ph


def master_caution(t, ph):
    v = 0.0
    for start in (0.0, 0.22):
        if t >= start:
            dt = t - start
            d = math.exp(-dt * 6.0)
            v += (0.34 * math.sin(2 * math.pi * 783.99 * dt) + 0.18 * math.sin(2 * math.pi * 1174.66 * dt)) * d
    return v, ph


SIRENS = [
    ("siren_nuclear_whoop", 2.0, nuclear_whoop),
    ("siren_air_raid", 2.5, air_raid),
    ("siren_klaxon_horn", 2.0, klaxon_horn),
    ("siren_scram_bell", 1.5, scram_bell),
    ("siren_warn_beep", 1.5, warn_beep),
    ("siren_geiger_burst", 2.0, geiger_burst),
    ("siren_steam_whistle", 2.0, steam_whistle),
    ("siren_chime_info", 1.5, chime_info),
    ("siren_containment_breach", 2.0, containment_breach),
    ("siren_reactor_trip", 2.0, reactor_trip),
    ("siren_coolant_low", 2.0, coolant_low),
    ("siren_overtemp_pulse", 2.0, overtemp_pulse),
    ("siren_grid_fault", 2.0, grid_fault),
    ("siren_overspeed", 2.0, overspeed),
    ("siren_evacuate", 2.0, evacuate),
    ("siren_all_clear", 1.8, all_clear),
    ("siren_buzzer_relay", 1.5, buzzer_relay),
    ("siren_sonar_ping", 1.5, sonar_ping),
    ("siren_arc_alarm", 1.6, arc_alarm),
    ("siren_master_caution", 1.4, master_caution),
]

for name, dur, fn in SIRENS:
    write_ogg(name, dur, fn)

print(f"Industrial siren sound layers: {len(SIRENS)}")
