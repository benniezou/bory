package com.bory.production.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 生产人员扩展主档，对应数据库表 prod_employee（Q090 / BORY-12-0169）。
 * <p>
 * 复用 sys_user 做账号与姓名事实源：本表一人一行（user_id 唯一），只承载生产域附加属性
 * （工种/状态）；emp_name 为建档时的中文名称快照，技能与资质明细见 {@link ProdEmployeeSkill}。
 * 编码 PE-YYYYMM-XXXXX 由统一编码中心 PROD_EMPLOYEE 发号（口径对齐 Q089 WORK_CENTER），
 * 创建后不可改；状态 ENABLED/DISABLED 与 site/work_center 主档口径一致，
 * 停用后不可被报工新引用（operator_id），存量引用不动。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@TableName("prod_employee")
public class ProdEmployee extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 人员档案编码（PE-YYYYMM-XXXXX，编码中心 PROD_EMPLOYEE 发号，创建后不可改） */
    private String empCode;

    /** 系统用户ID（sys_user.user_id，一人一档，建档后不可改） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "系统用户不能为空")
    private Long userId;

    /** 姓名快照（建档时取 sys_user 中文名称，缺省回退登录账号） */
    @Size(max = 128, message = "姓名长度不能超过128个字符")
    private String empName;

    /** 工种（文本描述，如 贴片工/焊接工；字典清单属业务决策，不预置） */
    @Size(max = 64, message = "工种长度不能超过64个字符")
    private String jobType;

    /** 状态：ENABLED 启用 / DISABLED 停用（停用后不可被报工新引用） */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 登录账号（查询侧回填 sys_user.user_name，非表列） */
    @TableField(exist = false)
    private String userName;

    /** 技能/资质条数（查询侧回填，非表列） */
    @TableField(exist = false)
    private Integer skillCount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getEmpCode() { return empCode; }
    public void setEmpCode(String empCode) { this.empCode = empCode; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getEmpName() { return empName; }
    public void setEmpName(String empName) { this.empName = empName; }

    public String getJobType() { return jobType; }
    public void setJobType(String jobType) { this.jobType = jobType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public Integer getSkillCount() { return skillCount; }
    public void setSkillCount(Integer skillCount) { this.skillCount = skillCount; }
}
