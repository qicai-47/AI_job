package com.example.service.impl.ticket;

import com.example.mapper.TicketMapper.TicketAttachmentMapper;
import com.example.pojo.TicketAttachment;
import com.example.service.API.ticketAPI.TicketAttachmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工单附件服务实现类
 */
@Service
public class TicketAttachmentServiceImpl implements TicketAttachmentService {

    @Autowired
    private TicketAttachmentMapper ticketAttachmentMapper;

    @Override
    public Integer addAttachment(TicketAttachment attachment) {
        if (attachment.getUploadTime() == null) {
            attachment.setUploadTime(LocalDateTime.now());
        }
        if (attachment.getIsActive() == null) {
            attachment.setIsActive(1); // 默认为活跃状态
        }

        int result = ticketAttachmentMapper.insert(attachment);
        if (result > 0) {
            return attachment.getId();
        }
        return null;
    }

    @Override
    @Transactional
    public int batchAddAttachments(List<TicketAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return 0;
        }

        // 设置默认值
        for (TicketAttachment attachment : attachments) {
            if (attachment.getUploadTime() == null) {
                attachment.setUploadTime(LocalDateTime.now());
            }
            if (attachment.getIsActive() == null) {
                attachment.setIsActive(1);
            }
        }

        return ticketAttachmentMapper.batchInsert(attachments);
    }

    @Override
    public List<TicketAttachment> getAttachmentsByTicketId(Integer ticketId) {
        return ticketAttachmentMapper.findByTicketId(ticketId);
    }

    @Override
    public List<TicketAttachment> getAllAttachmentsByTicketId(Integer ticketId) {
        return ticketAttachmentMapper.findAllByTicketId(ticketId);
    }

    @Override
    public TicketAttachment getAttachmentByFilePath(String filePath) {
        return ticketAttachmentMapper.findByFilePath(filePath);
    }

    @Override
    public TicketAttachment getAttachmentById(Integer id) {
        return ticketAttachmentMapper.findById(id);
    }

    @Override
    public List<TicketAttachment> getAttachmentsByMd5(String fileMd5) {
        return ticketAttachmentMapper.findByMd5(fileMd5);
    }

    @Override
    @Transactional
    public boolean updateAttachmentStatus(Integer id, Integer isActive) {
        int result = ticketAttachmentMapper.updateStatus(id, isActive);
        return result > 0;
    }

    @Override
    @Transactional
    public int batchUpdateAttachmentStatus(List<Integer> ids, Integer isActive) {
        int count = 0;
        for (Integer id : ids) {
            if (ticketAttachmentMapper.updateStatus(id, isActive) > 0) {
                count++;
            }
        }
        return count;
    }

    @Override
    @Transactional
    public boolean deleteAttachment(Integer id) {
        int result = ticketAttachmentMapper.deleteById(id);
        return result > 0;
    }

    @Override
    @Transactional
    public boolean deleteAttachmentsByTicketId(Integer ticketId) {
        int result = ticketAttachmentMapper.deleteByTicketId(ticketId);
        return result > 0;
    }

    @Override
    public boolean isFileExists(String fileMd5) {
        List<TicketAttachment> attachments = ticketAttachmentMapper.findByMd5(fileMd5);
        return attachments != null && !attachments.isEmpty();
    }
}
