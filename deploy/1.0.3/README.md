# 检索结果快照

按实际业务数据库执行对应脚本：

- MySQL：\`SQL-v1.0.3-mysql.sql\`
- Oracle：\`SQL-v1.0.3-oracle.sql\`

快照文件使用压缩 JSONL 分片，存放在应用配置的 \`custom.file-path/snapshots\` 目录。部署前请确认该目录所在磁盘有足够空间，并允许应用进程读写。

系统设置中的「检索结果保存」配置由脚本写入 \`sys_config\`，无需额外修改前端配置页面。
