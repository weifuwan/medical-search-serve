package com.jiayuan.modules.searchsnapshot.service;

import com.jiayuan.common.exception.BizException;
import com.jiayuan.common.utils.file.FileUploadUtils;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotStorageDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.FileStore;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.io.IOException;
import java.util.Locale;

/**
 * 快照存储磁盘资源检查。
 *
 * 始终检查快照目录所在的文件系统，兼容 Docker volume 和宿主机目录挂载。
 */
@Slf4j
@Service
public class SearchSnapshotStorageService {

    private static final long BYTES_PER_GB = 1024L * 1024L * 1024L;

    public SearchSnapshotStorageDTO getStorageInfo(long minFreeSpaceBytes, long configuredMaxSizeBytes) {
        SearchSnapshotStorageDTO result = new SearchSnapshotStorageDTO();
        Path root = getSnapshotRoot();
        result.setStoragePath("snapshots");
        result.setMinFreeSpaceBytes(minFreeSpaceBytes);
        result.setConfiguredMaxSizeBytes(configuredMaxSizeBytes);

        try {
            Files.createDirectories(root);
            FileStore fileStore = Files.getFileStore(root);
            long totalSpace = fileStore.getTotalSpace();
            long unallocatedSpace = fileStore.getUnallocatedSpace();
            long availableSpace = fileStore.getUsableSpace();
            long usedSpace = Math.max(0L, totalSpace - unallocatedSpace);
            long snapshotUsed = directorySize(root);
            long additionalCapacity = Math.max(0L, availableSpace - minFreeSpaceBytes);
            long maxConfigurableSize = safeAdd(snapshotUsed, additionalCapacity);

            result.setAvailable(true);
            result.setTotalSpaceBytes(totalSpace);
            result.setUsedSpaceBytes(usedSpace);
            result.setAvailableSpaceBytes(availableSpace);
            result.setSnapshotUsedBytes(snapshotUsed);
            result.setMaxConfigurableSizeBytes(maxConfigurableSize);
            result.setMaxConfigurableSizeGb(maxConfigurableSize / BYTES_PER_GB);
        } catch (Exception e) {
            log.error("Read search snapshot disk information failed, path={}", root, e);
            result.setAvailable(false);
            result.setErrorMessage("无法获取快照存储目录所在磁盘信息，请检查存储目录权限和挂载状态");
        }
        return result;
    }

    public void validateTotalQuota(long requestedTotalBytes, long minFreeSpaceBytes) {
        SearchSnapshotStorageDTO storage = getStorageInfo(minFreeSpaceBytes, requestedTotalBytes);
        ensureStorageAvailable(storage);
        if (requestedTotalBytes > storage.getMaxConfigurableSizeBytes()) {
            throw new BizException("当前快照目录所在磁盘最多允许配置 "
                    + formatGb(storage.getMaxConfigurableSizeBytes()) + " GB，当前设置为 "
                    + formatGb(requestedTotalBytes) + " GB；请降低总存储空间上限或调整磁盘预留空间");
        }
    }

    public void ensureAvailableSpace(long expectedAdditionalBytes, long minFreeSpaceBytes) {
        SearchSnapshotStorageDTO storage = getStorageInfo(minFreeSpaceBytes, 0L);
        ensureStorageAvailable(storage);
        long requiredSpace = safeAdd(Math.max(0L, expectedAdditionalBytes), minFreeSpaceBytes);
        if (storage.getAvailableSpaceBytes() < requiredSpace) {
            throw new BizException("服务器磁盘可用空间不足，当前可用 "
                    + formatGb(storage.getAvailableSpaceBytes()) + " GB，至少需要预留 "
                    + formatGb(requiredSpace) + " GB");
        }
    }

    public long getSnapshotUsedBytes() {
        SearchSnapshotStorageDTO storage = getStorageInfo(0L, 0L);
        ensureStorageAvailable(storage);
        return storage.getSnapshotUsedBytes();
    }

    private void ensureStorageAvailable(SearchSnapshotStorageDTO storage) {
        if (!Boolean.TRUE.equals(storage.getAvailable())) {
            throw new BizException(storage.getErrorMessage());
        }
    }

    private Path getSnapshotRoot() {
        return Paths.get(FileUploadUtils.getDefaultBaseDir())
                .toAbsolutePath().normalize().resolve("snapshots").normalize();
    }

    private long directorySize(Path root) throws IOException {
        final long[] size = {0L};
        if (!Files.exists(root)) {
            return 0L;
        }
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                size[0] = safeAdd(size[0], attributes.size());
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exception) throws IOException {
                throw exception;
            }
        });
        return size[0];
    }

    private long safeAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }

    private String formatGb(long bytes) {
        return String.format(Locale.ROOT, "%.2f", bytes / (double) BYTES_PER_GB);
    }
}
