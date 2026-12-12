-- 20261213_q040_schema_migration_backfill.sql
-- Q040 / BORY-12-0089：sys_schema_migration 历史行补齐元数据 + 重复脚本名去重定性。
-- 执行库:aerps(仅操作 sys_schema_migration 单表;脚本不写死库名,以 DATABASE() 为作用域)。
--
-- 背景(2026-12-13 本地 aerps 只读实测,bory_readonly 仅 SELECT):
--   total 26 / script_sha256 IS NULL 19 / applied_at IS NULL 19 / applied_by IS NULL 19;
--   applied_by 分布:NULL 19、register-migration 6、manual-root 1。
--   原工单台账数字(22/19)系 Q048 落地前快照,行数已增至 26,缺元数据行数 19 不变。
--   id=1..18 对应脚本文件在仓库基线 8254659 全部存在,且自入库后无二次提交改动
--   (git log 每文件仅 1 个 add commit),按现存文件回填 sha256 可靠。
--   id=19 `sql/print/01_print_center_ddl 2.sql` 文件已不在仓库(macOS 复制产生的
--   " 2" 后缀副本,内容与 id=16 同源),sha 不可考,不伪造。
--
-- 方案:
--   1) id 1..18:回填 script_sha256(基线 8254659 仓库现存文件实测值)、
--      applied_at 取脚本文件定稿时间近似值(主工作区文件系统 mtime,实测执行时间
--      未留痕,备注注明为记账口径)、applied_by='backfill-register'、remark 补口径说明。
--   2) id=19 去重定性:保留行作历史证据(不删除、不改 script_name 以免与 id=16 唯一键
--      uk_schema_migration_script 冲突),applied_by='backfill-register',
--      script_sha256/applied_at 维持 NULL 并在 remark 注明不可考、指向 id=16 正主。
--   幂等:每条 UPDATE 均以 "script_sha256 IS NULL AND applied_by IS NULL" 为守卫,
--   重复执行为 0 行受影响空操作。
--
-- 执行前必须:
--   1) 备份目标表:
--      mysqldump --single-transaction aerps sys_schema_migration \
--        > backup/Q040_sys_schema_migration_$(date +%Y%m%d%H%M).sql
--   2) DDL/DML 评审 + 生产执行前审批(runbooks/ddl-review-checklist.md)。
--   3) 本脚本自身执行后按既有纪律用 deploy/scripts/register-migration.sh 登记账本
--      (注意 Q110 已知缺陷:该脚本 --batch 取 NULL 渲染成字符串 "NULL",登记新行不受影响)。
-- 回滚:从备份恢复 sys_schema_migration;或逐条反向 UPDATE 置回
--   SET script_sha256=NULL, applied_at=NULL, applied_by=NULL,
--       remark='历史补录，执行时间未知'(id 1..18)/原 id=19 备注。
-- 验证:文末只读 SELECT——[V1] 应为 0 行;[V2] 应返回 1 行 id=19 墓碑;
--   [V3] 应返回 total=26 / sha_null=1(仅 id=19)/ applied_at_null=1 / by_backfill=19。

-- ============================================================
-- 1) sql/migration 历史 5 条(id 1..5)
-- ============================================================
UPDATE sys_schema_migration SET
  script_sha256='e2c36d72f1c7d7df6c61fb0db40391d838d26292b8c1ff89c723926d821ec441',
  applied_at='2026-12-10 10:27:23.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/migration/20261204_customer_contract_import.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='7d790fd16a151403f91ef823d27f0f6529c32ffa214614ed2d33abe63d6fb1f0',
  applied_at='2026-12-10 11:50:48.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/migration/20261210_asset_os_type_dict.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='97afc4b14c510ed53de8f5f29b9cd344627ec8f1dc5c9a04b6b947f10a434a69',
  applied_at='2026-12-10 13:59:30.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/migration/20261210_it_device_codes.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='0dc9e97c39fdbf82f96e1b90ff132fcfc47c0d1e14ec5e2c10970ec12a9c90f8',
  applied_at='2026-12-10 13:15:25.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/migration/20261210_qms_code_dicts.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='1aa1f12c05da4fbeef759b650538950acafaa0f5aac38ad7b238aed9912a6309',
  applied_at='2026-12-10 10:39:45.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/migration/20261210_supplier_company_status_dict.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

