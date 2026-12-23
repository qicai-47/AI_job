package com.example.mapper.ConversationMapper;

import com.example.pojo.ConversationUser;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 用户与对话关联数据访问接口
 */
@Mapper
public interface ConversationUserMapper {

    /**
     * 根据用户 ID 查询对话列表
     * @param userId 用户 ID
     * @return 用户对话关联列表
     */
    @Select("SELECT * FROM conversation_user WHERE user_id = #{userId} ORDER BY created_at DESC")
    List<ConversationUser> findByUserId(@Param("userId") Integer userId);

    /**
     * 根据对话 ID 和用户 ID 查询关联记录
     * @param userId 用户 ID
     * @param conversationId 对话 ID
     * @return 关联对象
     */
    @Select("SELECT * FROM conversation_user WHERE user_id = #{userId} AND conversation_id = #{conversationId}")
    ConversationUser findByUserIdAndConversationId(@Param("userId") Integer userId, @Param("conversationId") String conversationId);

    /**
     * 插入用户与对话关联记录
     * @param conversationUser 关联对象
     * @return 影响的行数
     */
    @Insert("INSERT INTO conversation_user(user_id, conversation_id, created_at) " +
            "VALUES(#{userId}, #{conversationId}, #{createdAt})")
    int insert(ConversationUser conversationUser);

    /**
     * 删除用户与对话关联记录
     * @param userId 用户 ID
     * @param conversationId 对话 ID
     * @return 影响的行数
     */
    @Delete("DELETE FROM conversation_user WHERE user_id = #{userId} AND conversation_id = #{conversationId}")
    int deleteByUserIdAndConversationId(@Param("userId") Integer userId, @Param("conversationId") String conversationId);

    /**
     * 根据对话 ID 删除所有关联记录
     * @param conversationId 对话 ID
     * @return 影响的行数
     */
    @Delete("DELETE FROM conversation_user WHERE conversation_id = #{conversationId}")
    int deleteByConversationId(@Param("conversationId") String conversationId);
}
