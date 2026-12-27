-- ============================================================================
-- 20261221_site_root_codes_drop_top_prefix.sql
-- 地点 V2 六大顶级领域根编码去掉 TOP- 前缀：
--   公司地点 COMP   办公地点 OFFC   仓库地点 WHSE
--   值班地点 DUTY   宿舍地点 DORM   生产地点 PROD
-- ============================================================================
SET NAMES utf8mb4;

START TRANSACTION;

UPDATE gad_site SET site_code = 'COMP', update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-COMP' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

UPDATE gad_site SET site_code = 'OFFC', update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-OFFC' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

UPDATE gad_site SET site_code = 'WHSE', update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-WHSE' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

UPDATE gad_site SET site_code = 'DUTY', update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-DUTY' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

UPDATE gad_site SET site_code = 'DORM', update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-DORM' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

UPDATE gad_site SET site_code = 'PROD', update_by = 'migration', update_time = sysdate()
 WHERE site_code = 'TOP-PROD' AND parent_id = 0 AND primary_usage = 'SYSTEM' AND del_flag = '0';

COMMIT;
