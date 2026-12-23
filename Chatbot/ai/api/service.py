"""
AI 服务 API 接口
提供 HTTP API 供 Java 后端调用
"""
import os
import sys
import time

# 添加 Chatbot 目录到 sys.path（本文件位于 Chatbot/ai/api/service.py）
CHATBOT_ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, CHATBOT_ROOT)

from flask import Flask, request, jsonify
from ai.handler.ticket_service import TicketService
from ai.handler.logger_handler import get_app_logger
from ai.api.service_auth import require_service_token

app = Flask(__name__)
logger = get_app_logger("api")

# 初始化售后工单服务
ticket_service = TicketService()

# 初始化 ReAct Agent（真正的智能体）
try:
    from ai.agent.react_agent import ReactAgent
    agent = ReactAgent()
    logger.info("ReAct Agent 初始化成功")
except Exception as e:
    logger.error(f"ReAct Agent 初始化失败：{e}，将使用简单模式")
    agent = None

# 初始化受限 ReAct Agent（用于普通用户）
try:
    from ai.agent.restricted_react_agent import RestrictedReactAgent
    restricted_agent = RestrictedReactAgent()
    logger.info("Restricted ReAct Agent 初始化成功")
except Exception as e:
    logger.error(f"Restricted ReAct Agent 初始化失败：{e}")
    restricted_agent = None


@app.route('/api/classify-ticket', methods=['POST'])
@require_service_token
def classify_ticket():
    """
    AI 自动分类售后工单
    :return: JSON 响应
    """
    try:
        data = request.get_json()
        if not data:
            return jsonify({
                'code': 400,
                'message': '请求参数为空'
            }), 400
        
        ticket_no = data.get('ticket_no')
        if not ticket_no:
            return jsonify({
                'code': 400,
                'message': '售后工单编号不能为空'
            }), 400
        
        logger.info(f"收到售后工单分类请求：工单编号={ticket_no}")
        
        # 查询售后工单信息
        ticket_data = ticket_service.get_ticket_by_ticket_no(ticket_no)
        if not ticket_data:
            return jsonify({
                'code': 404,
                'message': f'未找到售后工单：{ticket_no}'
            }), 404
        
        description = ticket_data.get('description', '')
        if not description:
            return jsonify({
                'code': 400,
                'message': '售后工单描述为空，无法分类'
            }), 400
        
        # 执行售后工单自动分类
        attachments = ticket_data.get('attachments_with_content', [])
        category = ticket_service.auto_classify_ticket(description, attachments)
        
        if category:
            logger.info(f"售后工单分类成功：{ticket_no} -> {category}")
            return jsonify({
                'code': 200,
                'message': '售后工单分类成功',
                'data': category
            })
        else:
            logger.error(f"售后工单分类失败：{ticket_no}")
            return jsonify({
                'code': 500,
                'message': '售后工单分类失败，请稍后重试'
            }), 500
            
    except Exception as e:
        logger.error(f"分类接口异常：{e}")
        import traceback
        logger.error(traceback.format_exc())
        return jsonify({
            'code': 500,
            'message': f'服务器内部错误：{str(e)}'
        }), 500


@app.route('/health', methods=['GET'])
def health():
    """健康检查接口"""
    return jsonify({
        'code': 200,
        'message': 'AI 服务运行正常'
    })


