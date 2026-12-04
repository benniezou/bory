package com.bory.qc.domain.dto;

import java.math.BigDecimal;

/**
 * 实测结果提交行：检验项目 × 样本序号
 * <p>
 * 判定时整批写入 quality_insp_result；标准值与上下限以基线项目为准，
 * 前端只回传实测值与判定，服务端按 itemId 回填快照，避免客户端篡改标准。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class QcResultItem
{
    /** 检验项目ID（quality_item.id，可空表示临时项目） */
    private Long itemId;

    /** 检验项目编码快照 */
    private String itemCode;

    /** 检验项目名称快照 */
    private String itemName;

    /** 样本序号（汇总记录为0，为空按0处理） */
    private Integer sampleSeq;

    /** 值类型：NUMERIC/BOOLEAN/TEXT */
    private String valueType;

    /** 实测数值 */
    private BigDecimal measuredVal;

    /** 实测文本/外观描述 */
    private String measuredText;

    /** 单项判定：PASS/FAIL */
    private String itemResult;

    /** 该项发现不良数量 */
    private BigDecimal defectQty;

    /** 不良现象代码 */
    private String defectCode;

    /** 不良现象描述 */
    private String defectDesc;

    /** 检测图片/附件URL（逗号分隔） */
    private String attachmentUrls;

    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }

    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public Integer getSampleSeq() { return sampleSeq; }
    public void setSampleSeq(Integer sampleSeq) { this.sampleSeq = sampleSeq; }

    public String getValueType() { return valueType; }
    public void setValueType(String valueType) { this.valueType = valueType; }

    public BigDecimal getMeasuredVal() { return measuredVal; }
    public void setMeasuredVal(BigDecimal measuredVal) { this.measuredVal = measuredVal; }

    public String getMeasuredText() { return measuredText; }
    public void setMeasuredText(String measuredText) { this.measuredText = measuredText; }

    public String getItemResult() { return itemResult; }
    public void setItemResult(String itemResult) { this.itemResult = itemResult; }

    public BigDecimal getDefectQty() { return defectQty; }
    public void setDefectQty(BigDecimal defectQty) { this.defectQty = defectQty; }

    public String getDefectCode() { return defectCode; }
    public void setDefectCode(String defectCode) { this.defectCode = defectCode; }

    public String getDefectDesc() { return defectDesc; }
    public void setDefectDesc(String defectDesc) { this.defectDesc = defectDesc; }

    public String getAttachmentUrls() { return attachmentUrls; }
    public void setAttachmentUrls(String attachmentUrls) { this.attachmentUrls = attachmentUrls; }
}
