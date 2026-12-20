#!/usr/bin/env python3
"""
Fast local word-level forced aligner using your existing line-synced `.lrc` files.
Uses `torchaudio.pipelines.MMS_FA` (multi-language CTC aligner) on CPU or CUDA and writes
Enhanced LRC (`[mm:ss.xx] <mm:ss.xx>Word <mm:ss.xx>next ... <mm:ss.xx>`) WITHOUT modifying originals.

Usage:
    python tools/align_word_lrc.py --input-dir <songs_dir> --output-dir <out_dir>
"""

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys
import time
import unicodedata
from dataclasses import dataclass
from pathlib import Path
from typing import List, Optional, Tuple

import numpy as np
import torch
import torchaudio

TIMESTAMP_RE = re.compile(r"\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]")
WORD_TAG_RE = re.compile(r"<\d{1,2}:\d{2}(?:[.:]\d{1,3})?>")
OFFSET_RE = re.compile(r"\[offset:\s*([+-]?\d+)\s*]", re.IGNORECASE)
META_RE = re.compile(r"^\[([a-zA-Z]{2,}):(.*)]$")
AUDIO_EXTS = {".mp3", ".m4a", ".flac", ".wav", ".ogg", ".opus", ".aac"}
SAMPLE_RATE = 16_000
MAX_LINE_WINDOW_MS = 12_000
PAD_BEFORE_MS = 350
PAD_AFTER_MS = 350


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

    offset_match = OFFSET_RE.search(text)
    offset_ms = int(offset_match.group(1)) if offset_match else 0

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
            t_ms = max(0, mins * 60_000 + secs * 1_000 + frac_ms - offset_ms)
            lines.append(LrcLine(time_ms=t_ms, text=lyric_text))

    lines.sort(key=lambda item: item.time_ms)
    return meta_headers, lines


def decode_audio_ffmpeg(audio_path: Path) -> torch.Tensor:
    cmd = [
        "ffmpeg",
        "-nostdin",
        "-hide_banner",
        "-loglevel",
        "error",
        "-i",
        str(audio_path),
        "-f",
        "f32le",
        "-ac",
        "1",
        "-ar",
        str(SAMPLE_RATE),
        "pipe:1",
    ]
    proc = subprocess.run(cmd, check=True, capture_output=True)
    wav = np.frombuffer(proc.stdout, dtype=np.float32).copy()
    return torch.from_numpy(wav).unsqueeze(0)


def normalize_word_for_mms(word: str, allowed: set[str]) -> str:
    # Handle Vietnamese Đ/đ explicitly before NFD folding
    w = word.replace("đ", "d").replace("Đ", "D")
    w = unicodedata.normalize("NFKD", w)
    w = "".join(ch for ch in w if not unicodedata.combining(ch))
    w = w.lower().replace("’", "'").replace("`", "'")
    cleaned = "".join(ch for ch in w if ch in allowed)
    return cleaned


def fallback_proportional(words: List[str], start_ms: int, end_ms: int) -> List[WordTiming]:
    if not words:
        return []
    span = max(300, end_ms - start_ms)
    weights = [max(1.0, len(re.sub(r"[^A-Za-z0-9]", "", w)) + 0.6) for w in words]
    total = sum(weights)
    cursor = float(start_ms)
    out: List[WordTiming] = []
    for w, wt in zip(words, weights):
        dur = span * (wt / total)
        out.append(WordTiming(start_ms=int(round(cursor)), end_ms=int(round(cursor + dur)), text=w))
        cursor += dur
    return out


