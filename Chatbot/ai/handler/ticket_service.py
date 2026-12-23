"""
售后工单服务类
用于从 web_ai.ticket 表查询售后工单信息
"""
import os
import sys
import json
from typing import Optional, Dict, Any, List

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

import pymysql
from ai.handler.logger_handler import get_app_logger
from ai.handler.config_handler import mysql_config
from ai.handler.attachment_handler import AttachmentHandler
from ai.model.factory import classification_model
from langchain_core.prompts import ChatPromptTemplate
from langchain_core.output_parsers import StrOutputParser

logger = get_app_logger("ticket_service")

# 与 ticket_classification.txt 保持同一套受控词表。模型只能返回其中一个标签；
# 非法/格式异常的返回值返回 None，由 Java 侧保留“待分类”状态等待人工处理。
ALLOWED_TICKET_CATEGORIES = (
    "产品质量问题",
    "退换货服务",
    "维修服务",
    "使用指导",
    "物流配送",
    "售后服务态度",
    "价格与费用",
    "保修政策",
    "投诉与建议",
    "配件与耗材",
)
_ALLOWED_TICKET_CATEGORY_SET = frozenset(ALLOWED_TICKET_CATEGORIES)


def normalize_ticket_category(raw: Optional[str]) -> Optional[str]:
    """清理常见的模型输出包装，并仅接受白名单内的单一分类。"""
    if not isinstance(raw, str):
        return None
    candidate = raw.strip().strip("\"'“”‘’").rstrip("。.!！ ").strip()
    return candidate if candidate in _ALLOWED_TICKET_CATEGORY_SET else None


