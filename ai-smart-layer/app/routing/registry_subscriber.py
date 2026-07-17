"""模型注册表变更订阅 — 监听 RabbitMQ fanout 交换机,收到变更即失效本地缓存。

完全可选 + fail-safe:aio-pika 缺失 / broker 不可用 / 连接断 → 静默降级,
缓存仍经 TTL(默认60s)收敛。不阻断 smart-layer 启动与服务。
"""
import asyncio
from app.config import settings
from app.routing.model_registry_client import get_registry_cache

EXCHANGE = "sellm.model.registry"   # 与 Java ModelRegistryChangePublisher.EXCHANGE 一致


async def _consume():
    try:
        import aio_pika
    except ImportError:
        return   # 未装 aio-pika → 退化 TTL
    while True:
        try:
            conn = await aio_pika.connect_robust(
                host=settings.rabbitmq_host, port=settings.rabbitmq_port,
                login=settings.rabbitmq_user, password=settings.rabbitmq_pass,
            )
            async with conn:
                channel = await conn.channel()
                exchange = await channel.declare_exchange(
                    EXCHANGE, aio_pika.ExchangeType.FANOUT, durable=True)
                queue = await channel.declare_queue("", exclusive=True, auto_delete=True)
                await queue.bind(exchange)
                async with queue.iterator() as it:
                    async for message in it:
                        async with message.process():
                            get_registry_cache().invalidate()   # 即时失效→下次请求拉最新
        except Exception:
            await asyncio.sleep(10)   # 连接失败/断开 → 退避重试,期间靠 TTL


def start_subscriber() -> asyncio.Task | None:
    """在 FastAPI 启动时调用;返回后台任务句柄(或 None)。异常不抛,不阻断启动。"""
    try:
        return asyncio.create_task(_consume())
    except Exception:
        return None
