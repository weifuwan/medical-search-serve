import React, { useEffect, useState } from 'react';
import { Form, Input, InputNumber, Switch, Button, message, Card, Row, Col, Progress, Tag, Alert, Space, Statistic, Typography } from 'antd';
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
                        {item.children.some(child => child.configCode === 'search.snapshot.max.total.size.gb') && (
                            <Card
                                size="small"
                                style={{ maxWidth: 900, marginBottom: 16 }}
                                title={
                                    <Space>
                                        <span>服务器磁盘情况</span>
                                        {storageInfo?.available && <Tag color="success">实时获取</Tag>}
                                    </Space>
                                }
                                extra={
                                    <Button size="small" loading={storageLoading} onClick={getStorageInfo}>
                                        刷新
                                    </Button>
                                }
                            >
                                {storageInfo?.available ? (
                                    <>
                                        <Typography.Text type="secondary">
                                            统计范围：快照存储目录所在文件系统（{storageInfo.storagePath}）
                                        </Typography.Text>
                                        <Progress
                                            percent={storageInfo.totalSpaceBytes > 0
                                                ? Math.min(100, Math.round(storageInfo.usedSpaceBytes / storageInfo.totalSpaceBytes * 100))
                                                : 0}
                                            status={storageInfo.availableSpaceBytes <= storageInfo.minFreeSpaceBytes ? 'exception' : 'normal'}
                                        />
                                        <Row gutter={[16, 16]}>
                                            <Col xs={12} md={6}>
                                                <Statistic title="磁盘总容量" value={formatBytes(storageInfo.totalSpaceBytes)} />
                                            </Col>
                                            <Col xs={12} md={6}>
                                                <Statistic title="磁盘已用空间" value={formatBytes(storageInfo.usedSpaceBytes)} />
                                            </Col>
                                            <Col xs={12} md={6}>
                                                <Statistic title="剩余可用空间" value={formatBytes(storageInfo.availableSpaceBytes)} />
                                            </Col>
                                            <Col xs={12} md={6}>
                                                <Statistic title="快照实际占用" value={formatBytes(storageInfo.snapshotUsedBytes)} />
                                            </Col>
                                        </Row>
                                        <Typography.Text type="secondary">
                                            当前快照配置上限：{formatBytes(storageInfo.configuredMaxSizeBytes)}
                                            {' · '}
                                            当前磁盘条件下最多可配置：{storageInfo.maxConfigurableSizeGb} GB
                                        </Typography.Text>
                                        {configuredTotalGb !== undefined && configuredTotalGb > storageInfo.maxConfigurableSizeGb && (
                                            <Alert
                                                style={{ marginTop: 12 }}
                                                type="warning"
                                                showIcon
                                                message={`当前配置的快照总上限为 ${configuredTotalGb} GB，已超过磁盘允许配置的 ${storageInfo.maxConfigurableSizeGb} GB；建议降低配置。`}
                                            />
                                        )}
                                    </>
                                ) : (
                                    <Alert
                                        type={storageLoading ? 'info' : 'error'}
                                        showIcon
                                        message={storageLoading
                                            ? '正在读取快照存储目录所在磁盘信息...'
                                            : storageInfo?.errorMessage || '暂时无法获取快照存储目录所在磁盘信息'}
                                    />
                                )}
                            </Card>
                        )}
                        <Form form={form} labelCol={{ span: 6 }} >
                            {
                                item.children.map(child => (
                                    <Form.Item
                                        key={child.configCode}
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