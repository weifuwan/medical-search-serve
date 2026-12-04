import React, { useEffect, useState } from 'react';
import { Form, Input, InputNumber, Switch, Button, message, Row, Col, Space, Typography } from 'antd';
import { getConfigList, saveConfigList } from '@/services/systemSet/api'
import { getSearchSnapshotStorage } from '@/services/saveData/api'

const Base: React.FC = () => {
    const [form] = Form.useForm()
    const [confgList, setConfigList] = useState<SYSTEMSET.ConfigListItem[]>()
    const [storageInfo, setStorageInfo] = useState<SAVEDATAAPI.SearchSnapshotStorage>()
    const [storageLoading, setStorageLoading] = useState(false)
    const [configuredTotalGb, setConfiguredTotalGb] = useState<number>()

    const formatBytes = (value?: number | string | null) => {
        if (value === undefined || value === null || value === '') return '-'
        let size = Number(value)
        if (!Number.isFinite(size) || size < 0) return '-'
        if (size === 0) return '0 B'

        const units = ['B', 'KB', 'MB', 'GB', 'TB']
        let unitIndex = 0
        while (size >= 1024 && unitIndex < units.length - 1) {
            size /= 1024
            unitIndex += 1
        }
        return `${size.toFixed(size >= 10 || unitIndex === 0 ? 1 : 2)} ${units[unitIndex]}`
    }

    const toNumber = (value: unknown): number => {
        const numberValue = Number(value)
        return Number.isFinite(numberValue) ? numberValue : 0
    }

    const getStorageInfo = async () => {
        setStorageLoading(true)
        try {
            const { code, data } = await getSearchSnapshotStorage()
            if (code === 0 && data) {
                setStorageInfo({
                    ...data,
                    totalSpaceBytes: toNumber(data.totalSpaceBytes),
                    usedSpaceBytes: toNumber(data.usedSpaceBytes),
                    availableSpaceBytes: toNumber(data.availableSpaceBytes),
                    snapshotUsedBytes: toNumber(data.snapshotUsedBytes),
                    minFreeSpaceBytes: toNumber(data.minFreeSpaceBytes),
                    configuredMaxSizeBytes: toNumber(data.configuredMaxSizeBytes),
                    maxConfigurableSizeBytes: toNumber(data.maxConfigurableSizeBytes),
                    maxConfigurableSizeGb: toNumber(data.maxConfigurableSizeGb),
                })
            } else {
                setStorageInfo(undefined)
                message.warning('获取服务器磁盘信息失败')
            }
        } catch {
            setStorageInfo(undefined)
            message.warning('获取服务器磁盘信息失败，请检查快照存储目录')
        } finally {
            setStorageLoading(false)
        }
    }

    const getConfig = async () => {
        const { code, data } = await getConfigList()
        if (code === 0) {
            let currModuleId = ''
            let list: SYSTEMSET.ConfigListItem[] = []
            data.map((item: any) => {
                if (item.moduleId !== currModuleId) {
                    currModuleId = item.moduleId
                    list.push({
                        moduleId: item.moduleId,
                        moduleName: item.moduleName,
                        children: []
                    })
                }

                if (item.configType == 2) {
                    item.configValue = item.configValue === 'Y'
                }

                list.forEach(child => {
                    if (item.moduleId === child.moduleId) {
                        child.children.push(item)
                    }
                })
            })
            let initsValue: any = {}
            data.forEach((item: any) => {
                initsValue[item.configCode] = item.configValue
            })

            form.setFieldsValue(initsValue)
            const totalQuota = data.find((item: any) => item.configCode === 'search.snapshot.max.total.size.gb')
            setConfiguredTotalGb(totalQuota ? Number(totalQuota.configValue) : undefined)
            setConfigList(list)
        }
    }

    const saveClick = async () => {
        let paramsData: SYSTEMSET.SaveConfigListItem[] = []
        let formValues = form.getFieldsValue()
        const requestedTotalGb = Number(formValues['search.snapshot.max.total.size.gb'])
        if (storageInfo?.available
            && configuredTotalGb !== undefined
            && requestedTotalGb > storageInfo.maxConfigurableSizeGb
            && requestedTotalGb > configuredTotalGb) {
            message.warning(`当前磁盘条件下，快照总存储空间最多允许配置 ${storageInfo.maxConfigurableSizeGb} GB`)
            return
        }

        for (const key in formValues) {
            paramsData.push({
                key,
                value: formValues[key]
            })
        }
        paramsData = paramsData.map(item => {
            if ((typeof item.value === 'boolean') && item.value) {
                item.value = 'Y'
            }
            if ((typeof item.value === 'boolean') && !item.value) {
                item.value = 'N'
            }

            return item
        })
        const { code } = await saveConfigList(paramsData)
        if (code === 0) {
            message.success('成功！')
            getConfig()
            getStorageInfo()
        }
    }

    useEffect(() => {
        getConfig()
        getStorageInfo()
    }, [])

    return (
        <div>
            {
                confgList?.map((item, index) => (
                    <div key={item.moduleId}>
                        <h3>{item.moduleName}</h3>
                        <Form form={form} labelCol={{ span: 6 }} >
                            {
                                item.children.map(child => (
                                    <React.Fragment key={child.configCode}>
                                        {child.configCode === 'search.snapshot.max.total.size.gb' && (
                                            <div
                                                style={{
                                                    maxWidth: 900,
                                                    margin: '18px 0 4px',
                                                    padding: '10px 14px',
                                                    background: '#fafafa',
                                                    borderRadius: 6,
                                                    display: 'flex',
                                                    alignItems: 'center',
                                                    justifyContent: 'space-between',
                                                    flexWrap: 'wrap',
                                                    gap: 12,
                                                }}
                                            >
                                                <Space size={24} wrap>
                                                    <Typography.Text type="secondary">服务器磁盘</Typography.Text>
                                                    {storageInfo?.available ? (
                                                        <>
                                                            <Space size={6}>
                                                                <Typography.Text type="secondary">总容量</Typography.Text>
                                                                <Typography.Text strong>{formatBytes(storageInfo.totalSpaceBytes)}</Typography.Text>
                                                            </Space>
                                                            <Space size={6}>
                                                                <Typography.Text type="secondary">已用</Typography.Text>
                                                                <Typography.Text strong>{formatBytes(storageInfo.usedSpaceBytes)}</Typography.Text>
                                                            </Space>
                                                            <Space size={6}>
                                                                <Typography.Text type="secondary">剩余</Typography.Text>
                                                                <Typography.Text strong>{formatBytes(storageInfo.availableSpaceBytes)}</Typography.Text>
                                                            </Space>
                                                        </>
                                                    ) : (
                                                        <Typography.Text type="secondary">
                                                            {storageLoading
                                                                ? '正在获取磁盘信息...'
                                                                : storageInfo?.errorMessage || '暂时无法获取磁盘信息'}
                                                        </Typography.Text>
                                                    )}
                                                </Space>
                                                <Button type="link" size="small" loading={storageLoading} onClick={getStorageInfo}>
                                                    刷新
                                                </Button>
                                            </div>
                                        )}
                                        <Form.Item
                                            label={child.configName}
                                            rules={[{ required: true, message: '请输入!' }]}
                                            style={{ marginTop: '16px' }}
                                        >
                                            {
                                                child.configType == 1 &&
                                                <Form.Item name={child.configCode} noStyle>
                                                    <Input style={{ width: '250px' }} />
                                                </Form.Item>
                                            }
                                            {
                                                child.configType == 2 &&
                                                <Form.Item name={child.configCode} noStyle valuePropName="checked">
                                                    <Switch />
                                                </Form.Item>
                                            }
                                            {
                                                child.configType == 3 &&
                                                <Form.Item name={child.configCode} noStyle>
                                                    <InputNumber
                                                        min={child.configCode === 'search.snapshot.min.free.space.gb' ? 0 : 1}
                                                        max={child.configCode === 'search.snapshot.max.total.size.gb' && storageInfo?.available
                                                            ? Math.max(storageInfo.maxConfigurableSizeGb, configuredTotalGb || 0)
                                                            : undefined}
                                                        precision={0}
                                                    />
                                                </Form.Item>
                                            }
                                            <span style={{ marginLeft: '16px' }}>
                                                提示：{child.description}
                                                {child.configCode === 'search.snapshot.max.total.size.gb' && storageInfo?.available
                                                    ? `，当前磁盘最多允许配置 ${storageInfo.maxConfigurableSizeGb} GB`
                                                    : ''}
                                            </span>
                                        </Form.Item>
                                    </React.Fragment>
                                ))
                            }
                            {
                                (confgList.length === (index + 1)) &&
                                <Form.Item wrapperCol={{ offset: 6 }}>
                                    <Button type="primary" onClick={() => { saveClick() }}>
                                        保存
                                    </Button>
                                </Form.Item>
                            }
                        </Form>
                    </div>
                ))
            }
        </div>
    );
};

export default Base;