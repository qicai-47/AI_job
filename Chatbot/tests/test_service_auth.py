import os

import pytest

from ai.api.service_auth import SERVICE_TOKEN_HEADER, token_matches


def test_token_matches_requires_non_empty_equal_values():
    assert token_matches("abc", "abc") is True
    assert token_matches("abc", "abcd") is False
    assert token_matches("", "") is False
    assert token_matches(None, "abc") is False
    assert token_matches("abc", "") is False


def test_service_routes_reject_missing_or_wrong_token_and_accept_shared_token(monkeypatch):
    # 在设置测试令牌后再导入服务；模块导入会构造真实客户端对象，但不会调用模型。
    monkeypatch.setenv("AI_SERVICE_TOKEN", "test-service-token")
    import ai.api.service as service

    client = service.app.test_client()
    assert client.get("/health").status_code == 200
    for method, path in [
        ("post", "/api/classify-ticket"),
        ("post", "/ai/chat"),
        ("get", "/ai/history"),
        ("delete", "/ai/history"),
        ("put", "/ai/history/rename"),
    ]:
        response = getattr(client, method)(path, json={})
        assert response.status_code == 401, path
        assert response.get_json()["success"] is False

    wrong = client.post("/api/classify-ticket", json={"ticket_no": "T1"},
                        headers={SERVICE_TOKEN_HEADER: "wrong"})
    assert wrong.status_code == 401

    # 带正确令牌后能进入业务函数（这里参数为空，应得到业务 400，而不是鉴权 401）。
    allowed = client.post("/api/classify-ticket", json={},
                          headers={SERVICE_TOKEN_HEADER: "test-service-token"})
    assert allowed.status_code == 400


def test_service_fails_closed_when_token_is_not_configured(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_TOKEN", "")
    import ai.api.service as service

    response = service.app.test_client().post("/ai/chat", json={},
                                              headers={SERVICE_TOKEN_HEADER: "anything"})
    assert response.status_code == 503
    assert response.get_json()["success"] is False
