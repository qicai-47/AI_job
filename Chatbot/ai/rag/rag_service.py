"""
总结服务类：用户提问，搜索参考资料，将提问和参考资料提交给模型，让模型总结回复
"""
import os
import sys
import uuid
from typing import Optional, List

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

from langchain_core.prompts import ChatPromptTemplate
from langchain_core.output_parsers import StrOutputParser
from langchain_core.runnables import RunnablePassthrough
from ai.rag.vector_store import VectorStoreService
from ai.handler.logger_handler import get_app_logger
from ai.handler.config_handler import prompts_config
from ai.model.factory import chat_model
from ai.handler.chat_history_store import ChatHistoryStore

logger = get_app_logger("rag_summarize_service")
# 设置日志级别为 WARNING 以屏蔽 INFO 级别的输出
import logging
logger.setLevel(logging.WARNING)


class RagSummarizeService(object):
    """RAG 总结服务类，用于检索相关知识并生成回答"""
    def __init__(self):
        # 直接使用已加载的配置
        self.prompts_config = prompts_config
        # 初始化向量存储服务
        self.vector_store_service = VectorStoreService()
        # 直接调用获取检索器的方法
        self.retriever = self.vector_store_service.get_retriever()
        if not self.retriever:
            logger.error("检索器未正确初始化")
        # 从配置获取提示模板路径并加载
        self.propt_template = self._load_prompt_template()
        # 从配置读取提示文本（如果有）
        self.propt_text = self.prompts_config.get(
            "rag_summarize_instruction",
            "请根据提供的参考资料回答问题。如果资料中没有相关信息，请告知用户。"
        )
        # 聊天模型
        self.model = chat_model
        if not self.model:
            logger.error("聊天模型未正确初始化，请检查 API key 配置")
        # 历史对话存储
        self.history_store = ChatHistoryStore()
        # 构建 RAG 链
        self.chain = self._build_chain()
        
        logger.info("RAG 总结服务初始化完成")
    
    def _load_prompt_template(self) -> Optional[ChatPromptTemplate]:
        """
        从配置文件加载提示模板
        :return: 提示模板对象
        """
        try:
            # 从配置获取模板文件路径
            prompt_rel_path = self.prompts_config.get(
                "rag_summarize_prompt_path",
                "prompt/rag_summarize_prompt.txt"
            )
            
            # 构建绝对路径
            prompt_path = os.path.join(
                os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                prompt_rel_path
            )
            
            with open(prompt_path, 'r', encoding='utf-8') as f:
                template = f.read()
            
            prompt = ChatPromptTemplate.from_template(template)
            logger.info(f"成功加载提示模板：{prompt_path}")
            return prompt
        except Exception as e:
            logger.error(f"加载提示模板失败：{e}")
            # 使用默认模板
            default_template = """基于以下参考资料回答问题：
                                    
                                    {context}
                                    
                                    问题：{question}
                                    
                                    回答："""
            return ChatPromptTemplate.from_template(default_template)
    
    def _build_chain(self):
        """构建RAG处理链：检索→格式化→生成"""
        if not self.model or not self.propt_template:
            logger.error("模型或提示模板未正确初始化")
            logger.error(f"model: {self.model}, propt_template: {self.propt_template}")
            return None
        
        # 格式化文档的函数
        def format_docs(docs):
            if not docs:
                return "（未检索到相关资料）"
            return "\n\n".join(
                f"[来源: {doc.metadata.get('source', '未知')}]\n{doc.page_content}"
                for doc in docs
            )
        
        try:
            logger.info(f"开始构建 RAG 链")

            # 复用 ChatModelFactory 创建的 OpenAI 兼容聊天模型
            chain = (
                {"context": self.retriever | format_docs,
                 "question": RunnablePassthrough()}
                | self.propt_template
                | self.model
                | StrOutputParser()
            )
            
            logger.info(f"RAG 链构建完成")
            return chain
        except Exception as e:
            logger.error(f"RAG 链构建失败：{e}")
            import traceback
            logger.error(traceback.format_exc())
            return None
    
    def query(self, question: str, user_id: str = "default_user", ai_id: str = "ai_assistant", 
              conversation_id: str = None) -> tuple:
        """处理用户提问，返回答案"""
        if not self.chain:
            logger.error("RAG 链未初始化")
            return conversation_id or str(uuid.uuid4()), "抱歉，服务暂时不可用。"
        
        if not self.model:
            logger.error("聊天模型未初始化，无法回答问题")
            return conversation_id or str(uuid.uuid4()), "抱歉，模型服务不可用，请检查 API key 配置。"
        
        try:
            logger.info(f"处理问题：{question[:50]}...")
            
            # 保存用户问题到历史
            _, conv_id = self.history_store.add_message(
                user_id=user_id,
                ai_id=ai_id,
                content=question,
                speaker="user",
                conversation_id=conversation_id
            )
            
            # 生成回答
            response = self.chain.invoke(question)
            
            # 保存 AI 回答到历史
            self.history_store.add_message(
                user_id=user_id,
                ai_id=ai_id,
                content=response,
                speaker="ai",
                conversation_id=conv_id
            )
            
            logger.info("回答生成成功")
            return conv_id, response
        except Exception as e:
            logger.error(f"生成回答失败：{e}")
            return conversation_id or str(uuid.uuid4()), f"抱歉，处理问题时发生错误：{str(e)}"
    
    def search_documents(self, query: str) -> List:
        """
        搜索相关文档
        :param query: 查询语句
        :return: 相关文档列表
        """
        try:
            docs = self.retriever.invoke(query)
            logger.info(f"找到 {len(docs)} 篇相关文档")
            return docs
        except Exception as e:
            logger.error(f"搜索文档失败：{e}")
            return []
