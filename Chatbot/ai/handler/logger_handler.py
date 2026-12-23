"""日志工具"""
import logging
from pathlib import Path
import sys
import os

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

from ai.handler.path_tool import get_project_root, ensure_dir

# 获取项目根目录
LOG_ROOT = ensure_dir(Path(get_project_root()) / "logs")

#日志的格式配置
DEFAULT_LOG_FORMAT=logging.Formatter(
    fmt="%(asctime)s - %(name)s - %(levelname)s %(filename)s:%(lineno)d- %(message)s",
    datefmt="%Y-%m-%d %H:%M:%S"
)

def get_logger(
        name:str,
        log_file:str=None,
        log_level:int=logging.WARNING,
        log_format:logging.Formatter=DEFAULT_LOG_FORMAT
) -> logging.Logger:
    """
    获取日志对象
    :param name: 日志对象名称
    :param log_file: 日志文件名
    :param log_level: 日志级别
    :param log_format: 日志格式
    :return: 日志对象
    """
    logger = logging.getLogger(name)
    logger.setLevel(log_level)
    #避免重复添加Handler
    if logger.hasHandlers():
        return logger
    #控制台Handler
    console_handler = logging.StreamHandler()
    console_handler.setFormatter(log_format)
    logger.addHandler(console_handler)

    #文件 Handler
    if log_file:
        file_path = LOG_ROOT / log_file
        file_handler = logging.FileHandler(file_path, encoding='utf-8')
        file_handler.setFormatter(log_format)
        logger.addHandler(file_handler)
        
    return logger

#快捷获取日志器
def get_app_logger(app_name: str) -> logging.Logger:
    """
    快速获取应用日志器
    :param app_name: 应用名称
    :return: 日志对象
    """
    return get_logger(app_name, log_file=f"{app_name}.log")