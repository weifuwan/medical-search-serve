package com.jiayuan.modules.sys.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.jiayuan.common.cache.SysConfigCache;
import com.jiayuan.common.exception.BizException;
import com.jiayuan.common.constant.SysConstant;
import com.jiayuan.common.dto.KeyValue;
import com.jiayuan.common.service.impl.CrudServiceImpl;
import com.jiayuan.common.validator.ValidList;
import com.jiayuan.modules.sys.dao.SysConfigDao;
import com.jiayuan.modules.sys.dto.SysConfigDTO;
import com.jiayuan.modules.sys.entity.SysConfigEntity;
import com.jiayuan.modules.sys.service.SysConfigService;
import com.jiayuan.modules.searchsnapshot.service.SearchSnapshotStorageService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 系统配置表
 *
 * @author lijiankui
 * @since 1.0.0 2023-11-22
 */
@Service
public class SysConfigServiceImpl extends CrudServiceImpl<SysConfigDao, SysConfigEntity, SysConfigDTO> implements SysConfigService {

    private static final long BYTES_PER_GB = 1024L * 1024L * 1024L;

    @Autowired
    private SearchSnapshotStorageService snapshotStorageService;

    @Override
    public QueryWrapper<SysConfigEntity> getWrapper(Map<String, Object> params) {
        String id = (String) params.get("id");

        QueryWrapper<SysConfigEntity> wrapper = new QueryWrapper<>();
        wrapper.eq(StringUtils.isNotBlank(id), "id", id);

        return wrapper;
    }


    @Override
    public List<SysConfigDTO> findList() {
        return this.list(Wrappers.<SysConfigEntity>lambdaQuery()
                .eq(SysConfigEntity::getWebShow, "Y")
                .eq(SysConfigEntity::getSysId, SysConstant.SYS_ID)
                .orderByAsc(SysConfigEntity::getModuleId)
                .orderByAsc(SysConfigEntity::getSortCode)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateByConfigCode(ValidList<KeyValue> configList) {
        validateSnapshotStorageConfig(configList);
        if (CollectionUtil.isNotEmpty(configList)) {
            configList.forEach(e -> {
                final String key = e.getKey().toString();
                this.update(new SysConfigEntity(), Wrappers.<SysConfigEntity>lambdaUpdate()
                        .eq(SysConfigEntity::getConfigCode, key)
                        .set(SysConfigEntity::getConfigValue, e.getValue()));
                //缓存移除
                SysConfigCache.removeCache(key);
            });
        }
    }

    private void validateSnapshotStorageConfig(ValidList<KeyValue> configList) {
        if (CollectionUtil.isEmpty(configList)) {
            return;
        }
        boolean totalQuotaChanged = containsConfig(configList, "search.snapshot.max.total.size.gb");
        boolean reservedSpaceChanged = containsConfig(configList, "search.snapshot.min.free.space.gb");
        if (!totalQuotaChanged && !reservedSpaceChanged) {
            return;
        }

        long oldTotalGb = getPersistedConfigLong("search.snapshot.max.total.size.gb", 20L);
        long oldReservedGb = getPersistedConfigLong("search.snapshot.min.free.space.gb", 5L);
        long newTotalGb = getRequestedConfigLong(configList, "search.snapshot.max.total.size.gb", oldTotalGb);
        long newReservedGb = getRequestedConfigLong(configList, "search.snapshot.min.free.space.gb", oldReservedGb);

        if (newTotalGb < 1L || newTotalGb > 102400L) {
            throw new BizException("快照总存储空间上限必须在 1～102400 GB 之间");
        }
        if (newReservedGb < 0L || newReservedGb > 102400L) {
            throw new BizException("磁盘最低预留空间必须在 0～102400 GB 之间");
        }

        // 允许管理员降低已有配额；任何扩大配额或增加预留空间的操作都必须通过真实磁盘校验。
        if (newTotalGb > oldTotalGb || newReservedGb > oldReservedGb) {
            snapshotStorageService.validateTotalQuota(newTotalGb * BYTES_PER_GB, newReservedGb * BYTES_PER_GB);
        }
    }

    private boolean containsConfig(ValidList<KeyValue> configList, String key) {
        for (KeyValue item : configList) {
            if (key.equals(String.valueOf(item.getKey()))) {
                return true;
            }
        }
        return false;
    }

    private long getPersistedConfigLong(String key, long defaultValue) {
        SysConfigEntity config = getByCode(key);
        return parseConfigLong(config == null ? null : config.getConfigValue(), key, defaultValue);
    }

    private long getRequestedConfigLong(ValidList<KeyValue> configList, String key, long defaultValue) {
        for (KeyValue item : configList) {
            if (key.equals(String.valueOf(item.getKey()))) {
                return parseConfigLong(item.getValue() == null ? null : String.valueOf(item.getValue()), key, defaultValue);
            }
        }
        return defaultValue;
    }

    private long parseConfigLong(String value, String key, long defaultValue) {
        if (StringUtils.isBlank(value)) {
            return defaultValue;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            throw new BizException("配置项 " + key + " 必须为整数");
        }
    }

    @Override
    public SysConfigEntity getByCode(String configCode) {
        if (StrUtil.isNotBlank(configCode)) {
            return this.baseDao.selectOne(Wrappers.<SysConfigEntity>lambdaQuery()
                    .eq(SysConfigEntity::getConfigCode, configCode)
                    .eq(SysConfigEntity::getSysId, "CBDSES"));
        }
        return null;
    }
}