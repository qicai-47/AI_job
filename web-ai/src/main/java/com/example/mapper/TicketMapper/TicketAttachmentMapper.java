package com.example.mapper.TicketMapper;

import com.example.pojo.TicketAttachment;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 工单附件 Mapper 接口
 */
@Mapper
public interface TicketAttachmentMapper {

    /**
     * 插入工单附件关联
     * @param attachment 工单附件对象
     * @return 影响行数
     */
    @Insert("INSERT INTO ticket_attachment (ticket_id, file_path, file_name, file_size, upload_time, is_active, upload_user_id, file_md5) " +
            "VALUES (#{ticketId}, #{filePath}, #{fileName}, #{fileSize}, #{uploadTime}, #{isActive}, #{uploadUserId}, #{fileMd5})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TicketAttachment attachment);

    /**
     * 根据工单 ID 查询所有附件
     * @param ticketId 工单 ID
     * @return 附件列表
     */
    @Select("SELECT * FROM ticket_attachment WHERE ticket_id = #{ticketId} AND is_active = 1 ORDER BY upload_time DESC")
    List<TicketAttachment> findByTicketId(Integer ticketId);

    /**
     * 根据工单 ID 查询所有附件（包括已删除的）
     * @param ticketId 工单 ID
     * @return 附件列表
     */
    @Select("SELECT * FROM ticket_attachment WHERE ticket_id = #{ticketId} ORDER BY upload_time DESC")
    List<TicketAttachment> findAllByTicketId(Integer ticketId);

    /**
     * 根据文件路径查询附件
     * @param filePath 文件路径
     * @return 附件对象
     */
    @Select("SELECT * FROM ticket_attachment WHERE file_path = #{filePath}")
    TicketAttachment findByFilePath(String filePath);

    /**
     * 根据 ID 查询附件
     * @param id 主键 ID
     * @return 附件对象
     */
    @Select("SELECT * FROM ticket_attachment WHERE id = #{id}")
    TicketAttachment findById(Integer id);

    /**
     * 根据 MD5 查询附件（用于秒传）
     * @param fileMd5 文件 MD5 值
     * @return 附件列表
     */
    @Select("SELECT * FROM ticket_attachment WHERE file_md5 = #{fileMd5} AND is_active = 1")
    List<TicketAttachment> findByMd5(String fileMd5);

    /**
     * 更新附件状态（软删除）
     * @param id 主键 ID
     * @param isActive 是否活跃
     * @return 影响行数
     */
    @Update("UPDATE ticket_attachment SET is_active = #{isActive} WHERE id = #{id}")
    int updateStatus(@Param("id") Integer id, @Param("isActive") Integer isActive);

    /**
     * 批量插入附件
     * @param attachments 附件列表
     * @return 影响行数
     */
    @Insert("<script>" +
            "INSERT INTO ticket_attachment (ticket_id, file_path, file_name, file_size, upload_time, is_active, upload_user_id, file_md5) " +
            "VALUES " +
            "<foreach collection='list' item='item' separator=','>" +
            "(#{item.ticketId}, #{item.filePath}, #{item.fileName}, #{item.fileSize}, #{item.uploadTime}, #{item.isActive}, #{item.uploadUserId}, #{item.fileMd5})" +
            "</foreach>" +
            "</script>")
    int batchInsert(@Param("list") List<TicketAttachment> attachments);

    /**
     * 删除工单的所有附件关联（物理删除）
     * @param ticketId 工单 ID
     * @return 影响行数
     */
    @Delete("DELETE FROM ticket_attachment WHERE ticket_id = #{ticketId}")
    int deleteByTicketId(Integer ticketId);

    /**
     * 删除单个附件关联（物理删除）
     * @param id 主键 ID
     * @return 影响行数
     */
    @Delete("DELETE FROM ticket_attachment WHERE id = #{id}")
    int deleteById(Integer id);
}
