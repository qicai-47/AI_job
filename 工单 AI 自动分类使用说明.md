# 售后工单 AI 自动分类功能

## 功能概述

实现了基于 AI 的售后工单自动分类功能，可以智能分析售后工单描述和附件内容，自动为售后工单分配合适的分类标签。

## 支持的分类类型

- **产品质量问题**：产品缺陷、材料问题、制造瑕疵、功能异常、性能不达标等质量相关问题
- **退换货服务**：退货申请、换货请求、退款处理、商品更换、尺寸调整等退换流程问题
- **维修服务**：产品维修、零部件更换、保修服务、上门维修、维修进度查询等售后服务
- **使用指导**：产品使用方法、操作说明、功能介绍、维护保养、注意事项等使用咨询
- **物流配送**：配送延迟、包裹丢失、运输损坏、地址变更、签收问题、物流跟踪等配送问题
- **售后服务态度**：服务人员态度、响应速度、服务质量、沟通效果、客户体验等服务评价
- **价格与费用**：价格争议、收费疑问、优惠活动、账单问题、退款金额等费用相关问题
- **保修政策**：保修期限、保修范围、保修条件、延保服务、保修凭证等保修政策咨询
- **投诉与建议**：服务投诉、改进建议、意见反馈、满意度调查、客户关系维护等
- **配件与耗材**：配件购买、耗材补充、配件兼容性、配件价格、配件供应等配件相关问题

## 架构设计

```
前端 (HTML/JS) 
    ↓
Java Spring Boot (REST API)
    ↓
Python Flask API Service
    ↓
LangChain + Qwen3-max AI Model
```

## 文件结构

### Python 端（Chatbot）
- `/ai/prompt/ticket_classification.txt` - AI 售后工单分类提示词模板
- `/ai/handler/ticket_service.py` - 售后工单服务类（包含 `auto_classify_ticket` 方法）
- `/ai/agent/tools/agent_tools.py` - Agent 工具函数（`classify_ticket` 工具）
- `/ai/api/service.py` - Flask HTTP API 服务
- `/ai/test/test_ticket_classification.py` - 测试脚本

### Java 端（web-ai）
- `/controller/TicketController.java` - 添加 `/ticket/auto-classify` 接口

## 使用方法

### 1. 启动 Python AI 服务

```bash
cd Chatbot
python ai\api\service.py
```

服务将运行在 `http://localhost:5000`

### 2. 调用分类 API

#### 方式一：通过 Java 后端 REST API

```java
POST http://localhost:8080/ticket/auto-classify
Content-Type: application/json

{
    "ticketNo": "T20260402134939-D330A866"
}
```

响应：
```json
{
    "code": 200,
    "message": "售后工单分类成功",
    "data": "产品质量问题"
}
```

#### 方式二：直接调用 Python API

```bash
POST http://localhost:5000/api/classify-ticket
Content-Type: application/json

{
    "ticket_no": "T20260402134939-D330A866"
}
```

#### 方式三：使用 Agent 工具

```python
from ai.agent.tools.agent_tools import classify_ticket

result = classify_ticket.invoke("T20260402134939-D330A866")
print(result)  # AI 分析结果：该售后工单应分类为【产品质量问题】
```

#### 方式四：直接调用服务类

```python
from ai.handler.ticket_service import TicketService

ticket_service = TicketService()
ticket_data = ticket_service.get_ticket_by_ticket_no("T20260402134939-D330A866")

category = ticket_service.auto_classify_ticket(
    description=ticket_data['description'],
    attachments=ticket_data.get('attachments_with_content', [])
)

print(f"分类结果：{category}")
```

### 3. 运行测试脚本

```bash
cd Chatbot
python ai\test\test_ticket_classification.py
```

## API 接口文档

### Python AI 服务接口

#### 1. 售后工单分类接口
- **URL**: `/api/classify-ticket`
- **方法**: POST
- **参数**:
  ```json
  {
      "ticket_no": "售后工单编号"
  }
  ```
- **响应**:
  ```json
  {
      "code": 200,
      "message": "售后工单分类成功",
      "data": "产品质量问题"
  }
  ```

#### 2. 健康检查接口
- **URL**: `/health`
- **方法**: GET
- **响应**:
  ```json
  {
      "code": 200,
      "message": "AI 服务运行正常"
  }
  ```

### Java 后端接口

#### 售后工单自动分类接口
- **URL**: `/ticket/auto-classify`
- **方法**: POST
- **参数**:
  ```json
  {
      "ticketNo": "售后工单编号"
  }
  ```
- **功能**: 调用 Python AI 服务进行分类，并自动更新数据库中的售后工单分类字段

## 工作流程

1. **接收请求**: Java 后端或 Agent 收到售后工单分类请求
2. **查询工单**: 从数据库获取售后工单详情（描述 + 附件）
3. **构建提示词**: 将售后工单描述和附件内容填入提示词模板
4. **AI 分析**: 调用 Qwen3-max 模型进行智能分析
5. **返回结果**: 返回分类标签
6. **更新数据库**: Java 后端自动将分类结果保存到 ticket 表

## 核心代码

### TicketService.auto_classify_ticket()

```python
def auto_classify_ticket(self, description: str, attachments: List[Dict] = None) -> Optional[str]:
    """
    自动分类售后工单
    :param description: 售后工单描述
    :param attachments: 附件列表（可选）
    :return: 分类标签，失败则返回 None
    """
    # 初始化分类链
    if not self._classification_chain:
        self._classification_chain = self._build_classification_chain()
    
    # 准备输入内容
    attachments_text = ""
    if attachments:
        for att in attachments:
            content = att.get('content', '')
            if content and not content.startswith('[不支持') and not content.startswith('[图片'):
                attachments_text += f"\n附件 {att.get('filename', '')}: {content}"
    
    # 调用分类链
    result = self._classification_chain.invoke({
        'description': description,
        'attachments': attachments_text.strip() if attachments_text.strip() else '无'
    })
    
    return result.strip()
```

## 注意事项

1. **环境依赖**:
   - Python 3.8+
   - LangChain
   - Flask
   - Dashscope SDK（通义千问）

2. **配置要求**:
   - 确保 `DASHSCOPE_API_KEY` 已配置
   - Java 后端需要运行在 `localhost:8080`
   - Python AI 服务运行在 `localhost:5000`

3. **分类准确性**:
   - 工单描述越详细，分类越准确
   - 支持分析文本附件内容（如日志文件）
   - 图片附件暂不支持内容分析

4. **性能优化**:
   - 分类链会缓存，避免重复初始化
   - 异步调用可考虑使用 Celery 等任务队列

## 扩展功能

未来可以添加：
- 分类置信度评分
- 多标签分类
- 自定义分类体系
- 分类历史追溯
- 人工审核流程
- 分类准确率统计
