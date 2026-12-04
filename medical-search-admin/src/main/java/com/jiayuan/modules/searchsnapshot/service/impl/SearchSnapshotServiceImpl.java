package com.jiayuan.modules.searchsnapshot.service.impl;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jiayuan.common.exception.BizException;
import com.jiayuan.common.page.PageData;
import com.jiayuan.common.utils.file.FileUploadUtils;
import com.jiayuan.modules.search.request.SearchRequest;
import com.jiayuan.modules.searchv2.modal.SearchVo;
import com.jiayuan.modules.searchv2.service.SearchServiceV2;
import com.jiayuan.modules.searchsnapshot.dao.SearchSnapshotDao;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotCreateDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotQuotaDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotRecordPageDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotStorageDTO;
import com.jiayuan.modules.searchsnapshot.entity.SearchSnapshotEntity;
import com.jiayuan.modules.searchsnapshot.service.SearchSnapshotService;
import com.jiayuan.modules.searchsnapshot.service.SearchSnapshotStorageService;
import com.jiayuan.modules.security.user.SecurityUser;
import com.jiayuan.modules.security.user.UserDetail;
import com.jiayuan.modules.sys.entity.SysConfigEntity;
import com.jiayuan.modules.sys.service.SysConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.shiro.subject.Subject;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.RejectedExecutionException;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * 检索结果快照服务实现。
 *
 * 使用压缩 JSONL 分片保存脱敏后的检索结果，避免将大批量数据写入关系数据库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchSnapshotServiceImpl implements SearchSnapshotService {

    private static final int CHUNK_SIZE = 100;
    private static final int MAX_PREVIEW_PAGE_SIZE = 100;
    private static final String PENDING = "PENDING";
    private static final String RUNNING = "RUNNING";
    private static final String SUCCESS = "SUCCESS";
    private static final String FAILED = "FAILED";
    private static final String EXPIRED = "EXPIRED";
    private static final String DELETED = "DELETED";
    private static final List<String> STORAGE_STATUSES = Arrays.asList(PENDING, RUNNING, SUCCESS);
    private static final List<String> RUNNING_STATUSES = Arrays.asList(PENDING, RUNNING);

    private final SearchSnapshotDao snapshotDao;
    private final SearchServiceV2 searchServiceV2;
    private final SysConfigService sysConfigService;
    private final ThreadPoolTaskExecutor threadPoolTaskExecutor;
    private final ObjectMapper objectMapper;
    private final SearchSnapshotStorageService snapshotStorageService;

    private final Object storageQuotaLock = new Object();

    @Override
    public synchronized SearchSnapshotDTO create(SearchSnapshotCreateDTO dto) {
        UserDetail user = requireCurrentUser();
        SnapshotSettings settings = loadSettings();
        if (!settings.enabled) {
            throw new BizException("管理员已关闭检索结果在线保存");
        }
        if (dto == null || dto.getSearchRequest() == null
                || StrUtil.isBlank(dto.getSearchRequest().getExpression())) {
            throw new BizException("检索条件不能为空");
        }

        long userCount = countUserSnapshots(user.getUserId());
        if (userCount >= settings.maxUserSnapshots) {
            throw new BizException("已达到个人快照数量上限");
        }
        if (countRunningTasks() >= settings.maxConcurrent) {
            throw new BizException("当前保存任务较多，请稍后重试");
        }
        if (snapshotStorageService.getSnapshotUsedBytes() >= settings.totalSizeBytes) {
            throw new BizException("服务器快照存储空间已用完");
        }
        snapshotStorageService.ensureAvailableSpace(0L, settings.minFreeSpaceBytes);

        Subject subject = SecurityUser.getSubject();
        if (subject == null) {
            throw new BizException("当前会话无法启动异步保存，请重新登录");
        }

        SearchRequest taskRequest = copySearchRequest(dto.getSearchRequest());
        // 快照保存必须从第一页开始，并使用固定分块大小，确保预检结果可被异步任务直接复用。
        taskRequest.setPage(1);
        taskRequest.setSize(CHUNK_SIZE);
        SearchVo firstPage = searchServiceV2.searchForSnapshot(taskRequest);
        int total = firstPage == null ? 0 : firstPage.getTotal();
        int dimension = taskRequest.getDimension() == null ? 0 : taskRequest.getDimension();
        validateResultLimit(total, dimension, settings);

        SearchSnapshotEntity entity = new SearchSnapshotEntity();
        entity.setCreator(user.getUserId());
        entity.setCreateUserName(StrUtil.blankToDefault(user.getRealName(), user.getUserName()));
        entity.setName(dto.getName().trim());
        entity.setRemark(dto.getRemark());
        entity.setExpression(taskRequest.getExpression());
        entity.setDimension(dimension);
        entity.setTemplateId(taskRequest.getTemplateId());
        entity.setOrderTableCode(taskRequest.getOrderTableCode());
        entity.setOrderFieldCode(taskRequest.getOrderFieldCode());
        entity.setOrderMode(taskRequest.getOrderMode());
        entity.setTotalCount((long) total);
        entity.setSavedCount(0L);
        entity.setFileSize(0L);
        entity.setChunkCount(0);
        entity.setStatus(PENDING);
        entity.setExpireDate(DateUtil.offsetDay(new Date(), settings.retentionDays));
        entity.setIsDeleted(0);
        entity.setCreateDate(new Date());
        entity.setUpdateDate(new Date());
        snapshotDao.insert(entity);

        entity.setStoragePath("snapshots/" + entity.getId());
        entity.setUpdateDate(new Date());
        snapshotDao.updateById(entity);

        final Long snapshotId = entity.getId();
        Runnable task = subject.associateWith(() -> processSnapshot(snapshotId, taskRequest, firstPage));
        try {
            threadPoolTaskExecutor.execute(task);
        } catch (RejectedExecutionException e) {
            entity.setStatus(FAILED);
            entity.setErrorMessage("保存任务队列已满，请稍后重试");
            entity.setUpdateDate(new Date());
            snapshotDao.updateById(entity);
            throw new BizException("保存任务队列已满，请稍后重试");
        }
        return toDTO(entity, false);
    }

    @Override
    public PageData<SearchSnapshotDTO> page(int current, int pageSize, String name) {
        Long userId = requireCurrentUser().getUserId();
        int pageNumber = Math.max(1, current);
        int size = Math.max(1, Math.min(pageSize, 100));
        String keyword = StrUtil.isBlank(name) ? null : name.trim();
        LambdaQueryWrapper<SearchSnapshotEntity> wrapper = new LambdaQueryWrapper<SearchSnapshotEntity>()
                .eq(SearchSnapshotEntity::getCreator, userId)
                .eq(SearchSnapshotEntity::getIsDeleted, 0)
                .like(StrUtil.isNotBlank(keyword), SearchSnapshotEntity::getName, keyword)
                .orderByDesc(SearchSnapshotEntity::getCreateDate);
        Page<SearchSnapshotEntity> page = snapshotDao.selectPage(new Page<>(pageNumber, size), wrapper);
        List<SearchSnapshotDTO> list = new ArrayList<>();
        for (SearchSnapshotEntity entity : page.getRecords()) {
            list.add(toDTO(entity, false));
        }
        return new PageData<>(list, page.getTotal());
    }

    @Override
    public SearchSnapshotDTO detail(Long id) {
        SearchSnapshotEntity entity = getOwnedSnapshot(id);
        return toDTO(entity, true);
    }

    @Override
    public SearchSnapshotRecordPageDTO records(Long id, int current, int pageSize) {
        SearchSnapshotEntity entity = getOwnedSnapshot(id);
        if (!SUCCESS.equals(entity.getStatus())) {
            throw new BizException("快照尚未保存完成或已过期");
        }

        int pageNumber = Math.max(1, current);
        int size = Math.max(1, Math.min(pageSize, MAX_PREVIEW_PAGE_SIZE));
        long total = entity.getSavedCount() == null ? 0L : entity.getSavedCount();
        long start = (long) (pageNumber - 1) * size;
        long end = Math.min(start + size, total);
        List<Map<String, Object>> records = new ArrayList<>();

        try {
            long position = start;
            while (position < end) {
                int chunkNumber = (int) (position / CHUNK_SIZE) + 1;
                int offset = (int) (position % CHUNK_SIZE);
                List<Map<String, Object>> chunk = readChunk(id, chunkNumber);
                if (offset >= chunk.size()) {
                    throw new BizException("快照文件不完整，请联系管理员");
                }
                int count = (int) Math.min(end - position, chunk.size() - offset);
                records.addAll(chunk.subList(offset, offset + count));
                position += count;
            }
        } catch (IOException e) {
            log.error("Read search snapshot failed, id={}", id, e);
            throw new BizException("读取快照失败，请联系管理员");
        }

        SearchSnapshotRecordPageDTO result = new SearchSnapshotRecordPageDTO();
        result.setColumns(parseColumns(entity.getColumnsJson()));
        result.setList(records);
        result.setTotal(total);
        result.setCurrent(pageNumber);
        result.setPageSize(size);
        return result;
    }

    /**
     * 流式导出完整快照。每次只读取一个 JSONL 分片，避免将整份快照加载到内存。
     */
    @Override
    public void download(Long id, OutputStream outputStream) throws IOException {
        if (outputStream == null) {
            throw new BizException("下载输出流不可用");
        }

        SearchSnapshotEntity entity = getOwnedSnapshot(id);
        if (!SUCCESS.equals(entity.getStatus())) {
            throw new BizException("快照尚未保存完成或已过期");
        }

        SXSSFWorkbook workbook = new SXSSFWorkbook(100);
        try {
            workbook.setCompressTempFiles(true);
            CellStyle headerStyle = createExcelHeaderStyle(workbook);
            Set<String> usedSheetNames = new LinkedHashSet<>();
            ExcelSheetWriter mainSheet = createExcelSheetWriter(
                    workbook, "检索结果", parseColumns(entity.getColumnsJson()), headerStyle, usedSheetNames);
            Map<String, ExcelSheetWriter> subTableSheets = new LinkedHashMap<>();

            long exportedCount = 0L;
            int chunkCount = entity.getChunkCount() == null ? 0 : entity.getChunkCount();
            for (int chunkNumber = 1; chunkNumber <= chunkCount; chunkNumber++) {
                List<Map<String, Object>> records = readChunk(id, chunkNumber);
                for (Map<String, Object> record : records) {
                    appendExcelRow(mainSheet, record);
                    appendSubTableRows(workbook, record, subTableSheets, usedSheetNames, headerStyle);
                    exportedCount++;
                }
            }

            long expectedCount = entity.getSavedCount() == null ? 0L : entity.getSavedCount();
            if (exportedCount != expectedCount) {
                throw new BizException("快照文件不完整，无法下载，请联系管理员");
            }

            workbook.write(outputStream);
            outputStream.flush();
        } finally {
            try {
                workbook.dispose();
            } finally {
                workbook.close();
            }
        }
    }

    @Override
    public SearchSnapshotQuotaDTO quota() {
        UserDetail user = requireCurrentUser();
        SnapshotSettings settings = loadSettings();
        SearchSnapshotQuotaDTO dto = new SearchSnapshotQuotaDTO();
        dto.setEnabled(settings.enabled);
        dto.setMaxRecords(settings.maxRecords);
        dto.setMaxPeople(settings.maxPeople);
        dto.setMaxFileSizeBytes(settings.maxFileSizeBytes);
        dto.setTotalSizeBytes(settings.totalSizeBytes);
        dto.setUsedSizeBytes(getStorageUsedBytes());
        dto.setMaxUserSnapshots(settings.maxUserSnapshots);
        dto.setUserSnapshotCount((int) countUserSnapshots(user.getUserId()));
        dto.setRetentionDays(settings.retentionDays);
        dto.setMaxConcurrent(settings.maxConcurrent);
        dto.setRunningTasks((int) countRunningTasks());
        return dto;
    }

    @Override
    public SearchSnapshotStorageDTO storage() {
        requireCurrentUser();
        SnapshotSettings settings = loadSettings();
        return snapshotStorageService.getStorageInfo(settings.minFreeSpaceBytes, settings.totalSizeBytes);
    }

    @Override
    public void delete(Long id) {
        SearchSnapshotEntity entity = getOwnedSnapshot(id);
        if (RUNNING.equals(entity.getStatus()) || PENDING.equals(entity.getStatus())) {
            throw new BizException("保存中的快照暂不支持删除");
        }
        FileUtil.del(resolveSnapshotDirectory(id).toFile());
        entity.setStatus(DELETED);
        entity.setIsDeleted(1);
        entity.setStoragePath(null);
        entity.setFileSize(0L);
        entity.setUpdateDate(new Date());
        snapshotDao.updateById(entity);
    }

    private void processSnapshot(Long snapshotId, SearchRequest request, SearchVo firstPage) {
        try {
            SearchSnapshotEntity snapshot = snapshotDao.selectById(snapshotId);
            if (snapshot == null || snapshot.getIsDeleted() != null && snapshot.getIsDeleted() == 1) {
                return;
            }
            snapshot.setStatus(RUNNING);
            snapshot.setUpdateDate(new Date());
            snapshotDao.updateById(snapshot);

            SnapshotSettings settings = loadSettings();
            request.setPage(1);
            request.setSize(CHUNK_SIZE);
            int total = firstPage == null ? 0 : firstPage.getTotal();
            int dimension = request.getDimension() == null ? 0 : request.getDimension();
            validateResultLimit(total, dimension, settings);

            List<Map<String, String>> columns = firstPage == null || firstPage.getColumns() == null
                    ? Collections.emptyList() : firstPage.getColumns();
            snapshot = snapshotDao.selectById(snapshotId);
            snapshot.setTotalCount((long) total);
            snapshot.setColumnsJson(objectMapper.writeValueAsString(columns));
            snapshot.setUpdateDate(new Date());
            snapshotDao.updateById(snapshot);

            int pageCount = (total + CHUNK_SIZE - 1) / CHUNK_SIZE;
            for (int page = 1; page <= pageCount; page++) {
                request.setPage(page);
                SearchVo pageResult = page == 1 ? firstPage : searchServiceV2.searchForSnapshot(request);
                List<Map<String, Object>> records = pageResult == null || pageResult.getResult() == null
                        ? Collections.emptyList() : pageResult.getResult();
                int expected = Math.min(CHUNK_SIZE, total - (page - 1) * CHUNK_SIZE);
                if (records.size() != expected) {
                    throw new BizException("检索结果发生变化，请重新检索后保存");
                }
                writeChunk(snapshotId, page, records, settings);
            }

            snapshot = snapshotDao.selectById(snapshotId);
            snapshot.setStatus(SUCCESS);
            snapshot.setErrorMessage(null);
            snapshot.setUpdateDate(new Date());
            snapshotDao.updateById(snapshot);
            log.info("Search snapshot saved, id={}, count={}, size={}",
                    snapshotId, snapshot.getSavedCount(), snapshot.getFileSize());
        } catch (Exception e) {
            log.error("Save search snapshot failed, id={}", snapshotId, e);
            try {
                FileUtil.del(resolveSnapshotDirectory(snapshotId).toFile());
            } catch (Exception cleanupError) {
                log.warn("Clean failed snapshot directory failed, id={}", snapshotId, cleanupError);
            }
            SearchSnapshotEntity failed = snapshotDao.selectById(snapshotId);
            if (failed != null) {
                failed.setStatus(FAILED);
                failed.setErrorMessage(toPublicErrorMessage(e));
                failed.setFileSize(0L);
                failed.setSavedCount(0L);
                failed.setChunkCount(0);
                failed.setStoragePath(null);
                failed.setUpdateDate(new Date());
                snapshotDao.updateById(failed);
            }
        }
    }

    private void writeChunk(Long snapshotId, int chunkNumber,
                            List<Map<String, Object>> records,
                            SnapshotSettings settings) throws IOException {
        long estimatedSize = estimateChunkSize(records);
        synchronized (storageQuotaLock) {
            snapshotStorageService.ensureAvailableSpace(estimatedSize, settings.minFreeSpaceBytes);

            Path directory = resolveSnapshotDirectory(snapshotId);
            Files.createDirectories(directory);
            Path target = directory.resolve(String.format(Locale.ROOT, "part-%05d.jsonl.gz", chunkNumber));
            Path temporary = directory.resolve(String.format(Locale.ROOT, "part-%05d.jsonl.gz.tmp", chunkNumber));

            try (GZIPOutputStream gzip = new GZIPOutputStream(Files.newOutputStream(temporary));
                 BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(gzip, StandardCharsets.UTF_8))) {
                for (Map<String, Object> record : records) {
                    writer.write(objectMapper.writeValueAsString(record));
                    writer.newLine();
                }
            }
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);

            long chunkSize = Files.size(target);
            SearchSnapshotEntity current = snapshotDao.selectById(snapshotId);
            if (current == null) {
                Files.deleteIfExists(target);
                throw new BizException("快照记录不存在");
            }
            long currentFileSize = current.getFileSize() == null ? 0L : current.getFileSize();
            if (currentFileSize + chunkSize > settings.maxFileSizeBytes) {
                Files.deleteIfExists(target);
                throw new BizException("快照超过管理员设置的单个文件大小限制");
            }
            if (snapshotStorageService.getSnapshotUsedBytes() > settings.totalSizeBytes) {
                Files.deleteIfExists(target);
                throw new BizException("服务器快照存储空间不足，已超过管理员设置的总存储空间上限");
            }
            snapshotStorageService.ensureAvailableSpace(0L, settings.minFreeSpaceBytes);

            current.setFileSize(currentFileSize + chunkSize);
            current.setSavedCount((current.getSavedCount() == null ? 0L : current.getSavedCount()) + records.size());
            current.setChunkCount(chunkNumber);
            current.setUpdateDate(new Date());
            snapshotDao.updateById(current);
        }
    }

    private long estimateChunkSize(List<Map<String, Object>> records) throws IOException {
        long size = 0L;
        for (Map<String, Object> record : records) {
            size += objectMapper.writeValueAsBytes(record).length + 1L;
        }
        return size;
    }

    private List<Map<String, Object>> readChunk(Long snapshotId, int chunkNumber) throws IOException {
        Path path = resolveSnapshotDirectory(snapshotId)
                .resolve(String.format(Locale.ROOT, "part-%05d.jsonl.gz", chunkNumber));
        if (!Files.exists(path)) {
            throw new BizException("快照文件不存在或已清理");
        }
        List<Map<String, Object>> records = new ArrayList<>();
        try (GZIPInputStream gzip = new GZIPInputStream(Files.newInputStream(path));
             BufferedReader reader = new BufferedReader(new InputStreamReader(gzip, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (StrUtil.isNotBlank(line)) {
                    records.add(objectMapper.readValue(line, new TypeReference<Map<String, Object>>() { }));
                }
            }
        }
        return records;
    }

    private CellStyle createExcelHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    private ExcelSheetWriter createExcelSheetWriter(
            Workbook workbook,
            String requestedName,
            List<? extends Map<String, ?>> columns,
            CellStyle headerStyle,
            Set<String> usedSheetNames) {
        String baseName = WorkbookUtil.createSafeSheetName(StrUtil.blankToDefault(requestedName, "关联数据"));
        if (StrUtil.isBlank(baseName)) {
            baseName = "关联数据";
        }
        if (baseName.length() > 31) {
            baseName = baseName.substring(0, 31);
        }

        String sheetName = baseName;
        int suffixNumber = 2;
        while (usedSheetNames.contains(sheetName)) {
            String suffix = "_" + suffixNumber++;
            sheetName = baseName.substring(0, Math.min(baseName.length(), 31 - suffix.length())) + suffix;
        }
        usedSheetNames.add(sheetName);

        Sheet sheet = workbook.createSheet(sheetName);
        sheet.createFreezePane(0, 1);
        Row headerRow = sheet.createRow(0);
        for (int i = 0; i < columns.size(); i++) {
            Map<String, ?> column = columns.get(i);
            Object title = column.get("title");
            Object dataIndex = column.get("dataIndex");
            String header = title == null || StrUtil.isBlank(String.valueOf(title))
                    ? (dataIndex == null ? "字段" + (i + 1) : String.valueOf(dataIndex))
                    : String.valueOf(title);
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(header);
            cell.setCellStyle(headerStyle);
            sheet.setColumnWidth(i, 20 * 256);
        }
        if (!columns.isEmpty()) {
            sheet.setAutoFilter(new CellRangeAddress(0, 0, 0, columns.size() - 1));
        }
        return new ExcelSheetWriter(sheet, columns);
    }

    private void appendExcelRow(ExcelSheetWriter writer, Map<String, Object> values) throws IOException {
        if (writer.nextRow >= 1_048_576) {
            throw new BizException("单个工作表的数据超过 Excel 最大行数限制");
        }

        Row row = writer.sheet.createRow(writer.nextRow++);
        for (int i = 0; i < writer.columns.size(); i++) {
            Object field = writer.columns.get(i).get("dataIndex");
            if (field == null) {
                continue;
            }
            Object value = values.get(String.valueOf(field));
            if (value != null) {
                row.createCell(i).setCellValue(toExcelText(value));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void appendSubTableRows(
            Workbook workbook,
            Map<String, Object> record,
            Map<String, ExcelSheetWriter> subTableSheets,
            Set<String> usedSheetNames,
            CellStyle headerStyle) throws IOException {
        Object subTablesValue = record.get("jykj_subTables");
        if (!(subTablesValue instanceof List)) {
            return;
        }

        for (Object subTableValue : (List<?>) subTablesValue) {
            if (!(subTableValue instanceof Map)) {
                continue;
            }
            Map<String, Object> subTable = (Map<String, Object>) subTableValue;
            Object tableNameValue = subTable.get("tableName");
            String tableName = tableNameValue == null
                    ? "关联数据" : StrUtil.blankToDefault(String.valueOf(tableNameValue), "关联数据");

            List<Map<String, Object>> data = toExcelMapList(subTable.get("data"));
            List<Map<String, Object>> columns = toExcelMapList(subTable.get("columns"));
            if (columns.isEmpty() && !data.isEmpty()) {
                columns = inferExcelColumns(data.get(0));
            }
            if (columns.isEmpty()) {
                continue;
            }

            ExcelSheetWriter writer = subTableSheets.get(tableName);
            if (writer == null) {
                writer = createExcelSheetWriter(workbook, tableName, columns, headerStyle, usedSheetNames);
                subTableSheets.put(tableName, writer);
            }
            for (Map<String, Object> row : data) {
                appendExcelRow(writer, row);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> toExcelMapList(Object value) {
        if (!(value instanceof List)) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (item instanceof Map) {
                result.add((Map<String, Object>) item);
            }
        }
        return result;
    }

    private List<Map<String, Object>> inferExcelColumns(Map<String, Object> row) {
        List<Map<String, Object>> columns = new ArrayList<>();
        for (String field : row.keySet()) {
            Map<String, Object> column = new LinkedHashMap<>();
            column.put("title", field);
            column.put("dataIndex", field);
            columns.add(column);
        }
        return columns;
    }

    private String toExcelText(Object value) throws IOException {
        String text = value instanceof Map || value instanceof Iterable || value.getClass().isArray()
                ? objectMapper.writeValueAsString(value) : String.valueOf(value);
        return text.length() > 32767 ? text.substring(0, 32767) : text;
    }

    private SearchSnapshotEntity getOwnedSnapshot(Long id) {
        if (id == null) {
            throw new BizException("快照不存在");
        }
        SearchSnapshotEntity entity = snapshotDao.selectOne(new LambdaQueryWrapper<SearchSnapshotEntity>()
                .eq(SearchSnapshotEntity::getId, id)
                .eq(SearchSnapshotEntity::getCreator, requireCurrentUser().getUserId())
                .eq(SearchSnapshotEntity::getIsDeleted, 0));
        if (entity == null) {
            throw new BizException("快照不存在或无权访问");
        }
        return entity;
    }

    private SearchSnapshotDTO toDTO(SearchSnapshotEntity entity, boolean includeColumns) {
        SearchSnapshotDTO dto = new SearchSnapshotDTO();
        dto.setId(entity.getId());
        dto.setName(entity.getName());
        dto.setRemark(entity.getRemark());
        dto.setDimension(entity.getDimension());
        dto.setExpression(entity.getExpression());
        dto.setTemplateId(entity.getTemplateId());
        dto.setTotalCount(entity.getTotalCount());
        dto.setSavedCount(entity.getSavedCount());
        dto.setFileSize(entity.getFileSize());
        dto.setChunkCount(entity.getChunkCount());
        dto.setStatus(entity.getStatus());
        dto.setErrorMessage(entity.getErrorMessage());
        dto.setCreateUserName(entity.getCreateUserName());
        dto.setCreateDate(entity.getCreateDate());
        dto.setExpireDate(entity.getExpireDate());
        if (includeColumns) {
            dto.setColumns(parseColumns(entity.getColumnsJson()));
        }
        return dto;
    }

    private List<Map<String, String>> parseColumns(String json) {
        if (StrUtil.isBlank(json)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, String>>>() { });
        } catch (Exception e) {
            log.warn("Parse search snapshot columns failed", e);
            return Collections.emptyList();
        }
    }

    private SearchRequest copySearchRequest(SearchRequest source) {
        SearchRequest target = new SearchRequest();
        target.setExpression(source.getExpression());
        target.setTemplateId(source.getTemplateId());
        target.setScopeExpression(source.getScopeExpression());
        target.setDimension(source.getDimension());
        target.setOrderTableCode(source.getOrderTableCode());
        target.setOrderFieldCode(source.getOrderFieldCode());
        target.setOrderMode(source.getOrderMode());
        target.setSorts(source.getSorts() == null ? null : new ArrayList<>(source.getSorts()));
        target.setEsBatchSize(source.getEsBatchSize());
        target.setHighlight(false);
        target.setPage(1);
        target.setSize(CHUNK_SIZE);
        return target;
    }

    private UserDetail requireCurrentUser() {
        UserDetail user = SecurityUser.getUser();
        if (user == null || user.getUserId() == null) {
            throw new BizException("请先登录");
        }
        return user;
    }

    private long countUserSnapshots(Long userId) {
        Long count = snapshotDao.selectCount(new LambdaQueryWrapper<SearchSnapshotEntity>()
                .eq(SearchSnapshotEntity::getCreator, userId)
                .eq(SearchSnapshotEntity::getIsDeleted, 0)
                .in(SearchSnapshotEntity::getStatus, STORAGE_STATUSES)
                .gt(SearchSnapshotEntity::getExpireDate, new Date()));
        return count == null ? 0L : count;
    }

    private long countRunningTasks() {
        Long count = snapshotDao.selectCount(new LambdaQueryWrapper<SearchSnapshotEntity>()
                .eq(SearchSnapshotEntity::getIsDeleted, 0)
                .in(SearchSnapshotEntity::getStatus, RUNNING_STATUSES));
        return count == null ? 0L : count;
    }

    private long getStorageUsedBytes() {
        List<SearchSnapshotEntity> entities = snapshotDao.selectList(new LambdaQueryWrapper<SearchSnapshotEntity>()
                .select(SearchSnapshotEntity::getFileSize)
                .eq(SearchSnapshotEntity::getIsDeleted, 0)
                .in(SearchSnapshotEntity::getStatus, STORAGE_STATUSES));
        long used = 0L;
        for (SearchSnapshotEntity entity : entities) {
            if (entity.getFileSize() != null) {
                used += entity.getFileSize();
            }
        }
        return used;
    }

    private SnapshotSettings loadSettings() {
        SnapshotSettings settings = new SnapshotSettings();
        settings.enabled = "Y".equalsIgnoreCase(configValue("search.snapshot.enabled", "Y"));
        settings.maxRecords = (int) configLong("search.snapshot.max.records", 10000L, 1L, Integer.MAX_VALUE);
        settings.maxPeople = (int) configLong("search.snapshot.max.people", 10000L, 1L, Integer.MAX_VALUE);
        long maxFileSizeMb = configLong("search.snapshot.max.file.size.mb", 500L, 1L, 102400L);
        long totalSizeGb = configLong("search.snapshot.max.total.size.gb", 20L, 1L, 102400L);
        long minFreeSpaceGb = configLong("search.snapshot.min.free.space.gb", 5L, 0L, 102400L);
        settings.maxFileSizeBytes = maxFileSizeMb * 1024L * 1024L;
        settings.totalSizeBytes = totalSizeGb * 1024L * 1024L * 1024L;
        settings.minFreeSpaceBytes = minFreeSpaceGb * 1024L * 1024L * 1024L;
        settings.maxUserSnapshots = (int) configLong("search.snapshot.max.user.count", 20L, 1L, 100000L);
        settings.retentionDays = (int) configLong("search.snapshot.retention.days", 30L, 1L, 3650L);
        settings.maxConcurrent = (int) configLong("search.snapshot.max.concurrent", 2L, 1L, 100L);
        return settings;
    }

    private String configValue(String code, String defaultValue) {
        SysConfigEntity config = sysConfigService.getByCode(code);
        return config == null || StrUtil.isBlank(config.getConfigValue())
                ? defaultValue : config.getConfigValue().trim();
    }

    private long configLong(String code, long defaultValue, long min, long max) {
        try {
            long value = Long.parseLong(configValue(code, String.valueOf(defaultValue)));
            return Math.max(min, Math.min(max, value));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private void validateResultLimit(int total, int dimension, SnapshotSettings settings) {
        if (dimension == 1) {
            if (total > settings.maxPeople) {
                throw new BizException(maxPeopleExceededMessage(total, settings.maxPeople));
            }
            return;
        }
        if (total > settings.maxRecords) {
            throw new BizException(maxRecordsExceededMessage(total, settings.maxRecords));
        }
    }

    private String maxRecordsExceededMessage(int total, int maxRecords) {
        return "当前检索结果共 " + total + " 人次，超过单次最大允许保存人次 "
                + maxRecords + " 人次，请调整检索条件后重试";
    }

    private String maxPeopleExceededMessage(int total, int maxPeople) {
        return "当前检索结果共 " + total + " 人，超过单次最大允许保存人数 "
                + maxPeople + " 人，请调整检索条件后重试";
    }

    private String toPublicErrorMessage(Exception e) {
        String message = e.getMessage();
        if (StrUtil.isNotBlank(message)
                && (message.contains("管理员设置") || message.contains("存储空间")
                || message.contains("磁盘") || message.contains("可用空间")
                || message.contains("数量上限") || message.contains("最大允许保存"))) {
            return message;
        }
        return "保存失败，请检查检索条件或联系管理员";
    }

    private Path resolveSnapshotDirectory(Long id) {
        Path root = Paths.get(FileUploadUtils.getDefaultBaseDir())
                .toAbsolutePath().normalize().resolve("snapshots").normalize();
        Path directory = root.resolve(String.valueOf(id)).normalize();
        if (!directory.startsWith(root)) {
            throw new BizException("快照存储路径不合法");
        }
        return directory;
    }

    @Scheduled(cron = "0 0 3 * * ?")
    public void cleanupSnapshots() {
        Date now = new Date();
        List<SearchSnapshotEntity> expired = snapshotDao.selectList(new LambdaQueryWrapper<SearchSnapshotEntity>()
                .eq(SearchSnapshotEntity::getIsDeleted, 0)
                .eq(SearchSnapshotEntity::getStatus, SUCCESS)
                .le(SearchSnapshotEntity::getExpireDate, now));
        for (SearchSnapshotEntity entity : expired) {
            FileUtil.del(resolveSnapshotDirectory(entity.getId()).toFile());
            entity.setStatus(EXPIRED);
            entity.setStoragePath(null);
            entity.setFileSize(0L);
            entity.setUpdateDate(now);
            snapshotDao.updateById(entity);
        }

        Date staleBefore = DateUtil.offsetHour(now, -2);
        List<SearchSnapshotEntity> stale = snapshotDao.selectList(new LambdaQueryWrapper<SearchSnapshotEntity>()
                .eq(SearchSnapshotEntity::getIsDeleted, 0)
                .in(SearchSnapshotEntity::getStatus, RUNNING_STATUSES)
                .le(SearchSnapshotEntity::getUpdateDate, staleBefore));
        for (SearchSnapshotEntity entity : stale) {
            FileUtil.del(resolveSnapshotDirectory(entity.getId()).toFile());
            entity.setStatus(FAILED);
            entity.setErrorMessage("保存任务超时，临时文件已清理");
            entity.setStoragePath(null);
            entity.setFileSize(0L);
            entity.setSavedCount(0L);
            entity.setChunkCount(0);
            entity.setUpdateDate(now);
            snapshotDao.updateById(entity);
        }
    }

    private static class ExcelSheetWriter {
        private final Sheet sheet;
        private final List<? extends Map<String, ?>> columns;
        private int nextRow = 1;

        private ExcelSheetWriter(Sheet sheet, List<? extends Map<String, ?>> columns) {
            this.sheet = sheet;
            this.columns = columns;
        }
    }

    private static class SnapshotSettings {
        private boolean enabled;
        private int maxRecords;
        private int maxPeople;
        private long maxFileSizeBytes;
        private long totalSizeBytes;
        private long minFreeSpaceBytes;
        private int maxUserSnapshots;
        private int retentionDays;
        private int maxConcurrent;
    }
}
