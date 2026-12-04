-- 检索结果快照人数上限配置：MySQL
-- 已执行过 SQL-v1.0.3-mysql.sql 的环境可单独执行本脚本。

UPDATE sys_config
SET config_name = '单次最大保存人次',
    description = '按人次检索时，单次快照允许保存的最大人次数',
    sort_code = 2
WHERE sys_id = 'CBDSES'
  AND config_code = 'search.snapshot.max.records';

UPDATE sys_config SET sort_code = 4
WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.file.size.mb';
UPDATE sys_config SET sort_code = 5
WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.total.size.gb';
UPDATE sys_config SET sort_code = 6
WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.user.count';
UPDATE sys_config SET sort_code = 7
WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.retention.days';
UPDATE sys_config SET sort_code = 8
WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.concurrent';

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3018, '7', 'search.snapshot.max.people', '单次最大保存人数',
       '按人数检索时，单次快照允许保存的最大人数', '10000', '3', 3,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (
    SELECT 1 FROM sys_config
    WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.people'
);


-- 快照存储磁盘最低预留空间：MySQL
-- 默认预留 5GB，管理员可在系统设置中按实际磁盘情况调整。
UPDATE sys_config
SET description = '所有快照允许占用的最大磁盘空间，不能超过磁盘可用空间扣除预留空间后的上限'
WHERE sys_id = 'CBDSES'
  AND config_code = 'search.snapshot.max.total.size.gb';

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3019, '7', 'search.snapshot.min.free.space.gb', '磁盘最低预留空间(GB)',
       '保存快照时要求磁盘至少保留的可用空间，防止快照占满系统磁盘', '5', '3', 9,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (
    SELECT 1 FROM sys_config
    WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.min.free.space.gb'
);
