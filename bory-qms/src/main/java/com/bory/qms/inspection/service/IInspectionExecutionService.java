package com.bory.qms.inspection.service;

import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.inspection.domain.InspectionOrder;
import com.bory.qms.inspection.domain.dto.DefectEntryDTO;
import com.bory.qms.inspection.domain.dto.OrderConfirmDTO;
import com.bory.qms.inspection.domain.dto.OrderSubmitDTO;
import com.bory.qms.inspection.domain.dto.ReinspectDTO;
import com.bory.qms.inspection.domain.dto.ResultSaveDTO;

/**
 * 检验执行服务（执行单轮次、实测录入自动判定、提交、质量确认、复检）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IInspectionExecutionService
{
    IPage<InspectionOrder> selectPage(Page<InspectionOrder> page, InspectionOrder query);

    /** 开始/继续检验：无进行中执行单则按轮次新建，返回执行单ID */
    Long start(Long taskId, Long userId);

    Map<String, Object> detail(Long orderId);

    /** 整单覆盖式保存实测结果（自动判定，人工改判必须备注） */
    void saveResults(ResultSaveDTO dto, Long userId);

    void addDefect(DefectEntryDTO dto, Long userId);

    /** 提交检验（按项目 Ac/Re 聚合判定） */
    void submit(Long orderId, OrderSubmitDTO dto, Long userId);

    /** 质量确认；判定不合格时同事务生成 NCR + 自动冻结 + 发件箱事件 */
    void confirm(Long orderId, OrderConfirmDTO dto, Long userId);

    /** 复检：在原任务上新建下一轮执行单 */
    Long reinspect(ReinspectDTO dto, Long userId);

    void cancelOrder(Long orderId, String reason, Long userId);
}
