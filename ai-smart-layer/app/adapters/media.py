"""文生媒体适配器 — 可切换(mock/openai),默认 mock 不外联。

镜像 llm.py 范式:抽象基类 + Mock(默认零外联确定性产物)+ 真实实现(仅显式配 key 时启用,
发请求抽为 _send() 便于测试子类化注入假响应、不真连网)。

红线:只接收已脱敏文本 prompt(Java 出网前脱敏),不接触明文/图片,无新 PII 出网面。
真实生成器出网即代表配置方自担合规(同后端 MultimodalProperties 注释惯例)。
"""
import base64
import struct

from app.config import settings

# 占位图:生成一张肉眼可见的 256x256 PNG(带说明文字),而非 1x1 透明图,
# 便于 mock 模式下前端预览「看得到」。PIL 不可用时退化为不透明纯色方块(仍可见)。
def _placeholder_png() -> bytes:
    import io
    try:
        from PIL import Image, ImageDraw
        img = Image.new("RGB", (256, 256), (232, 240, 254))
        d = ImageDraw.Draw(img)
        d.rectangle([4, 4, 251, 251], outline=(120, 150, 200), width=2)
        d.text((40, 110), "MOCK 占位素材", fill=(80, 100, 150))
        d.text((28, 132), "接真模型后为真实图", fill=(120, 140, 170))
        buf = io.BytesIO()
        img.save(buf, format="PNG")
        return buf.getvalue()
    except Exception:
        # 退化:16x16 不透明浅蓝纯色 PNG(可见方块),避免 1x1 透明看不到
        return base64.b64decode(
            "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAIAAACQkWg2AAAAI0lEQVR4nGP8z8"
            "DwnwEPYMKvfVTDqIZRDaMaRjWMagAAVYsD/Xp7Xz8AAAAASUVORK5CYII="
        )


_PLACEHOLDER_PNG = _placeholder_png()


def _placeholder_wav() -> bytes:
    """生成极简静音 WAV(44 字节头 + 0 采样),最小合法音频占位。"""
    sample_rate = 8000
    data = b""
    header = b"RIFF"
    header += struct.pack("<I", 36 + len(data))
    header += b"WAVE"
    header += b"fmt "
    header += struct.pack("<IHHIIHH", 16, 1, 1, sample_rate, sample_rate, 1, 8)
    header += b"data"
    header += struct.pack("<I", len(data))
    return header + data


def _placeholder_mp4() -> bytes:
    """最小合法 MP4 容器(ftyp box,无媒体轨),确定性占位,零外联。"""
    # ftyp box: size(4) + 'ftyp' + major_brand 'isom' + minor_version(4) + compatible 'isom''mp42'
    brand = b"isom"
    body = brand + struct.pack(">I", 0x200) + b"isom" + b"mp42"
    box = struct.pack(">I", 8 + len(body)) + b"ftyp" + body
    return box


class MediaGenerator:
    """文生媒体抽象。generate 返回 {media_b64, mime_type, ext} 或 None(纯文本类)。"""

    async def generate(self, asset_type: str, prompt: str) -> dict | None:
        raise NotImplementedError


class MockMediaGenerator(MediaGenerator):
    """默认媒体生成器:按类型产最小合法占位二进制,零外联、确定性。用于 dev/test 与未配 key 环境。"""

    async def generate(self, asset_type: str, prompt: str) -> dict | None:
        t = (asset_type or "").upper()
        if t in ("IMAGE", "PICTUREBOOK"):
            return {
                "media_b64": base64.b64encode(_PLACEHOLDER_PNG).decode("ascii"),
                "mime_type": "image/png",
                "ext": "png",
            }
        if t == "AUDIO":
            return {
                "media_b64": base64.b64encode(_placeholder_wav()).decode("ascii"),
                "mime_type": "audio/wav",
                "ext": "wav",
            }
        if t == "VIDEO":
            return {
                "media_b64": base64.b64encode(_placeholder_mp4()).decode("ascii"),
                "mime_type": "video/mp4",
                "ext": "mp4",
            }
        return None


