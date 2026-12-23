"""
yaml 配置文件加载工具
支持 ${ENV_VAR} 和 ${ENV_VAR:default} 形式的环境变量替换
"""
import os
import re
import sys
from pathlib import Path

import yaml

try:
    from dotenv import load_dotenv

    # 始终从 Chatbot/.env 读取，避免受启动目录影响
    load_dotenv(dotenv_path=Path(__file__).resolve().parents[2] / ".env")
except ImportError:
    pass

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

# 配置目录
CONFIG_DIR = Path(AGENT_ROOT) / "config"

_ENV_PATTERN = re.compile(r"\$\{([A-Za-z_][A-Za-z0-9_]*)(?::([^}]*))?\}")


def _expand_env(value):
    """递归替换配置中的 ${VAR} / ${VAR:default}。"""
    if isinstance(value, dict):
        return {key: _expand_env(item) for key, item in value.items()}
    if isinstance(value, list):
        return [_expand_env(item) for item in value]
    if isinstance(value, str):
        return _ENV_PATTERN.sub(
            lambda match: os.getenv(match.group(1), match.group(2) or ""),
            value,
        )
    return value


def _load_config(config_file: str) -> dict:
    """
    通用配置加载函数
    :param config_file: 配置文件名
    :return: 配置字典
    """
    file_path = CONFIG_DIR / config_file
    with open(file_path, 'r', encoding='utf-8') as file:
        config = yaml.safe_load(file)
    return _expand_env(config)


# 加载 rag 的配置文件
def load_rag_config(config_file: str = "rag.yaml") -> dict:
    """
    加载 RAG 配置文件
    :param config_file: 配置文件名
    :return: 配置字典
    """
    return _load_config(config_file)


# 加载 chroma 的配置文件
def load_chroma_config(config_file: str = "chroma.yaml") -> dict:
    """
    加载 Chroma 配置文件
    :param config_file: 配置文件名
    :return: 配置字典
    """
    return _load_config(config_file)


# 加载 prompts 的配置文件
def load_prompts_config(config_file: str = "prompts.yaml") -> dict:
    """
    加载 Prompts 配置文件
    :param config_file: 配置文件名
    :return: 配置字典
    """
    return _load_config(config_file)


# 加载 ai 的配置文件
def load_agent_config(config_file: str = "agent.yaml") -> dict:
    """
    加载 Agent 配置文件
    :param config_file: 配置文件名
    :return: 配置字典
    """
    return _load_config(config_file)


# 加载 mysql 的配置文件
def load_mysql_config(config_file: str = "mysql.yaml") -> dict:
    """
    加载 MySQL 配置文件
    :param config_file: 配置文件名
    :return: 配置字典
    """
    return _load_config(config_file)


rag_config = load_rag_config()
chroma_config = load_chroma_config()
prompts_config = load_prompts_config()
agent_config = load_agent_config()
mysql_config = load_mysql_config()