class MmsWordAligner:
    def __init__(self, device: str = "cpu") -> None:
        self.device = torch.device(device)
        bundle = torchaudio.pipelines.MMS_FA
        self.model = bundle.get_model().to(self.device).eval()
        self.labels = bundle.get_labels()
        self.dict = bundle.get_dict()
        self.allowed = set(self.dict.keys()) - {"-", "*"}
        self.blank_id = self.dict.get("-", 0)

    @torch.inference_mode()
    def align_line(
        self,
        waveform: torch.Tensor,
        audio_len_ms: int,
        line_start_ms: int,
        line_end_ms: int,
        text: str,
    ) -> Tuple[List[WordTiming], bool]:
        raw_words = [w for w in text.split() if w]
        if not raw_words:
            return [], False

        win_start_ms = max(0, line_start_ms - PAD_BEFORE_MS)
        win_end_ms = min(audio_len_ms, max(line_start_ms + 800, min(line_end_ms + PAD_AFTER_MS, line_start_ms + MAX_LINE_WINDOW_MS)))
        if win_end_ms <= win_start_ms + 160:
            return fallback_proportional(raw_words, line_start_ms, max(line_start_ms + 600, line_end_ms)), False

        # Keep mapping from alignable normalized words back to raw_words indices
        norm_words: List[str] = []
        norm_to_raw_idx: List[int] = []
        for idx, rw in enumerate(raw_words):
            nw = normalize_word_for_mms(rw, self.allowed)
            if nw:
                norm_words.append(nw)
                norm_to_raw_idx.append(idx)

        if not norm_words:
            return fallback_proportional(raw_words, line_start_ms, line_end_ms), False

        s0 = int(win_start_ms * SAMPLE_RATE / 1000)
        s1 = int(win_end_ms * SAMPLE_RATE / 1000)
        chunk = waveform[:, s0:s1].to(self.device)
        if chunk.shape[1] < 400:
            return fallback_proportional(raw_words, line_start_ms, line_end_ms), False

        emission, _ = self.model(chunk)
        log_probs = torch.log_softmax(emission, dim=-1)  # (1, T, C)
        num_frames = log_probs.shape[1]
        token_ids: List[int] = []
        word_char_spans: List[Tuple[int, int]] = []
        for nw in norm_words:
            start_c = len(token_ids)
            for ch in nw:
                token_ids.append(self.dict[ch])
            word_char_spans.append((start_c, len(token_ids)))

        if num_frames < len(token_ids) + 1:
            return fallback_proportional(raw_words, line_start_ms, line_end_ms), False

        targets = torch.tensor([token_ids], dtype=torch.int32, device=self.device)
        try:
            aligned_tokens, scores = torchaudio.functional.forced_align(
                log_probs, targets, blank=self.blank_id
            )
            spans = torchaudio.functional.merge_tokens(aligned_tokens[0], scores[0])
        except Exception:
            return fallback_proportional(raw_words, line_start_ms, line_end_ms), False

        if len(spans) != len(token_ids):
            return fallback_proportional(raw_words, line_start_ms, line_end_ms), False

        ratio_ms = (win_end_ms - win_start_ms) / float(num_frames)
        raw_timings: List[Optional[Tuple[int, int]]] = [None] * len(raw_words)
        for (c0, c1), raw_idx in zip(word_char_spans, norm_to_raw_idx):
            w_start_ms = int(round(win_start_ms + spans[c0].start * ratio_ms))
            w_end_ms = int(round(win_start_ms + spans[c1 - 1].end * ratio_ms))
            w_start_ms = max(0, min(w_start_ms, audio_len_ms))
            w_end_ms = max(w_start_ms + 40, min(w_end_ms, audio_len_ms))
            raw_timings[raw_idx] = (w_start_ms, w_end_ms)

        # Fill any pure-punctuation/symbol tokens cleanly between neighbors
        result: List[WordTiming] = []
        last_end = line_start_ms
        for i, rw in enumerate(raw_words):
            t = raw_timings[i]
            if t is not None:
                st, en = t
                if st < last_end:
                    st = last_end
                en = max(st + 40, en)
                result.append(WordTiming(start_ms=st, end_ms=en, text=rw))
                last_end = st
            else:
                next_start = next((raw_timings[j][0] for j in range(i + 1, len(raw_words)) if raw_timings[j] is not None), line_end_ms)
                st = max(last_end, min(next_start - 40, line_end_ms))
                en = max(st + 40, next_start)
                result.append(WordTiming(start_ms=st, end_ms=en, text=rw))
                last_end = st

        return result, True


