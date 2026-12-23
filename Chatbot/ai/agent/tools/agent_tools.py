from langchain.tools import tool
from pydantic import BaseModel, Field
from ai.handler.config_handler import rag_config
from ai.rag.rag_service import RagSummarizeService
from ai.handler.ticket_service import TicketService

# 初始化 RAG 总结服务
_rag_service = RagSummarizeService()

# 初始化售后工单服务
_ticket_service = TicketService()


class RagSummarizeInput(BaseModel):
    query: str = Field(description="用户问题或查询语句")

@tool("rag_summarize", args_schema=RagSummarizeInput)
def rag_summarize(query: str) -> str:
    """
    从向量存储中检索参考资料并生成回答
    """
    # 如果传入的是字典或JSON字符串，提取 query 字段
    if isinstance(query, dict):
        query = query.get('query', '')
    elif isinstance(query, str) and query.strip().startswith('{'):
        import json
        try:
            query = json.loads(query).get('query', '')
        except:
            pass
    
    # 注意：此工具用于 Agent 内部调用，不记录历史对话
    # 历史对话在 API 层面记录
    return _rag_service.query(query)[1]


class ReportInput(BaseModel):
    topic: str = Field(description="报告主题")

@tool("report", args_schema=ReportInput)
def report(topic: str) -> str:
    """
    生成结构化报告
    """
    # 如果传入的是字典或JSON字符串，提取 topic 字段
    if isinstance(topic, dict):
        topic = topic.get('topic', '')
    elif isinstance(topic, str) and topic.strip().startswith('{'):
        import json
        try:
            topic = json.loads(topic).get('topic', '')
        except:
            pass
    
    # 注意：此工具用于 Agent 内部调用，不记录历史对话
    return _rag_service.query(f"请生成一个关于{topic}的详细报告")[1]


class ViewTicketInput(BaseModel):
    ticket_no: str = Field(description="售后工单编号 (如 T20260402134939-D330A866)")

@tool("view_ticket", args_schema=ViewTicketInput)
def view_ticket(ticket_no: str) -> str:
    """
    查看售后工单详情，包括附件信息
    """
    # 如果传入的是字典或JSON字符串，提取 ticket_no 字段
    if isinstance(ticket_no, dict):
        ticket_no = ticket_no.get('ticket_no', '')
    elif isinstance(ticket_no, str) and ticket_no.strip().startswith('{'):
        import json
        try:
            ticket_no = json.loads(ticket_no).get('ticket_no', '')
        except:
            pass
    
    ticket_data = _ticket_service.get_ticket_by_ticket_no(ticket_no)
    if not ticket_data:
        return f"未找到售后工单编号为 {ticket_no} 的工单"
    
    return _ticket_service.format_ticket_info(ticket_data)


class ClassifyTicketInput(BaseModel):
    ticket_no: str = Field(description="售后工单编号 (如 T20260402134939-D330A866)")

@tool("classify_ticket", args_schema=ClassifyTicketInput)
def classify_ticket(ticket_no: str) -> str:
    """
    使用 AI 自动分析售后工单内容并生成分类标签
    """
    # 如果传入的是字典或JSON字符串，提取 ticket_no 字段
    if isinstance(ticket_no, dict):
        ticket_no = ticket_no.get('ticket_no', '')
    elif isinstance(ticket_no, str) and ticket_no.strip().startswith('{'):
        import json
        try:
            ticket_no = json.loads(ticket_no).get('ticket_no', '')
        except:
            pass
    
    ticket_data = _ticket_service.get_ticket_by_ticket_no(ticket_no)
    if not ticket_data:
        return f"未找到售后工单编号为 {ticket_no} 的工单"
    
    description = ticket_data.get('description', '')
    attachments = ticket_data.get('attachments_with_content', [])
    
    if not description:
        return "售后工单描述为空，无法分类"
    
    category = _ticket_service.auto_classify_ticket(description, attachments)
    
    if category:
        return f"AI 分析结果：该售后工单应分类为【{category}】"
    else:
        return "售后工单分类失败，请稍后重试"


