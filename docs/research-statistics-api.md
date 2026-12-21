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
| GET | `/mysql/total` | Long | MySQL `task_execution.execution_data_count` 总和 |
| GET | `/mysql/daily` | List | MySQL `task_execution` 按执行开始日期汇总 |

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


## MySQL 任务执行数据量统计

这两个接口读取 Yak Data Platform 的 MySQL 表 `task_execution`，只返回聚合指标，不返回任务执行明细。

### 总数据量

`GET /mysql/total`

统计所有执行记录的 `execution_data_count` 总和，不按执行状态过滤：

```sql
SELECT COALESCE(SUM(execution_data_count), 0)
FROM task_execution;
```

### 按日统计

`GET /mysql/daily`

参数为必填：

| 参数 | 类型 | 说明 |
|---|---|---|
| `startDate` | yyyy-MM-dd | 开始日期，包含当天 |
| `endDate` | yyyy-MM-dd | 结束日期，包含当天 |

按 `execution_start_time` 所属日期分组，对每天的 `execution_data_count` 求和。查询范围采用左闭右开区间：开始日期当天零点（包含）至结束日期次日零点（不包含）。没有执行记录的日期不返回。

响应数据示例：

```json
[
  {
    "statDate": "2026-12-18",
    "totalCount": 120000
  },
  {
    "statDate": "2026-12-19",
    "totalCount": 350000
  }
]
```

### 数据源要求与统计口径

- 使用独立的可选 MySQL 数据源 `jyDataPlatformDataSource`，不复用 medical-search-serve 的 `master` 数据源（不同部署环境的 master 可能是 Oracle 或业务库）。
- `execution_data_count` 为 NULL 的记录由 SQL SUM 忽略；空表或无有效数值时总量返回 0。
- 不过滤 SUCCESS、FAILURE、RUNNING 等执行状态，按表内所有记录累计。
- 这里统计的是任务执行记录上报的数据量累计值，不是业务表当前去重后的物理行数；同一批业务数据被多次执行时会重复累计。

### Yak Data Platform 数据库连接配置

为避免与 medical-search-serve 自身的 Oracle/MySQL 主数据源混用，需要单独配置 Yak Data Platform 的 MySQL 连接。通过环境变量注入，不在仓库中保存数据库账号或密码：

```bash
JY_DATASOURCE_URL='jdbc:mysql://<mysql-host>:3306/<database>?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true'
JY_DATASOURCE_USERNAME='<username>'
JY_DATASOURCE_PASSWORD='<password>'
JY_DATASOURCE_DRIVER_CLASS_NAME='com.mysql.cj.jdbc.Driver'
```

其中 URL、用户名和密码为启用该数据源的必需配置；Driver 可省略，默认使用 `com.mysql.cj.jdbc.Driver`。未配置时应用仍可正常启动，但调用上述 MySQL 统计接口会返回明确的未配置数据源错误。
