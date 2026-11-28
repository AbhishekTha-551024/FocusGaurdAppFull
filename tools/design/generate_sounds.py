"""Generate subtle, original FocusGuard tactile UI sounds in app/src/main/res/raw/."""
from pathlib import Path
import wave
import numpy as np

SR = 44100


def write_wav(path: Path, samples: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    peak = np.max(np.abs(samples))
    if peak > 0.98:
        samples = samples * (0.98 / peak)
    pcm = (np.clip(samples, -1.0, 1.0) * 32767.0).astype(np.int16)
    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def fade_edges(buf: np.ndarray, fade_in_ms: float = 1.2, fade_out_ms: float = 4.0) -> np.ndarray:
    n_in = min(len(buf), int(SR * fade_in_ms / 1000.0))
    n_out = min(len(buf), int(SR * fade_out_ms / 1000.0))
    if n_in > 0:
        buf[:n_in] *= np.linspace(0.0, 1.0, n_in)
    if n_out > 0:
        buf[-n_out:] *= np.linspace(1.0, 0.0, n_out)
    return buf


def make_tick_minor(out_dir: Path) -> None:
    dur = 0.018
    t = np.linspace(0.0, dur, int(SR * dur), endpoint=False)
    freq = 2400.0 * np.exp(-t * 90.0) + 750.0
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    env = np.exp(-t / 0.0045)
    sig = 0.28 * np.sin(phase) * env
    write_wav(out_dir / "fg_tick_minor.wav", fade_edges(sig, 0.8, 3.0))


def make_tick_major(out_dir: Path) -> None:
    dur = 0.028
    t = np.linspace(0.0, dur, int(SR * dur), endpoint=False)
    env = np.exp(-t / 0.0075)
    sig = (0.34 * np.sin(2 * np.pi * 1650.0 * t) + 0.16 * np.sin(2 * np.pi * 3300.0 * t)) * env
    write_wav(out_dir / "fg_tick_major.wav", fade_edges(sig, 1.0, 4.0))


def make_preset_snap(out_dir: Path) -> None:
    dur = 0.055
    t = np.linspace(0.0, dur, int(SR * dur), endpoint=False)
    env = np.exp(-t / 0.018)
    sig = (0.28 * np.sin(2 * np.pi * 880.0 * t) + 0.14 * np.sin(2 * np.pi * 1320.0 * t)) * env
    write_wav(out_dir / "fg_preset_snap.wav", fade_edges(sig, 1.5, 8.0))


def make_boundary_bump(out_dir: Path) -> None:
    dur = 0.036
    t = np.linspace(0.0, dur, int(SR * dur), endpoint=False)
    freq = 210.0 * np.exp(-t * 45.0) + 95.0
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    env = np.exp(-t / 0.012)
    sig = 0.36 * np.sin(phase) * env
    write_wav(out_dir / "fg_boundary_bump.wav", fade_edges(sig, 1.2, 6.0))


def make_lock_confirm(out_dir: Path) -> None:
    dur = 0.15
    t = np.linspace(0.0, dur, int(SR * dur), endpoint=False)
    half = len(t) // 3
    sig = np.zeros_like(t)
    sig += 0.26 * np.sin(2 * np.pi * 523.25 * t) * np.exp(-t / 0.05)
    t2 = np.maximum(0.0, t - t[half])
    mask2 = t >= t[half]
    sig[mask2] += 0.30 * np.sin(2 * np.pi * 783.99 * t2[mask2]) * np.exp(-t2[mask2] / 0.065)
    write_wav(out_dir / "fg_lock_confirm.wav", fade_edges(sig, 2.0, 15.0))


def main() -> None:
    repo_root = Path(__file__).resolve().parents[2]
    raw_dir = repo_root / "app" / "src" / "main" / "res" / "raw"
    make_tick_minor(raw_dir)
    make_tick_major(raw_dir)
    make_preset_snap(raw_dir)
    make_boundary_bump(raw_dir)
    make_lock_confirm(raw_dir)
    for f in sorted(raw_dir.glob("fg_*.wav")):
        print(f"Generated {f.name}: {f.stat().st_size} bytes")


if __name__ == "__main__":
    main()