class TicketService:
    """
    售后工单服务类
    用于查询和处理售后工单信息
    """
    
    def __init__(self, db_config: dict = None):
        """
        初始化工单服务
        :param db_config: MySQL 数据库配置字典
        """
        self.db_config = db_config or mysql_config
        self.attachment_handler = AttachmentHandler()
        self._classification_chain = None
    
    def _get_connection(self):
        """获取数据库连接"""
        conn = pymysql.connect(
            host=self.db_config['host'],
            user=self.db_config['user'],
            password=self.db_config['password'],
            database=self.db_config['database'],
            charset=self.db_config['charset'],
            cursorclass=pymysql.cursors.DictCursor
        )
        return conn
    
    def get_ticket_by_ticket_no(self, ticket_no: str) -> Optional[Dict[str, Any]]:
        """
        根据售后工单编号查询工单详情
        :param ticket_no: 售后工单编号
        :return: 售后工单信息字典，如果不存在则返回 None
        """
        try:
            conn = self._get_connection()
            cursor = conn.cursor()
            
            # 查询售后工单主表信息
            cursor.execute('''
                SELECT * FROM ticket 
                WHERE ticket_no = %s
            ''', (ticket_no,))
            
            ticket = cursor.fetchone()
            
            if not ticket:
                logger.warning(f"未找到售后工单编号：{ticket_no}")
                return None
            
            # 查询售后工单附件 (从 ticket 表的 attachments 字段)
            attachments = self.get_ticket_attachments(ticket['id'], ticket)
            
            # 将附件信息添加到工单数据中
            ticket['attachments'] = attachments
            
            # 读取附件内容
            attachments_with_content = self.get_attachments_content(attachments)
            ticket['attachments_with_content'] = attachments_with_content
            
            conn.close()
            
            logger.info(f"成功查询售后工单编号：{ticket_no}")
            return ticket
            
        except Exception as e:
            logger.error(f"查询工单失败：{e}")
            return None
    
    def get_all_tickets(self) -> List[Dict[str, Any]]:
        """
        获取所有售后工单列表
        :return: 售后工单列表
        """
        try:
            conn = self._get_connection()
            cursor = conn.cursor()
            
            # 注意：ticket 表没有 title 字段，使用 description 代替
            cursor.execute('''
                SELECT id, ticket_no, description, status, priority, category,
                       contact_name, submit_time, update_time
                FROM ticket
                ORDER BY submit_time DESC
            ''')
            
            tickets = cursor.fetchall()
            conn.close()
            
            logger.info(f"成功获取 {len(tickets)} 个售后工单")
            return tickets
            
        except Exception as e:
            logger.error(f"获取工单列表失败：{e}")
            return []
    
    def get_ticket_attachments(self, ticket_id: str, ticket_data: Dict[str, Any] = None) -> List[Dict[str, Any]]:
        """
        查询售后工单附件 (从 ticket 表的 attachments 字段)
        :param ticket_id: 售后工单 ID
        :param ticket_data: 售后工单数据字典
        :return: 附件列表
        """
        try:
            # 尝试从 ticket_data 中获取 attachments 字段
            if ticket_data:
                attachments_str = ticket_data.get('attachments', '')
                if attachments_str:
                    import json
                    try:
                        # 解析 JSON 数组
                        attachments_list = json.loads(attachments_str)
                        if isinstance(attachments_list, list):
                            # 转换为统一的格式
                            return [
                                {
                                    'filename': os.path.basename(path),
                                    'path': path,
                                    'file_size': 'N/A'
                                }
                                for path in attachments_list if path
                            ]
                    except (json.JSONDecodeError, Exception) as e:
                        logger.warning(f"解析附件 JSON 失败：{e}")
                        return []
            
            return []
        except Exception as e:
            logger.error(f"查询附件失败：{e}")
            return []
    
    def get_attachments_content(self, attachments: list) -> list:
        """
        读取所有附件内容
        :param attachments: 附件列表
        :return: 包含内容的附件列表
        """
        result = []
        for att in attachments:
            path = att.get('path', '')
                
            # 获取项目根目录
            # 当前文件路径：Chatbot/ai/handler/ticket_service.py
            base_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))  # Chatbot/ai
            project_root = os.path.dirname(base_dir)  # Chatbot
            ai_job_dir = os.path.dirname(project_root)  # AI_job
                
            # 处理 Linux 风格的路径 /data/uploads/...
            if path.startswith('/data/'):
                # 去掉 /data/ 前缀，添加到 AI_job 项目根目录
                relative_path = path[6:]  # 去掉 /data/
                path = os.path.join(ai_job_dir, 'data', relative_path)
            elif path.startswith('data/'):
                # 相对路径 data/...
                path = os.path.join(ai_job_dir, 'data', path[5:])
            elif not os.path.isabs(path):
                # 其他相对路径，相对于 Chatbot 目录
                path = os.path.join(project_root, path)
                        
            # 统一路径分隔符为 Windows 风格
            path = path.replace('/', os.sep)
                
            content = self.attachment_handler.read_file(path)
            att_copy = att.copy()
            att_copy['content'] = content
            result.append(att_copy)
        return result
    
    def format_ticket_info(self, ticket_data: Dict[str, Any]) -> str:
        """
        格式化输出售后工单信息
        :param ticket_data: 售后工单数据字典
        :return: 格式化的售后工单信息字符串
        """
        if not ticket_data:
            return "未找到该工单信息"
        
        # 构建输出文本 - 根据实际数据库字段
        output_lines = [
            f"售后工单 ID: {ticket_data.get('id', 'N/A')}",
            f"编号：{ticket_data.get('ticket_no', 'N/A')}",
            f"来源渠道：{ticket_data.get('channel', 'N/A')}",
            f"提交时间：{ticket_data.get('submit_time', 'N/A')}",
            f"用户 ID: {ticket_data.get('user_id', 'N/A')}",
            f"联系人：{ticket_data.get('contact_name', 'N/A')}",
            f"联系电话：{ticket_data.get('contact_phone', 'N/A')}",
            f"联系邮箱：{ticket_data.get('contact_email', 'N/A')}",
            f"所属部门：{ticket_data.get('department', 'N/A')}",
            f"分类：{ticket_data.get('category', 'N/A')}",
            f"优先级：{ticket_data.get('priority', 'N/A')}",
            f"状态：{ticket_data.get('status', 'N/A')}",
            f"当前处理人：{ticket_data.get('current_handler_name', ticket_data.get('current_handler_id', 'N/A'))}",
            f"描述：{ticket_data.get('description', 'N/A')}",
            f"最后更新时间：{ticket_data.get('update_time', 'N/A')}",
        ]
        
        # 添加附件信息
        attachments = ticket_data.get('attachments', [])
        if attachments:
            output_lines.append("\n附件列表:")
            for idx, attachment in enumerate(attachments, 1):
                filename = attachment.get('filename', 'N/A')
                path = attachment.get('path', '')
                file_size = attachment.get('file_size', 'N/A')
                output_lines.append(f"  {idx}. {filename}")
                if path != filename:
                    output_lines.append(f"     路径：{path}")
                if file_size != 'N/A':
                    output_lines.append(f"     大小：{file_size} 字节")
        else:
            output_lines.append("\n暂无附件")
        
        # 添加附件内容
        attachments_with_content = ticket_data.get('attachments_with_content', [])
        if attachments_with_content:
            output_lines.append("\n\n附件详细内容:")
            for idx, att in enumerate(attachments_with_content, 1):
                filename = att.get('filename', 'N/A')
                content = att.get('content', '')
                output_lines.append(f"\n--- 附件 {idx}: {filename} ---")
                output_lines.append(content)
                output_lines.append("--- 结束 ---")
        
        return "\n".join(output_lines)
    
    def _build_classification_chain(self):
        """
        构建售后工单分类链
        :return: 分类链
        """
        try:
            # 读取提示词模板
            prompt_path = os.path.join(AGENT_ROOT, 'prompt', 'ticket_classification.txt')
            with open(prompt_path, 'r', encoding='utf-8') as f:
                classification_prompt = f.read()
            
            # 创建提示词模板
            prompt = ChatPromptTemplate.from_template(classification_prompt)
            
            if not classification_model:
                logger.error("分类模型未初始化，无法构建分类链")
                return None

            # 创建分类链：独立低温模型，避免与通用聊天/Agent 相互影响。
            chain = prompt | classification_model | StrOutputParser()
            
            logger.info("售后工单分类链构建完成")
            return chain
        except Exception as e:
            logger.error(f"构建分类链失败：{e}")
            return None
    
    def auto_classify_ticket(self, description: str, attachments: List[Dict] = None) -> Optional[str]:
        """自动分类工单"""
        try:
            # 初始化分类链
            if not self._classification_chain:
                self._classification_chain = self._build_classification_chain()
            
            if not self._classification_chain:
                logger.error("分类链未初始化")
                return None
            
            # 准备输入内容
            attachments_text = ""
            if attachments:
                for att in attachments:
                    content = att.get('content', '')
                    if content and not content.startswith('[不支持') and not content.startswith('[图片'):
                        attachments_text += f"\n附件 {att.get('filename', '')}: {content}"
            
            # 调用分类链
            result = self._classification_chain.invoke({
                'description': description,
                'attachments': attachments_text.strip() if attachments_text.strip() else '无'
            })
            
            # 清理并校验结果；模型可能返回解释、额外标签或不在词表中的文本。
            raw_category = result.strip()
            category = normalize_ticket_category(raw_category)
            if category is None:
                logger.error(f"模型返回了非法工单分类：{raw_category!r}")
                return None
            logger.info(f"售后工单自动分类结果：{category}")
            return category
            
        except Exception as e:
            logger.error(f"自动分类失败：{e}")
            import traceback
            logger.error(traceback.format_exc())
            return None
    
    def create_ticket(self, ticket_data: Dict[str, Any]) -> Optional[Dict[str, Any]]:
        """
        创建售后工单
        :param ticket_data: 售后工单数据字典，包含以下字段：
            - channel: 来源渠道
            - contact_name: 联系人姓名
            - contact_phone: 联系电话
            - contact_email: 联系邮箱
            - department: 所属部门（可选）
            - description: 问题描述
            - priority: 优先级（低/中/高/紧急）
            - user_id: 用户ID（可选）
        :return: 创建的售后工单信息，失败返回 None
        """
        try:
            conn = self._get_connection()
            cursor = conn.cursor()
            
            # 生成售后工单编号
            import datetime
            timestamp = datetime.datetime.now().strftime('%Y%m%d%H%M%S')
            import uuid
            random_str = uuid.uuid4().hex[:8].upper()
            ticket_no = f"T{timestamp}-{random_str}"
            
            # 自动分类售后工单
            category = '未分类'
            if ticket_data.get('description'):
                category_result = self.auto_classify_ticket(ticket_data['description'])
                if category_result:
                    category = category_result
            
            # 插入售后工单
            cursor.execute('''
                INSERT INTO ticket (
                    ticket_no, channel, contact_name, contact_phone, 
                    contact_email, department, description, category, 
                    priority, status, user_id, submit_time, update_time
                ) VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, NOW(), NOW())
            ''', (
                ticket_no,
                ticket_data.get('channel', '表单'),
                ticket_data.get('contact_name', ''),
                ticket_data.get('contact_phone', ''),
                ticket_data.get('contact_email', ''),
                ticket_data.get('department', ''),
                ticket_data.get('description', ''),
                category,
                ticket_data.get('priority', '中'),
                '待分类',
                ticket_data.get('user_id', None)
            ))
            
            conn.commit()
            ticket_id = cursor.lastrowid
            
            # 查询刚创建的售后工单
            cursor.execute('SELECT * FROM ticket WHERE id = %s', (ticket_id,))
            new_ticket = cursor.fetchone()
            
            conn.close()
            
            logger.info(f"成功创建售后工单：{ticket_no}, ID: {ticket_id}")
            return new_ticket
            
        except Exception as e:
            logger.error(f"创建工单失败：{e}")
            import traceback
            logger.error(traceback.format_exc())
            return None