@tool
def get_handlers(dummy: str = "") -> str:
    """
    获取所有售后处理员列表，包括姓名、部门、擅长领域、当前工单数和状态
    """
    import pymysql
    from ai.handler.config_handler import mysql_config
    
    try:
        conn = pymysql.connect(
            host=mysql_config['host'],
            user=mysql_config['user'],
            password=mysql_config['password'],
            database=mysql_config['database'],
            charset=mysql_config['charset'],
            cursorclass=pymysql.cursors.DictCursor
        )
        cursor = conn.cursor()
        
        cursor.execute('''
            SELECT th.id, th.name, th.department, th.specialty, 
                   th.current_tickets, th.max_tickets, th.is_available,
                   th.rating, th.completed_count,
                   u.username as account
            FROM ticket_handler th
            LEFT JOIN user u ON th.user_id = u.id
            ORDER BY th.id
        ''')
        
        handlers = cursor.fetchall()
        conn.close()
        
        if not handlers:
            return "暂无售后处理员数据"
        
        result = []
        for h in handlers:
            status = "可用" if h['is_available'] == 1 else "不可用"
            result.append(
                f"ID: {h['id']}, 姓名: {h['name']}, 账号: {h['account']}, "
                f"部门: {h['department'] or '未设置'}, 擅长: {h['specialty'] or '未设置'}, "
                f"工单: {h['current_tickets']}/{h['max_tickets']}, "
                f"评分: {h['rating']}, 已完成: {h['completed_count']}, 状态: {status}"
            )
        
        return "售后处理员列表：\n" + "\n".join(result)
    except Exception as e:
        return f"获取处理员列表失败：{str(e)}"


@tool
def analyze_pending_tickets(priority: str = "") -> str:
    """
    分析待处理售后工单，按优先级排序并提供处理建议
    :param priority: 可选的优先级筛选条件（紧急/高/中/低）
    :return: 待处理售后工单分析报告
    """
    # 如果传入的是字典或JSON字符串，提取 priority 字段
    if isinstance(priority, dict):
        priority = priority.get('priority', '')
    elif isinstance(priority, str) and priority.strip().startswith('{'):
        import json
        try:
            priority = json.loads(priority).get('priority', '')
        except:
            priority = ''
    
    import pymysql
    from ai.handler.config_handler import mysql_config
    
    try:
        conn = pymysql.connect(
            host=mysql_config['host'],
            user=mysql_config['user'],
            password=mysql_config['password'],
            database=mysql_config['database'],
            charset=mysql_config['charset'],
            cursorclass=pymysql.cursors.DictCursor
        )
        cursor = conn.cursor()
        
        # 查询待处理售后工单
        if priority:
            cursor.execute('''
                SELECT ticket_no, description as title, priority, category, submit_time, contact_name
                FROM ticket 
                WHERE status IN ('待处理', '待派单', 'pending')
                AND priority = %s
                ORDER BY FIELD(priority, '紧急', '高', '中', '低'), submit_time ASC
                LIMIT 10
            ''', (priority,))
        else:
            cursor.execute('''
                SELECT ticket_no, description as title, priority, category, submit_time, contact_name
                FROM ticket 
                WHERE status IN ('待处理', '待派单', 'pending')
                ORDER BY FIELD(priority, '紧急', '高', '中', '低'), submit_time ASC
                LIMIT 10
            ''')
        
        tickets = cursor.fetchall()
        conn.close()
        
        if not tickets:
            return "当前没有待处理的售后工单"
        
        result = [f"📊 待处理售后工单分析（共{len(tickets)}个）\n"]
        
        # 统计优先级分布
        priority_count = {}
        for t in tickets:
            p = t.get('priority', '中')
            priority_count[p] = priority_count.get(p, 0) + 1
        
        result.append("【优先级分布】")
        for p in ['紧急', '高', '中', '低']:
            if p in priority_count:
                result.append(f"  {p}: {priority_count[p]}个")
        
        result.append("\n【建议优先处理】")
        for i, t in enumerate(tickets[:5], 1):
            hours_ago = None
            if t.get('submit_time'):
                from datetime import datetime
                submit_time = t['submit_time']
                if isinstance(submit_time, str):
                    submit_time = datetime.fromisoformat(submit_time)
                hours_ago = (datetime.now() - submit_time).total_seconds() / 3600
            
            wait_info = f"（已等待{hours_ago:.1f}小时）" if hours_ago else ""
            result.append(
                f"{i}. {t['ticket_no']} - {t.get('priority', '中')}优先级 "
                f"{wait_info}\n"
                f"   分类: {t.get('category', '未分类')} | 联系人: {t.get('contact_name', '未知')}\n"
                f"   描述: {(t.get('description', '') or '')[:50]}..."
            )
        
        return "\n".join(result)
    except Exception as e:
        return f"分析失败：{str(e)}"


