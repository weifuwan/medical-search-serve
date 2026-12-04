// @ts-ignore
/* eslint-disable */

declare namespace SAVEDATAAPI {
    type SaveDataListItem = {
        id: number | string;
        dimension: number;
        name: string;
        amount: number;
        expression: string;
        remark: string;
        createDate: string;
        updateDate: string;
        isDeleted: number;
    }

    type SaveDataUD = {
        id: number | string;
        dimension: number;
    }

    type FieldContentItemReq = {
        code: string;
        name: string
    }

    type FieldContentItem = {
        key?: string;
        title?: string;
        code?: string;
        name?: string
    }

    type SeniorExportItem = {
        id: string | number;
        contentType: number;
        fieldId: string | number;
        tableFieldId: string | number;
        fieldCode: string;
        fieldName: string;
        fieldSort: number;
        fieldContentDTOList: FieldContentItem[];
        tableId: string | number;
        tableCode: string;
        tableName: string;
        tableSort: number;
        sort?: any;
        title?: string;
        val?: string;
    }

    type SeniorExport = {
        id: string | number;
        fieldDTOList: SeniorExportItem[];
        page?: number,
        size?: number
    }

    // 表格分页
    type PageParams = {
        current?: number;
        pageSize?: number;
        id: string | number;
        fieldDTOList: SeniorExportItem[];
    }

    type RecycledStationListItem = {
        id?: number | string;
        searchId?: number | string;
        searchName: string;
        dimension: number;
        amount: string | number;
        expression: string;
        remark: string;
        createDate: string;
        createUserName: string;
        expireDate: string;
    }

    type ExportRecordListItem = {
        id: number | string;
        status: number;
        searchId?: number | string;
        searchName: string;
        dimension: number;
        amount: string | number;
        expression: string;
        fieldAmount: number;
        createDate: string;
        createUserName: string;
    }

    type SearchSnapshot = {
        id: number | string;
        name: string;
        remark?: string;
        dimension: number;
        expression: string;
        templateId?: number | string;
        totalCount: number;
        savedCount: number;
        fileSize: number;
        chunkCount: number;
        status: string;
        errorMessage?: string;
        createUserName?: string;
        createDate: string;
        expireDate: string;
    };

    type SearchSnapshotColumn = {
        title: string;
        dataIndex: string;
    };

    type SearchSnapshotCreateParams = {
        name: string;
        remark?: string;
        searchRequest: HOMEAPI.SnapshotSearchRequest;
    };

    type SearchSnapshotQuota = {
        enabled: boolean;
        maxRecords: number;
        maxPeople: number;
        maxFileSizeBytes: number;
        totalSizeBytes: number;
        usedSizeBytes: number;
        maxUserSnapshots: number;
        userSnapshotCount: number;
        retentionDays: number;
        maxConcurrent: number;
        runningTasks: number;
    };

    type SearchSnapshotStorage = {
        available: boolean;
        storagePath: string;
        errorMessage?: string;
        totalSpaceBytes: number;
        usedSpaceBytes: number;
        availableSpaceBytes: number;
        snapshotUsedBytes: number;
        minFreeSpaceBytes: number;
        configuredMaxSizeBytes: number;
        maxConfigurableSizeBytes: number;
        maxConfigurableSizeGb: number;
    };

}
