import warnings
import logging

import uuid
from langchain.agents import AgentExecutor, create_react_agent
from langchain_core.prompts import ChatPromptTemplate
from langchain_core.messages import HumanMessage, AIMessage
from ai.model.factory import chat_model
from ai.handler.prompt_loader import get_prompt
from ai.handler.config_handler import load_agent_config
from ai.agent.tools import agent_tools
from typing import List, Optional

# 屏蔽不必要的警告
warnings.filterwarnings('ignore', category=DeprecationWarning)
warnings.filterwarnings('ignore', category=FutureWarning)
logging.getLogger('urllib3').setLevel(logging.ERROR)
logging.getLogger('chromadb').setLevel(logging.ERROR)



class ReactAgent:
    """
    ReAct 智能体类
    基于 LangChain 的 ReAct 模式实现智能对话代理
    """
    
    def __init__(self):
        """
        初始化 ReAct 智能体
        """
        # 获取聊天模型
        self.model = chat_model
        if not self.model:
            raise ValueError("聊天模型未初始化，请检查 API key 配置")
        
        # 获取系统提示词 (从文件读取内容)
        from ai.handler.prompt_loader import get_prompt
        from pathlib import Path
        
        # 获取提示词文件路径并读取内容
        prompt_file_path = get_prompt('main_prompt_path')
        # 构建绝对路径
        config_dir = Path(__file__).parent.parent / "config"
        prompt_full_path = config_dir.parent / prompt_file_path
        
        with open(prompt_full_path, 'r', encoding='utf-8') as f:
            system_prompt_text = f.read()
        
        self.tools = [
            agent_tools.rag_summarize,          # RAG 检索工具
            agent_tools.report,                 # 报告生成工具
            agent_tools.view_ticket,            # 工单查看工具
            agent_tools.classify_ticket,        # 工单分类工具
            agent_tools.get_handlers,           # 获取处理员列表
            agent_tools.analyze_pending_tickets, # 分析待处理工单
            agent_tools.weekly_ticket_summary,  # 工单周总结
            agent_tools.urgent_tickets,         # 紧急工单查询
            agent_tools.category_statistics,    # 分类统计
            agent_tools.overtime_warning,       # 超时预警
            agent_tools.dispatch_recommendation, # 智能派单建议
        ]
        
        # 应用提示词模板 (使用 PromptTemplate 而不是 ChatPromptTemplate)
        from langchain.prompts import PromptTemplate
        prompt = PromptTemplate.from_template(
            template=system_prompt_text + "\n\nQuestion: {input}\n\n{agent_scratchpad}"
        )
        
        # 创建 ReAct Agent（使用 create_react_agent，它会自动注入 tools 和 tool_names）
        agent = create_react_agent(
            self.model,
            self.tools,
            prompt,
        )
        
        # 创建 Agent 执行器：把配置中的最大步数与超时真正传入，
        # 防止模型陷入 ReAct 循环无限调用工具。
        executor_config = load_agent_config().get("executor", {}) or {}
        self.agent_executor = AgentExecutor(
            agent=agent,
            tools=self.tools,
            verbose=bool(executor_config.get("verbose", True)),
            return_intermediate_steps=True,  # 返回中间步骤
            handle_parsing_errors=True,  # 处理解析错误
            max_iterations=int(executor_config.get("max_iterations", 10)),
            max_execution_time=float(executor_config.get("timeout", 60)),
            early_stopping_method="force",
        )
        
        # 历史对话存储
        from ai.handler.chat_history_store import ChatHistoryStore
        self.history_store = ChatHistoryStore()
    
    def chat(self, query: str, user_id: str = "default_user", ai_id: str = "ai_assistant", 
             conversation_id: str = None) -> tuple:
        """
        带历史对话的聊天方法
        :param query: 用户问题
        :param user_id: 用户 ID
        :param ai_id: AI ID
        :param conversation_id: 会话 ID（可选）
        :return: (会话 ID, AI 回复)
        """
        try:
            # 保存用户问题到历史
            _, conv_id = self.history_store.add_message(
                user_id=user_id,
                ai_id=ai_id,
                content=query,
                speaker="user",
                conversation_id=conversation_id
            )
            
            # 加载历史对话（最近 10 条）
            history_messages = self.history_store.get_conversation_by_id(conv_id, limit=10)
            
            # 构建带历史的输入
            if history_messages and len(history_messages) > 1:
                # 有历史对话，构建上下文
                history_context = "\n".join([
                    f"{'用户' if msg['speaker'] == 'user' else 'AI'}: {msg['content']}"
                    for msg in history_messages[:-1]  # 排除当前问题
                ])
                full_input = f"历史对话：\n{history_context}\n\n当前问题：{query}"
            else:
                # 没有历史，直接问
                full_input = query
            
            # 执行 Agent
            result = self.agent_executor.invoke({"input": full_input})
            response = result.get("output", "抱歉，我没有理解你的问题。")
            
            # 保存 AI 回答到历史
            self.history_store.add_message(
                user_id=user_id,
                ai_id=ai_id,
                content=response,
                speaker="ai",
                conversation_id=conv_id
            )
            
            return conv_id, response
            
        except Exception as e:
            logging.error(f"Agent 聊天失败：{e}")
            import traceback
            logging.error(traceback.format_exc())
            return conversation_id or str(uuid.uuid4()), f"抱歉，处理问题时发生错误：{str(e)}"
    
    def execute_stream(self, query: str):
        """执行查询并流式返回结果（不支持历史对话）"""
        result = self.agent_executor.invoke({"input": query})
        if "output" in result:
            yield result["output"]



if __name__ == "__main__":
    # 测试多轮对话
    agent = ReactAgent()
    
    print("=" * 60)
    print("ReactAgent 多轮对话测试")
    print("=" * 60)
    
    user_id = "test_user"
    ai_id = "ai_assistant"
    conversation_id = None
    
    # 第 1 轮
    print("\n【第 1 轮】")
    query1 = "你好，说一下工单T20260402134939-D330A866的内容"
    print(f"用户：{query1}")
    conversation_id, response = agent.chat(query1, user_id=user_id, ai_id=ai_id)
    print(f"AI: {response}")
    print(f"会话 ID: {conversation_id}")
    