@tool
def weekly_ticket_summary(days: str = "7") -> str:
    """总结最近N天的工单情况"""
    try:
        days = int(days)
    except:
        days = 7
    
    import pymysql
    from ai.handler.config_handler import mysql_config
    from datetime import datetime, timedelta
    
    try:
        conn = pymysql.connect(
            host=mysql_config['host'],
            user=mysql_config['user'],
            password=mysql_config['password'],
            database=mysql_config['database'],
            charset=mysql_config['charset'],
            cursorclass=pymysql.cursors.DictCursor
        )
        cursor = conn.cursor()
        
        start_date = datetime.now() - timedelta(days=days)
        
        # 总售后工单数
        cursor.execute('''
            SELECT COUNT(*) as total FROM ticket WHERE submit_time >= %s
        ''', (start_date,))
        total = cursor.fetchone()['total']
        
        # 按状态统计
        cursor.execute('''
            SELECT status, COUNT(*) as count FROM ticket 
            WHERE submit_time >= %s GROUP BY status
        ''', (start_date,))
        status_stats = cursor.fetchall()
        
        # 按优先级统计
        cursor.execute('''
            SELECT priority, COUNT(*) as count FROM ticket 
            WHERE submit_time >= %s GROUP BY priority
        ''', (start_date,))
        priority_stats = cursor.fetchall()
        
        # 按分类统计
        cursor.execute('''
            SELECT category, COUNT(*) as count FROM ticket 
            WHERE submit_time >= %s AND category IS NOT NULL 
            GROUP BY category ORDER BY count DESC LIMIT 5
        ''', (start_date,))
        category_stats = cursor.fetchall()
        
        conn.close()
        
        result = [f"📈 最近{days}天售后工单总结\n"]
        result.append(f"总售后工单数：{total}个\n")
        
        result.append("【按状态分布】")
        for s in status_stats:
            result.append(f"  {s['status']}: {s['count']}个")
        
        result.append("\n【按优先级分布】")
        for p in priority_stats:
            result.append(f"  {p['priority']}: {p['count']}个")
        
        if category_stats:
            result.append("\n【热门分类 TOP 5】")
            for c in category_stats:
                result.append(f"  {c['category']}: {c['count']}个")
        
        return "\n".join(result)
    except Exception as e:
        return f"统计失败：{str(e)}"


@tool
def urgent_tickets(dummy: str = "") -> str:
    """
    查看所有紧急售后工单
    :return: 紧急售后工单列表
    """
    import pymysql
    from ai.handler.config_handler import mysql_config
    
    try:
        conn = pymysql.connect(
            host=mysql_config['host'],
            user=mysql_config['user'],
            password=mysql_config['password'],
            database=mysql_config['database'],
            charset=mysql_config['charset'],
            cursorclass=pymysql.cursors.DictCursor
        )
        cursor = conn.cursor()
        
        cursor.execute('''
            SELECT ticket_no, description as title, priority, category, submit_time, 
                   contact_name, status, current_handler_name
            FROM ticket 
            WHERE priority = '紧急' AND status NOT IN ('已解决', '已关闭')
            ORDER BY submit_time ASC
        ''')
        
        tickets = cursor.fetchall()
        conn.close()
        
        if not tickets:
            return "✅ 当前没有紧急售后工单"
        
        result = [f"⚠️ 紧急售后工单列表（共{len(tickets)}个）\n"]
        
        for i, t in enumerate(tickets, 1):
            handler = t.get('current_handler_name') or '未分配'
            result.append(
                f"{i}. {t['ticket_no']} - {t.get('status', '待处理')}\n"
                f"   联系人: {t.get('contact_name', '未知')} | 处理人: {handler}\n"
                f"   分类: {t.get('category', '未分类')}\n"
                f"   描述: {(t.get('description', '') or '')[:80]}...\n"
            )
        
        return "\n".join(result)
    except Exception as e:
        return f"查询失败：{str(e)}"


@tool
def category_statistics(dummy: str = "") -> str:
    """
    售后工单分类统计
    :return: 各分类售后工单数量统计
    """
    import pymysql
    from ai.handler.config_handler import mysql_config
    
    try:
        conn = pymysql.connect(
            host=mysql_config['host'],
            user=mysql_config['user'],
            password=mysql_config['password'],
            database=mysql_config['database'],
            charset=mysql_config['charset'],
            cursorclass=pymysql.cursors.DictCursor
        )
        cursor = conn.cursor()
        
        cursor.execute('''
            SELECT category, COUNT(*) as count 
            FROM ticket 
            WHERE category IS NOT NULL AND category != ''
            GROUP BY category 
            ORDER BY count DESC
        ''')
        
        stats = cursor.fetchall()
        
        # 总数
        cursor.execute('SELECT COUNT(*) as total FROM ticket')
        total = cursor.fetchone()['total']
        
        conn.close()
        
        if not stats:
            return "暂无分类数据"
        
        result = ["🏷️ 售后工单分类统计\n"]
        result.append(f"总售后工单数：{total}个\n")
        
        for s in stats:
            percentage = (s['count'] / total * 100) if total > 0 else 0
            bar = "█" * int(percentage / 2)
            result.append(
                f"{s['category']}: {s['count']}个 ({percentage:.1f}%) {bar}"
            )
        
        return "\n".join(result)
    except Exception as e:
        return f"统计失败：{str(e)}"


