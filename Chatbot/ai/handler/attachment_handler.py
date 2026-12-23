"""
附件处理类
读取和解析不同类型附件的内容
"""
import os
import json
from typing import Optional
from ai.handler.logger_handler import get_app_logger

logger = get_app_logger("attachment_handler")


class AttachmentHandler:
    """附件处理类 - 读取和解析附件内容"""
    
    def __init__(self):
        # 文本文件支持
        self.text_types = ['.txt', '.md', '.log']
        # JSON 文件
        self.json_types = ['.json']
        # CSV 文件
        self.csv_types = ['.csv']
    
    def read_file(self, file_path: str) -> str:
        """
        读取文件内容
        :param file_path: 文件路径
        :return: 文件内容文本
        """
        try:
            if not os.path.exists(file_path):
                logger.warning(f"文件不存在：{file_path}")
                return f"[文件不存在：{os.path.basename(file_path)}]"
            
            # 获取文件扩展名
            _, ext = os.path.splitext(file_path)
            ext = ext.lower()
            
            # 根据类型读取
            if ext in self.text_types:
                return self._read_text_file(file_path)
            elif ext in self.json_types:
                return self._read_json_file(file_path)
            elif ext in self.csv_types:
                return self._read_csv_file(file_path)
            else:
                return f"[不支持的文件类型：{ext}]"
                
        except Exception as e:
            logger.error(f"读取文件失败：{e}")
            return f"[读取失败：{os.path.basename(file_path)}]"
    
    def _read_text_file(self, file_path: str) -> str:
        """读取文本文件"""
        try:
            with open(file_path, 'r', encoding='utf-8') as f:
                content = f.read()
            return self._truncate_content(content, "文本内容")
        except UnicodeDecodeError:
            try:
                with open(file_path, 'r', encoding='gbk') as f:
                    content = f.read()
                return self._truncate_content(content, "文本内容")
            except Exception as e:
                logger.error(f"读取文本文件失败 (尝试多种编码): {e}")
                return "[无法读取的文本文件]"
    
    def _read_json_file(self, file_path: str) -> str:
        """读取 JSON 文件"""
        try:
            with open(file_path, 'r', encoding='utf-8') as f:
                data = json.load(f)
            content = json.dumps(data, ensure_ascii=False, indent=2)
            return self._truncate_content(content, "JSON 内容")
        except Exception as e:
            logger.error(f"读取 JSON 文件失败：{e}")
            return "[无效的 JSON 文件]"
    
    def _read_csv_file(self, file_path: str) -> str:
        """读取 CSV 文件"""
        try:
            with open(file_path, 'r', encoding='utf-8') as f:
                content = f.read()
            return self._truncate_content(content, "CSV 内容")
        except Exception as e:
            logger.error(f"读取 CSV 文件失败：{e}")
            return "[无法读取的 CSV 文件]"
    
    def _truncate_content(self, content: str, content_type: str = "内容", max_length: int = 3000) -> str:
        """
        截断过长的内容
        :param content: 原始内容
        :param content_type: 内容类型标识
        :param max_length: 最大长度
        :return: 截断后的内容
        """
        if len(content) <= max_length:
            return f"【{content_type}】\n{content}"
        
        truncated = content[:max_length]
        remaining = len(content) - max_length
        return f"【{content_type} - 部分显示，剩余{remaining}字符】\n{truncated}\n\n... [内容过长已截断] ..."
