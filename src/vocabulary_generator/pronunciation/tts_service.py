"""Free, fully local text-to-speech fallback (pyttsx3 -> espeak/SAPI/NSSpeech)."""
from __future__ import annotations

import logging
from pathlib import Path

log = logging.getLogger(__name__)


class TTSService:
    def synthesize(self, text: str, out_path: Path) -> bool:
        try:
            import pyttsx3  # optional dependency: pip install ".[tts]"
        except ImportError:
            log.warning("pyttsx3 not installed; TTS fallback unavailable")
            return False
        try:
            engine = pyttsx3.init()
            engine.save_to_file(text, str(out_path))
            engine.runAndWait()
        except Exception as e:  # driver errors vary per OS
            log.warning("TTS failed: %s", e)
            return False
        return out_path.exists() and out_path.stat().st_size > 0
