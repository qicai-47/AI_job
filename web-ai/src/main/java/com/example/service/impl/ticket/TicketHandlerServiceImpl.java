package com.example.service.impl.ticket;

import com.example.mapper.TicketMapper.TicketHandlerMapper;
import com.example.mapper.UserMapper.UserRegisterMapper;
import com.example.pojo.TicketHandler;
import com.example.pojo.User;
import com.example.service.API.ticketAPI.TicketHandlerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TicketHandlerServiceImpl implements TicketHandlerService {
    
    @Autowired
    private TicketHandlerMapper handlerMapper;
    
    @Autowired
    private UserRegisterMapper userMapper;
    
    @Override
    public List<TicketHandler> getAllHandlers() {
        return handlerMapper.getAllHandlers();
    }
    
    @Override
    public TicketHandler getHandlerById(Integer id) {
        return handlerMapper.getHandlerById(id);
    }
    
    @Override
    public TicketHandler getHandlerByUserId(Long userId) {
        return handlerMapper.getHandlerByUserId(userId);
    }
    
    @Override
    @Transactional
    public boolean createHandler(TicketHandler handler) {
        if (handler.getMaxTickets() == null) handler.setMaxTickets(10);
        if (handler.getCurrentTickets() == null) handler.setCurrentTickets(0);
        if (handler.getIsAvailable() == null) handler.setIsAvailable(1);
        if (handler.getRating() == null) handler.setRating(5.00);
        if (handler.getCompletedCount() == null) handler.setCompletedCount(0);
        
        // 更新用户权限为处理员
        User user = new User();
        user.setId(handler.getUserId().intValue());
        user.setRole("HANDLER");
        userMapper.updateUserRole(user);
        
        return handlerMapper.insertHandler(handler) > 0;
    }
    
    @Override
    public boolean updateHandler(TicketHandler handler) {
        return handlerMapper.updateHandler(handler) > 0;
    }
    
    @Override
    @Transactional
    public boolean deleteHandler(Integer id) {
        // 先获取处理员信息
        TicketHandler handler = handlerMapper.getHandlerById(id);
        if (handler == null) {
            return false;
        }
        
        // TODO: 检查是否有正在处理的工单，如果有则不允许删除或需要转移
        // 这里暂时直接删除，实际项目中应该增加校验逻辑
        
        // 删除处理员记录
        boolean deleted = handlerMapper.deleteHandler(id) > 0;
        
        if (deleted) {
            // 将用户角色恢复为普通用户
            User user = new User();
            user.setId(handler.getUserId().intValue());
            user.setRole("USER");
            userMapper.updateUserRole(user);
        }
        
        return deleted;
    }
    
    @Override
    public List<TicketHandler> getAvailableHandlers() {
        return handlerMapper.getAvailableHandlers();
    }
    
    @Override
    @Transactional
    public boolean incrementCurrentTickets(Integer handlerId) {
        return handlerMapper.incrementCurrentTickets(handlerId) > 0;
    }
}
