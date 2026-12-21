# Marvel-Plus

**v1.0.0** · [管理前端](https://github.com/ideal-jun/marvel-admin-vuetify) · [开发与升级指南](docs/architecture.md) · [运维手册](docs/operations.md) · [版本下载](https://github.com/ideal-jun/Marvel-plus/releases)

Marvel-Plus 是基于 Java 21 和 Spring Boot 4 的后台管理服务。认证、系统管理、文件与消息、工作流在一个 Spring 应用中运行。构建后启动一个 `marvel-admin.jar`，即可为 [Marvel Admin Vuetify](https://github.com/ideal-jun/marvel-admin-vuetify) 提供接口。

| 能力 | 业务入口 |
| --- | --- |
| 登录与会话 | 密码登录、数学或字符验证码、登录重试限制、在线设备和强制下线 |
| 组织与权限 | 部门树、用户与岗位、角色授权、动态菜单、按钮权限和数据范围 |
| 资源与消息 | Excel 导入导出、对象存储、通知公告、站内消息、SSE 推送 |
| 流程审批 | 流程定义与发布、待办、抄送、退回重提、撤销和定时事件恢复 |

## 本地启动

### 同时启动前后端

Windows 下准备 JDK 21、Docker Compose v2、PowerShell 7.4+、Node.js 24.15+（24.x）和 pnpm 11.28.5。在同一工作目录克隆两个仓库，保持下列目录名称。脚本会按名称查找前端。

```powershell
git clone --branch v1.0.0 https://github.com/ideal-jun/Marvel-plus.git Marvel-Plus
git clone --branch v1.0.0 https://github.com/ideal-jun/marvel-admin-vuetify.git
cd marvel-admin-vuetify
pnpm install --frozen-lockfile
cd ../Marvel-Plus/script/dev
./init.ps1
./start.ps1 -Build
./status.ps1
```

首次执行 `init.ps1` 会生成本机专用的 `.env`。已有配置时跳过这一步。启动脚本会创建开发容器、初始化新数据库，并将登录公钥传给前端。请勿提交生成的配置。

| 服务 | 本地地址或端口 |
| --- | --- |
| 管理前端 | [127.0.0.1:9527](http://127.0.0.1:9527) |
| 后端 | [验证码接口](http://127.0.0.1:8080/auth/code)，响应中的 `code` 应为 `200` |
| MySQL / Redis | `13306` / `16379` |
| MinIO API / 控制台 | `9000` / `9001` |

使用环境分配的管理员账号登录。要测试文件上传，先在 MinIO 创建私有桶，再在后台文件配置中添加存储端点、桶和凭据，设为默认配置。

在 `script/dev` 中执行 `./restart.ps1 -Build` 重新构建并启动，`./stop.ps1` 停止环境。日志在 `.runtime`，`./backup.ps1` 默认备份数据库，使用 `-Bucket` 同时备份指定桶的当前文件。

## 手动启动

已有 MySQL 和 Redis 时，可以只运行后端。新建 MySQL 库 `marvel-plus` 后依次导入 [基础数据](script/sql/marvel_plus.sql) 和 [工作流数据](script/sql/marvel_workflow.sql)。已有库请先备份并查阅[升级说明](docs/architecture.md#版本升级)，不要重复导入初始化脚本。

按[开发配置](marvel-admin/src/main/resources/application-dev.yml) 设置服务端环境变量。

| 环境变量 | 用途 |
| --- | --- |
| `MARVEL_DB_URL`、`MARVEL_DB_USERNAME`、`MARVEL_DB_PASSWORD` | MySQL JDBC URL 和单体库账号 |
| `MARVEL_REDIS_PASSWORD` | Redis 密码 |
| `MARVEL_JWT_SECRET` | 独立随机会话签名密钥，轮换后重新登录 |
| `MARVEL_API_PRIVATE_KEY`、`MARVEL_API_PUBLIC_KEY` | 按环境生成的 RSA 密钥对，PKCS#8 私钥和 SPKI 公钥使用 Base64 DER。前端只配置同一公钥 |

开发配置默认连接 `localhost:6379` 的 Redis 数据库 0。可用 `SPRING_DATA_REDIS_HOST`、`SPRING_DATA_REDIS_PORT` 和 `SPRING_DATA_REDIS_DATABASE` 覆盖。前端仅使用公钥，变量名为 `VITE_MARVEL_PUBLIC_KEY`。

在仓库根目录执行以下命令。Windows PowerShell 中将 `bash mvnw` 换成 `.\mvnw.cmd`。

```sh
bash mvnw -Pdev -DskipTests=false clean verify
java -jar marvel-admin/target/marvel-admin.jar --spring.profiles.active=dev
```

## 开发导航

| 目录 | 职责 |
| --- | --- |
| [marvel-admin](marvel-admin) | 启动入口、环境配置、架构和集成测试 |
| [marvel-api](marvel-api) | 跨模块接口、数据对象和事件 |
| [marvel-common](marvel-common) | 数据访问、缓存、鉴权、Excel 与公共工具 |
| [marvel-auth](marvel-modules/marvel-auth) | 登录、验证码与会话生命周期 |
| [marvel-system](marvel-modules/marvel-system) | 用户组织、授权、公告和审计日志 |
| [marvel-resource](marvel-modules/marvel-resource) | 文件存储、消息中心、邮件和短信 |
| [marvel-workflow](marvel-modules/marvel-workflow) | 流程设计、实例与任务办理 |

## 部署前检查

- 使用独立的生产配置和密钥，核对[生产环境配置](marvel-admin/src/main/resources/application-prod.yml)。请先自行构建镜像，再使用 [Docker Compose 示例](script/docker/docker-compose.yml)。
- 前端默认通过同源 `/api/` 访问后端。反向代理应去掉此前缀，并关闭 SSE 响应缓冲。当前消息推送适用于单实例部署。
- 邮件和短信默认关闭。启用前请核对[资源模块配置](docs/architecture.md#资源模块)及投递任务的恢复方式。

## 许可

本项目采用 [MIT 许可证](LICENSE)。分发时请保留原有版权和许可声明。
