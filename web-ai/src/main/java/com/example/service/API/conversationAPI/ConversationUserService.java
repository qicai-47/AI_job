package com.example.service.API.conversationAPI;

import com.example.pojo.ConversationUser;

import java.util.List;

/**
 * 用户与对话关联服务接口
 */
public interface ConversationUserService {

    /**
     * 根据用户 ID 查询对话列表
     * @param userId 用户 ID
     * @return 用户对话关联列表
     */
    List<ConversationUser> findByUserId(Integer userId);

    /**
     * 根据用户 ID 和对话 ID 查询关联记录
     * @param userId 用户 ID
     * @param conversationId 对话 ID
     * @return 关联对象
     */
    ConversationUser findByUserIdAndConversationId(Integer userId, String conversationId);

    /**
     * 创建用户与对话关联
     * @param userId 用户 ID
     * @param conversationId 对话 ID
     * @return 是否成功
     */
    boolean create(Integer userId, String conversationId);

    /**
     * 删除用户与对话关联
     * @param userId 用户 ID
     * @param conversationId 对话 ID
     * @return 是否成功
     */
    boolean delete(Integer userId, String conversationId);

    /**
     * 删除对话的所有关联
     * @param conversationId 对话 ID
     * @return 是否成功
     */
    boolean deleteByConversationId(String conversationId);
}
