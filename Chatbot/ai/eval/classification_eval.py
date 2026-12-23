"""在自建场景题上评估工单自动分类（10 类）的实际模型输出。

用法（在 Chatbot 目录下）：
    python ai/eval/classification_eval.py --output ai/eval/results/classification_eval_baseline.json

说明：
- 用例为围绕分类规则自建的合成场景，不代表真实业务分布或生产准确率；
- 评价完整分类链 + 白名单校验后的结果；非法输出按错误计并单独统计；
- 指标：Accuracy、Macro-F1、每类 precision/recall/F1、混淆矩阵、平均/P95 延迟。
"""
import argparse
import json
import os
import sys
import time
from datetime import datetime, timezone

CHATBOT_ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, CHATBOT_ROOT)

from ai.handler.ticket_service import ALLOWED_TICKET_CATEGORIES, TicketService, normalize_ticket_category


def main():
    parser = argparse.ArgumentParser(description="Evaluate LLM ticket classification on a synthetic labeled set")
    parser.add_argument("--cases", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "classification_cases.json"))
    parser.add_argument("--output", default="")
    args = parser.parse_args()
    with open(args.cases, "r", encoding="utf-8") as f:
        cases = json.load(f)

    labels = list(ALLOWED_TICKET_CATEGORIES)
    service = TicketService()
    chain = service._build_classification_chain()
    if chain is None:
        raise RuntimeError("classification chain is not ready (check DASHSCOPE_API_KEY/model configuration)")

    records = []
    confusion = {actual: {pred: 0 for pred in labels + ["<invalid>"]} for actual in labels}
    latencies = []
    for case in cases:
        started = time.perf_counter()
        try:
            raw = chain.invoke({"description": case["description"], "attachments": "无"})
            latency_ms = round((time.perf_counter() - started) * 1000, 1)
            latencies.append(latency_ms)
            pred = normalize_ticket_category(raw)
            display_pred = pred if pred is not None else "<invalid>"
            error = None
        except Exception as exc:  # 单条模型调用失败也计入错误，不隐藏失败样本
            raw = None
            latency_ms = round((time.perf_counter() - started) * 1000, 1)
            latencies.append(latency_ms)
            pred = None
            display_pred = "<error>"
            error = f"{type(exc).__name__}: {str(exc)[:300]}"
        expected = case["expected"]
        correct = pred == expected
        confusion.setdefault(expected, {}).setdefault(display_pred, 0)
        confusion[expected][display_pred] += 1
        records.append({"id": case["id"], "description": case["description"], "expected": expected,
                        "raw_output": raw, "predicted": pred, "correct": correct,
                        "latency_ms": latency_ms, "error": error})
        print(f"[{'OK' if correct else 'MISS'}] Q{case['id']}: expected={expected} pred={display_pred} raw={raw!r} {latency_ms} ms")

    total = len(records)
    correct_count = sum(1 for r in records if r["correct"])
    invalid_count = sum(1 for r in records if r["predicted"] is None)
    per_class = {}
    for label in labels:
        tp = sum(1 for r in records if r["expected"] == label and r["predicted"] == label)
        fp = sum(1 for r in records if r["expected"] != label and r["predicted"] == label)
        fn = sum(1 for r in records if r["expected"] == label and r["predicted"] != label)
        precision = tp / (tp + fp) if tp + fp else 0.0
        recall = tp / (tp + fn) if tp + fn else 0.0
        f1 = 2 * precision * recall / (precision + recall) if precision + recall else 0.0
        per_class[label] = {"support": tp + fn, "tp": tp, "precision": round(precision, 4),
                            "recall": round(recall, 4), "f1": round(f1, 4)}
    macro_f1 = sum(v["f1"] for v in per_class.values()) / len(labels)
    sorted_lat = sorted(latencies)
    p95 = sorted_lat[min(len(sorted_lat) - 1, int(0.95 * len(sorted_lat) + 0.999999) - 1)]
    accuracy = correct_count / total if total else 0.0
    print(f"\nAccuracy: {correct_count}/{total} = {accuracy * 100:.1f}%")
    print(f"Macro-F1: {macro_f1:.4f}")
    print(f"Invalid/error outputs: {invalid_count}/{total}")
    print(f"Average latency: {sum(latencies)/len(latencies):.1f} ms; P95: {p95:.1f} ms")
    print("注意：这是自建合成评测，样本量小，不等同于真实工单生产准确率。")
    report = {
        "evaluated_at_utc": datetime.now(timezone.utc).isoformat(),
        "dataset": os.path.relpath(os.path.abspath(args.cases), CHATBOT_ROOT).replace("\\", "/"),
        "evaluation_type": "synthetic_balanced_classification_chain_with_whitelist_validation",
        "total": total, "correct": correct_count, "accuracy": round(accuracy, 4),
        "macro_f1": round(macro_f1, 4), "invalid_or_error_outputs": invalid_count,
        "average_latency_ms": round(sum(latencies) / len(latencies), 1), "p95_latency_ms": p95,
        "per_class": per_class, "confusion_matrix": confusion, "records": records,
    }
    if args.output:
        output_path = os.path.abspath(args.output)
        os.makedirs(os.path.dirname(output_path), exist_ok=True)
        with open(output_path, "w", encoding="utf-8") as f:
            json.dump(report, f, ensure_ascii=False, indent=2)
        print(f"报告已保存：{output_path}")


if __name__ == "__main__":
    main()
