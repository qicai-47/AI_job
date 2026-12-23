package com.example.mapper.TicketMapper;

import com.example.pojo.TicketHandler;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface TicketHandlerMapper {
    
    @Select("SELECT th.id, th.user_id, th.name, th.department, th.specialty, th.max_tickets, " +
            "(SELECT COUNT(*) FROM ticket t WHERE t.current_handler_id = th.user_id AND t.status NOT IN ('已解决', '已关闭')) as current_tickets, " +
            "th.is_available, " +
            "(SELECT AVG(t.rating) FROM ticket t WHERE t.current_handler_id = th.user_id AND t.rating IS NOT NULL) as rating, " +
            "(SELECT COUNT(*) FROM ticket t WHERE t.current_handler_id = th.user_id AND t.status IN ('已解决', '已关闭')) as completed_count, " +
            "th.create_time, th.update_time, u.username " +
            "FROM ticket_handler th LEFT JOIN user u ON th.user_id = u.id ORDER BY th.id DESC")
    List<TicketHandler> getAllHandlers();
    
    @Select("SELECT th.*, u.username FROM ticket_handler th LEFT JOIN user u ON th.user_id = u.id WHERE th.id = #{id}")
    TicketHandler getHandlerById(Integer id);
    
    @Select("SELECT th.*, u.username FROM ticket_handler th LEFT JOIN user u ON th.user_id = u.id WHERE th.user_id = #{userId}")
    TicketHandler getHandlerByUserId(Long userId);
    
    @Insert("INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) " +
            "VALUES (#{userId}, #{name}, #{department}, #{specialty}, #{maxTickets}, #{currentTickets}, #{isAvailable}, #{rating}, #{completedCount})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertHandler(TicketHandler handler);
    
    @Update("UPDATE ticket_handler SET user_id=#{userId}, name=#{name}, department=#{department}, specialty=#{specialty}, " +
            "max_tickets=#{maxTickets}, is_available=#{isAvailable}, rating=#{rating}, completed_count=#{completedCount} WHERE id=#{id}")
    int updateHandler(TicketHandler handler);
    
    @Delete("DELETE FROM ticket_handler WHERE id = #{id}")
    int deleteHandler(Integer id);
    
    @Select("SELECT th.*, u.username FROM ticket_handler th LEFT JOIN user u ON th.user_id = u.id WHERE th.is_available = 1 AND th.current_tickets < th.max_tickets")
    List<TicketHandler> getAvailableHandlers();
    
    @Select("SELECT AVG(rating) as avg_rating FROM ticket WHERE current_handler_id = #{handlerId} AND rating IS NOT NULL")
    Double calculateAverageRating(Integer handlerId);
    
    @Update("UPDATE ticket_handler SET current_tickets = current_tickets + 1, update_time = NOW() WHERE id = #{handlerId}")
    int incrementCurrentTickets(@Param("handlerId") Integer handlerId);
}