@tool
def overtime_warning(dummy: str = "") -> str:
    """超时预警：查看超过24小时未处理的工单"""
    import pymysql
    from ai.handler.config_handler import mysql_config
    from datetime import datetime
    
    try:
        conn = pymysql.connect(
            host=mysql_config['host'],
            user=mysql_config['user'],
            password=mysql_config['password'],
            database=mysql_config['database'],
            charset=mysql_config['charset'],
            cursorclass=pymysql.cursors.DictCursor
        )
        cursor = conn.cursor()
        
        cursor.execute('''
            SELECT ticket_no, description as title, priority, category, submit_time, 
                   contact_name, status, current_handler_name
            FROM ticket 
            WHERE status NOT IN ('已解决', '已关闭')
            ORDER BY submit_time ASC
        ''')
        
        tickets = cursor.fetchall()
        conn.close()
        
        now = datetime.now()
        warning_tickets = []
        
        for t in tickets:
            if t.get('submit_time'):
                submit_time = t['submit_time']
                if isinstance(submit_time, str):
                    submit_time = datetime.fromisoformat(submit_time)
                hours_passed = (now - submit_time).total_seconds() / 3600
                if hours_passed > 24:
                    t['hours_passed'] = hours_passed
                    warning_tickets.append(t)
        
        if not warning_tickets:
            return "✅ 没有超时的售后工单"
        
        result = [f"⏰ 超时预警（超过24小时未处理，共{len(warning_tickets)}个）\n"]
        
        # 按超时时间排序
        warning_tickets.sort(key=lambda x: x['hours_passed'], reverse=True)
        
        for i, t in enumerate(warning_tickets, 1):
            hours = t['hours_passed']
            handler = t.get('current_handler_name') or '未分配'
            urgency = "🔴" if hours > 72 else "🟡" if hours > 48 else "🟠"
            
            result.append(
                f"{urgency} {i}. {t['ticket_no']} - 已等待{hours:.1f}小时\n"
                f"   优先级: {t.get('priority', '中')} | 状态: {t.get('status', '待处理')}\n"
                f"   处理人: {handler} | 联系人: {t.get('contact_name', '未知')}\n"
                f"   描述: {(t.get('description', '') or '')[:60]}...\n"
            )
        
        return "\n".join(result)
    except Exception as e:
        return f"查询失败：{str(e)}"


@tool
def dispatch_recommendation(dummy: str = "") -> str:
    """智能派单建议：根据工单分类和处理员专长匹配"""
    import pymysql
    from ai.handler.config_handler import mysql_config
    
    try:
        conn = pymysql.connect(
            host=mysql_config['host'],
            user=mysql_config['user'],
            password=mysql_config['password'],
            database=mysql_config['database'],
            charset=mysql_config['charset'],
            cursorclass=pymysql.cursors.DictCursor
        )
        cursor = conn.cursor()
        
        # 获取待派单售后工单
        cursor.execute('''
            SELECT id, ticket_no, category, priority, submit_time
            FROM ticket 
            WHERE status IN ('待处理', '待派单', 'pending')
            ORDER BY FIELD(priority, '紧急', '高', '中', '低'), submit_time ASC
            LIMIT 10
        ''')
        pending_tickets = cursor.fetchall()
        
        if not pending_tickets:
            conn.close()
            return "当前没有待派单的售后工单"
        
        # 获取可用处理员
        cursor.execute('''
            SELECT id, name, specialty, current_tickets, max_tickets, rating
            FROM ticket_handler 
            WHERE is_available = 1 AND current_tickets < max_tickets
            ORDER BY rating DESC
        ''')
        handlers = cursor.fetchall()
        conn.close()
        
        if not handlers:
            return "⚠️ 没有可用的处理员"
        
        result = ["💡 智能派单建议\n"]
        
        for ticket in pending_tickets:
            category = ticket.get('category', '') or '未分类'
            priority = ticket.get('priority', '中')
            # 匹配最合适的处理员
            best_handler = None
            best_score = -1
            for handler in handlers:
                score = 0
                specialty = handler.get('specialty', '') or ''
                # 专长匹配
                if category and category in specialty:
                    score += 50
                # 负载平衡
                load_ratio = handler['current_tickets'] / handler['max_tickets']
                score += (1 - load_ratio) * 30
                # 评分
                score += handler.get('rating', 0) * 10
                if score > best_score:
                    best_score = score
                    best_handler = handler
            
            if best_handler:
                result.append(
                    f"工单 {ticket['ticket_no']} ({priority}优先级)\n"
                    f"  分类: {category}\n"
                    f"  👉 推荐分配给: {best_handler['name']} "
                    f"(评分: {best_handler.get('rating', 0)}, "
                    f"负载: {best_handler['current_tickets']}/{best_handler['max_tickets']})\n"
                )
        
        return "\n".join(result)
    except Exception as e:
        return f"生成建议失败：{str(e)}"





