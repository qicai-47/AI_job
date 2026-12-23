import hashlib
from pathlib import Path
from typing import List, Optional
import fitz  # PyMuPDF
import sys
import os

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

# 使用绝对导入
from ai.handler.logger_handler import get_app_logger

logger = get_app_logger("file_handler")

#获取文件的 md5 值
def get_file_md5_hex(file_path: str) -> str:
    """
    计算文件的 MD5 值
    :param file_path: 文件路径
    :return: MD5 十六进制字符串
    """
    logger.debug(f"计算文件 MD5: {file_path}")
    md5_hash = hashlib.md5()
    with open(file_path, 'rb') as f:
        for chunk in iter(lambda: f.read(4096), b''):
            md5_hash.update(chunk)
    logger.debug(f"MD5: {md5_hash.hexdigest()}")
    return md5_hash.hexdigest()

#检查 MD5 是否已存在
def check_file_md5_hex(md5_hex: str, md5_store_path: str) -> bool:
    """
    检查文件的 MD5 值是否已存在于记录文件中
    :param md5_hex: 文件的 MD5 值
    :param md5_store_path: MD5 记录文件路径
    :return: True/False
    """
    logger.debug(f"检查 MD5 记录：{md5_hex}, 存储路径：{md5_store_path}")
    if os.path.exists(md5_store_path):
        with open(md5_store_path, "r", encoding='utf-8') as f:
            md5_list = f.read().splitlines()
        exists = md5_hex in md5_list
        logger.debug(f"MD5 是否存在：{exists}")
        return exists
    logger.debug("MD5 记录文件不存在")
    return False

#保存 MD5 值到记录文件
def save_file_md5_hex(md5_hex: str, md5_store_path: str) -> None:
    """
    保存 MD5 值到记录文件
    :param md5_hex: 文件的 MD5 值
    :param md5_store_path: MD5 记录文件路径
    """
    logger.debug(f"保存 MD5: {md5_hex}, 存储路径：{md5_store_path}")
    os.makedirs(os.path.dirname(md5_store_path), exist_ok=True)
    with open(md5_store_path, "a", encoding='utf-8') as f:
        f.write(md5_hex + "\n")
    logger.debug("MD5 保存成功")

#返回文件夹内的文件列表（允许文件后缀）
def listdir_with_allow_type(
    dir_path: str,
    allow_types: Optional[List[str]] = None
) -> List[Path]:
    """
    获取目录内指定类型的文件列表
    :param dir_path: 目录路径
    :param allow_types: 允许的文件后缀列表，如 ['.pdf', '.txt']
    :return: 文件路径列表
    """
    logger.debug(f"扫描目录：{dir_path}, 允许类型：{allow_types}")
    path = Path(dir_path)
    if not path.exists():
        logger.warning(f"目录不存在：{dir_path}")
        return []
    
    files = []
    for item in path.iterdir():
        if item.is_file():
            if allow_types is None or item.suffix.lower() in allow_types:
                files.append(item)
    logger.info(f"找到 {len(files)} 个文件")
    return files

#加载 pdf 文档
def pdf_loader(pdf_path: str) -> str:
    """
    加载 PDF 文件内容
    :param pdf_path: PDF 文件路径
    :return: PDF 文本内容
    """
    logger.info(f"加载 PDF: {pdf_path}")
    try:
        doc = fitz.open(pdf_path)
        try:
            page_count = len(doc)
            text = ""
            for page in doc:
                text += page.get_text()
        finally:
            doc.close()
        logger.info(f"PDF 加载成功，{page_count} 页")
        return text
    except Exception as e:
        logger.error(f"PDF 加载失败：{e}")
        raise

#加载文本文档
def text_loader(text_path: str, encoding: str = 'utf-8') -> str:
    """
    加载文本文件内容
    :param text_path: 文本文件路径
    :param encoding: 文件编码
    :return: 文本内容
    """
    logger.info(f"加载文本：{text_path}")
    try:
        with open(text_path, 'r', encoding=encoding) as f:
            content = f.read()
        logger.info(f"文本加载成功，{len(content)} 字符")
        return content
    except Exception as e:
        logger.error(f"文本加载失败：{e}")
        raise