class OpenAiImageGenerator(MediaGenerator):
    """OpenAI 兼容图像生成(provider=openai 且配 key 时启用)。仅图像;音视频仍降级 mock/文本。

    ⚠️ 出网会把(已脱敏的)prompt 发往第三方 —— 合规风险由配置方承担。
    发请求抽为 _send() 便于测试子类化注入假响应,不真连网。
    base_url/model/api_key 可由注册表条目覆盖(get_media_generator_for),否则取全局 settings。
    """

    def __init__(self, base_url=None, model_id=None, api_key=None):
        self._ov_base = base_url
        self._ov_model = model_id
        self._ov_key = api_key

    def _base(self): return self._ov_base or settings.media_base_url
    def _model(self): return self._ov_model or settings.media_model
    def _key(self): return self._ov_key or settings.media_api_key

    async def generate(self, asset_type: str, prompt: str) -> dict | None:
        t = (asset_type or "").upper()
        if t not in ("IMAGE", "PICTUREBOOK"):
            return None  # 非图像类暂不真实生成,上层存文本/mock
        resp = await self._send({
            "model": self._model(),
            "prompt": prompt,
            "n": 1,
            "size": "512x512",
            "response_format": "b64_json",
        })
        b64 = resp.get("data", [{}])[0].get("b64_json", "")
        if not b64:
            return None
        return {"media_b64": b64, "mime_type": "image/png", "ext": "png"}

    async def _send(self, payload: dict) -> dict:
        """实际发请求(OpenAI 兼容图像生成 API)。强制 HTTP/1.1(部分网关与 HTTP/2 协商卡死)。

        测试子类覆盖注入假响应,不真连网。
        """
        import httpx

        url = self._base().rstrip("/") + "/v1/images/generations"
        headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {self._key()}",
        }
        async with httpx.AsyncClient(http1=True, http2=False,
                                     timeout=settings.media_timeout) as client:
            resp = await client.post(url, json=payload, headers=headers)
            if resp.status_code // 100 != 2:
                raise RuntimeError(f"图像生成返回非 2xx: {resp.status_code}")
            return resp.json()


class WanxImageGenerator(MediaGenerator):
    """阿里云通义万相文生图(provider=wanx 且配 key 时启用)。仅图像;其他类型返 None。

    DashScope 专有异步 API:提交任务(X-DashScope-Async)→ 轮询 task → 取图 URL → 下载转 b64。
    四步各抽为可覆写方法,测试子类注入假响应、不真连网。强制 HTTP/1.1。
    ⚠️ 出网会把(已脱敏的)prompt 发往第三方 —— 合规风险由配置方承担。
    """

    SUBMIT_PATH = "/api/v1/services/aigc/text2image/image-synthesis"
    TASK_PATH = "/api/v1/tasks/"

    def __init__(self, base_url=None, model_id=None, api_key=None):
        self._ov_base = base_url
        self._ov_model = model_id
        self._ov_key = api_key

    def _base(self): return self._ov_base or settings.media_base_url
    def _model(self): return self._ov_model or settings.media_model
    def _key(self): return self._ov_key or settings.media_api_key

    async def generate(self, asset_type: str, prompt: str) -> dict | None:
        if (asset_type or "").upper() not in ("IMAGE", "PICTUREBOOK"):
            return None
        task_id = await self._submit(prompt)
        if not task_id:
            return None
        for _ in range(settings.media_max_polls):
            status = await self._poll(task_id)
            state = (status.get("output", {}).get("task_status", "") or "").upper()
            if state == "SUCCEEDED":
                results = status.get("output", {}).get("results", [])
                url = results[0].get("url", "") if results else ""
                if not url:
                    return None
                data = await self._download(url)
                return {
                    "media_b64": base64.b64encode(data).decode("ascii"),
                    "mime_type": "image/png",
                    "ext": "png",
                }
            if state in ("FAILED", "CANCELED", "UNKNOWN"):
                raise RuntimeError(f"万相生成失败: {status.get('output', {}).get('message', state)}")
            await self._sleep(settings.media_poll_interval)
        raise RuntimeError("万相生成超时")

    async def _submit(self, prompt: str) -> str:
        """提交异步文生图任务,返回 task_id。"""
        import httpx

        url = self._base().rstrip("/") + self.SUBMIT_PATH
        headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {self._key()}",
            "X-DashScope-Async": "enable",
        }
        payload = {
            "model": self._model(),
            "input": {"prompt": prompt},
            "parameters": {"size": settings.media_size, "n": 1},
        }
        async with httpx.AsyncClient(http1=True, http2=False,
                                     timeout=settings.media_timeout) as client:
            resp = await client.post(url, json=payload, headers=headers)
            if resp.status_code // 100 != 2:
                raise RuntimeError(f"万相任务提交返回非 2xx: {resp.status_code}")
            return resp.json().get("output", {}).get("task_id", "")

    async def _poll(self, task_id: str) -> dict:
        """查询任务状态(返回完整 DashScope 响应体)。"""
        import httpx

        url = self._base().rstrip("/") + self.TASK_PATH + task_id
        headers = {"Authorization": f"Bearer {self._key()}"}
        async with httpx.AsyncClient(http1=True, http2=False,
                                     timeout=settings.media_timeout) as client:
            resp = await client.get(url, headers=headers)
            if resp.status_code // 100 != 2:
                raise RuntimeError(f"万相任务轮询返回非 2xx: {resp.status_code}")
            return resp.json()

    async def _download(self, url: str) -> bytes:
        """下载产物图片字节。"""
        import httpx

        async with httpx.AsyncClient(http1=True, http2=False,
                                     timeout=settings.media_timeout) as client:
            resp = await client.get(url)
            if resp.status_code // 100 != 2:
                raise RuntimeError(f"万相产物下载返回非 2xx: {resp.status_code}")
            return resp.content

    async def _sleep(self, seconds: float) -> None:
        """轮询间隔(抽出便于测试覆盖为 no-op)。"""
        import asyncio
        await asyncio.sleep(seconds)


