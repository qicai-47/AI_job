package com.example.mapper.TicketMapper;

import com.example.pojo.Ticket;
import com.example.pojo.TicketRecord;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 工单数据访问接口
 */
@Mapper
public interface TicketMapper {

    /**
     * 插入工单
     * @param ticket 工单对象
     * @return 影响的行数
     */
    @Insert("INSERT INTO ticket(ticket_no, channel, submit_time, user_id, contact_name, " +
            "contact_phone, contact_email, department, description, category, priority, " +
            "attachments, status, current_handler_id, current_handler_name, update_time) " +
            "VALUES(#{ticketNo}, #{channel}, #{submitTime}, #{userId}, #{contactName}, " +
            "#{contactPhone}, #{contactEmail}, #{department}, #{description}, #{category}, " +
            "#{priority}, #{attachments,typeHandler=com.example.handler.ListTypeHandler}, #{status}, #{currentHandlerId}, #{currentHandlerName}, #{updateTime})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Ticket ticket);

    /**
     * 根据 ID 查询工单
     * @param id 工单 ID
     * @return 工单对象
     */
    @Select("SELECT * FROM ticket WHERE id = #{id}")
    Ticket findById(@Param("id") Integer id);

    /**
     * 根据工单号查询工单
     * @param ticketNo 工单号
     * @return 工单对象
     */
    @Select("SELECT * FROM ticket WHERE ticket_no = #{ticketNo}")
    Ticket findByTicketNo(@Param("ticketNo") String ticketNo);

    /**
     * 根据用户 ID 查询工单列表
     * @param userId 用户 ID
     * @return 工单列表
     */
    @Select("SELECT * FROM ticket WHERE user_id = #{userId} ORDER BY submit_time DESC")
    List<Ticket> findByUserId(@Param("userId") Integer userId);

    /**
     * 查询所有工单列表
     * @return 工单列表
     */
    @Select("SELECT * FROM ticket ORDER BY submit_time DESC")
    List<Ticket> findAll();

    /**
     * 根据状态查询工单列表
     * @param status 工单状态
     * @return 工单列表
     */
    @Select("SELECT * FROM ticket WHERE status = #{status} ORDER BY FIELD(priority, '紧急', '高', '中', '低'), submit_time ASC")
    List<Ticket> findByStatus(@Param("status") String status);

    /**
     * 更新工单信息（动态更新，只更新非 null 字段）
     * @param ticket 工单对象
     * @return 影响的行数
     */
    @Update("<script>UPDATE ticket " +
            "<set>" +
            "<if test='channel != null'>channel = #{channel},</if>" +
            "<if test='contactName != null'>contact_name = #{contactName},</if>" +
            "<if test='contactPhone != null'>contact_phone = #{contactPhone},</if>" +
            "<if test='contactEmail != null'>contact_email = #{contactEmail},</if>" +
            "<if test='department != null'>department = #{department},</if>" +
            "<if test='description != null'>description = #{description},</if>" +
            "<if test='category != null'>category = #{category},</if>" +
            "<if test='priority != null'>priority = #{priority},</if>" +
            "<if test='attachments != null'>attachments = #{attachments,typeHandler=com.example.handler.ListTypeHandler},</if>" +
            "<if test='status != null'>status = #{status},</if>" +
            "<if test='currentHandlerId != null'>current_handler_id = #{currentHandlerId},</if>" +
            "<if test='currentHandlerName != null'>current_handler_name = #{currentHandlerName},</if>" +
            "<if test='handlerComment != null'>handler_comment = #{handlerComment},</if>" +
            "<if test='rating != null'>rating = #{rating},</if>" +
            "<if test='qcStatus != null'>qc_status = #{qcStatus},</if>" +
            "<if test='qcRating != null'>qc_rating = #{qcRating},</if>" +
            "<if test='qcComment != null'>qc_comment = #{qcComment},</if>" +
            "<if test='qcUserId != null'>qc_user_id = #{qcUserId},</if>" +
            "<if test='qcTime != null'>qc_time = #{qcTime},</if>" +
            "update_time = #{updateTime}" +
            "</set>" +
            "WHERE id = #{id}</script>")
    int update(Ticket ticket);

    /**
     * 只更新工单分类和更新时间
     * @param id 工单 ID
     * @param category 新分类
     * @return 影响的行数
     */
    @Update("UPDATE ticket SET category = #{category}, update_time = NOW() WHERE id = #{id}")
    int updateCategory(@Param("id") Integer id, @Param("category") String category);

    /**
     * 删除工单
     * @param id 工单 ID
     * @return 影响的行数
     */
    @Delete("DELETE FROM ticket WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);

    // ==================== 工单记录相关方法 ====================

    /**
     * 插入工单记录
     * @param record 工单记录对象
     * @return 影响的行数
     */
    @Insert("INSERT INTO ticket_record(ticket_id, operator_id, operator_name, action_type, " +
            "action_content, status_change, remark, rating, operation_time) " +
            "VALUES(#{ticketId}, #{operatorId}, #{operatorName}, #{actionType}, " +
            "#{actionContent}, #{statusChange}, #{remark}, #{rating}, #{operationTime})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRecord(TicketRecord record);

    /**
     * 根据工单 ID 查询记录列表
     * @param ticketId 工单 ID
     * @return 工单记录列表
     */
    @Select("SELECT * FROM ticket_record WHERE ticket_id = #{ticketId} ORDER BY operation_time DESC")
    List<TicketRecord> findRecordsByTicketId(@Param("ticketId") Integer ticketId);

    /**
     * 删除工单记录
     * @param id 记录 ID
     * @return 影响的行数
     */
    @Delete("DELETE FROM ticket_record WHERE id = #{id}")
    int deleteRecordById(@Param("id") Integer id);
    
    /**
     * 计算处理员的平均评分（只计算已评分的工单）
     * @param handlerId 处理员ID
     * @return 平均评分，如果没有评分记录则返回 null
     */
    @Select("SELECT AVG(rating) as avg_rating FROM ticket WHERE current_handler_id = #{handlerId} AND rating IS NOT NULL")
    Double calculateAverageRating(@Param("handlerId") Integer handlerId);
}
