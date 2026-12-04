-- 检索结果快照磁盘空间配置：Oracle
-- 已执行过 SQL-v1.0.3-oracle.sql 的环境执行本脚本。
-- 默认保留 5GB 可用磁盘空间，管理员可在系统设置中按实际资源调整。

UPDATE SYS_CONFIG
SET DESCRIPTION = '所有快照允许占用的最大磁盘空间，不能超过磁盘可用空间扣除预留空间后的上限'
WHERE SYS_ID = 'CBDSES'
  AND CONFIG_CODE = 'search.snapshot.max.total.size.gb';

INSERT INTO SYS_CONFIG
(ID, MODULE_ID, CONFIG_CODE, CONFIG_NAME, DESCRIPTION, CONFIG_VALUE, CONFIG_TYPE, SORT_CODE,
 DELETED_FLAG, CREATE_BY, CREATE_TIME, UPDATE_BY, UPDATE_TIME, SYS_ID, WEB_SHOW, MODULE_NAME)
SELECT 3019, '7', 'search.snapshot.min.free.space.gb', '磁盘最低预留空间(GB)',
       '保存快照时要求磁盘至少保留的可用空间，防止快照占满系统磁盘', '5', '3', 9,
       '0', '1067246875800000001', SYSDATE, '1067246875800000001', SYSDATE, 'CBDSES', 'Y', '检索结果保存'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM SYS_CONFIG
    WHERE SYS_ID = 'CBDSES' AND CONFIG_CODE = 'search.snapshot.min.free.space.gb'
);
