-- =============================================================
-- 历史固定资产台账导入前置调整
-- 关联需求：资产台账导入「資產分類層級字典 (11).xlsx」（1052 条历史明细）
-- 内容：
--   1. 启用明细用到的 67 个国标分类及其祖先路径（当前全部停用）
--   2. 非末级目标分类置为末级（其子类当前全部停用，不显示在可选树中）
--   3. 资产编号 ASSET_INFO 规则流水位数 3 -> 4（1052 条同月导入会突破 999）
-- 幂等：可重复执行；回滚见文件末尾说明
-- =============================================================

-- 1. 启用 67 个目标分类 + 其祖先路径节点（category_path 格式 /id1/id2/.../）
--    注意：AssetCategoryConstants 中 STATUS_ENABLED=1、STATUS_DISABLED=0
UPDATE asset_category
SET status = 1, update_time = NOW()
WHERE del_flag = '0'
  AND id IN (
    SELECT id FROM (
        SELECT t.id
        FROM asset_category t
        WHERE t.del_flag = '0'
          AND t.category_code IN (
            'B010101', 'B010102', 'B010103', 'B0202', 'B0203', 'B0204',
            'B0205', 'B020502', 'B030201', 'B0304', 'B040201', 'B040202',
            'B040203', 'B040204', 'B040206', 'B040207', 'B040208', 'B0403',
            'B0404', 'B040401', 'B0405', 'B040501', 'B0407', 'B0409',
            'B0410', 'B041001', 'B0411', 'B041201', 'B0413', 'B0414',
            'B050101', 'B050201', 'B050203', 'B050301', 'B050302', 'B0504',
            'B050401', 'B050402', 'B050404', 'B050406', 'B050501', 'B0601',
            'B060302', 'B060401', 'B070103', 'B070202', 'B080101', 'B080201',
            'B0803', 'B0804', 'B080402', 'B080403', 'B0805', 'B0806',
            'B080601', 'B080701', 'B080702', 'B080703', 'B080704', 'B0810',
            'B0902', 'B0903', 'B1001', 'B1101', 'C0103', 'C0201',
            'C0202'
          )
        UNION
        SELECT a.id
        FROM asset_category a
        JOIN asset_category t
          ON t.del_flag = '0'
         AND t.category_code IN (
            'B010101', 'B010102', 'B010103', 'B0202', 'B0203', 'B0204',
            'B0205', 'B020502', 'B030201', 'B0304', 'B040201', 'B040202',
            'B040203', 'B040204', 'B040206', 'B040207', 'B040208', 'B0403',
            'B0404', 'B040401', 'B0405', 'B040501', 'B0407', 'B0409',
            'B0410', 'B041001', 'B0411', 'B041201', 'B0413', 'B0414',
            'B050101', 'B050201', 'B050203', 'B050301', 'B050302', 'B0504',
            'B050401', 'B050402', 'B050404', 'B050406', 'B050501', 'B0601',
            'B060302', 'B060401', 'B070103', 'B070202', 'B080101', 'B080201',
            'B0803', 'B0804', 'B080402', 'B080403', 'B0805', 'B0806',
            'B080601', 'B080701', 'B080702', 'B080703', 'B080704', 'B0810',
            'B0902', 'B0903', 'B1001', 'B1101', 'C0103', 'C0201',
            'C0202'
          )
         AND t.category_path LIKE CONCAT('%/', a.id, '/%')
        WHERE a.del_flag = '0'
    ) target_ids
  );

-- 2. 非末级目标分类置为末级（明细按这些分类编码直接归类；部分分类存在已启用子类，
--    置 is_leaf=1 后父级本身也可选。若将来不再直接归类到父级，需将对应父类 is_leaf 置回 0）
UPDATE asset_category
SET is_leaf = 1, update_time = NOW()
WHERE del_flag = '0'
  AND is_leaf = 0
  AND category_code IN (
    'B010101', 'B010102', 'B010103', 'B0202', 'B0203', 'B0204',
    'B0205', 'B020502', 'B030201', 'B0304', 'B040201', 'B040202',
    'B040203', 'B040204', 'B040206', 'B040207', 'B040208', 'B0403',
    'B0404', 'B040401', 'B0405', 'B040501', 'B0407', 'B0409',
    'B0410', 'B041001', 'B0411', 'B041201', 'B0413', 'B0414',
    'B050101', 'B050201', 'B050203', 'B050301', 'B050302', 'B0504',
    'B050401', 'B050402', 'B050404', 'B050406', 'B050501', 'B0601',
    'B060302', 'B060401', 'B070103', 'B070202', 'B080101', 'B080201',
    'B0803', 'B0804', 'B080402', 'B080403', 'B0805', 'B0806',
    'B080601', 'B080701', 'B080702', 'B080703', 'B080704', 'B0810',
    'B0902', 'B0903', 'B1001', 'B1101', 'C0103', 'C0201',
    'C0202'
  );

-- 3. 启用导入明细映射到的 14 个使用部门（sys_dept.status：0=正常 1=停用；
--    这些部门当前全部为停用状态，导入校验会拒绝带部门的历史明细）
UPDATE sys_dept
SET status = '0', update_time = NOW()
WHERE del_flag = '0'
  AND status <> '0'
  AND dept_name IN (
    '组装一课', '主轴加工课', '注塑成型课', '粉末冶金课', '品保部', '管理部',
    '滚齿加工课', '资材部', '工务部', '工装模具室', '研发部', '财务部',
    '营销部', '制造部'
  );

-- 4. 资产编号规则流水位 3 -> 4（同期 1052 条编号需求；overflow_policy=ERROR 下 3 位会在第 1000 条失败）
UPDATE sys_number_rule
SET sequence_length = 4, update_time = NOW()
WHERE del_flag = '0'
  AND rule_code = 'ASSET_INFO'
  AND status = 1;

-- 5. 校验（预期：target=67、enabled≥67、leaf_ready=67、dept_ready=14、rule_len=4）
-- SELECT COUNT(*) AS target FROM asset_category WHERE del_flag='0' AND category_code IN (...同上...);
-- SELECT COUNT(*) AS leaf_ready FROM asset_category WHERE del_flag='0' AND status=1 AND is_leaf=1 AND category_code IN (...同上...);
-- SELECT rule_code, version, status, sequence_length FROM sys_number_rule WHERE rule_code='ASSET_INFO' AND del_flag='0';

-- 回滚说明：
--   UPDATE sys_number_rule SET sequence_length = 3 WHERE rule_code = 'ASSET_INFO' AND status = 1;
--   分类 status / is_leaf 如需恢复停用/非末级，按上表编码反向 UPDATE 即可（导入台账后不建议回退）。
