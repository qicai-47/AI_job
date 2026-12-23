package com.example.service.API.conversationAPI;

import com.example.pojo.Conversation;

import java.util.List;

/**
 * 对话服务接口
 */
public interface ConversationService {

    /**
     * 根据对话 ID 查询对话
     * @param conversationId 对话 ID
     * @return 对话对象
     */
    Conversation findById(String conversationId);

    /**
     * 创建对话
     * @param conversation 对话对象
     * @return 是否成功
     */
    boolean create(Conversation conversation);

    /**
     * 更新对话标题
     * @param conversationId 对话 ID
     * @param title 新标题
     * @return 是否成功
     */
    boolean updateTitle(String conversationId, String title);

    /**
     * 删除对话
     * @param conversationId 对话 ID
     * @return 是否成功
     */
    boolean delete(String conversationId);

    /**
     * 查询所有对话
     * @return 对话列表
     */
    List<Conversation> findAll();
}
