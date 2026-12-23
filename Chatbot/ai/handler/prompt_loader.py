"""提示词加载工具"""
import yaml
from pathlib import Path
import sys
import os

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

from ai.handler.logger_handler import get_app_logger

logger = get_app_logger("prompt_loader")

# 配置目录
CONFIG_DIR = Path(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))) / "config"
PROMPTS_FILE = CONFIG_DIR / "prompts.yaml"

def load_prompts() -> dict:
    """
    加载提示词配置文件
    :return: 提示词字典
    """
    logger.info(f"加载提示词配置：{PROMPTS_FILE}")
    try:
        with open(PROMPTS_FILE, 'r', encoding='utf-8') as f:
            prompts = yaml.safe_load(f)
        logger.info(f"成功加载 {len(prompts)} 个提示词模板")
        return prompts
    except FileNotFoundError:
        logger.error(f"提示词配置文件不存在：{PROMPTS_FILE}")
        raise
    except Exception as e:
        logger.error(f"加载提示词配置失败：{e}")
        raise

def get_prompt(prompt_name: str, default: str = None) -> str:
    """
    获取指定名称的提示词模板
    :param prompt_name: 提示词名称
    :param default: 默认值（如果提示词不存在）
    :return: 提示词模板字符串
    """
    prompts = load_prompts()
    prompt = prompts.get(prompt_name, default)
    if prompt is None:
        logger.warning(f"未找到提示词：{prompt_name}")
        return ""
    logger.debug(f"获取提示词：{prompt_name}")
    return prompt

def format_prompt(prompt_name: str, **kwargs) -> str:
    """
    获取并格式化提示词模板
    :param prompt_name: 提示词名称
    :param kwargs: 用于格式化模板的参数
    :return: 格式化后的提示词
    """
    prompt = get_prompt(prompt_name)
    if not prompt:
        return ""
    try:
        formatted = prompt.format(**kwargs)
        logger.debug(f"格式化提示词：{prompt_name}")
        return formatted
    except KeyError as e:
        logger.error(f"格式化提示词失败，缺少参数：{e}")
        raise

