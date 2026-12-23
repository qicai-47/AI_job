"""
受限的 ReAct Agent - 用于普通用户
只允许访问知识库，不能查询工单、处理员等敏感数据
"""
import os
import sys
import uuid
import logging
from pathlib import Path

# 添加项目根目录到路径
AGENT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, AGENT_ROOT)

from langchain.agents import create_react_agent, AgentExecutor
from ai.agent import tools as agent_tools
from ai.model.factory import chat_model
from ai.handler.prompt_loader import get_prompt
from ai.handler.config_handler import load_agent_config


class RestrictedReactAgent(object):
    """
    受限的 ReAct Agent
    仅允许用户使用 rag_summarize 工具获取知识库帮助
    """
    
    def __init__(self):
        self.model = chat_model
        
        # 只注册 rag_summarize 工具
        self.tools = [
            agent_tools.rag_summarize,          # RAG 检索工具 - 提供填写工单的帮助
        ]
        
        # 加载受限提示词
        prompt_file_path = get_prompt('main_prompt_path')
        config_dir = Path(__file__).parent.parent / "config"
        prompt_full_path = config_dir.parent / prompt_file_path
        
        with open(prompt_full_path, 'r', encoding='utf-8') as f:
            system_prompt_text = f.read()
        
        # 添加权限限制说明
        restricted_prompt = system_prompt_text + """

## 重要限制

你可以使用以下工具：
- rag_summarize: 从知识库检索信息，帮助用户了解如何填写工单

禁止执行以下操作：
- 查询现有工单详情
- 查看处理员信息
- 分类已有工单
- 访问数据库中的任何业务数据
- 自动创建工单

你的职责是：
1. 分析用户问题，给出专业建议
2. 如果用户需要创建工单，告知他们前往工单页面手动提交
3. 不要主动收集联系方式或自动创建工单
4. 当用户明确要求“创建工单”时，回复中包含关键词“建议您创建工单”或“请前往工单页面”，并简要总结问题

## 工单创建指引

当用户要求创建工单时，请按以下格式回复：

**问题分析**：[简要总结用户问题]

**建议您创建工单**，并在工单描述中补充以下信息（缺失部分请用括号提示）：
- 问题描述：[用户原始问题] (请补充：具体页面/模块名称)
- 设备环境：(请填写：操作系统、浏览器版本)
- 复现步骤：(请填写：详细操作步骤)
- 截图附件：(如有，请上传相关截图)

这样可以帮助技术团队更快定位问题。
"""
        
        from langchain.prompts import PromptTemplate
        prompt = PromptTemplate.from_template(
            template=restricted_prompt + "\n\nQuestion: {input}\n\n{agent_scratchpad}"
        )
        
        # 创建 ReAct Agent
        agent = create_react_agent(
            self.model,
            self.tools,
            prompt,
        )
        
        # 创建受限 Agent 执行器，同样施加步数与超时上限。
        executor_config = load_agent_config().get("executor", {}) or {}
        self.agent_executor = AgentExecutor(
            agent=agent,
            tools=self.tools,
            verbose=bool(executor_config.get("verbose", True)),
            return_intermediate_steps=True,
            handle_parsing_errors=True,  # 处理解析错误
            max_iterations=int(executor_config.get("max_iterations", 10)),
            max_execution_time=float(executor_config.get("timeout", 60)),
            early_stopping_method="force",
        )
        
        # 历史对话存储
        from ai.handler.chat_history_store import ChatHistoryStore
        self.history_store = ChatHistoryStore()
    
    def chat(self, query: str, user_id: str = "default_user", ai_id: str = "user_assistant", 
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
                history_context = "\n".join([
                    f"{'用户' if msg['speaker'] == 'user' else 'AI'}: {msg['content']}"
                    for msg in history_messages[:-1]
                ])
                full_input = f"历史对话：\n{history_context}\n\n当前问题：{query}"
            else:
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
            logging.error(f"受限 Agent 聊天失败：{e}")
            import traceback
            logging.error(traceback.format_exc())
            return conversation_id or str(uuid.uuid4()), f"抱歉，处理问题时发生错误：{str(e)}"
