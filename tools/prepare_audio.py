"""Build the local ACNL BGM resource pack from user-provided audio."""
import argparse
import json
import math
import re
import subprocess
import tempfile
import wave
from pathlib import Path
from zipfile import ZipFile

NAMESPACE = "acnl_bgm"
ROOT = Path(__file__).resolve().parent.parent
PACK_VERSION = [97, 1]


def run(*command):
    result = subprocess.run(command, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if result.returncode:
        raise ValueError(f"{command[0]} failed: {result.stderr.strip() or result.stdout.strip()}")
    return result


def tracks(root, standard_labels):
    for weather in ("sunny", "rainy", "snowy"):
        seen = set()
        for path in sorted((root / weather).glob("*.mp3")):
            match = re.fullmatch(r"\d+ - (1[0-2]|[1-9]) (AM|PM)(?: - .+)?", path.stem)
            if not match:
                raise ValueError(f"Unrecognized track name: {path.name}")
            hour = int(match[1])
            pm = match[2] == "PM"
            if hour == 12 and not standard_labels:
                pm = not pm
            key = f"{weather}/{hour % 12 + 12 * pm:02d}"
            if key in seen:
                raise ValueError(f"Duplicate track: {key}")
            seen.add(key)
            yield key, path

    themes = sorted((root / "title").glob("*.mp3"))
    menu_tracks = {}
    for path in themes:
        key = "loading" if path.name.startswith("002 - ") else "title"
        if key in menu_tracks:
            raise ValueError(f"Duplicate menu track: {path.name}")
        menu_tracks[key] = path
    yield from menu_tracks.items()


def loudness(path, trim):
    result = run(
        "ffmpeg", "-hide_banner", "-i", str(path), "-vn",
        "-af", f"{trim}loudnorm=print_format=json", "-f", "null", "-",
    )
    match = re.search(r'\{\s*"input_i".*?\}', result.stderr, re.S)
    if not match:
        raise ValueError(f"Could not measure loudness: {path.name}")
    values = json.loads(match[0])
    return float(values["input_i"]), float(values["input_tp"])


def loop_filter(pcm, override):
    with wave.open(str(pcm), "rb") as audio:
        length = audio.getnframes()
    if override is None:
        result = run("pymusiclooper", "export-points", "--path", str(pcm), "--fmt", "samples")
        match = re.search(r"LOOP_START:\s*(\d+)\s+LOOP_END:\s*(\d+)", result.stdout)
        if not match:
            match = re.search(r"^\s*(\d+)\s+(\d+)\s*$", result.stdout, re.M)
        if not match:
            raise ValueError("No loop points found. Supply sample positions with --loops.")
        start, end = map(int, match.groups())
    else:
        start, end = override
    if type(start) is not int or type(end) is not int or not 0 <= start < end <= length:
        raise ValueError(f"Invalid loop interval {start}:{end} for {length} frames")
    return f"atrim=start_sample={start}:end_sample={end},asetpts=PTS-STARTPTS,"


def title_filter():
    trim_silence = "silenceremove=start_periods=1:start_threshold=-55dB:start_silence=0.05"
    return f"{trim_silence},areverse,{trim_silence},areverse,asetpts=PTS-STARTPTS,"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", type=Path, default=ROOT / "BGM")
    parser.add_argument("--standard-12-hour-labels", action="store_true")
    parser.add_argument("--loops", type=Path, help="JSON mapping track IDs to [start, end] at 48 kHz")
    parser.add_argument("--reference", type=Path, required=True, help="Local vanilla gameplay BGM")
    parser.add_argument("--title-reference", type=Path, help="Local vanilla title BGM")
    args = parser.parse_args()

    try:
        overrides = json.loads(args.loops.read_text(encoding="utf-8")) if args.loops else {}
        sources = list(tracks(args.input, args.standard_12_hour_labels))
        if not sources:
            raise ValueError(f"No tracks found under {args.input}")
        reference, _ = loudness(args.reference, "")
        title_reference = loudness(args.title_reference, "")[0] if args.title_reference else reference
        if not math.isfinite(reference) or not math.isfinite(title_reference):
            raise ValueError("The vanilla reference must contain audible music")

        output = ROOT / "generated-packs"
        output.mkdir(exist_ok=True)
        with tempfile.TemporaryDirectory(dir=output) as directory:
            temp = Path(directory)
            pcm = temp / "track.wav"
            encoded = temp / "track.ogg"
            archive = temp / "pack.zip"
            sounds = {}
            with ZipFile(archive, "w") as pack:
                for key, source in sources:
                    print(f"{key}: {source.name}", flush=True)
                    try:
                        run("ffmpeg", "-v", "error", "-y", "-i", str(source), "-vn",
                            "-ar", "48000", "-c:a", "pcm_s16le", str(pcm))
                        if key == "title" and key not in overrides:
                            trim = title_filter()
                        else:
                            trim = loop_filter(pcm, overrides.get(key))
                        measured, peak = loudness(pcm, trim)
                        if not math.isfinite(measured) or not math.isfinite(peak):
                            raise ValueError("The loop must contain audible music")
                        target = title_reference if "/" not in key else reference
                        gain = min(target - measured, -1.5 - peak)
                        run("ffmpeg", "-v", "error", "-y", "-i", str(pcm),
                            "-af", f"{trim}volume={gain:.3f}dB", "-c:a", "libvorbis", "-q:a", "6",
                            str(encoded))
                    except (OSError, ValueError) as error:
                        raise ValueError(f"{key}: {error}") from error
                    pack.write(encoded, f"assets/{NAMESPACE}/sounds/{key}.ogg")
                    sounds[key] = {"sounds": [{"name": f"{NAMESPACE}:{key}", "stream": True}]}

                pack.writestr(f"assets/{NAMESPACE}/sounds.json", json.dumps(sounds))
                pack.writestr("pack.mcmeta", json.dumps({"pack": {
                    "description": "ACNL BGM",
                    "min_format": PACK_VERSION,
                    "max_format": PACK_VERSION,
                }}))
            archive.replace(output / "ACNL-BGM.zip")
    except (OSError, ValueError) as error:
        parser.exit(1, f"{error}\n")

    print(output / "ACNL-BGM.zip")


if __name__ == "__main__":
    main()
