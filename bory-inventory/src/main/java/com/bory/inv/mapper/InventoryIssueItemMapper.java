package com.bory.inv.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inv.domain.InventoryIssueItem;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
    @Delete("DELETE FROM inv_issue_item WHERE issue_id = #{issueId}")
    int deleteByIssueId(@Param("issueId") Long issueId);

    /**
     * 锁定某出库单的全部明细行（当前读，行级 FOR UPDATE）。
     * <p>用于追加式编辑：REPEATABLE READ 下普通 SELECT 读的是事务一致性快照，
     * 锁等待期间其它事务已提交的明细行看不到，续号会撞唯一键 uk_inv_issue_item_line。</p>
     */
    @Select("SELECT * FROM inv_issue_item WHERE issue_id = #{issueId} AND del_flag = '0' "
            + "ORDER BY line_no FOR UPDATE")
    List<InventoryIssueItem> selectByIssueIdForUpdate(@Param("issueId") Long issueId);
}
