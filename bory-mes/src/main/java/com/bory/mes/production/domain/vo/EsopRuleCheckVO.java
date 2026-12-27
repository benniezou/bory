package com.bory.mes.production.domain.vo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * ESOP 适用规则发布前静态预检结果（§7 M01 冲突预检 + Y08 SOP 指向校验）。
 * <p>
 * 首期口径（自裁，规格 FE-G17 采用值方向）：静态预检 ≠ 运行时判定——预检问题首期 OBSERVE，
 * 仅阻断级（同 code 生效区间重叠 / 未指向具体 SOP）阻止发布，其余以警告返回现场解释。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopRuleCheckVO implements Serializable
{
    private static final long serialVersionUID = 1L;

    private Boolean pass;
    /** 阻断项（存在则 publish 拒绝） */
    private List<String> errors = new ArrayList<>();
    /** 观察项（不阻断，进解释） */
    private List<String> warnings = new ArrayList<>();

    public Boolean getPass() { return pass; }
    public void setPass(Boolean pass) { this.pass = pass; }
    public List<String> getErrors() { return errors; }
    public void setErrors(List<String> errors) { this.errors = errors; }
    public List<String> getWarnings() { return warnings; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings; }
}
