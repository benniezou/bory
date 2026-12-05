-- =====================================================================
-- 固定资产分类字典 V1.0 —— 历史数据迁移与校验
-- 适用：MySQL 8+ / 本项目 aerps
--
-- 使用顺序：
--   1. 执行 01_asset_category_ddl.sql（结构）
--   2. 调 POST /asset/category/seed 初始化分类目录（推荐）
--      或由管理员在页面点击「初始化分类」按钮
--   3. 按本文件第 1 节盘点历史资产，制定映射清单
--   4. 执行映射 SQL（第 2 节为模板，禁止全量塞入「其他固定资产」）
--   5. 执行第 3 节校验，全部返回 0 行才可切换正式业务
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 迁移前盘点
-- ---------------------------------------------------------------------
-- 1.1 现有资产数量按「资产大类」分布（asset_category 是扩展判别，不是新分类）
SELECT asset_category, COUNT(*) AS asset_count
FROM asset_info
WHERE del_flag = '0'
GROUP BY asset_category;

-- 1.2 尚未分类的资产（迁移完成后此结果应为 0；如保留待分类，需登记清单）
SELECT id, asset_code, asset_name, asset_category, asset_status
FROM asset_info
WHERE del_flag = '0'
  AND category_id IS NULL
ORDER BY asset_code;

-- 1.3 分类目录初始化结果
SELECT category_level, COUNT(*) AS category_count
FROM asset_category
WHERE del_flag = '0'
GROUP BY category_level
ORDER BY category_level;

-- ---------------------------------------------------------------------
-- 2. 历史资产映射（模板，按实际盘点结果逐条执行）
-- ---------------------------------------------------------------------
-- 2.1 按「资产编号」精确映射（推荐：可控、可审计）
-- UPDATE asset_info
-- SET category_id   = (SELECT id FROM asset_category WHERE category_code = 'FA_PRODUCTION_CNC' AND del_flag = '0'),
--     category_code = 'FA_PRODUCTION_CNC',
--     category_name = 'CNC加工中心'
-- WHERE asset_code = 'AST-202612-00001'
--   AND del_flag = '0';

-- 2.2 按「资产大类 + 名称关键字」批量映射（执行前先用同样条件 SELECT 复核）
-- UPDATE asset_info
-- SET category_id   = (SELECT id FROM asset_category WHERE category_code = 'FA_OFFICE_COMPUTER' AND del_flag = '0'),
--     category_code = 'FA_OFFICE_COMPUTER',
--     category_name = '电脑'
-- WHERE asset_category = 'COMPUTER'
--   AND asset_name LIKE '%电脑%'
--   AND category_id IS NULL
--   AND del_flag = '0';

-- 2.3 无法判断的资产保持 category_id = NULL，登记到「待分类清单」，
--     不得为了清零而统一归入 FA_OTHER_GENERAL。

-- 2.4 迁移时保留历史折旧参数：只补分类字段，不覆盖
--     depreciation_method / useful_life_months / residual_rate。
--     若历史资产缺少起算规则，可按企业会计政策统一补默认值（示例）：
-- UPDATE asset_info
-- SET depreciation_start_rule = 'NEXT_MONTH'
-- WHERE del_flag = '0'
--   AND depreciation_start_rule IS NULL;

-- ---------------------------------------------------------------------
-- 3. 迁移后校验（每条必须返回 0 行）
-- ---------------------------------------------------------------------

-- 3.1 资产引用了不存在或已删除的分类
SELECT a.id, a.asset_code, a.category_id
FROM asset_info a
LEFT JOIN asset_category c ON a.category_id = c.id
WHERE a.del_flag = '0'
  AND a.category_id IS NOT NULL
  AND (c.id IS NULL OR c.del_flag <> '0');

-- 3.2 资产选择了非末级分类
SELECT a.id, a.asset_code, c.category_code, c.category_name
FROM asset_info a
INNER JOIN asset_category c ON a.category_id = c.id
WHERE a.del_flag = '0'
  AND c.is_leaf <> 1;

-- 3.3 资产选择了已停用分类（历史资产允许，但需确认清单）
SELECT a.id, a.asset_code, c.category_code, c.category_name
FROM asset_info a
INNER JOIN asset_category c ON a.category_id = c.id
WHERE a.del_flag = '0'
  AND c.status <> 1;

-- 3.4 资产折旧参数缺失
SELECT id, asset_code, asset_name,
       depreciation_method, useful_life_months, residual_rate, depreciation_start_rule
FROM asset_info
WHERE del_flag = '0'
  AND (depreciation_method IS NULL
    OR useful_life_months IS NULL
    OR residual_rate IS NULL
    OR depreciation_start_rule IS NULL);

-- 3.5 分类路径为空或格式错误（必须以 / 开头和结尾）
SELECT id, category_code, category_name, category_path
FROM asset_category
WHERE del_flag = '0'
  AND (category_path IS NULL
    OR category_path = ''
    OR category_path NOT LIKE '/%/');

-- 3.6 分类层级与路径段数不一致（路径 /id/id/ 的段数应等于 category_level）
SELECT id, category_code, category_name, category_level, category_path,
       (LENGTH(category_path) - LENGTH(REPLACE(category_path, '/', '')) - 1) AS path_depth
FROM asset_category
WHERE del_flag = '0'
  AND (LENGTH(category_path) - LENGTH(REPLACE(category_path, '/', '')) - 1) <> category_level;

-- 3.7 父分类不存在 / 已删除 / 层级不连续
SELECT c.id, c.category_code, c.category_name, c.parent_id, c.category_level
FROM asset_category c
LEFT JOIN asset_category p ON c.parent_id = p.id
WHERE c.del_flag = '0'
  AND c.parent_id IS NOT NULL
  AND (p.id IS NULL OR p.del_flag <> '0' OR c.category_level <> p.category_level + 1);

-- 3.8 父分类被标记为末级，但实际存在子分类
SELECT p.id, p.category_code, p.category_name, p.is_leaf
FROM asset_category p
WHERE p.del_flag = '0'
  AND p.is_leaf = 1
  AND EXISTS (SELECT 1 FROM asset_category c
              WHERE c.del_flag = '0' AND c.parent_id = p.id);

-- 3.9 分类编码重复（唯一索引应已阻止，用于迁移库二次核对）
SELECT category_code, COUNT(*) AS cnt
FROM asset_category
GROUP BY category_code
HAVING COUNT(*) > 1;

-- 3.10 分类被资产引用但分类已被逻辑删除（逻辑删除守卫失效时会出现）
SELECT c.id, c.category_code, c.category_name, COUNT(a.id) AS asset_count
FROM asset_category c
INNER JOIN asset_info a ON a.category_id = c.id AND a.del_flag = '0'
WHERE c.del_flag = '2'
GROUP BY c.id, c.category_code, c.category_name;
