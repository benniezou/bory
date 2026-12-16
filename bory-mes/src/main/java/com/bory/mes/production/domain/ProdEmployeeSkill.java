package com.bory.mes.production.domain;

import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 生产人员技能/资质明细，对应数据库表 prod_employee_skill（Q090 / BORY-12-0169）。
 * <p>
 * 一人多条：技能（SKILL）与资质（QUALIFICATION）共用一条明细口径，
 * 资质类可挂证书编号（cert_no）与有效期（valid_from/valid_until，valid_until 为空视为长期有效）。
 * 技能/资质的具体字典清单属业务决策，本表只提供技术承载，取值以文本录入。
 * 状态 ENABLED/DISABLED：资质过期或失效由维护方改停用，有效期仅作展示与预警依据，
 * 报工不因其拦截（避免业务规则未定期误伤生产）。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@TableName("prod_employee_skill")
public class ProdEmployeeSkill extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 明细类型：技能 */
    public static final String TYPE_SKILL = "SKILL";

    /** 明细类型：资质 */
    public static final String TYPE_QUALIFICATION = "QUALIFICATION";

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 人员档案ID（prod_employee.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "生产人员不能为空")
    private Long employeeId;

    /** 明细类型：SKILL 技能 / QUALIFICATION 资质 */
    @NotBlank(message = "明细类型不能为空")
    private String skillType;

    /** 技能/资质名称（文本录入，字典清单属业务决策） */
    @NotBlank(message = "技能/资质名称不能为空")
    @Size(max = 128, message = "技能/资质名称长度不能超过128个字符")
    private String skillName;

    /** 证书编号（资质类可空） */
    @Size(max = 64, message = "证书编号长度不能超过64个字符")
    private String certNo;

    /** 有效期起始（可空） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validFrom;

    /** 有效期截止（可空 = 长期有效） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validUntil;

    /** 状态：ENABLED 有效 / DISABLED 停用 */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }

    public String getSkillType() { return skillType; }
    public void setSkillType(String skillType) { this.skillType = skillType; }

    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }

    public String getCertNo() { return certNo; }
    public void setCertNo(String certNo) { this.certNo = certNo; }

    public LocalDate getValidFrom() { return validFrom; }
    public void setValidFrom(LocalDate validFrom) { this.validFrom = validFrom; }

    public LocalDate getValidUntil() { return validUntil; }
    public void setValidUntil(LocalDate validUntil) { this.validUntil = validUntil; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
