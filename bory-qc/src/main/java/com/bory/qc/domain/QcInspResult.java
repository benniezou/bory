package com.bory.qc.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 检验实测结果，对应数据库表 quality_insp_result
 * <p>
 * 检验项目 × 样本序号一行；sample_seq=0 表示汇总记录。
 * 判定提交时整批写入，详情页与基线项目左连接后合并展示。
 * 本表无 del_flag：实测记录不做逻辑删除，重检按新检验轮次新建检验批。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("quality_insp_result")
public class QcInspResult extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验批ID（quality_insp_lot.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspId;

    /** 检验项目ID（quality_item.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long itemId;

    /** 检验项目编码快照 */
    private String itemCode;

    /** 检验项目名称快照 */
    private String itemName;

    /** 样本序号（汇总记录为0） */
    private Integer sampleSeq;

    /** 值类型：NUMERIC/BOOLEAN/TEXT */
    private String valueType;

    /** 实测数值 */
    private BigDecimal measuredVal;

    /** 实测文本/外观描述 */
    private String measuredText;

    /** 标准值快照 */
    private BigDecimal standardVal;

    /** 上限值快照 */
    private BigDecimal upperLimit;

    /** 下限值快照 */
    private BigDecimal lowerLimit;

    /** 单项判定：PASS/FAIL */
    private String itemResult;

    /** 该项发现不良数量 */
    private BigDecimal defectQty;

    /** 不良现象代码 */
    private String defectCode;

    /** 不良现象描述 */
    private String defectDesc;

    /** 检测图片/附件URL */
    private String attachmentUrls;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getInspId() { return inspId; }
    public void setInspId(Long inspId) { this.inspId = inspId; }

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

    public BigDecimal getStandardVal() { return standardVal; }
    public void setStandardVal(BigDecimal standardVal) { this.standardVal = standardVal; }

    public BigDecimal getUpperLimit() { return upperLimit; }
    public void setUpperLimit(BigDecimal upperLimit) { this.upperLimit = upperLimit; }

    public BigDecimal getLowerLimit() { return lowerLimit; }
    public void setLowerLimit(BigDecimal lowerLimit) { this.lowerLimit = lowerLimit; }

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
