package com.example.service.impl.conversation;

import com.example.mapper.ConversationMapper.ConversationMapper;
import com.example.pojo.Conversation;
import com.example.service.API.conversationAPI.ConversationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 对话服务实现类
 */
@Service
public class ConversationServiceImpl implements ConversationService {

    @Autowired
    private ConversationMapper conversationMapper;

    @Override
    public Conversation findById(String conversationId) {
        return conversationMapper.findById(conversationId);
    }

    @Override
    public boolean create(Conversation conversation) {
        if (conversation.getId() == null || conversation.getId().trim().isEmpty()) {
            return false;
        }
        
        // 先检查是否已存在，如果存在则更新，不存在则插入
        Conversation existing = conversationMapper.findById(conversation.getId());
        if (existing != null) {
            // 已存在，只更新标题
            if (conversation.getTitle() != null && !conversation.getTitle().equals(existing.getTitle())) {
                return updateTitle(conversation.getId(), conversation.getTitle());
            }
            return true; // 已存在且标题相同，直接返回成功
        }
        
        // 如果创建时间为空，设置当前时间
        if (conversation.getCreatedAt() == null) {
            conversation.setCreatedAt(LocalDateTime.now());
        }
        if (conversation.getUpdatedAt() == null) {
            conversation.setUpdatedAt(LocalDateTime.now());
        }
        
        return conversationMapper.insert(conversation) > 0;
    }

    @Override
    public boolean updateTitle(String conversationId, String title) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            return false;
        }
        return conversationMapper.updateTitle(conversationId, title) > 0;
    }

    @Override
    public boolean delete(String conversationId) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            return false;
        }
        return conversationMapper.deleteById(conversationId) > 0;
    }

    @Override
    public List<Conversation> findAll() {
        return conversationMapper.findAll();
    }
}
