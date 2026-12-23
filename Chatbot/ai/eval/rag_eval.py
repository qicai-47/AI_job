"""
RAG 检索评测脚本（只测检索证据是否找回，不调用聊天模型，也不评价生成答案质量）

用法（在 Chatbot 目录下）：
    python ai/eval/rag_eval.py
    python ai/eval/rag_eval.py --output ai/eval/results/rag_eval_baseline.json

说明：
- 读取 eval/questions.json 中的问题；
- 使用当前 Chroma 向量库和相似度阈值检索，参数与线上检索器一致（当前 k=3, threshold=0.3）；
- 对可回答问题：expected_any 任一关键词出现在召回文本中记为命中；
- 对资料库未覆盖的问题（expected_empty=true）：阈值过滤后未返回任何片段记为正确拒答/无证据；
- 本脚本的题集为围绕示例文档自建的评测集，不是生产流量或独立金标准。
"""
import argparse
import json
import os
import sys
import time
from datetime import datetime, timezone

# 添加 Chatbot 目录到 sys.path
CHATBOT_ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, CHATBOT_ROOT)

from ai.rag.vector_store import VectorStoreService


def main():
    parser = argparse.ArgumentParser(description="Run retrieval-only RAG evaluation")
    parser.add_argument("--questions", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "questions.json"))
    parser.add_argument("--output", default="")
    args = parser.parse_args()
    questions_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "questions.json")
    questions_path = args.questions
    with open(questions_path, "r", encoding="utf-8") as file:
        questions = json.load(file)

    retriever = VectorStoreService().get_retriever()
    answerable_total = 0
    hits = 0
    unanswerable_total = 0
    correct_empty = 0
    records = []

    for item in questions:
        started = time.perf_counter()
        docs = retriever.invoke(item["question"])
        elapsed_ms = round((time.perf_counter() - started) * 1000, 1)
        merged = "\n".join(doc.page_content for doc in docs)
        record = {"id": item["id"], "category": item.get("category", ""), "question": item["question"],
                  "retrieved": len(docs), "latency_ms": elapsed_ms}
        if item.get("expected_empty"):
            unanswerable_total += 1
            matched = len(docs) == 0
            correct_empty += 1 if matched else 0
            mark = "NO_EVIDENCE" if matched else "EVIDENCE_RETURNED"
            record.update({"type": "unanswerable", "correct_no_evidence": matched})
        else:
            answerable_total += 1
            keywords = item.get("expected_any", [])
            matched = any(keyword in merged for keyword in keywords)
            hits += 1 if matched else 0
            mark = "HIT" if matched else "MISS"
            record.update({"type": "answerable", "hit": matched,
                           "matched_keywords": [k for k in keywords if k in merged]})
        records.append(record)
        print(f"[{mark}] Q{item['id']}: {item['question']} ({len(docs)} docs, {elapsed_ms} ms)")

    hit_rate = (hits / answerable_total * 100) if answerable_total else 0
    empty_rate = (correct_empty / unanswerable_total * 100) if unanswerable_total else 0
    print(f"\n可回答问题检索命中率: {hits}/{answerable_total} = {hit_rate:.1f}%")
    print(f"无依据问题正确返回无证据: {correct_empty}/{unanswerable_total} = {empty_rate:.1f}%")
    print("注意：仅评价检索命中；命中关键词不等于生成答案正确。")
    report = {
        "evaluated_at_utc": datetime.now(timezone.utc).isoformat(),
        "dataset": os.path.relpath(questions_path, CHATBOT_ROOT).replace("\\", "/"),
        "evaluation_type": "retrieval_only_keyword_hit_and_empty_evidence",
        "total_questions": len(questions),
        "answerable": {"total": answerable_total, "hits": hits, "hit_rate_percent": round(hit_rate, 1)},
        "unanswerable": {"total": unanswerable_total, "correct_no_evidence": correct_empty,
                         "no_evidence_rate_percent": round(empty_rate, 1)},
        "average_retrieval_latency_ms": round(sum(r["latency_ms"] for r in records) / len(records), 1),
        "records": records,
    }
    if args.output:
        output_path = os.path.abspath(args.output)
        os.makedirs(os.path.dirname(output_path), exist_ok=True)
        with open(output_path, "w", encoding="utf-8") as file:
            json.dump(report, file, ensure_ascii=False, indent=2)
        print(f"报告已保存：{output_path}")


if __name__ == "__main__":
    main()
