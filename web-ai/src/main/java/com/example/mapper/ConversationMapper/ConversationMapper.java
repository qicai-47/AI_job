package com.example.mapper.ConversationMapper;

import com.example.pojo.Conversation;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 对话数据访问接口
 */
@Mapper
public interface ConversationMapper {

    /**
     * 根据对话 ID 查询对话
     * @param conversationId 对话 ID
     * @return 对话对象
     */
    @Select("SELECT * FROM conversation WHERE id = #{conversationId}")
    Conversation findById(@Param("conversationId") String conversationId);

    /**
     * 插入对话记录
     * @param conversation 对话对象
     * @return 影响的行数
     */
    @Insert("INSERT INTO conversation(id, title, ai_id, created_at, updated_at) " +
            "VALUES(#{id}, #{title}, #{aiId}, #{createdAt}, #{updatedAt})")
    int insert(Conversation conversation);

    /**
     * 更新对话标题
     * @param conversationId 对话 ID
     * @param title 新标题
     * @return 影响的行数
     */
    @Update("UPDATE conversation SET title = #{title}, updated_at = NOW() WHERE id = #{conversationId}")
    int updateTitle(@Param("conversationId") String conversationId, @Param("title") String title);

    /**
     * 删除对话记录
     * @param conversationId 对话 ID
     * @return 影响的行数
     */
    @Delete("DELETE FROM conversation WHERE id = #{conversationId}")
    int deleteById(@Param("conversationId") String conversationId);

    /**
     * 查询所有对话
     * @return 对话列表
     */
    @Select("SELECT * FROM conversation ORDER BY updated_at DESC")
    List<Conversation> findAll();
}
