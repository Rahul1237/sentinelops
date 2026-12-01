from fastapi import FastAPI

from app.api.health import router as health_router

app = FastAPI(
    title="SentinelOps AI Engine",
    version="0.1.0",
    summary="Health endpoint only. Root-cause analysis arrives in phase 6.",
)
app.include_router(health_router)
