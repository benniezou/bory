package com.bory.inventory.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryIssueItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 出库单明细 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryIssueItemMapper extends BaseMapper<InventoryIssueItem>
{
    /**
     * 物理删除某出库单的全部明细行，用于草稿整单替换。
     * <p>
     * 唯一键 uk_inv_issue_item_line 是 (issue_id, line_no)，逻辑删除会把旧行留在表里
     * 导致同号行无法重新插入，因此草稿替换必须物理删除。
     * </p>
     */
    int deleteByIssueId(@Param("issueId") Long issueId);

    /**
     * 锁定某出库单的全部明细行（当前读，行级 FOR UPDATE）。
     * <p>用于追加式编辑：REPEATABLE READ 下普通 SELECT 读的是事务一致性快照，
     * 锁等待期间其它事务已提交的明细行看不到，续号会撞唯一键 uk_inv_issue_item_line。</p>
     */
    List<InventoryIssueItem> selectByIssueIdForUpdate(@Param("issueId") Long issueId);
}
