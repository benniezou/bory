package com.bory.qc.domain.dto;

/**
 * 不合格品单处置入参
 * <p>
 * 处置方式驱动 HOLD 库存转换：RTV/SCRAP → REJECTED，CONCESSION/DOWNGRADE → AVAILABLE，
 * REWORK 不移动库存（保持 HOLD 待复检）。单据统一关闭为 CLOSED。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class QcNcrDisposeDTO
{
    /** 不合格品单ID */
    private Long id;

    /** 处置方式：RTV/REWORK/CONCESSION/SCRAP/DOWNGRADE */
    private String dispositionType;

    /** MRB 评审意见 */
    private String dispositionOpinion;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDispositionType() { return dispositionType; }
    public void setDispositionType(String dispositionType) { this.dispositionType = dispositionType; }

    public String getDispositionOpinion() { return dispositionOpinion; }
    public void setDispositionOpinion(String dispositionOpinion) { this.dispositionOpinion = dispositionOpinion; }
}
