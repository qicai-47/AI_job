"""
聊天历史存储类
使用 MySQL 数据库存储对话历史
"""
import os
import sys
import pymysql
from datetime import datetime
import uuid

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

from ai.handler.logger_handler import get_app_logger
from ai.handler.config_handler import mysql_config

logger = get_app_logger("chat_history_store")


class ChatHistoryStore:
    def __init__(self, db_config: dict = None):
        """
        初始化聊天历史存储
        :param db_config: MySQL 数据库配置字典
        """
        self.db_config = db_config or mysql_config
        self._create_table()
    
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
    
    def _create_table(self):
        """创建聊天历史表"""
        conn = self._get_connection()
        cursor = conn.cursor()
        
        cursor.execute('''
            CREATE TABLE IF NOT EXISTS chat_history (
                id VARCHAR(36) PRIMARY KEY COMMENT '对话标识 (UUID)',
                user_id VARCHAR(100) NOT NULL COMMENT '用户标识',
                ai_id VARCHAR(100) NOT NULL COMMENT 'AI 标识',
                conversation_id VARCHAR(100) NOT NULL COMMENT '会话 ID（同一个用户可以有多个会话）',
                conversation_title VARCHAR(200) COMMENT '对话标题/名称',
                content TEXT NOT NULL COMMENT '对话内容',
                speaker VARCHAR(10) NOT NULL COMMENT '谁说的 (user 或 ai)',
                timestamp DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '对话时间',
                created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间'
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天历史记录表'
        ''')
        
        # 创建索引（如果不存在）
        try:
            cursor.execute('CREATE INDEX idx_user_id ON chat_history(user_id)')
        except:
            pass
        
        try:
            cursor.execute('CREATE INDEX idx_ai_id ON chat_history(ai_id)')
        except:
            pass
        
        try:
            cursor.execute('CREATE INDEX idx_conversation_id ON chat_history(conversation_id)')
        except:
            pass
        
        try:
            cursor.execute('CREATE INDEX idx_timestamp ON chat_history(timestamp)')
        except:
            pass
        
        conn.commit()
        conn.close()
        logger.info(f"聊天历史表初始化完成，数据库：{self.db_config['database']}")
    
    def add_message(self, user_id: str, ai_id: str, content: str, speaker: str, 
                    conversation_id: str = None, conversation_title: str = None):
        """
        添加一条对话记录
        :param user_id: 用户标识
        :param ai_id: AI 标识
        :param content: 对话内容
        :param speaker: 谁说的 ('user' 或 'ai')
        :param conversation_id: 会话 ID
        :param conversation_title: 对话标题
        :return: (对话标识 UUID, 会话 ID)
        """
        if speaker not in ['user', 'ai']:
            raise ValueError("speaker 必须是 'user' 或 'ai'")
        
        if not conversation_id:
            conversation_id = str(uuid.uuid4())
        
        conn = self._get_connection()
        cursor = conn.cursor()
        
        message_id = str(uuid.uuid4())
        timestamp = datetime.now().strftime('%Y-%m-%d %H:%M:%S')
        
        cursor.execute('''
            INSERT INTO chat_history (id, user_id, ai_id, conversation_id, conversation_title, content, speaker, timestamp)
            VALUES (%s, %s, %s, %s, %s, %s, %s, %s)
        ''', (message_id, user_id, ai_id, conversation_id, conversation_title, content, speaker, timestamp))
        
        conn.commit()
        conn.close()
        
        logger.debug(f"添加消息：{message_id[:8]}... 到会话：{conversation_id[:8]}...")
        return message_id, conversation_id
    
    def get_conversation_by_id(self, conversation_id: str, limit: int = 50):
        """
        根据 conversation_id 获取对话历史
        :param conversation_id: 会话 ID
        :param limit: 返回记录数量限制
        :return: 对话消息列表
        """
        if not conversation_id:
            return []
        
        conn = self._get_connection()
        cursor = conn.cursor()
        
        cursor.execute('''
            SELECT speaker, content, timestamp
            FROM chat_history 
            WHERE conversation_id = %s
            ORDER BY created_at DESC
            LIMIT %s
        ''', (conversation_id, limit))
        
        rows = cursor.fetchall()
        conn.close()
        # 查询时按时间倒序取最近 N 条，返回前恢复为时间正序
        rows = list(reversed(rows))
        
        results = []
        for row in rows:
            results.append({
                'speaker': row['speaker'],
                'content': row['content'],
                'timestamp': row['timestamp']
            })
        
        return results
    
    def get_all_conversations(self, user_id: str = None, limit: int = 100):
        """
        获取所有对话列表
        :param user_id: 用户 ID（可选）
        :param limit: 返回记录数量限制
        :return: 对话列表
        """
        conn = self._get_connection()
        cursor = conn.cursor()
        
        if user_id:
            cursor.execute('''
                SELECT DISTINCT conversation_id, conversation_title, MAX(created_at) as last_updated
                FROM chat_history 
                WHERE conversation_id IS NOT NULL AND user_id = %s
                GROUP BY conversation_id, conversation_title
                ORDER BY last_updated DESC
                LIMIT %s
            ''', (user_id, limit))
        else:
            cursor.execute('''
                SELECT DISTINCT conversation_id, conversation_title, MAX(created_at) as last_updated
                FROM chat_history 
                WHERE conversation_id IS NOT NULL
                GROUP BY conversation_id, conversation_title
                ORDER BY last_updated DESC
                LIMIT %s
            ''', (limit,))
        
        rows = cursor.fetchall()
        conn.close()
        
        conversations = []
        for row in rows:
            conv_id = row['conversation_id']
            if not conv_id:
                continue
            
            messages = self.get_conversation_by_id(conv_id)
            
            title = row['conversation_title']
            if not title:
                for msg in messages:
                    if msg['speaker'] == 'user':
                        title = msg['content'][:30] + ('...' if len(msg['content']) > 30 else '')
                        break
                if not title:
                    title = f'对话 {conv_id[:8]}'
            
            conversations.append({
                'conversation_id': conv_id,
                'title': title,
                'messages': messages,
                'last_updated': row['last_updated'].strftime('%Y-%m-%d %H:%M:%S') if row['last_updated'] else None
            })
        
        return conversations
    
    def delete_by_conversation_id(self, conversation_id: str):
        """
        根据 conversation_id 删除整个会话
        :param conversation_id: 会话 ID
        :return: 被删除的记录数
        """
        if not conversation_id:
            return 0
        
        conn = self._get_connection()
        cursor = conn.cursor()
        
        cursor.execute('DELETE FROM chat_history WHERE conversation_id = %s', (conversation_id,))
        
        deleted_count = cursor.rowcount
        conn.commit()
        conn.close()
        
        logger.info(f"删除会话 {conversation_id[:8]}...，共 {deleted_count} 条记录")
        return deleted_count
    
    def update_conversation_title(self, conversation_id: str, title: str):
        """
        更新对话标题
        :param conversation_id: 会话 ID
        :param title: 新标题
        :return: 更新的记录数
        """
        if not conversation_id:
            return 0
        
        conn = self._get_connection()
        cursor = conn.cursor()
        
        cursor.execute('''
            UPDATE chat_history 
            SET conversation_title = %s
            WHERE conversation_id = %s
        ''', (title, conversation_id))
        
        updated_count = cursor.rowcount
        conn.commit()
        conn.close()
        
        return updated_count
    
    # ========== Agent API 兼容方法 ==========
    
    def get_conversations(self, user_id: str = "default_user"):
        """
        获取用户的对话列表（Agent API 兼容）
        :param user_id: 用户 ID
        :return: 对话列表
        """
        conversations = self.get_all_conversations(user_id=user_id)
        return [
            {
                'id': conv['conversation_id'],
                'title': conv['title'],
                'last_updated': conv['last_updated']
            }
            for conv in conversations
        ]
    
    def get_messages(self, conversation_id: str):
        """
        获取单个对话的消息列表（Agent API 兼容）
        :param conversation_id: 会话 ID
        :return: 消息列表
        """
        messages = self.get_conversation_by_id(conversation_id)
        return [
            {
                'role': 'assistant' if msg['speaker'] == 'ai' else msg['speaker'],
                'content': msg['content'],
                'time': msg['timestamp'].strftime('%H:%M') if hasattr(msg['timestamp'], 'strftime') else str(msg['timestamp'])[-8:-3]
            }
            for msg in messages
        ]
    
    def delete_conversation(self, conversation_id: str):
        """
        删除对话（Agent API 兼容）
        :param conversation_id: 会话 ID
        :return: 是否成功
        """
        try:
            count = self.delete_by_conversation_id(conversation_id)
            return count > 0
        except Exception as e:
            logger.error(f"删除对话失败：{e}")
            return False
    
    def rename_conversation(self, conversation_id: str, title: str):
        """
        重命名对话（Agent API 兼容）
        :param conversation_id: 会话 ID
        :param title: 新标题
        :return: 是否成功
        """
        try:
            count = self.update_conversation_title(conversation_id, title)
            return count > 0
        except Exception as e:
            logger.error(f"重命名对话失败：{e}")
            return False
