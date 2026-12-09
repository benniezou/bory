package com.bory.inventory.domain.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * QC 库存状态转换命令：检验判定后驱动余额在 IQC_PENDING/HOLD/AVAILABLE/REJECTED/SCRAP 间转移
 * <p>
 * 一次命令对应一个检验批的一次放行动作；eventKey 区分同一检验单的多次库存动作
 * （如首轮放行 RELEASE、NCR 处置处置单号），与行号、目标状态共同组成流水幂等键。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class QcTransitionCommand
{
    /** 检验批ID（quality_insp_lot.id，写入流水 doc_id） */
    private Long inspId;

    /** 检验单号（写入流水 doc_no） */
    private String inspNo;

    /** 库存动作标识（同一检验单多次转换的唯一区分，如 RELEASE / NCR 单号） */
    private String eventKey;

    /** 过账操作人 */
    private String operator;

    /** 状态转换行 */
    private List<QcTransitionLine> lines = new ArrayList<>();

    public Long getInspId() { return inspId; }
    public void setInspId(Long inspId) { this.inspId = inspId; }

    public String getInspNo() { return inspNo; }
    public void setInspNo(String inspNo) { this.inspNo = inspNo; }

    public String getEventKey() { return eventKey; }
    public void setEventKey(String eventKey) { this.eventKey = eventKey; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public List<QcTransitionLine> getLines() { return lines; }
    public void setLines(List<QcTransitionLine> lines) { this.lines = lines; }
}
