"""
测试工单查看工具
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


def test_ticket_service():
    """测试工单服务"""
    print("=" * 60)
    print("工单查看工具测试")
    print("=" * 60)
    
    # 初始化工单服务
    ticket_service = TicketService()
    
    # 测试工单编号 (请替换为实际的工单编号)
    test_ticket_no = "T20260402134939-D330A866"  # 使用工单编号
    
    print(f"\n查询工单编号：{test_ticket_no}")
    print("-" * 60)
    
    # 查询工单
    ticket_data = ticket_service.get_ticket_by_ticket_no(test_ticket_no)
    
    if ticket_data:
        # 格式化输出
        formatted_info = ticket_service.format_ticket_info(ticket_data)
        print(formatted_info)
    else:
        print(f"未找到工单：{test_ticket_no}")
        print("\n提示：请确保数据库中存在该工单记录")
    
    print("\n" + "=" * 60)

if __name__ == "__main__":
    test_ticket_service()
