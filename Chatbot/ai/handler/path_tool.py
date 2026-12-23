import os
from pathlib import Path

"""获取项目根目录"""

def get_project_root():
    """获取项目根目录"""
    return os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

def get_ads_path(path):
    """传入相对路径，返回绝对路径"""
    return os.path.join(get_project_root(), path)

def ensure_dir(dir_path: str) -> Path:
    """
    确保目录存在，不存在则创建
    :param dir_path: 目录路径
    :return: Path 对象
    """
    path = Path(dir_path)
    path.mkdir(parents=True, exist_ok=True)
    return path

def get_file_path(relative_path: str) -> Path:
    """
    获取文件的绝对路径
    :param relative_path: 相对路径
    :return: Path 对象
    """
    return Path(get_project_root()) / relative_path