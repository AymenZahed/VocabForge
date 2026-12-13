from .alternative import FreeDictionaryProvider
from .base import DictionaryEntry, DictionaryProvider, ProviderError, ProviderNotPermitted, Sense
from .cambridge import CambridgeProvider

__all__ = [
    "CambridgeProvider", "DictionaryEntry", "DictionaryProvider", "FreeDictionaryProvider",
    "ProviderError", "ProviderNotPermitted", "Sense",
]
