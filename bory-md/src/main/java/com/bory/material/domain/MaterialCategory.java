package com.bory.material.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 物料分类层级节点实体，对应数据库表 material_category（Q055 / BORY-12-0128）
 * <p>
 * 分类的「存在性」仍以字典 erp_material_category 为准（material.category_id 存其 dict_code），
 * 本表只承载层级：一行对应一个字典分类节点，节点业务键是 dict_code（唯一），
 * 树形结构用物化路径维护：node_path 形如 /0/101/205/（路径段为 dict_code），node_level 从 1 开始；
 * 字典里有值但本表无行的分类视为一级节点（根），因此不预置业务分类数据也能出树。
 * 删除是逻辑删除（del_flag：0 存在 / 2 删除），只回收层级关系，不动字典值本身；
 * 审计字段与 remark 来自 BaseEntity。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@TableName("material_category")
public class MaterialCategory extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 分类节点业务键：sys_dict_data.dict_code（字典 erp_material_category），全局唯一 */
    private Long dictCode;

    /** 父节点 dict_code，根节点为 0 */
    private Long parentId;

    /** 物化路径，格式如 /0/101/205/（路径段为 dict_code） */
    private String nodePath;

    /** 树层级，从 1 开始，最大 MAX_NODE_LEVEL（服务层守卫） */
    private Integer nodeLevel;

    /** 同级排序号 */
    private Integer sortOrder;

    /** 状态（0启用 1停用，停用节点禁止移入/新增子级） */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDictCode() { return dictCode; }
    public void setDictCode(Long dictCode) { this.dictCode = dictCode; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public String getNodePath() { return nodePath; }
    public void setNodePath(String nodePath) { this.nodePath = nodePath; }

    public Integer getNodeLevel() { return nodeLevel; }
    public void setNodeLevel(Integer nodeLevel) { this.nodeLevel = nodeLevel; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("dictCode", getDictCode())
                .append("parentId", getParentId())
                .append("nodePath", getNodePath())
                .append("nodeLevel", getNodeLevel())
                .append("sortOrder", getSortOrder())
                .append("status", getStatus())
                .append("delFlag", getDelFlag())
                .toString();
    }
}
