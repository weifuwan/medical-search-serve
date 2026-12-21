# 科研数据中心统计 API

## 基本信息

- Controller：`ResearchStatisticsController`
- Base path：`/medical-search-admin/research/statistics`
- 认证：支持 OAuth2 用户 Token，或复用应用现有固定 API Token。
- 固定 API Token 从配置项 `medical-search.patient-api.token` 读取，请求通过 `X-API-Token` Header 传递；不单独生成科研统计 Token，也不设置有效期。
- 患者和就诊数据读取 Elasticsearch 的 `patient`、`ms_visit_record` 索引；字段数量读取业务字段元数据表。
- 只返回统计值，不返回患者明细或个人标识。

## 接口清单

| 方法 | 路径 | 返回值 | 统计来源 |
|---|---|---|---|
| GET | `/total-patients` | Long | `patient` |
| GET | `/total-cases` | Long | `ms_visit_record` |
| GET | `/total-fields` | Long | `cbdses_table_field` |
| GET | `/last-update-time` | String | `ms_visit_record.visit_date` 最大值 |
| GET | `/oracle/total` | Long | Oracle `CBDSES_YAK_EXECUTION_METRIC.EXECUTION_DATA_COUNT` 总和 |
| GET | `/oracle/daily` | List | Oracle `CBDSES_YAK_EXECUTION_METRIC` 按执行开始日期汇总 |

所有接口均使用项目统一的 `Result` 响应包装。

## 认证方式

使用固定 API Token 时，在请求 Header 中传入 `X-API-Token`：

```bash
curl -G "http://127.0.0.1:8080/medical-search-admin/research/statistics/total-patients" \
  -H "X-API-Token: ${MEDICAL_SEARCH_PATIENT_API_TOKEN}" \
  --data-urlencode "startDate=2026-12-01" \
  --data-urlencode "endDate=2026-12-08"
```

也可以继续使用现有 OAuth2 用户 Token（Header：`token`）。固定 API Token 与患者接口共用同一配置，不需要单独维护第二个 Token。

## 日期参数

`total-patients` 和 `total-cases` 支持以下可选参数：

| 参数 | 类型 | 说明 |
|---|---|---|
| `startDate` | yyyy-MM-dd | 开始日期，包含当天 |
| `endDate` | yyyy-MM-dd | 结束日期，包含当天 |

- 不传日期时统计全量数据。
- 日期按业务时区 `Asia/Shanghai` 解释。
- 结束日期使用次日零点作为排他上界。
- 开始日期不能晚于结束日期。

## 统计口径

### 总患者数

- 数据源：Elasticsearch 索引 `patient`。
- 按 `empi_id.keyword` 精确去重。
- 排除 `delete_flag = 1` 的患者记录。
- 日期范围按 `last_update_time` 筛选，表示统计区间内有更新的患者数。

### 总病例数

- 数据源：Elasticsearch 索引 `ms_visit_record`。
- 按 `visit_no.keyword` 精确去重。
- 日期范围按 `visit_date` 筛选。

患者数和病例数使用 Composite Aggregation 分页统计唯一值，避免 Cardinality 聚合的近似误差。

### 字段总数

- 数据源：关系数据库表 `cbdses_table_field`。
- 只统计 `is_effective = 1`、`is_show = 1` 且 `is_deleted = 0` 的字段。
- 使用数据库 COUNT 查询，不加载全部字段记录。

### 最近数据时间

- 数据源：Elasticsearch 索引 `ms_visit_record`。
- 取 `visit_date` 的最大值。
- 返回格式：`yyyy-MM-dd HH:mm:ss`，按 `Asia/Shanghai` 格式化。
- 该值表示索引中最新的就诊日期，不代表数据实际入库或修改时间。
- 索引暂无有效就诊日期时返回 null。



## Yak Ops 任务执行数据量统计（Oracle）

统计数据不再从 Yak Ops 的 MySQL `task_execution` 直接读取。科研数据中心在自己的 Oracle 数据库中维护独立指标表，由 Yak Ops 在任务执行完成后写入。

### 接口

| 方法 | 路径 | 参数 | 说明 |
|---|---|---|---|
| GET | `/oracle/total` | 无 | 汇总指标表中所有执行记录的数据量 |
| GET | `/oracle/daily` | `startDate`、`endDate` | 按任务实际开始日期分组汇总 |

完整路径：

- `/medical-search-admin/research/statistics/oracle/total`
- `/medical-search-admin/research/statistics/oracle/daily?startDate=2026-12-01&endDate=2026-12-21`

每日统计日期范围为闭区间日期，SQL 使用开始日零点（包含）至结束日次日零点（不包含）。没有执行记录的日期不返回。

### Oracle 指标表

执行 `deploy/1.0.3/20261221-yak-execution-metric-oracle.sql`，在科研数据中心 Oracle schema 中创建：

`CBDSES_YAK_EXECUTION_METRIC`

| 字段 | 类型 | 说明 |
|---|---|---|
| `EXECUTION_ID` | VARCHAR2(128) | Yak Ops 执行实例 ID，主键，用于幂等写入 |
| `TASK_ID` | VARCHAR2(128) | Yak Ops 任务定义 ID |
| `EXECUTION_DATA_COUNT` | NUMBER(19,0) | 本次执行处理的数据量 |
| `EXECUTION_START_TIME` | TIMESTAMP(6) | 任务实际开始时间 |
| `CREATE_TIME` | TIMESTAMP(6) | 指标记录写入时间 |

表上有执行开始时间索引，供日期范围统计使用。

### 数据写入约定

Yak Ops 每次执行完成后写入一条记录。使用 `EXECUTION_ID` 作为唯一键，建议采用 SQL 文件中的 Oracle `MERGE` 示例实现幂等写入，避免任务重试或回调重复导致重复累计。

- `EXECUTION_DATA_COUNT` 写入该次执行最终的数据量。
- `EXECUTION_START_TIME` 写入任务实际开始时间，而不是回调到达时间。
- 总量接口对全部记录的 `EXECUTION_DATA_COUNT` 求和。
- 日统计按 `EXECUTION_START_TIME` 分组求和。
- 不区分成功、失败状态；写入指标表的记录均纳入累计。
- 这里是执行量累计，同一批业务数据多次执行会重复累计，不代表业务表当前物理行数。

### 数据源

DAO 使用项目已有动态数据源 `meta`（Oracle），不新增外部数据库连接配置。部署环境需要确保 `meta` 指向创建上述指标表的 Oracle schema，并为应用账号授予该表的 SELECT 权限。
