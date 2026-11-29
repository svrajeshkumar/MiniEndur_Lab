"""Cache: dict (local mode) or Redis (docker mode). Same tiny interface."""
from __future__ import annotations

import json

from . import MODE


class DictCache:
    def __init__(self):
        self.store: dict[str, str] = {}

    def set(self, key, value, ttl=None): self.store[key] = json.dumps(value)
    def get(self, key):
        v = self.store.get(key)
        return None if v is None else json.loads(v)
    def keys(self, prefix=""): return sorted(k for k in self.store if k.startswith(prefix))
    def flush(self): self.store.clear()


class RedisCache:  # pragma: no cover - needs Docker or Azure
    def __init__(self, url=None):
        """REDIS_URL examples: redis://localhost:6379/0 (Docker/AKS pod),
        rediss://:<access-key>@<name>.redis.cache.windows.net:6380/0 (Azure Cache for Redis, TLS)."""
        import os
        import redis
        self.r = redis.Redis.from_url(url or os.environ.get("REDIS_URL", "redis://localhost:6379/0"), decode_responses=True)

    def set(self, key, value, ttl=None): self.r.set(key, json.dumps(value), ex=ttl)
    def get(self, key):
        v = self.r.get(key)
        return None if v is None else json.loads(v)
    def keys(self, prefix=""): return sorted(self.r.scan_iter(match=prefix + "*"))
    def flush(self): self.r.flushdb()


def make_cache():
    """NS_CACHE=redis|memory overrides NS_MODE."""
    import os
    kind = os.environ.get("NS_CACHE", "redis" if MODE in ("docker", "azure") else "memory")
    return RedisCache() if kind == "redis" else DictCache()
