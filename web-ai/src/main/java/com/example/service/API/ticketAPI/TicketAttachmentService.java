package com.example.service.API.ticketAPI;

import com.example.pojo.TicketAttachment;

import java.util.List;

/**
 * 工单附件服务接口
 */
public interface TicketAttachmentService {

    /**
     * 添加工单附件关联
     * @param attachment 工单附件对象
     * @return 附件 ID
     */
    Integer addAttachment(TicketAttachment attachment);

    /**
     * 批量添加附件关联
     * @param attachments 附件列表
     * @return 成功添加的数量
     */
    int batchAddAttachments(List<TicketAttachment> attachments);

    /**
     * 根据工单 ID 查询所有活跃附件
     * @param ticketId 工单 ID
     * @return 附件列表
     */
    List<TicketAttachment> getAttachmentsByTicketId(Integer ticketId);

    /**
     * 根据工单 ID 查询所有附件（包括已删除的）
     * @param ticketId 工单 ID
     * @return 附件列表
     */
    List<TicketAttachment> getAllAttachmentsByTicketId(Integer ticketId);

    /**
     * 根据文件路径查询附件
     * @param filePath 文件路径
     * @return 附件对象
     */
    TicketAttachment getAttachmentByFilePath(String filePath);

    /**
     * 根据 ID 查询附件
     * @param id 主键 ID
     * @return 附件对象
     */
    TicketAttachment getAttachmentById(Integer id);

    /**
     * 根据 MD5 查询附件（用于秒传）
     * @param fileMd5 文件 MD5 值
     * @return 附件列表
     */
    List<TicketAttachment> getAttachmentsByMd5(String fileMd5);

    /**
     * 更新附件状态（软删除）
     * @param id 附件 ID
     * @param isActive 是否活跃（1-活跃，0-删除）
     * @return 是否成功
     */
    boolean updateAttachmentStatus(Integer id, Integer isActive);

    /**
     * 批量更新附件状态
     * @param ids 附件 ID 列表
     * @param isActive 是否活跃
     * @return 成功的数量
     */
    int batchUpdateAttachmentStatus(List<Integer> ids, Integer isActive);

    /**
     * 删除单个附件关联（物理删除）
     * @param id 附件 ID
     * @return 是否成功
     */
    boolean deleteAttachment(Integer id);

    /**
     * 删除工单的所有附件关联（物理删除）
     * @param ticketId 工单 ID
     * @return 是否成功
     */
    boolean deleteAttachmentsByTicketId(Integer ticketId);

    /**
     * 检查文件是否已被上传（用于秒传）
     * @param fileMd5 文件 MD5 值
     * @return true-已存在，false-不存在
     */
    boolean isFileExists(String fileMd5);
}
