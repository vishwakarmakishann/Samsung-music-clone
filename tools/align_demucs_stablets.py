#!/usr/bin/env python3
"""
Studio-grade word-level lyric aligner: Demucs (htdemucs) vocal isolation -> stable-ts alignment.
Exports Enhanced LRC (`[mm:ss.xx] <mm:ss.xx>Word <mm:ss.xx>next ... <mm:ss.xx>`) compatible with
smusic's LyricsLoader without modifying original `.lrc` or `.mp3` files.

Usage:
    python tools/align_demucs_stablets.py \
        --audio "scratch/word_sync_test/in/10,000 Hours (with Justin Bieber).mp3" \
        --lrc "scratch/word_sync_test/in/10,000 Hours (with Justin Bieber).lrc" \
        --output-dir "scratch/word_sync_test/out_stablets" \
        --model small
"""

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys
import time
from dataclasses import dataclass
from pathlib import Path
from typing import List, Optional, Tuple

TIMESTAMP_RE = re.compile(r"\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]")
WORD_TAG_RE = re.compile(r"<\d{1,2}:\d{2}(?:[.:]\d{1,3})?>")
META_RE = re.compile(r"^\[([a-zA-Z]{2,}):(.*)]$")
MUSIC_ONLY_RE = re.compile(r"^[\s♪♫♩♬🎵🎶•·\-–—….,!?()\[\]]+$")


@dataclass
class LrcLine:
    time_ms: int
    text: str


@dataclass
class WordTiming:
    start_ms: int
    end_ms: int
    text: str


def format_ts(ms: int, angle: bool = False) -> str:
    ms = max(0, int(round(ms)))
    minutes = ms // 60_000
    seconds = (ms % 60_000) // 1_000
    centis = (ms % 1_000) // 10
    body = f"{minutes:02d}:{seconds:02d}.{centis:02d}"
    return f"<{body}>" if angle else f"[{body}]"


def parse_lrc(path: Path) -> Tuple[List[str], List[LrcLine]]:
    raw = path.read_bytes()
    if raw.startswith(b"\xef\xbb\xbf"):
        text = raw[3:].decode("utf-8", errors="replace")
    elif raw.startswith((b"\xff\xfe", b"\xfe\xff")):
        text = raw.decode("utf-16", errors="replace")
    else:
        text = raw.decode("utf-8", errors="replace")

    meta_headers: List[str] = []
    lines: List[LrcLine] = []
    for line_raw in text.splitlines():
        line = line_raw.strip()
        if not line:
            continue
        matches = list(TIMESTAMP_RE.finditer(line))
        if not matches:
            if META_RE.match(line) and not line.lower().startswith("[offset:"):
                meta_headers.append(line)
            continue
        lyric_text = WORD_TAG_RE.sub("", line[matches[-1].end() :]).strip()
        if not lyric_text:
            continue
        for m in matches:
            mins = int(m.group(1))
            secs = int(m.group(2))
            frac = m.group(3) or ""
            if len(frac) == 0:
                frac_ms = 0
            elif len(frac) == 1:
                frac_ms = int(frac) * 100
            elif len(frac) == 2:
                frac_ms = int(frac) * 10
            else:
                frac_ms = int(frac[:3])
            t_ms = max(0, mins * 60_000 + secs * 1_000 + frac_ms)
            lines.append(LrcLine(time_ms=t_ms, text=lyric_text))

    lines.sort(key=lambda item: item.time_ms)
    return meta_headers, lines


def separate_vocals_demucs(audio_path: Path, stems_dir: Path, device: str, model_name: str = "htdemucs") -> Path:
    expected = stems_dir / model_name / audio_path.stem / "vocals.wav"
    if expected.exists():
        print(f"Reusing cached vocals stem: {expected}", flush=True)
        return expected

    stems_dir.mkdir(parents=True, exist_ok=True)
    # Decode to clean WAV first so Demucs never hits torchaudio/torchcodec MP3 backend issues
    temp_wav = stems_dir / f"{audio_path.stem}_input.wav"
    subprocess.run(
        ["ffmpeg", "-y", "-nostdin", "-hide_banner", "-loglevel", "error", "-i", str(audio_path), "-ar", "44100", "-ac", "2", str(temp_wav)],
        check=True,
    )
    expected_from_wav = stems_dir / model_name / temp_wav.stem / "vocals.wav"
    if expected_from_wav.exists():
        return expected_from_wav

    print(f"Running Demucs ({model_name}, vocals-only) on {device}...", flush=True)
    t0 = time.perf_counter()
    cmd = [
        sys.executable,
        "-m",
        "demucs.separate",
        "--two-stems=vocals",
        "-n",
        model_name,
        "-d",
        device,
        "--shifts",
        "0",  # 2x faster on CPU with virtually identical vocal stem quality
        "-o",
        str(stems_dir),
        str(temp_wav),
    ]
    subprocess.run(cmd, check=True)
    print(f"Demucs finished in {time.perf_counter() - t0:.1f}s -> {expected_from_wav}", flush=True)
    try:
        temp_wav.unlink()
    except OSError:
        pass
    return expected_from_wav


