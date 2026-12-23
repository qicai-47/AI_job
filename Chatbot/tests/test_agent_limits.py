def test_react_agent_executor_receives_configured_limits():
    import ai.api.service as service

    # 若运行环境未配置模型密钥，服务会降级为 None；本地配置完整时应验证真实执行器。
    if service.agent is not None:
        assert service.agent.agent_executor.max_iterations == 10
        assert service.agent.agent_executor.max_execution_time == 60
        assert service.agent.agent_executor.handle_parsing_errors is True
    if service.restricted_agent is not None:
        assert service.restricted_agent.agent_executor.max_iterations == 10
        assert service.restricted_agent.agent_executor.max_execution_time == 60
