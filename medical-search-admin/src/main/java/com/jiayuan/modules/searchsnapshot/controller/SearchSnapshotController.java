package com.jiayuan.modules.searchsnapshot.controller;

import cn.hutool.core.util.StrUtil;
import com.jiayuan.common.annotation.LogOperation;
import com.jiayuan.common.exception.BizException;
import com.jiayuan.common.utils.file.FileUtils;
import com.jiayuan.common.page.PageData;
import com.jiayuan.common.utils.Result;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotCreateDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotQuotaDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotRecordPageDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotStorageDTO;
import com.jiayuan.modules.searchsnapshot.service.SearchSnapshotService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;

/**
 * 检索结果快照
 */
@RestController
@RequestMapping("search/snapshot")
@Api(tags = "检索结果快照")
@RequiredArgsConstructor
public class SearchSnapshotController {

    private final SearchSnapshotService searchSnapshotService;

    @PostMapping
    @ApiOperation("创建检索结果快照")
    @LogOperation("创建检索结果快照")
    public Result<SearchSnapshotDTO> create(@RequestBody @Valid SearchSnapshotCreateDTO dto) {
        return Result.ok(searchSnapshotService.create(dto));
    }

    @GetMapping("page")
    @ApiOperation("快照分页")
    public Result<PageData<SearchSnapshotDTO>> page(
            @RequestParam(value = "current", defaultValue = "1") int current,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(value = "name", required = false) String name) {
        return Result.ok(searchSnapshotService.page(current, pageSize, name));
    }

    @GetMapping("quota")
    @ApiOperation("快照存储配额")
    public Result<SearchSnapshotQuotaDTO> quota() {
        return Result.ok(searchSnapshotService.quota());
    }

    @GetMapping("storage")
    @ApiOperation("快照存储目录所在磁盘资源信息")
    public Result<SearchSnapshotStorageDTO> storage() {
        return Result.ok(searchSnapshotService.storage());
    }

    @GetMapping("{id}")
    @ApiOperation("快照详情")
    public Result<SearchSnapshotDTO> detail(@PathVariable("id") Long id) {
        return Result.ok(searchSnapshotService.detail(id));
    }

    @GetMapping("{id}/records")
    @ApiOperation("快照记录分页")
    public Result<SearchSnapshotRecordPageDTO> records(
            @PathVariable("id") Long id,
            @RequestParam(value = "current", defaultValue = "1") int current,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return Result.ok(searchSnapshotService.records(id, current, pageSize));
    }

    @GetMapping("{id}/download")
    @ApiOperation("下载快照 Excel")
    @LogOperation("下载检索结果快照")
    public void download(@PathVariable("id") Long id, HttpServletResponse response) throws IOException {
        SearchSnapshotDTO snapshot = searchSnapshotService.detail(id);
        if (!"SUCCESS".equals(snapshot.getStatus())) {
            throw new BizException("快照尚未保存完成或已过期");
        }

        String fileName = StrUtil.blankToDefault(snapshot.getName(), "检索结果快照")
                .replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_") + ".xlsx";
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        FileUtils.setAttachmentResponseHeader(response, fileName);
        searchSnapshotService.download(id, response.getOutputStream());
    }

    @DeleteMapping("{id}")
    @ApiOperation("删除快照")
    @LogOperation("删除检索结果快照")
    public Result delete(@PathVariable("id") Long id) {
        searchSnapshotService.delete(id);
        return Result.ok();
    }
}
