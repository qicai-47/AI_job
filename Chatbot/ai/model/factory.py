# 模型工厂代码
from abc import ABC, abstractmethod
from typing import Optional, Union

import sys

from langchain_core.embeddings import Embeddings
from langchain_core.language_models.chat_models import BaseChatModel
from langchain_openai import ChatOpenAI
from langchain_community.embeddings import DashScopeEmbeddings
import os

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

try:
    from ai.handler.logger_handler import get_app_logger
    from ai.handler.config_handler import load_rag_config, load_agent_config
    logger = get_app_logger("model_factory")
except (ImportError, ModuleNotFoundError):
    import logging
    logger = logging.getLogger("model_factory")
    
    def load_rag_config():
        """备用配置加载函数"""
        import yaml
        config_path = os.path.join(AGENT_ROOT, "config", "rag.yaml")
        with open(config_path, 'r', encoding='utf-8') as f:
            return yaml.safe_load(f)
    
    def load_agent_config():
        """备用配置加载函数"""
        import yaml
        config_path = os.path.join(AGENT_ROOT, "config", "agent.yaml")
        with open(config_path, 'r', encoding='utf-8') as f:
            return yaml.safe_load(f)


class ModelFactory(ABC):
    """
    模型工厂基类
    """
    @abstractmethod
    def generator(self) -> Optional[Union[Embeddings, BaseChatModel]]:
        """
        生成模型实例
        :return: 嵌入模型或聊天模型实例
        """
        pass

class EmbeddingModelFactory(ModelFactory):
    """
    嵌入模型工厂类
    """
    def __init__(self, model_name: str = None, api_key: str = None):
        """
        初始化嵌入模型工厂
        :param model_name: 模型名称，如 "text-embedding-v4"
        :param api_key: API 密钥，如果不传则从环境变量读取
        """
        self.model_name = model_name
        # 优先从 rag.yaml 读取配置，其次使用默认值
        if not self.model_name:
            try:
                config = load_rag_config()
                self.model_name = config.get("embedding_models_name", "text-embedding-v4")
            except Exception as e:
                logger.warning(f"加载配置失败，使用默认模型：{e}")
                self.model_name = "text-embedding-v4"
        
        # 优先从 agent.yaml 读取 API Key
        try:
            agent_config = load_agent_config()
            model_config = agent_config.get("model", {})
            self.api_key = api_key or model_config.get("api_key") or os.getenv("DASHSCOPE_API_KEY", "")
        except Exception as e:
            logger.warning(f"加载 agent 配置失败：{e}")
            self.api_key = api_key or os.getenv("DASHSCOPE_API_KEY", "")
        
        logger.info(f"初始化嵌入模型：{self.model_name}")
    
    def generator(self) -> Optional[Embeddings]:
        """
        生成嵌入模型实例
        :return: DashScope 嵌入模型实例
        """
        try:
            embedding = DashScopeEmbeddings(
                model=self.model_name,
                dashscope_api_key=self.api_key
            )
            logger.info(f"成功创建嵌入模型：{self.model_name}")
            return embedding
        except Exception as e:
            logger.error(f"创建嵌入模型失败：{e}")
            return None

class ChatModelFactory(ModelFactory):
    """
    聊天模型工厂类
    """
    def __init__(self, model_name: str = None, api_key: str = None, temperature: Optional[float] = None):
        """
        初始化聊天模型工厂
        :param model_name: 模型名称，如 "qwen4-max"
        :param api_key: API 密钥，如果不传则从环境变量读取
        :param temperature: 温度参数，控制生成文本的随机性 (0.0-1.0)
        """
        # 优先从 agent.yaml 读取配置
        try:
            agent_config = load_agent_config()
            model_config = agent_config.get("model", {})
            self.model_name = model_name or model_config.get("model_name")
            # 显式传入 temperature 时优先使用（例如分类任务需要确定性输出）；
            # 否则沿用 agent.yaml 中为通用对话配置的温度。
            self.temperature = model_config.get("temperature", 0.7) if temperature is None else temperature
            # 优先使用配置文件中的 api_key，其次环境变量
            self.api_key = api_key or model_config.get("api_key") or os.getenv("DASHSCOPE_API_KEY", "")
        except Exception as e:
            logger.warning(f"加载 agent 配置失败：{e}")
            # 回退到原有逻辑
            self.model_name = model_name
            self.temperature = 0.7 if temperature is None else temperature
            self.api_key = api_key or os.getenv("DASHSCOPE_API_KEY", "")
        
        if not self.model_name:
            try:
                config = load_rag_config()
                self.model_name = config.get("chat_models_name", "qwen4-max")
            except Exception as e:
                logger.warning(f"加载 rag 配置失败：{e}")
                self.model_name = "qwen4-max"
        
        logger.info(f"初始化聊天模型：{self.model_name}, temperature={self.temperature}")
    
    def generator(self) -> Optional[BaseChatModel]:
        """
        生成聊天模型实例
        :return: 聊天模型实例
        """
        try:
            if not self.api_key:
                logger.error("API key 未设置，请配置环境变量 DASHSCOPE_API_KEY")
                return None
            
            # 使用 ChatOpenAI 兼容模式调用通义千问，稳定性最高
            chat_model = ChatOpenAI(
                model=self.model_name,
                api_key=self.api_key,
                base_url="https://dashscope.aliyuncs.com/compatible-mode/v1",
                temperature=float(self.temperature)
            )
            logger.info(f"成功创建聊天模型：{self.model_name}")
            return chat_model
        except Exception as e:
            logger.error(f"创建聊天模型失败：{e}")
            return None

embedding_model=EmbeddingModelFactory().generator()
if not embedding_model:
    logger.error("嵌入模型初始化失败")

chat_model=ChatModelFactory().generator()
if not chat_model:
    logger.error("聊天模型初始化失败")
else:
    logger.info(f"聊天模型对象已创建：{type(chat_model)}")

# 分类任务只需要输出一个受控标签，使用独立实例避免继承对话模型的高随机性。
classification_model = ChatModelFactory(temperature=0.0).generator()
if not classification_model:
    logger.error("分类模型初始化失败")
