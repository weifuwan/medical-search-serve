# 科研数据中心统计 API

## 1. 基本信息

- Controller：`ResearchStatisticsController`
- Base path：`/medical-search-admin/research/statistics`
- Elasticsearch：兼容项目当前 ES 7.x RestHighLevelClient（目标集群为 ES 7.6.2）
- 认证：沿用 Shiro 当前 OAuth2 用户认证；不复用患者检索接口的共享 `X-API-Token`
- 所有接口只返回聚合结果或统计 DTO，不返回患者明细或个人标识。

## 2. 查询参数

### 日期范围

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| startDate | yyyy-MM-dd | 不限 | 开始日期，包含当天 |
| endDate | yyyy-MM-dd | 不限 | 结束日期，包含当天 |

四个业务增量汇总接口只接收 `startDate`、`endDate`，不再接收趋势粒度或 Top N 参数。

### 其他统计接口参数

| 参数 | 类型 | 默认值 | 适用接口 | 说明 |
|---|---|---|---|---|
| interval | day/week/month | month | `visit-trend` | 趋势聚合粒度 |
| topSize | 1-50 | 10 | `patient-profile`、`disease-distribution` | Top N 聚合数量 |

开始日期不能晚于结束日期。日期区间统一按业务时区 Asia/Shanghai 解释，结束日期通过次日零点作为排他上界。

## 3. 接口清单

| 方法 | 路径 | 返回对象 | 主要数据源 |
|---|---|---|---|
| GET | `/overview` | Map | patient、ms_visit_record、各业务索引更新时间 |
| GET | `/visit-trend` | Map | ms_visit_record |
| GET | `/patient-profile` | Map | patient |
| GET | `/empi-operations` | `EmpiOperationsSummaryDTO` | `EmpiOperationsSummaryProvider`（当前为模拟数据） |
| GET | `/outpatient-summary` | `OutpatientSummaryDTO` | 门诊就诊、门诊病历、处方、检查申请及报告 |
| GET | `/inpatient-summary` | `InpatientSummaryDTO` | 住院病案、入院、出院、病程、医嘱、护理、手术及麻醉记录 |
| GET | `/disease-distribution` | Map | cdr_mz_diagnose_detail、cdr_zy_diagnose_detail |
| GET | `/medical-tech-summary` | `MedicalTechSummaryDTO` | 检验申请、检验结果明细、检查申请及检查报告 |

## 4. 统计口径

### overview

- `totalPatients`：`patient.empi_id.keyword` Cardinality 去重。
- `totalVisits`：`ms_visit_record.visit_no.keyword` Cardinality 去重；传入日期范围时按 `visit_date` 过滤。
- `visitStartDate` / `visitEndDate`：就诊主表 `visit_date` 最小/最大值。
- `hospitalCount`：`patient.hospital_id.keyword` Cardinality 去重，不代表接入系统数量。
- `fieldCount`：现有字段元数据中有效、启用展示且未删除的字段数量。
- `lastDataUpdateTime`：已登记业务索引的 `last_update_time` 最大值。

患者总数是全量当前患者口径；总就诊数和时间跨度会受传入日期范围影响。

### visit-trend

按 `ms_visit_record.visit_date` 做 Date Histogram；每个桶分别统计 `visit_no` 和 `patient_id` 的 Cardinality，并按 `visit_type.keyword` 分组。

### patient-profile

以 `patient` 为数据源，过滤 `delete_flag != 1` 且存在 `empi_id`。按性别、所在省市、民族、婚姻状况、职业、医保类型分组，并在每个分组内按 `empi_id` 去重。

当前 `ms_visit_record.age` 是 text，患者索引主要提供 `birth_time` 日期字段，因此本版本不对年龄文本做数值区间聚合。

### empi-operations

返回 `EmpiOperationsSummaryDTO`，当前由 `MockEmpiOperationsSummaryProvider` 提供固定模拟数据，不访问 Elasticsearch：

| 返回字段 | 模拟值 | 说明 |
|---|---:|---|
| `newMasterPatients` | 1268 | 新增主索引患者数 |
| `mergedPatients` | 92 | 合并患者数 |
| `splitPatients` | 14 | 拆分患者数 |
| `deduplicatedRecords` | 157 | 去重记录数 |

模拟数据不受 `startDate`、`endDate` 影响。后续接入第三方 EMPI 系统时，实现 `EmpiOperationsSummaryProvider` 并通过配置 `research.empi.provider=third-party` 切换数据提供器；接口路径和 `EmpiOperationsSummaryDTO` 保持不变。当前默认提供器配置为 `mock`（未配置时也默认使用 mock）。

### outpatient-summary

返回 `OutpatientSummaryDTO`，仅包含四个数量：

