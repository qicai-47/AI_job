package com.example.service.API.ticketAPI;

import com.example.pojo.Ticket;
import com.example.pojo.TicketRecord;

import java.util.List;

/**
 * 工单服务接口
 */
public interface TicketService {

    /**
     * 创建工单
     * @param ticket 工单对象
     * @return 创建的工单 ID
     */
    Integer createTicket(Ticket ticket);

    /**
     * 根据 ID 获取工单详情
     * @param id 工单 ID
     * @return 工单对象
     */
    Ticket getTicketById(Integer id);

    /**
     * 根据工单号获取工单详情
     * @param ticketNo 工单号
     * @return 工单对象
     */
    Ticket getTicketByTicketNo(String ticketNo);

    /**
     * 获取用户的工单列表
     * @param userId 用户 ID
     * @return 工单列表
     */
    List<Ticket> getUserTickets(Integer userId);

    /**
     * 获取所有工单列表
     * @return 工单列表
     */
    List<Ticket> getAllTickets();

    /**
     * 更新工单信息
     * @param ticket 工单对象
     * @return 是否成功
     */
    boolean updateTicket(Ticket ticket);

    /**
     * 只更新工单分类
     * @param ticketId 工单 ID
     * @param category 新分类
     * @return 是否成功
     */
    boolean updateTicketCategory(Integer ticketId, String category);

    /**
     * 删除工单
     * @param id 工单 ID
     * @return 是否成功
     */
    boolean deleteTicket(Integer id);

    /**
     * 添加工单记录
     * @param record 工单记录对象
     * @return 记录 ID
     */
    Integer addTicketRecord(TicketRecord record);

    /**
     * 获取工单记录列表
     * @param ticketId 工单 ID
     * @return 工单记录列表
     */
    List<TicketRecord> getTicketRecords(Integer ticketId);

    /**
     * 自动派单 - 批量为待处理工单分配处理员
     * @return 派单结果反馈信息
     */
    String autoAssignTickets();

    /**
     * 质检通过
     * @param ticketId 工单ID
     * @param qcId 质检员ID
     * @param rating 评分
     * @param comment 质检意见
     * @return 是否成功
     */
    boolean qcApprove(Integer ticketId, Integer qcId, Integer rating, String comment);

    /**
     * 质检退回
     * @param ticketId 工单ID
     * @param qcId 质检员ID
     * @param comment 退回原因
     * @return 是否成功
     */
    boolean qcReject(Integer ticketId, Integer qcId, String comment);
}
