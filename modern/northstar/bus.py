"""Event bus: in-memory Kafka look-alike (local mode) or real Kafka (docker mode).

The in-memory bus copies Kafka's key ideas so students can see them without Docker:
partitions chosen by key hash, ordering per partition, consumer-group offsets, replay.
"""
from __future__ import annotations

import zlib
from collections import defaultdict

from . import MODE


class InMemoryBus:
    def __init__(self, partitions: int = 3):
        self.partitions = partitions
        self.log: dict[str, list[list[tuple[str, str]]]] = defaultdict(lambda: [[] for _ in range(partitions)])
        self.offsets: dict[tuple[str, str, int], int] = defaultdict(int)

    def partition_for(self, key: str) -> int:
        return zlib.crc32(key.encode()) % self.partitions     # same key -> same partition

    def publish(self, topic: str, key: str, value: str) -> int:
        p = self.partition_for(key)
        self.log[topic][p].append((key, value))
        return p

    def poll(self, topic: str, group: str, max_records: int = 1000) -> list[tuple[int, str, str]]:
        out = []
        for p, records in enumerate(self.log[topic]):
            start = self.offsets[(group, topic, p)]
            batch = records[start:start + max_records]
            out.extend((p, k, v) for k, v in batch)
            self.offsets[(group, topic, p)] = start + len(batch)   # commit
        return out

    def reset_group(self, topic: str, group: str) -> None:
        """Replay from the beginning (like --reset-offsets --to-earliest)."""
        for p in range(self.partitions):
            self.offsets[(group, topic, p)] = 0

    def lag(self, topic: str, group: str) -> int:
        return sum(len(r) - self.offsets[(group, topic, p)] for p, r in enumerate(self.log[topic]))


class KafkaBus:  # pragma: no cover - needs Docker or Azure
    """KAFKA_BOOTSTRAP=localhost:9092 for Docker/AKS. For Azure Event Hubs (Kafka endpoint) also set
    KAFKA_SASL_PASSWORD to the Event Hubs connection string; bootstrap = <namespace>.servicebus.windows.net:9093."""

    def __init__(self, bootstrap: str | None = None):
        import os
        from kafka import KafkaConsumer, KafkaProducer
        self._KafkaConsumer = KafkaConsumer
        self.bootstrap = bootstrap or os.environ.get("KAFKA_BOOTSTRAP", "localhost:9092")
        self.security = {}
        if os.environ.get("KAFKA_SASL_PASSWORD"):                # Event Hubs: SASL_SSL + PLAIN
            self.security = dict(security_protocol="SASL_SSL", sasl_mechanism="PLAIN",
                                 sasl_plain_username="$ConnectionString",
                                 sasl_plain_password=os.environ["KAFKA_SASL_PASSWORD"])
        idem = not self.security                                 # keep the Event Hubs config simple
        self.producer = KafkaProducer(bootstrap_servers=self.bootstrap, acks="all", enable_idempotence=idem,
                                      key_serializer=str.encode, value_serializer=str.encode, **self.security)
        self.consumers = {}

    def publish(self, topic, key, value):
        md = self.producer.send(topic, key=key, value=value).get(timeout=10)
        return md.partition

    def poll(self, topic, group, max_records=1000):
        if group not in self.consumers:
            self.consumers[group] = self._KafkaConsumer(topic, bootstrap_servers=self.bootstrap, group_id=group,
                                                        auto_offset_reset="earliest", enable_auto_commit=True,
                                                        key_deserializer=bytes.decode, value_deserializer=bytes.decode,
                                                        **self.security)
        batches = self.consumers[group].poll(timeout_ms=2000, max_records=max_records)
        return [(tp.partition, r.key, r.value) for tp, recs in batches.items() for r in recs]


def make_bus():
    """NS_BUS=kafka|memory overrides NS_MODE (e.g. Kubernetes with Redis but no Kafka yet)."""
    import os
    kind = os.environ.get("NS_BUS", "kafka" if MODE in ("docker", "azure") else "memory")
    return KafkaBus() if kind == "kafka" else InMemoryBus()
