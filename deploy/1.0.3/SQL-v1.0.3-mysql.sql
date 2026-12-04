-- 检索结果快照：MySQL
-- 执行一次即可。快照文件存放在 custom.file-path/snapshots 目录。

CREATE TABLE IF NOT EXISTS cbdses_search_snapshot (
    id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    remark VARCHAR(1000) DEFAULT NULL,
    expression LONGTEXT NOT NULL,
    dimension INT NOT NULL DEFAULT 0,
    template_id BIGINT DEFAULT NULL,
    order_table_code VARCHAR(100) DEFAULT NULL,
    order_field_code VARCHAR(100) DEFAULT NULL,
    order_mode VARCHAR(20) DEFAULT NULL,
    columns_json LONGTEXT DEFAULT NULL,
    total_count BIGINT NOT NULL DEFAULT 0,
    saved_count BIGINT NOT NULL DEFAULT 0,
    file_size BIGINT NOT NULL DEFAULT 0,
    chunk_count INT NOT NULL DEFAULT 0,
    storage_path VARCHAR(1000) DEFAULT NULL,
    status VARCHAR(20) NOT NULL,
    error_message VARCHAR(2000) DEFAULT NULL,
    create_user_name VARCHAR(255) DEFAULT NULL,
    expire_date DATETIME(3) DEFAULT NULL,
    creator BIGINT DEFAULT NULL,
    create_date DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
    is_deleted INT NOT NULL DEFAULT 0,
    updater BIGINT DEFAULT NULL,
    update_date DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_snapshot_user_date (creator, is_deleted, create_date),
    KEY idx_snapshot_status_expire (status, expire_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='检索结果快照';

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3011, '7', 'search.snapshot.enabled', '启用在线保存', '是否允许用户保存检索结果快照', 'Y', '2', 1,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.enabled');

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3012, '7', 'search.snapshot.max.records', '单次最大保存人次', '按人次检索时，单次快照允许保存的最大人次数', '10000', '3', 2,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.records');

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3018, '7', 'search.snapshot.max.people', '单次最大保存人数', '按人数检索时，单次快照允许保存的最大人数', '10000', '3', 3,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.people');

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3013, '7', 'search.snapshot.max.file.size.mb', '单个快照大小上限(MB)', '单个快照文件允许占用的最大空间', '500', '3', 4,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.file.size.mb');

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3014, '7', 'search.snapshot.max.total.size.gb', '总存储空间上限(GB)', '所有快照允许占用的最大磁盘空间，不能超过磁盘可用空间扣除预留空间后的上限', '20', '3', 5,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.total.size.gb');

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3015, '7', 'search.snapshot.max.user.count', '每人最大快照数量', '每个用户最多保留的有效快照数量', '20', '3', 6,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.user.count');

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3016, '7', 'search.snapshot.retention.days', '快照保留时间(天)', '快照到期后自动清理文件并释放空间', '30', '3', 7,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.retention.days');

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3017, '7', 'search.snapshot.max.concurrent', '最大并发保存任务', '同时运行的快照保存任务数量', '2', '3', 8,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.max.concurrent');

INSERT INTO sys_config
(id, module_id, config_code, config_name, description, config_value, config_type, sort_code,
 deleted_flag, create_by, create_time, update_by, update_time, sys_id, web_show, module_name)
SELECT 3019, '7', 'search.snapshot.min.free.space.gb', '磁盘最低预留空间(GB)',
       '保存快照时要求磁盘至少保留的可用空间，防止快照占满系统磁盘', '5', '3', 9,
       '0', '1067246875800000001', NOW(), '1067246875800000001', NOW(), 'CBDSES', 'Y', '检索结果保存'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE sys_id = 'CBDSES' AND config_code = 'search.snapshot.min.free.space.gb');
