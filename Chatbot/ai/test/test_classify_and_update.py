"""
测试工单分类并更新数据库
"""
import sys
import os
import requests

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

from ai.handler.ticket_service import TicketService

def test_full_flow():
    """测试完整的分类 + 更新流程"""
    print("=" * 60)
    print("工单自动分类 + 数据库更新测试")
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
        print(f"❌ 未找到工单：{test_ticket_no}")
        return
    
    description = ticket_data.get('description', '')
    current_category = ticket_data.get('category', 'None')
    
    print(f"\n当前分类：{current_category}")
    print(f"工单描述：{description}")
    print("-" * 60)
    
    # 自动分类
    print("\n正在进行 AI 自动分类...")
    attachments = ticket_data.get('attachments_with_content', [])
    category = ticket_service.auto_classify_ticket(description, attachments)
    
    if category:
        print(f"\n✅ AI 分类结果：【{category}】")
        
        # 测试调用 Java API 更新数据库
        print("\n正在调用 Java API 更新数据库...")
        java_api_url = "http://localhost:8080/ticket/auto-classify"
        
        try:
            response = requests.post(java_api_url, json={"ticketNo": test_ticket_no}, timeout=10)
            
            if response.status_code == 200:
                result = response.json()
                if result.get('code') == 200:
                    print(f"✅ 数据库更新成功！新分类：{result.get('data')}")
                    
                    # 重新查询验证
                    print("\n重新查询工单验证...")
                    new_ticket_data = ticket_service.get_ticket_by_ticket_no(test_ticket_no)
                    if new_ticket_data:
                        new_category = new_ticket_data.get('category', 'None')
                        print(f"✅ 数据库中当前分类：【{new_category}】")
                        
                        if new_category == category:
                            print("\n🎉 分类已成功写入数据库！")
                        else:
                            print(f"\n⚠️  警告：分类不一致 (期望:{category}, 实际:{new_category})")
                else:
                    print(f"❌ API 返回错误：{result.get('message')}")
            else:
                print(f"❌ HTTP 请求失败：{response.status_code}")
                
        except requests.exceptions.ConnectionError:
            print("❌ 无法连接到 Java API，请确保后端服务已启动 (localhost:8080)")
        except Exception as e:
            print(f"❌ 调用失败：{e}")
    else:
        print("\n❌ 分类失败")
    
    print("\n" + "=" * 60)

if __name__ == "__main__":
    test_full_flow()