def write_enhanced_lrc(out_path: Path, meta_headers: List[str], aligned_lines: List[List[WordTiming]]) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    buf: List[str] = list(meta_headers)
    if buf:
        buf.append("")
    for words in aligned_lines:
        if not words:
            continue
        line_start = words[0].start_ms
        parts = [f"{format_ts(w.start_ms, angle=True)}{w.text}" for w in words]
        end_tag = format_ts(words[-1].end_ms, angle=True)
        buf.append(f"{format_ts(line_start)} {' '.join(parts)} {end_tag}")
    out_path.write_text("\n".join(buf) + "\n", encoding="utf-8")


def find_matching_audio(lrc_path: Path) -> Optional[Path]:
    stem = lrc_path.stem
    for ext in AUDIO_EXTS:
        cand = lrc_path.with_suffix(ext)
        if cand.exists():
            return cand
    # Case-insensitive fallback inside the same directory
    target = stem.lower()
    for f in lrc_path.parent.iterdir():
        if f.is_file() and f.suffix.lower() in AUDIO_EXTS and f.stem.lower() == target:
            return f
    return None


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--input-dir", required=True, type=Path)
    parser.add_argument("--output-dir", required=True, type=Path)
    parser.add_argument("--device", default="cuda" if torch.cuda.is_available() else "cpu")
    parser.add_argument("--resume", action="store_true")
    parser.add_argument("--threads", type=int, default=max(1, (os.cpu_count() or 4) - 2))
    args = parser.parse_args()

    if args.device == "cpu":
        torch.set_num_threads(args.threads)

    lrc_files = sorted(args.input_dir.rglob("*.lrc"))
    if not lrc_files:
        print(f"No .lrc files found under {args.input_dir}", file=sys.stderr)
        return 1

    print(f"Loading MMS_FA on {args.device} (threads={args.threads}) for {len(lrc_files)} .lrc files...", flush=True)
    t_load = time.perf_counter()
    aligner = MmsWordAligner(device=args.device)
    print(f"Model ready in {time.perf_counter() - t_load:.1f}s", flush=True)

    for idx, lrc_path in enumerate(lrc_files, start=1):
        rel = lrc_path.relative_to(args.input_dir)
        out_path = args.output_dir / rel
        if args.resume and out_path.exists():
            print(f"[{idx}/{len(lrc_files)}] SKIP (exists): {rel}", flush=True)
            continue
        audio_path = find_matching_audio(lrc_path)
        if audio_path is None:
            print(f"[{idx}/{len(lrc_files)}] SKIP (no audio): {rel}", flush=True)
            continue

        t0 = time.perf_counter()
        meta_headers, lines = parse_lrc(lrc_path)
        if not lines:
            print(f"[{idx}/{len(lrc_files)}] SKIP (empty lrc): {rel}", flush=True)
            continue

        waveform = decode_audio_ffmpeg(audio_path)
        audio_len_ms = int(round(waveform.shape[1] * 1000.0 / SAMPLE_RATE))

        aligned_lines: List[List[WordTiming]] = []
        aligned_ok = 0
        for i, line in enumerate(lines):
            next_ms = lines[i + 1].time_ms if i + 1 < len(lines) else audio_len_ms
            words, ok = aligner.align_line(waveform, audio_len_ms, line.time_ms, next_ms, line.text)
            if ok:
                aligned_ok += 1
            aligned_lines.append(words)

        write_enhanced_lrc(out_path, meta_headers, aligned_lines)
        dt = time.perf_counter() - t0
        print(f"[{idx}/{len(lrc_files)}] OK {aligned_ok}/{len(lines)} lines in {dt:.2f}s -> {out_path.name}", flush=True)

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