class OpenAiVideoGenerator(MediaGenerator):
    """文生视频(provider=openai 且配 key 时启用)。仅 VIDEO;其他类型返 None(上层降级)。

    真实文生视频通常异步:提交任务 → 轮询状态 → 下载产物。三步各抽为可覆写方法,
    测试子类注入假响应、不真连网。强制 HTTP/1.1。
    base_url/model/api_key 可由注册表条目覆盖,否则取全局 settings.video_*。
    ⚠️ 出网会把(已脱敏的)prompt 发往第三方 —— 合规风险由配置方承担。
    """

    def __init__(self, base_url=None, model_id=None, api_key=None):
        self._ov_base = base_url
        self._ov_model = model_id
        self._ov_key = api_key

    def _base(self): return self._ov_base or settings.video_base_url
    def _model(self): return self._ov_model or settings.video_model
    def _key(self): return self._ov_key or settings.video_api_key

    async def generate(self, asset_type: str, prompt: str) -> dict | None:
        if (asset_type or "").upper() != "VIDEO":
            return None
        job_id = await self._submit(prompt)
        # 轮询直到完成 / 失败 / 超时
        for _ in range(settings.video_max_polls):
            status = await self._poll(job_id)
            state = status.get("status", "")
            if state in ("succeeded", "completed", "success"):
                url = status.get("url") or status.get("video_url", "")
                b64 = status.get("b64_json", "")
                if b64:
                    return {"media_b64": b64, "mime_type": "video/mp4", "ext": "mp4"}
                if url:
                    data = await self._download(url)
                    return {
                        "media_b64": base64.b64encode(data).decode("ascii"),
                        "mime_type": "video/mp4",
                        "ext": "mp4",
                    }
                return None
            if state in ("failed", "error", "cancelled"):
                raise RuntimeError(f"视频生成失败: {status.get('error', state)}")
            await self._sleep(settings.video_poll_interval)
        raise RuntimeError("视频生成超时")

    async def _submit(self, prompt: str) -> str:
        """提交生成任务,返回 job_id。"""
        import httpx

        url = self._base().rstrip("/") + "/v1/videos/generations"
        headers = {"Content-Type": "application/json",
                   "Authorization": f"Bearer {self._key()}"}
        payload = {"model": self._model(), "prompt": prompt}
        async with httpx.AsyncClient(http1=True, http2=False,
                                     timeout=settings.video_timeout) as client:
            resp = await client.post(url, json=payload, headers=headers)
            if resp.status_code // 100 != 2:
                raise RuntimeError(f"视频任务提交返回非 2xx: {resp.status_code}")
            return resp.json().get("id", "")

    async def _poll(self, job_id: str) -> dict:
        """查询任务状态。"""
        import httpx

        url = self._base().rstrip("/") + f"/v1/videos/generations/{job_id}"
        headers = {"Authorization": f"Bearer {self._key()}"}
        async with httpx.AsyncClient(http1=True, http2=False,
                                     timeout=settings.video_timeout) as client:
            resp = await client.get(url, headers=headers)
            if resp.status_code // 100 != 2:
                raise RuntimeError(f"视频任务轮询返回非 2xx: {resp.status_code}")
            return resp.json()

    async def _download(self, url: str) -> bytes:
        """下载产物字节。"""
        import httpx

        async with httpx.AsyncClient(http1=True, http2=False,
                                     timeout=settings.video_timeout) as client:
            resp = await client.get(url)
            if resp.status_code // 100 != 2:
                raise RuntimeError(f"视频产物下载返回非 2xx: {resp.status_code}")
            return resp.content

    async def _sleep(self, seconds: float) -> None:
        """轮询间隔等待(抽出便于测试覆盖为 no-op)。"""
        import asyncio
        await asyncio.sleep(seconds)


