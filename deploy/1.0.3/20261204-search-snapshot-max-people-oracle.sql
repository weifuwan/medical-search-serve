-- 检索结果快照人数上限配置：Oracle
-- 已执行过 SQL-v1.0.3-oracle.sql 的环境可单独执行本脚本。

UPDATE SYS_CONFIG
SET CONFIG_NAME = '单次最大保存人次',
    DESCRIPTION = '按人次检索时，单次快照允许保存的最大人次数',
    SORT_CODE = 2
WHERE SYS_ID = 'CBDSES'
  AND CONFIG_CODE = 'search.snapshot.max.records';

UPDATE SYS_CONFIG SET SORT_CODE = 4
WHERE SYS_ID = 'CBDSES' AND CONFIG_CODE = 'search.snapshot.max.file.size.mb';
UPDATE SYS_CONFIG SET SORT_CODE = 5
WHERE SYS_ID = 'CBDSES' AND CONFIG_CODE = 'search.snapshot.max.total.size.gb';
UPDATE SYS_CONFIG SET SORT_CODE = 6
WHERE SYS_ID = 'CBDSES' AND CONFIG_CODE = 'search.snapshot.max.user.count';
UPDATE SYS_CONFIG SET SORT_CODE = 7
WHERE SYS_ID = 'CBDSES' AND CONFIG_CODE = 'search.snapshot.retention.days';
UPDATE SYS_CONFIG SET SORT_CODE = 8
WHERE SYS_ID = 'CBDSES' AND CONFIG_CODE = 'search.snapshot.max.concurrent';

INSERT INTO SYS_CONFIG
(ID, MODULE_ID, CONFIG_CODE, CONFIG_NAME, DESCRIPTION, CONFIG_VALUE, CONFIG_TYPE, SORT_CODE,
 DELETED_FLAG, CREATE_BY, CREATE_TIME, UPDATE_BY, UPDATE_TIME, SYS_ID, WEB_SHOW, MODULE_NAME)
SELECT 3018, '7', 'search.snapshot.max.people', '单次最大保存人数',
       '按人数检索时，单次快照允许保存的最大人数', '10000', '3', 3,
       '0', '1067246875800000001', SYSDATE, '1067246875800000001', SYSDATE, 'CBDSES', 'Y', '检索结果保存'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM SYS_CONFIG
    WHERE SYS_ID = 'CBDSES' AND CONFIG_CODE = 'search.snapshot.max.people'
);