def write_enhanced_lrc(out_path: Path, meta_headers: List[str], aligned_lines: List[List[WordTiming]]) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    buf: List[str] = list(meta_headers)
    if buf:
        buf.append("")
    prev_end = 0
    for words in aligned_lines:
        if not words:
            continue
        # Clamp tiny boundary overlaps smoothly so line transitions never flicker
        st0 = max(prev_end, words[0].start_ms) if words[0].start_ms < prev_end and (prev_end - words[0].start_ms) < 250 else words[0].start_ms
        words[0].start_ms = st0
        for i in range(1, len(words)):
            if words[i].start_ms < words[i - 1].start_ms:
                words[i].start_ms = words[i - 1].start_ms
            if words[i - 1].end_ms > words[i].start_ms:
                words[i - 1].end_ms = max(words[i - 1].start_ms + 30, words[i].start_ms)
        if words[-1].end_ms <= words[-1].start_ms:
            words[-1].end_ms = words[-1].start_ms + 250
        prev_end = words[-1].end_ms
        parts = [f"{format_ts(w.start_ms, angle=True)}{w.text}" for w in words]
        end_tag = format_ts(words[-1].end_ms, angle=True)
        buf.append(f"{format_ts(words[0].start_ms)} {' '.join(parts)} {end_tag}")
    out_path.write_text("\n".join(buf) + "\n", encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--audio", required=True, type=Path)
    parser.add_argument("--lrc", required=True, type=Path)
    parser.add_argument("--output-dir", required=True, type=Path)
    parser.add_argument("--stems-dir", type=Path, default=None)
    parser.add_argument("--model", default="small")
    parser.add_argument("--language", default="en")
    parser.add_argument("--demucs-model", default="htdemucs")
    parser.add_argument("--device", default="cpu")
    parser.add_argument("--threads", type=int, default=max(1, (os.cpu_count() or 4) - 2))
    args = parser.parse_args()

    import torch
    import stable_whisper

    if args.device == "cpu":
        torch.set_num_threads(args.threads)

    meta_headers, lines = parse_lrc(args.lrc)
    if not lines:
        print("Empty LRC file", file=sys.stderr)
        return 1

    stems_dir = args.stems_dir or (args.output_dir / "_stems")
    vocals_wav = separate_vocals_demucs(args.audio, stems_dir, device=args.device, model_name=args.demucs_model)

    # Filter out pure symbol lines like "♪" before aligning, remember their slots
    singable_indices = [i for i, ln in enumerate(lines) if not MUSIC_ONLY_RE.match(ln.text)]
    plain_lines = [lines[i].text for i in singable_indices]
    full_text = "\n".join(plain_lines)

    print(f"Loading stable-ts Whisper '{args.model}' on {args.device}...", flush=True)
    t_load = time.perf_counter()
    model = stable_whisper.load_model(args.model, device=args.device)
    print(f"Whisper '{args.model}' ready in {time.perf_counter() - t_load:.1f}s", flush=True)

    print(f"Aligning {len(plain_lines)} lyric lines against isolated vocals...", flush=True)
    t_align = time.perf_counter()
    result = model.align(
        str(vocals_wav),
        full_text,
        language=args.language,
        original_split=True,
        fast_mode=False,
        verbose=False,
    )
    print(f"Alignment finished in {time.perf_counter() - t_align:.1f}s", flush=True)

    aligned_map: dict[int, List[WordTiming]] = {}
    for pos, seg in enumerate(result.segments):
        if pos >= len(singable_indices):
            break
        orig_idx = singable_indices[pos]
        words: List[WordTiming] = []
        for w in seg.words:
            txt = w.word.strip()
            if not txt:
                continue
            st_ms = int(round(max(0.0, w.start) * 1000.0))
            en_ms = int(round(max(w.start + 0.04, w.end) * 1000.0))
            words.append(WordTiming(start_ms=st_ms, end_ms=en_ms, text=txt))
        if words:
            aligned_map[orig_idx] = words

    final_lines: List[List[WordTiming]] = []
    for i, ln in enumerate(lines):
        if i in aligned_map:
            final_lines.append(aligned_map[i])
        else:
            next_ms = lines[i + 1].time_ms if i + 1 < len(lines) else ln.time_ms + 2000
            final_lines.append([WordTiming(start_ms=ln.time_ms, end_ms=max(ln.time_ms + 300, next_ms), text=ln.text)])

    out_path = args.output_dir / args.lrc.name
    write_enhanced_lrc(out_path, meta_headers, final_lines)
    print(f"DONE -> {out_path} ({len(aligned_map)}/{len(singable_indices)} singable lines aligned)", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