-- ============================================================
-- 2) sql/equipment_v11 历史 10 条(id 6..15,同批定稿 mtime 2026-12-10 20:04:01)
-- ============================================================
UPDATE sys_schema_migration SET
  script_sha256='5cb9234fc0813e9510d8a7034de08b9ef3aad052a369af5a5a05cc3e0d45ad40',
  applied_at='2026-12-10 20:04:01.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/equipment_v11/01_md_equipment_identity.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='40f50d17d2e0d656808e395b37e5efa2b02b26bff703122a611b817795f5b6c9',
  applied_at='2026-12-10 20:04:01.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/equipment_v11/02_migrate_eam_equipment.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='d543d658fcd457cbbc35db828072cbbb0fca7800c313d9cb458379a8763d6694',
  applied_at='2026-12-10 20:04:01.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/equipment_v11/03_rename_to_md.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='4df3fe503dad36ad7ab29c9cdff75cf1c11d2cd7d560ea89ab31d291e918bdd1',
  applied_at='2026-12-10 20:04:01.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/equipment_v11/04_enums_and_code_comment.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='7818288924b694d406dff5601229bb5745777e3cb552924c0942088cbdd1a622',
  applied_at='2026-12-10 20:04:01.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/equipment_v11/05_md_equipment_asset_code.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='6595c69d6ecfcef5f33528d1a3abe5d7fdfce99fddfbc0201407925774d31c24',
  applied_at='2026-12-10 20:04:01.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/equipment_v11/06_md_column_comments.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='7d8c2cc080c911ac6da466f093c2f3de99c6736cdcc0d91f63f69447cb88fcd4',
  applied_at='2026-12-10 20:04:01.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/equipment_v11/07_md_equipment_ledger_bridge.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='15b577ffa1bf6bc4cebd4c3ec024d63332766437a4e5375b7fd229df0991dfa4',
  applied_at='2026-12-10 20:04:01.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/equipment_v11/08_backfill_update_by_name.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='68e4a1a14d63edaa4e605bd5ccdd9b3012cf73d6f1b1026a341fdcb284f178e0',
  applied_at='2026-12-10 20:04:01.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/equipment_v11/09_it_equipment_link.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='3b00f1decbe75199b65ed6b53fcb7057559f63d0c0b410a7e44b973f008500c5',
  applied_at='2026-12-10 20:04:01.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/equipment_v11/10_it_menus.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

-- ============================================================
-- 3) sql/print 历史 3 条(id 16..18)
-- ============================================================
UPDATE sys_schema_migration SET
  script_sha256='4c003508669196ae1a7ea1f274c0cb500288f3f257340a2cea87ead0d630fa27',
  applied_at='2026-12-10 09:39:43.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/print/01_print_center_ddl.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='0854f7fd9cc064f69c33885f38cf2bfc79410b659573fd762a8bab53fe7ee969',
  applied_at='2026-12-10 10:28:54.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/print/02_print_center_menu.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

UPDATE sys_schema_migration SET
  script_sha256='9a552577a6417cbcf5d163aa84a0e847530362b008685e40b05da74a7cc1e8ac',
  applied_at='2026-12-10 11:02:07.000',
  applied_by='backfill-register',
  remark='Q040 补录:sha256 按基线 8254659 仓库文件实测;applied_at 取文件定稿时间近似(mtime),非实测执行时间'
WHERE script_name='sql/print/03_purchase_order_template.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

-- ============================================================
-- 4) 重复脚本名去重定性(id=19,文件已不在仓库,不伪造 sha)
-- ============================================================
UPDATE sys_schema_migration SET
  applied_by='backfill-register',
  remark='Q040 去重定性:id=16 sql/print/01_print_center_ddl.sql 的重复副本(macOS 复制产生" 2"文件名),仓库文件已移除;sha256/applied_at 不可考维持 NULL,以 id=16 登记为准;禁止再按本路径登记同名脚本'
WHERE script_name='sql/print/01_print_center_ddl 2.sql'
  AND script_sha256 IS NULL AND applied_by IS NULL;

-- ============================================================
-- 验证(只读)
-- ============================================================
-- [V1] 未补齐且非墓碑的行——应为 0 行
SELECT id, script_name FROM sys_schema_migration
WHERE script_sha256 IS NULL AND id <> 19;

-- [V2] id=19 墓碑定性——应返回 1 行,applied_by='backfill-register' 且 remark 含"去重定性"
SELECT id, script_name, script_sha256, applied_at, applied_by, remark
FROM sys_schema_migration WHERE id=19;

-- [V3] 汇总:期望 total=26, sha_null=1, applied_at_null=1, backfill=19
SELECT COUNT(*) total,
       SUM(script_sha256 IS NULL) sha_null,
       SUM(applied_at IS NULL) applied_at_null,
       SUM(applied_by='backfill-register') backfill
FROM sys_schema_migration;
