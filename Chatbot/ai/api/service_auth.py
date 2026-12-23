"""Java → Flask 服务间鉴权。

AI 服务默认只监听本机，但仅依赖网络位置不是权限边界。除健康检查外，
所有接口都必须携带与环境变量 AI_SERVICE_TOKEN 一致的请求头。
未配置令牌时按失败关闭处理，避免部署时忘记配置而裸奔。
"""
from __future__ import annotations

import hmac
import os
from functools import wraps
from typing import Callable

from flask import jsonify, request

SERVICE_TOKEN_HEADER = "X-AI-Service-Token"


def _configured_token() -> str:
    return os.getenv("AI_SERVICE_TOKEN", "").strip()


def token_matches(provided: str | None, expected: str | None = None) -> bool:
    """使用常量时间比较，避免简单的计时侧信道；空令牌永不通过。"""
    expected_value = (_configured_token() if expected is None else expected) or ""
    provided_value = provided or ""
    if not expected_value or not provided_value:
        return False
    return hmac.compare_digest(provided_value.encode("utf-8"), expected_value.encode("utf-8"))


def require_service_token(view: Callable):
    @wraps(view)
    def wrapped(*args, **kwargs):
        if not _configured_token():
            return jsonify({
                "success": False,
                "code": 503,
                "error": "AI 服务未配置服务间令牌",
                "message": "AI 服务未配置服务间令牌",
            }), 503
        if not token_matches(request.headers.get(SERVICE_TOKEN_HEADER)):
            return jsonify({
                "success": False,
                "code": 401,
                "error": "未授权的服务调用",
                "message": "未授权的服务调用",
            }), 401
        return view(*args, **kwargs)

    return wrapped
