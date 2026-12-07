# 部署指南

## 一、部署`Docker`

### 解压

```linux
tar -zxvf docker-24.0.9.tgz
```

### 移动到/usr/bin

```linux
mv ./docker/* /usr/bin
```

### 创建docker.service文件

```linux
cd /etc/systemd/system/
touch docker.service
```

### 编辑docker.service文件

```linux
vim docker.service
```

### 然后将下边内容复制到docker.service

```linux
[Unit]
Description=Docker Application Container Engine
Documentation=https://docs.docker.com
After=network-online.target firewalld.service
Wants=network-online.target
 
[Service]
Type=notify
# the default is not to use systemd for cgroups because the delegate issues still
# exists and systemd currently does not support the cgroup feature set required
# for containers run by docker
ExecStart=/usr/bin/dockerd
ExecReload=/bin/kill -s HUP $MAINPID
# Having non-zero Limit*s causes performance problems due to accounting overhead
# in the kernel. We recommend using cgroups to do container-local accounting.
LimitNOFILE=infinity
LimitNPROC=infinity
LimitCORE=infinity
# Uncomment TasksMax if your systemd version supports it.
# Only systemd 226 and above support this version.
#TasksMax=infinity
TimeoutStartSec=0
# set delegate yes so that systemd does not reset the cgroups of docker containers
Delegate=yes
# kill only the docker process, not all processes in the cgroup
KillMode=process
# restart the docker process if it exits prematurely
Restart=on-failure
StartLimitBurst=3
StartLimitInterval=60s
 
[Install]
WantedBy=multi-user.target
```

### 添加可执行权限

```linux
chmod +x docker.service
```

### 加载docker.service，注意，若修改了docker.service文件，则要重新加载该文件。

```linux
systemctl daemon-reload
```

### 启动docker

```linux
systemctl start docker
```

### 查看docker

```linux
systemctl status docker
```

### 设置开机自启动

```linux
systemctl enable docker.service
```

## 二、部署`jdk8`、`redis`、`nginx`

### 导入镜像

```linux
docker load -i java_8u111.tar
docker load -i redis_7.2.10.tar
docker load -i nginx_latest.tar
```

### 验证

```linux
docker images
```

## 三、部署后端

```linux
mkdir -p /home/jykj/ms-api/config
mkdir -p /home/jykj/ms-api/logs

docker run --name ms-api \
-d \
-p 8082:8082 \
--restart=always \
-v /home/jykj/ms-api/medical-search-admin.jar:/usr/local/medical-search-admin.jar \
-v /home/jykj/ms-api/config:/usr/local/config \
-v /home/jykj/ms-api/logs:/usr/local/logs \
-v /data/ms/attach:/data/ms/attach \
-e TZ="Asia/Shanghai" \
java:8u111 \
sh -c "java -XX:+UseG1GC -Xms512m -Xmx4g -jar /usr/local/medical-search-admin.jar --server.port=8082 --spring.profiles.active=cdbytest"
```

## 三、后端运行环境（JDK 17）

当前后端使用 JDK 17。检索结果快照通过 Apache POI 的 `SXSSFWorkbook` 流式生成 Excel。即使业务代码使用固定列宽，POI 在创建 SXSSF 工作表时仍会初始化 AWT 字体度量，因此 Linux 运行环境必须提供 `fontconfig` 和至少一种可用字体。

### 方案 A：直接在 Linux 主机运行 JAR

Ubuntu / Debian：

```bash
sudo apt-get update
sudo apt-get install -y fontconfig fonts-dejavu-core
fc-cache -f
fc-list | head
```

CentOS / RHEL：

```bash
sudo yum install -y fontconfig dejavu-sans-fonts
fc-cache -f
fc-list | head
```

安装完成后，使用 headless 模式启动：

```bash
java -Djava.awt.headless=true -XX:+UseG1GC -Xms512m -Xmx4g \\
  -jar medical-search-admin.jar \\
  --server.port=8082 --spring.profiles.active=prod
```

### 方案 B：使用包含字体依赖的 JDK 17 Docker 镜像（推荐）

在仓库根目录执行：

```bash
docker build -t medical-search-runtime:17-fonts -f deploy/backend/Dockerfile .
```

然后使用该镜像启动后端。JAR、配置、日志和附件仍通过 volume 挂载：

```bash
docker run --name ms-api \\
  -d -p 8082:8082 \\
  --restart=always \\
  -v /home/jykj/ms-api/medical-search-admin.jar:/usr/local/medical-search-admin.jar:ro \\
  -v /home/jykj/ms-api/config:/usr/local/config \\
  -v /home/jykj/ms-api/logs:/usr/local/logs \\
  -v /data/ms/attach:/data/ms/attach \\
  -e TZ="Asia/Shanghai" \\
  medical-search-runtime:17-fonts \\
  --server.port=8082 --spring.profiles.active=prod
```

验证运行环境：

```bash
docker exec ms-api sh -lc 'fc-list | head'
```

> 不要只添加 `-Djava.awt.headless=true`：headless 模式不会替代 Linux 的 fontconfig 和字体文件。缺少系统字体依赖时，SXSSFWorkbook 仍可能在创建工作表时抛出 `Fontconfig head is null`。

## 四、部署前端

```linux
docker run \
-d -p 9000:80 \
--name ms-web \
--privileged=true \
--restart=always \
-v /home/jykj/ms-web/conf/nginx.conf:/etc/nginx/nginx.conf \
-v /home/jykj/ms-web/logs:/var/log/nginx \
-v /home/jykj/ms-web/dist:/usr/share/nginx/html \
nginx:latest
```
