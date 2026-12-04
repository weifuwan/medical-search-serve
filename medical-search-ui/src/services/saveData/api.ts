// @ts-ignore
/* eslint-disable */
import { request } from '@umijs/max';
import { getTablePageList } from '../common/api'

/** 获取数据保存列表（分页） GET /medical-search-admin/export/exportsearchresult/page */
export async function getSaveDataList(
    params: {
        // query
        /** 当前的页码 */
        current?: number;
        /** 页面的容量 */
        pageSize?: number;
    },
    options?: { [key: string]: any },
) {
    return getTablePageList('/medical-search-admin/export/exportsearchresult/page', params, options)
}

/** 删除 DELETE /medical-search-admin/export/exportsearchresult  */
export async function dSaveData(body: SAVEDATAAPI.SaveDataListItem[], options?: { [key: string]: any }) {
    return request<API.RequestResult>('/medical-search-admin/export/exportsearchresult', {
        method: 'DELETE',
        data: body,
        ...(options || {}),
    });
}

/** 升级/降级 PUT /medical-search-admin/export/exportsearchresult */
export async function udSaveData(body: SAVEDATAAPI.SaveDataUD, options?: { [key: string]: any }) {
    return request<API.RequestResult>('/medical-search-admin/export/exportsearchresult', {
        method: 'PUT',
        data: body,
        ...(options || {}),
    });
}

/** 基本导出 GET /medical-search-admin/export/exportsearchresult/basicExport */
export async function basicExport(
    params: {
        id?: string | number;
    },
    options?: { [key: string]: any },
) {
    return request<any>('/medical-search-admin/export/exportsearchresult/basicExport', {
        method: 'GET',
        params: {
            ...params
        },
        // responseType: "blob",
        // getResponse: true,
        ...(options || {}),
    });
}

/** 预览导出结果(高级导出) GET /medical-search-admin/export/exportsearchresult/preview */
export async function previewExport(
    params: {
        /** 当前的页码 */
        page?: number;
        /** 页面的容量 */
        size?: number;
    },
    options?: { [key: string]: any },
) {

    return request<API.RequestResult>('/medical-search-admin/export/exportsearchresult/preview', {
        method: 'POST',
        data: {
            page: params.page,
            size: params.size,
            ...params,
        },
        ...(options || {}),
    })
}


/** 获取高级导出字段字段列表 GET /medical-search-admin/export/exportsearchresult/getExportFields */
export async function getExportFields(
    params: {
        saveDataId?: string | number;
    },
    options?: { [key: string]: any },
) {
    return request<any>('/medical-search-admin/export/exportsearchresult/getExportFields', {
        method: 'GET',
        params: {
            ...params
        },
        ...(options || {}),
    });
}

/** 高级导出 POST /medical-search-admin/export/exportsearchresult/seniorExport */
export async function seniorExport(body: SAVEDATAAPI.SeniorExport, options?: { [key: string]: any }) {
    return request<API.RequestResult>('/medical-search-admin/export/exportsearchresult/seniorExport', {
        method: 'POST',
        data: body,
        // responseType: "blob",
        // getResponse: true,
        ...(options || {}),
    });
}

/** 查询选择字段内容列表 GET /medical-search-admin/export/exportsearchresult/pageFieldContent */
export async function pageFieldContent(
    params: {
        fieldId?: string | number;
        name?: string;
        limit: number;
        page: number;
    },
    options?: { [key: string]: any },
) {
    return request<API.RequestResult>('/medical-search-admin/export/exportsearchresult/pageFieldContent', {
        method: 'GET',
        params: {
            ...params
        },
        ...(options || {}),
    });
}


/** 创建检索结果快照 */
export async function createSearchSnapshot(
    body: SAVEDATAAPI.SearchSnapshotCreateParams,
    options?: { [key: string]: any },
) {
    return request<API.RequestResult>('/medical-search-admin/search/snapshot', {
        method: 'POST',
        data: body,
        ...(options || {}),
    });
}

/** 快照分页列表 */
export async function getSearchSnapshotList(
    params: { current?: number; pageSize?: number; name?: string },
    options?: { [key: string]: any },
) {
    return getTablePageList('/medical-search-admin/search/snapshot/page', params, options);
}

/** 快照详情 */
export async function getSearchSnapshotDetail(id: string | number, options?: { [key: string]: any }) {
    return request<API.RequestResult>('/medical-search-admin/search/snapshot/' + id, {
        method: 'GET',
        ...(options || {}),
    });
}

/** 快照记录分页 */
export async function getSearchSnapshotRecords(
    id: string | number,
    params: { current?: number; pageSize?: number },
    options?: { [key: string]: any },
) {
    return request<API.RequestResult>('/medical-search-admin/search/snapshot/' + id + '/records', {
        method: 'GET',
        params: { ...params },
        ...(options || {}),
    });
}

/** 下载完整快照 Excel */
export async function downloadSearchSnapshot(id: string | number, options?: { [key: string]: any }) {
    return request<any>('/medical-search-admin/search/snapshot/' + id + '/download', {
        method: 'GET',
        responseType: 'blob',
        getResponse: true,
        ...(options || {}),
    });
}

/** 删除快照 */
export async function deleteSearchSnapshot(id: string | number, options?: { [key: string]: any }) {
    return request<API.RequestResult>('/medical-search-admin/search/snapshot/' + id, {
        method: 'DELETE',
        ...(options || {}),
    });
}

/** 快照存储配额 */
export async function getSearchSnapshotQuota(options?: { [key: string]: any }) {
    return request<API.RequestResult>('/medical-search-admin/search/snapshot/quota', {
        method: 'GET',
        ...(options || {}),
    });
}

/** 快照存储目录所在磁盘资源信息 */
export async function getSearchSnapshotStorage(options?: { [key: string]: any }) {
    return request<API.RequestResult>('/medical-search-admin/search/snapshot/storage', {
        method: 'GET',
        ...(options || {}),
    });
}