@app.route('/ai/chat', methods=['POST'])
@require_service_token
def ai_chat():
    """AI 聊天接口 - 根据 ai_id 选择不同的 Agent"""
    try:
        data = request.get_json()
        if not data:
            return jsonify({
                'success': False,
                'error': '请求参数为空'
            }), 400
        
        question = data.get('question', '')
        user_id = data.get('user_id', 'default_user')
        ai_id = data.get('ai_id', 'ai_assistant')
        conversation_id = data.get('conversation_id', '')
        
        logger.info(f"收到聊天请求：user={user_id}, ai_id={ai_id}, question={question[:50]}...")
        
        # 根据 ai_id 选择 Agent
        # 管理员使用完整功能的 Agent，普通用户使用受限 Agent
        if ai_id == 'admin_ticket_assistant':
            # 管理员 AI 助手 - 使用完整功能的 Agent
            current_agent = agent
            logger.info("使用管理员 Agent（完整权限）")
        else:
            # 普通用户 AI 助手 - 使用受限 Agent
            current_agent = restricted_agent
            logger.info("使用受限 Agent（仅知识库访问）")
        
        # 使用选定的 Agent
        if current_agent:
            try:
                conv_id, response_text = current_agent.chat(
                    query=question,
                    user_id=user_id,
                    ai_id=ai_id,
                    conversation_id=conversation_id if conversation_id else None
                )
                logger.info(f"Agent 回复成功，长度：{len(response_text)}")
                
                return jsonify({
                    'success': True,
                    'data': {
                        'answer': response_text,
                        'conversation_id': conv_id,
                        'title': '新对话'
                    }
                })
            except Exception as e:
                logger.error(f"Agent 调用失败：{e}")
                import traceback
                logger.error(traceback.format_exc())
                return jsonify({
                    'success': False,
                    'error': f'Agent 处理失败：{str(e)}'
                }), 500
        else:
            # 降级：简单回复
            return jsonify({
                'success': True,
                'data': {
                    'answer': f'AI Agent 未初始化，无法处理您的问题。\n您的问题：{question}',
                    'conversation_id': conversation_id or 'conv_' + str(int(time.time())),
                    'title': '新对话'
                }
            })
        
    except Exception as e:
        logger.error(f"聊天接口异常：{e}")
        import traceback
        logger.error(traceback.format_exc())
        return jsonify({
            'success': False,
            'error': f'服务器内部错误：{str(e)}'
        }), 500


@app.route('/ai/history', methods=['GET'])
@require_service_token
def get_history():
    """获取历史对话 - 使用 Agent 的历史存储"""
    try:
        conversation_id = request.args.get('conversation_id', '')
        user_id = request.args.get('user_id', 'default_user')
        
        if not agent:
            return jsonify({
                'success': False,
                'error': 'Agent 未初始化'
            }), 500
        
        if not conversation_id or conversation_id == 'all':
            # 返回对话列表
            conversations = agent.history_store.get_conversations(user_id=user_id)
            return jsonify({
                'success': True,
                'data': {
                    'conversations': conversations or []
                }
            })
        else:
            # 返回单个对话的消息
            messages = agent.history_store.get_messages(conversation_id=conversation_id)
            return jsonify({
                'success': True,
                'data': {
                    'conversation_id': conversation_id,
                    'messages': messages or []
                }
            })
    except Exception as e:
        logger.error(f"获取历史失败：{e}")
        return jsonify({
            'success': False,
            'error': str(e)
        }), 500


@app.route('/ai/history', methods=['DELETE'])
@require_service_token
def delete_history():
    """删除历史对话 - 使用 Agent 的历史存储"""
    try:
        data = request.get_json()
        conversation_id = data.get('conversation_id', '')
        
        if not agent:
            return jsonify({
                'success': False,
                'error': 'Agent 未初始化'
            }), 500
        
        logger.info(f"删除对话：{conversation_id}")
        success = agent.history_store.delete_conversation(conversation_id)
        
        return jsonify({
            'success': success,
            'message': '删除成功' if success else '删除失败',
            'data': None
        })
    except Exception as e:
        logger.error(f"删除历史失败：{e}")
        return jsonify({
            'success': False,
            'error': str(e)
        }), 500


@app.route('/ai/history/rename', methods=['PUT'])
@require_service_token
def rename_conversation():
    """重命名对话 - 使用 Agent 的历史存储"""
    try:
        data = request.get_json()
        conversation_id = data.get('conversation_id', '')
        title = data.get('title', '')
        
        if not agent:
            return jsonify({
                'success': False,
                'error': 'Agent 未初始化'
            }), 500
        
        logger.info(f"重命名对话：{conversation_id} -> {title}")
        success = agent.history_store.rename_conversation(conversation_id, title)
        
        return jsonify({
            'success': success,
            'message': '标题已更新' if success else '更新失败',
            'data': None
        })
    except Exception as e:
        logger.error(f"重命名失败：{e}")
        return jsonify({
            'success': False,
            'error': str(e)
        }), 500


if __name__ == '__main__':
    logger.info("启动 AI 服务 API...")
    # 默认只监听本机，避免 AI 服务被局域网直接访问；需要远程访问时设置 AI_SERVICE_HOST=0.0.0.0
    app.run(host=os.getenv("AI_SERVICE_HOST", "127.0.0.1"), port=5000, debug=False)
