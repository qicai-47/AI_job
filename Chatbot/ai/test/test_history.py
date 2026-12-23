"""
历史对话功能测试脚本
"""
import sys
import os

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AGENT_ROOT)

from ai.rag.rag_service import RagSummarizeService

def test_history():
    """测试历史对话功能"""
    print("=" * 60)
    print("历史对话功能测试")
    print("=" * 60)
    
    # 初始化 RAG 服务
    rag = RagSummarizeService()
    
    # 测试用户 ID
    user_id = "test_user_001"
    ai_id = "ai_assistant"
    
    print(f"\n用户 ID: {user_id}")
    print(f"AI ID: {ai_id}")
    print("-" * 60)
    
    # 第一次对话（创建新会话）
    print("\n【第 1 轮对话】")
    question1 = "你好，请介绍一下你自己"
    print(f"用户：{question1}")
    
    conv_id, response = rag.query(question1, user_id=user_id, ai_id=ai_id)
    print(f"AI: {response}")
    print(f"会话 ID: {conv_id}")
    
    # 继续同一会话
    print("\n【第 2 轮对话】- 同一会话")
    question2 = "你能做什么？"
    print(f"用户：{question2}")
    
    conv_id, response = rag.query(question2, user_id=user_id, ai_id=ai_id, conversation_id=conv_id)
    print(f"AI: {response}")
    
    # 新会话
    print("\n【第 3 轮对话】- 新会话")
    question3 = "今天天气怎么样？"
    print(f"用户：{question3}")
    
    new_conv_id, response = rag.query(question3, user_id=user_id, ai_id=ai_id)
    print(f"AI: {response}")
    print(f"新会话 ID: {new_conv_id}")
    
    print("\n" + "=" * 60)
    print("测试完成！")
    print(f"共创建了 2 个会话")
    print("=" * 60)

if __name__ == "__main__":
    try:
        test_history()
    except Exception as e:
        print(f"\n❌ 测试失败：{e}")
        import traceback
        traceback.print_exc()
