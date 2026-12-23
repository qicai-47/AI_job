from ai.handler.ticket_service import (
    ALLOWED_TICKET_CATEGORIES,
    TicketService,
    normalize_ticket_category,
)
from ai.model.factory import ChatModelFactory


class _FakeChain:
    def __init__(self, output):
        self.output = output

    def invoke(self, _payload):
        return self.output


def _service_with_output(output):
    service = object.__new__(TicketService)
    service._classification_chain = _FakeChain(output)
    return service


def test_taxonomy_has_exactly_ten_unique_categories():
    assert len(ALLOWED_TICKET_CATEGORIES) == 10
    assert len(set(ALLOWED_TICKET_CATEGORIES)) == 10


def test_model_output_is_normalized_and_validated():
    assert normalize_ticket_category(" 产品质量问题。 ") == "产品质量问题"
    assert normalize_ticket_category("“退换货服务”") == "退换货服务"
    assert normalize_ticket_category("这个应该算退款") is None
    assert normalize_ticket_category("产品质量问题、退换货服务") is None
    assert normalize_ticket_category(None) is None
    assert normalize_ticket_category("产品质量问题\n退换货服务") is None


def test_classification_returns_only_whitelisted_label():
    assert _service_with_output("物流配送").auto_classify_ticket("快递停滞") == "物流配送"
    assert _service_with_output("物流配送。").auto_classify_ticket("快递停滞") == "物流配送"


def test_classification_rejects_freeform_or_unknown_model_output():
    assert _service_with_output("我认为这是物流配送问题").auto_classify_ticket("快递停滞") is None
    assert _service_with_output("其他").auto_classify_ticket("未知") is None
    assert _service_with_output("").auto_classify_ticket("未知") is None


def test_classification_model_uses_low_temperature(monkeypatch):
    # 构造函数只创建客户端配置，不发网络请求。
    monkeypatch.setenv("DASHSCOPE_API_KEY", "test-only-placeholder")
    assert float(ChatModelFactory(temperature=0.0).temperature) == 0.0
    assert float(ChatModelFactory().temperature) == 0.7
