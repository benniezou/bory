package com.bory.eam.mold.domain.vo;

import com.bory.eam.mold.domain.MoldLifeRecord;

/**
 * 寿命台账列表行（design §7.3）：在实体上补充模具编号/名称快照，
 * 列表页无需逐行回查主档、也不直接渲染雪花 ID。
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldLifeRecordVO extends MoldLifeRecord
{
    private static final long serialVersionUID = 1L;

    /** 模具编号（列表渲染用，非 mold_life_record 列） */
    private String moldCode;

    /** 模具名称（列表渲染用，非 mold_life_record 列） */
    private String moldName;

    public String getMoldCode() { return moldCode; }
    public void setMoldCode(String moldCode) { this.moldCode = moldCode; }

    public String getMoldName() { return moldName; }
    public void setMoldName(String moldName) { this.moldName = moldName; }
}
