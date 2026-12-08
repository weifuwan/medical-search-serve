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