class CompositeMediaGenerator(MediaGenerator):
    """按类型分发到不同真实适配器:图像→image_gen,视频→video_gen,其余→fallback(mock)。"""

    def __init__(self, image_gen=None, video_gen=None, fallback=None):
        self.image_gen = image_gen
        self.video_gen = video_gen
        self.fallback = fallback or MockMediaGenerator()

    async def generate(self, asset_type: str, prompt: str) -> dict | None:
        t = (asset_type or "").upper()
        if t in ("IMAGE", "PICTUREBOOK") and self.image_gen is not None:
            return await self.image_gen.generate(asset_type, prompt)
        if t == "VIDEO" and self.video_gen is not None:
            return await self.video_gen.generate(asset_type, prompt)
        # 音频等无真实适配器的类型走 mock 占位
        return await self.fallback.generate(asset_type, prompt)


def get_media_generator() -> MediaGenerator:
    if settings.media_provider == "wanx" and settings.media_api_key:
        image_gen = WanxImageGenerator()
    elif settings.media_provider == "openai" and settings.media_api_key:
        image_gen = OpenAiImageGenerator()
    else:
        image_gen = None
    video_gen = (OpenAiVideoGenerator()
                 if settings.video_provider == "openai" and settings.video_api_key else None)
    if image_gen is None and video_gen is None:
        return MockMediaGenerator()   # 全 mock(默认零外联)
    return CompositeMediaGenerator(image_gen=image_gen, video_gen=video_gen)


def _resolve_key(api_key_ref):
    """注册表别名 → env SELLM_MODELKEY_<REF> 真实 key(与 llm._resolve_key 对齐)。"""
    if not api_key_ref:
        return None
    import os
    return os.environ.get("SELLM_MODELKEY_" + api_key_ref.strip().upper()) or None


def get_media_generator_for(model_entry, asset_type: str) -> MediaGenerator:
    """据路由选中的注册表条目建媒体生成器(图/视频);条目缺失/缺key/不支持的模态 → 回退 get_media_generator()。

    provider=wanx → 万相文生图;provider=openai-compatible → OpenAI 兼容(图按 IMAGE、视频按 VIDEO)。
    AUDIO 等暂无真实适配器 → 回退(mock 占位)。base_url/model_id/key 来自注册表条目。
    """
    if not model_entry:
        return get_media_generator()
    provider = model_entry.get("provider")
    key = _resolve_key(model_entry.get("apiKeyRef"))
    base_url = model_entry.get("baseUrl")
    model_id = model_entry.get("modelId")
    if not (key and base_url and model_id):
        return get_media_generator()   # 缺 key/地址 → 回退(默认 mock,不外联)

    t = (asset_type or "").upper()
    if t in ("IMAGE", "PICTUREBOOK"):
        if provider == "wanx":
            return CompositeMediaGenerator(image_gen=WanxImageGenerator(base_url, model_id, key))
        if provider == "openai-compatible":
            return CompositeMediaGenerator(image_gen=OpenAiImageGenerator(base_url, model_id, key))
    elif t == "VIDEO":
        if provider == "openai-compatible":
            return CompositeMediaGenerator(video_gen=OpenAiVideoGenerator(base_url, model_id, key))
    # AUDIO / 不支持的 provider → 回退
    return get_media_generator()
