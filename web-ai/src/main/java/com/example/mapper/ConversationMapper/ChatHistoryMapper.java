package com.example.mapper.ConversationMapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 聊天历史数据访问接口
 */
@Mapper
public interface ChatHistoryMapper {

    /**
     * 根据会话 ID 获取消息列表
     * @param conversationId 会话 ID
     * @return 消息列表
     */
    @Select("SELECT speaker, content, timestamp FROM chat_history WHERE conversation_id = #{conversationId} ORDER BY created_at ASC")
    List<Map<String, Object>> getMessagesByConversationId(@Param("conversationId") String conversationId);
}