| 返回字段 | ES 数据源 | 日期字段 | 统计口径 |
|---|---|---|---|
| `outpatientVisitRecords` | `cdr_mz_visit_detail` | `visit_time` | 门诊就诊明细数，排除 `delete_flag=1` |
| `outpatientMedicalRecords` | `cdr_outpatientmedicalrecord` | `creattime` | 门诊病历数，排除 `delete_flag=1` |
| `outpatientPrescriptions` | `cdr_mz_recipel_info` | `record_time` | 处方记录数，排除 `detail_delete_flag=1` |
| `outpatientCheckApplicationReports` | `cdr_check_applyinfo` + `cdr_check_report` | 分别使用 `apply_time`、`report_date` | 门诊域检查申请数与检查报告数之和；仅统计 `domain_id=01` 且存在 `outpatient_no` 的记录 |

### inpatient-summary

返回 `InpatientSummaryDTO`，仅包含八个数量：

| 返回字段 | ES 数据源 | 日期字段 | 统计口径 |
|---|---|---|---|
| `inpatientCaseFiles` | `cdr_emr_firstpage_medicalrecord` | `out_hospital_date` | 住院病案首页数，排除 `delete_flag=1` |
| `admissionRecords` | `cdr_emr_admissionrecord` | `in_hospital_date` | 入院记录数 |
| `dischargeSummaries` | `cdr_emr_discharged_briefrecord` | `record_createdate` | 出院小结数 |
| `courseRecords` | `cdr_emr_firstrecord`、`cdr_emr_dailyrecord`、`cdr_emr_firstrecord_afteropreation` | `record_createdate` | 首次病程、日常病程、术后首次病程记录数之和 |
| `medicalOrders` | `cdr_zy_drugorder`、`cdr_zy_otherorder` | 分别使用 `order_issuedate`、`order_creattime` | 药品医嘱与其他医嘱记录数之和，均排除 `delete_flag=1` |
| `nursingRecords` | `cdr_emr_general_nurserecord` | `record_createdate` | 一般护理记录数 |
| `surgeryRecords` | `cdr_emr_general_surgeryrecord`、`cdr_emr_sm_surgeryrecord` | `operation_begindate` | 一般手术记录与手麻手术记录数之和 |
| `anesthesiaAndPostoperativeFollowUpRecords` | `cdr_emr_anesthesiarecord`、`cdr_emr_anesthesia_postrecord` | `record_createdate` | 麻醉记录与麻醉术后访视记录数之和 |

### medical-tech-summary

返回 `MedicalTechSummaryDTO`，仅包含四个数量。`laboratoryResults` 统计检验报告明细文档数；同一份报告包含多个检验项目时，会对应多条结果明细，不按报告号或申请单号去重：

| 返回字段 | ES 数据源 | 日期字段 | 统计口径 |
|---|---|---|---|
| `laboratoryApplications` | `cdr_laboratory_applyinfo` | `author_time` | 检验申请数，排除 `delete_flag=1` |
| `laboratoryResults` | `cdr_laboratory_report_detail` | `report_date` | 检验结果明细数，按明细文档数统计；该索引无 `delete_flag`，不附加删除过滤 |
| `examinationApplications` | `cdr_check_applyinfo` | `apply_time` | 检查申请数，排除 `delete_flag=1` |
| `examinationReports` | `cdr_check_report` | `report_date` | 检查报告数，排除 `delete_flag=1` |

## 5. 精度和性能说明

- 四个业务增量汇总接口只读取命中总数或少量 Filter 聚合，不再执行 Date Histogram，不返回趋势数组。
- 数量使用 ES 命中总数，查询开启 `trackTotalHits=true`，不使用 Cardinality 近似去重。
- 所有请求使用 `size=0`，只返回统计结果。
- 日期范围按各业务索引实际存在的业务时间字段过滤，不统一使用 `last_update_time`。
- 统计使用原始业务索引；不使用 `cdr_medical_search_all*` 综合检索索引，避免 nested 结构及日期字段类型不一致带来的统计偏差。
- 对存在删除标志的索引排除 `delete_flag=1`；无该字段的索引不附加删除条件。

## 6. 数据侧口径说明

1. EMPI 当前使用固定模拟数据，不依赖 patient 索引；后续接入第三方 EMPI 系统时，通过 `EmpiOperationsSummaryProvider` 扩展数据来源。
2. 门诊检查申请/报告是门诊域申请与报告记录数之和；医技统计中的检查申请、检查报告则统计全量业务域。
3. 住院病程、医嘱、手术、麻醉指标由表中列出的子索引汇总；后续调整统计范围时，应同步更新 DTO 字段注释和本说明。
4. 本接口的“增量”按各业务记录的对应业务时间字段筛选，不代表 Elasticsearch 实际写入时间。如需统计实际入库增量，应在入库链路统一写入 `_ingested_at`。
