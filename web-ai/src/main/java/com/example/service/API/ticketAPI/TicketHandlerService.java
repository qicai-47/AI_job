package com.example.service.API.ticketAPI;

import com.example.pojo.TicketHandler;

import java.util.List;

public interface TicketHandlerService {
    
    List<TicketHandler> getAllHandlers();
    
    TicketHandler getHandlerById(Integer id);
    
    TicketHandler getHandlerByUserId(Long userId);
    
    boolean createHandler(TicketHandler handler);
    
    boolean updateHandler(TicketHandler handler);
    
    boolean deleteHandler(Integer id);
    
    List<TicketHandler> getAvailableHandlers();
    
    /**
     * 增加处理员的当前工单数
     * @param handlerId 处理员ID
     * @return 是否成功
     */
    boolean incrementCurrentTickets(Integer handlerId);
}
