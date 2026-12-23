package com.example.service.impl.conversation;

import com.example.mapper.ConversationMapper.ConversationUserMapper;
import com.example.pojo.ConversationUser;
import com.example.service.API.conversationAPI.ConversationUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户与对话关联服务实现类
 */
@Service
public class ConversationUserServiceImpl implements ConversationUserService {

    @Autowired
    private ConversationUserMapper conversationUserMapper;

    @Override
    public List<ConversationUser> findByUserId(Integer userId) {
        return conversationUserMapper.findByUserId(userId);
    }

    @Override
    public ConversationUser findByUserIdAndConversationId(Integer userId, String conversationId) {
        return conversationUserMapper.findByUserIdAndConversationId(userId, conversationId);
    }

    @Override
    public boolean create(Integer userId, String conversationId) {
        if (userId == null || conversationId == null || conversationId.trim().isEmpty()) {
            return false;
        }
        
        // 检查是否已存在
        ConversationUser existing = conversationUserMapper.findByUserIdAndConversationId(userId, conversationId);
        if (existing != null) {
            return true; // 已存在，直接返回成功
        }
        
        ConversationUser conversationUser = new ConversationUser();
        conversationUser.setUserId(userId);
        conversationUser.setConversationId(conversationId);
        conversationUser.setCreatedAt(LocalDateTime.now());
        
        return conversationUserMapper.insert(conversationUser) > 0;
    }

    @Override
    public boolean delete(Integer userId, String conversationId) {
        if (userId == null || conversationId == null || conversationId.trim().isEmpty()) {
            return false;
        }
        return conversationUserMapper.deleteByUserIdAndConversationId(userId, conversationId) > 0;
    }

    @Override
    public boolean deleteByConversationId(String conversationId) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            return false;
        }
        return conversationUserMapper.deleteByConversationId(conversationId) > 0;
    }
}
