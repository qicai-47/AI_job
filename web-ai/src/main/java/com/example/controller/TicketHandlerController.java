package com.example.controller;

import com.example.pojo.Result;
import com.example.pojo.TicketHandler;
import com.example.service.API.ticketAPI.TicketHandlerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/handler")
public class TicketHandlerController {
    
    @Autowired
    private TicketHandlerService handlerService;
    
    @GetMapping("/list")
    public Result getAllHandlers() {
        try {
            List<TicketHandler> handlers = handlerService.getAllHandlers();
            return Result.success(handlers);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("获取处理员列表失败：" + e.getMessage());
        }
    }
    
    @GetMapping("/{id:\\d+}")
    public Result getHandlerById(@PathVariable Integer id) {
        try {
            TicketHandler handler = handlerService.getHandlerById(id);
            if (handler == null) {
                return Result.error("处理员不存在");
            }
            return Result.success(handler);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("获取处理员信息失败：" + e.getMessage());
        }
    }
    
    @PostMapping
    public Result createHandler(@RequestBody Map<String, Object> params) {
        try {
            TicketHandler handler = new TicketHandler();
            handler.setUserId(((Number) params.get("userId")).longValue());
            handler.setName((String) params.get("name"));
            handler.setDepartment((String) params.get("department"));
            handler.setSpecialty((String) params.get("specialty"));
            handler.setMaxTickets(params.get("maxTickets") != null ? 
                ((Number) params.get("maxTickets")).intValue() : 10);
            handler.setIsAvailable(params.get("isAvailable") != null ? 
                ((Number) params.get("isAvailable")).intValue() : 1);
            
            boolean success = handlerService.createHandler(handler);
            if (success) {
                return Result.success("添加成功");
            }
            return Result.error("添加失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("添加失败：" + e.getMessage());
        }
    }
    
    @PutMapping("/{id:\\d+}")
    public Result updateHandler(@PathVariable Integer id, @RequestBody Map<String, Object> params) {
        try {
            TicketHandler handler = handlerService.getHandlerById(id);
            if (handler == null) {
                return Result.error("处理员不存在");
            }
            
            handler.setUserId(((Number) params.get("userId")).longValue());
            handler.setName((String) params.get("name"));
            handler.setDepartment((String) params.get("department"));
            handler.setSpecialty((String) params.get("specialty"));
            handler.setMaxTickets(((Number) params.get("maxTickets")).intValue());
            handler.setIsAvailable(((Number) params.get("isAvailable")).intValue());
            
            boolean success = handlerService.updateHandler(handler);
            if (success) {
                return Result.success("修改成功");
            }
            return Result.error("修改失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("修改失败：" + e.getMessage());
        }
    }
    
    @DeleteMapping("/{id:\\d+}")
    public Result deleteHandler(@PathVariable Integer id) {
        try {
            boolean success = handlerService.deleteHandler(id);
            if (success) {
                return Result.success("删除成功");
            }
            return Result.error("删除失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("删除失败：" + e.getMessage());
        }
    }
    
    @GetMapping("/available")
    public Result getAvailableHandlers() {
        try {
            List<TicketHandler> handlers = handlerService.getAvailableHandlers();
            return Result.success(handlers);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("获取可用处理员失败：" + e.getMessage());
        }
    }
}
