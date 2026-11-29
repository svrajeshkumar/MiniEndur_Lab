"""NorthStar modern stack lab: events, cache, warehouse, API and AI around the MiniEndur core."""
import os
MODE = os.environ.get("NS_MODE", "local")   # local = in-memory | docker = Kafka/Redis containers | azure = Event Hubs/Azure Redis
