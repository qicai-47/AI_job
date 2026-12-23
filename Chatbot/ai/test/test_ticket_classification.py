"""
测试工单自动分类功能
"""
import sys
import os

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

# 添加 Chatbot 目录到路径
CHATBOT_ROOT = os.path.dirname(AGENT_ROOT)
sys.path.insert(0, CHATBOT_ROOT)

from ai.handler.ticket_service import TicketService

def test_classification():
    """测试工单自动分类"""
    print("=" * 60)
    print("工单自动分类测试")
    print("=" * 60)
    
    # 初始化工单服务
    ticket_service = TicketService()
    
    # 测试工单编号
    test_ticket_no = "T20260402134939-D330A866"
    
    print(f"\n查询工单编号：{test_ticket_no}")
    print("-" * 60)
    
    # 查询工单
    ticket_data = ticket_service.get_ticket_by_ticket_no(test_ticket_no)
    
    if not ticket_data:
        print(f"未找到工单：{test_ticket_no}")
        return
    
    description = ticket_data.get('description', '')
    print(f"\n工单描述：{description}")
    print("-" * 60)
    
    # 自动分类
    print("\n正在进行 AI 自动分类...")
    category = ticket_service.auto_classify_ticket(description, ticket_data.get('attachments_with_content', []))
    
    if category:
        print(f"\n✅ 分类结果：【{category}】")
    else:
        print("\n❌ 分类失败")
    
    print("\n" + "=" * 60)

if __name__ == "__main__":
    test_classification()
