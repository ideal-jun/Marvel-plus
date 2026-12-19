# Marvel-Plus

Marvel-Plus 是基于 [RuoYi-Vue-Plus v6.1.0](https://gitee.com/dromara/RuoYi-Vue-Plus/tree/v6.1.0) 改造的模块化单体后台，配套前端为 `marvel-admin-vuetify`。上游介绍保存在[原版说明](docs/upstream.md)，版权和授权条款见 [LICENSE](LICENSE)。

## 模块

| Maven 模块 | 职责 |
| --- | --- |
| `marvel-admin` | 唯一启动入口、认证与应用配置 |
| `marvel-api` | 模块间共享接口及数据对象 |
| `marvel-common` | 公共技术组件与依赖管理 |
| `marvel-modules/marvel-system` | 系统管理、通知公告 |
| `marvel-modules/marvel-resource` | OSS、消息中心、邮件和短信投递 |
| `marvel-modules/marvel-workflow` | 工作流 |

## Service 调用约定

模块内直接注入 `service` 包下的具体类，例如 `SysUserController` 使用 `SysUserService`。新增普通业务时只写一个 `@Service` 类。

跨业务模块调用时，在 `marvel-api` 中声明调用方需要的方法和数据对象，由提供方的 Service 直接实现。例如工作流使用 `UserService`，由系统模块的 `SysUserService` 实现。各模块在同一个 Spring 容器内调用，无需 HTTP 客户端。WarmFlow 等框架要求的扩展接口按框架约定实现。

## 公共模块与单体运行

- `marvel-common` 不依赖 `marvel-api`。Sa-Token 会话模型位于 `com.marvel.common.security.model`。当前用户的角色和权限优先从会话读取，查询其他用户时使用本地权限服务。升级后请重新登录。
- 数据权限和字典由系统模块查询并缓存。字段翻译的批量处理框架由 `marvel-common-translation` 提供，用户、部门和字典翻译在系统模块实现，文件地址翻译在资源模块实现。
- 登录日志与操作日志由系统模块异步监听 Spring 事件并写入数据库。跨模块数据库写入使用 Spring 本地事务。
- SSE 由 `marvel-resource` 在当前进程内投递，适用于单实例部署。定向发布传入空收件人列表时跳过，广播使用 `publishAll`。关闭 `message.enabled` 后仍保存符合消息盒子条件的消息。

## 本地启动

Windows 可在同级目录放置前端仓库 `marvel-admin-vuetify`，先在前端执行 `pnpm install --frozen-lockfile`。准备 JDK 21、Docker Compose v2、Node 24、PowerShell 7.4+ 后，进入 `script/dev`。

```powershell
./init.ps1
./start.ps1 -Build
./status.ps1
./backup.ps1
./restart.ps1
./stop.ps1
```

`init.ps1` 仅首次执行，在当前目录生成独立的 `.env`。`start.ps1` 通过 Docker 启动 MySQL 13306、Redis 16379 和 MinIO 9000/9001，本地运行 Java 8080 和 Vite 9527。修改 Java 后使用 `./restart.ps1 -Build`。脚本将公钥传给 Vite，无需另外复制私钥。开发环境使用独立卷，首次创建自动导入 MySQL 基础与工作流数据。启动前确保端口空闲，已有环境继续使用原来的连接配置和数据卷。MinIO 需在控制台创建私有桶并在系统文件存储配置中添加，管理员用户名为 `marveladmin`。`backup.ps1` 只备份 MySQL，MinIO 文件须单独备份。日志在 `.runtime`，备份在 `backups`。

### 从第八阶段前两批升级

停止原服务、备份数据库，在 MySQL 执行 [第三批升级脚本](script/sql/update/mysql/6.1.0-phase8-batch3.sql)，清理本应用原客户端、参数、字典缓存和旧会话，前后端同步更新。登录只提交用户名、密码、验证码和验证码标识，移除客户端管理和自助注册。默认会话有效期 7 天，空闲超时 30 分钟。保留动态数据源与四种数据库的初始化脚本。其他数据库已有实例需按各自方言迁移。

### 手动启动


使用 JDK 21 或更高版本，准备 MySQL 和 Redis。新建 MySQL 数据库 `marvel-plus` 时，依次导入 [基础数据](script/sql/marvel_plus.sql) 和 [工作流](script/sql/marvel_workflow.sql)。已有数据库无需重复初始化。

启动前在服务端注入以下环境变量，开发和生产应分别配置。不要将真实值提交到仓库。

| 环境变量 | 用途 |
| --- | --- |
| `MARVEL_DB_URL`、`MARVEL_DB_USERNAME`、`MARVEL_DB_PASSWORD` | MySQL JDBC URL 和单体库账号 |
| `MARVEL_REDIS_PASSWORD` | Redis 密码 |
| `MARVEL_JWT_SECRET` | 独立随机会话签名密钥，轮换后重新登录 |
| `MARVEL_API_PRIVATE_KEY`、`MARVEL_API_PUBLIC_KEY` | 按环境生成的 RSA 密钥对，PKCS#8 私钥和 SPKI 公钥使用 Base64 DER。前端只配置同一公钥 |

新库不预置存储凭据。首次使用前在文件配置中添加并启用私有桶，编辑时留空保留原凭据。旧库升级前先备份，核对遗留表和示例数据。仅适用于已完成 Cloud 切换的 MySQL 清理脚本见 [第八阶段迁移](script/sql/update/mysql/6.1.0-phase8.sql)。该脚本会永久删除旧表，不能用于新库。

按 [开发配置](marvel-admin/src/main/resources/application-dev.yml) 设置数据源和 Redis 连接，凭据通过环境变量注入。开发和生产配置中的 Redisson 键前缀为 `marvel-plus`。从旧包名切换后请重新登录。

在项目根目录使用 PowerShell 构建和启动。

```powershell
.\mvnw.cmd -Pdev -DskipTests=false clean verify
java -jar marvel-admin/target/marvel-admin.jar --spring.profiles.active=dev
```

IDE 启动类为 [com.marvel.MarvelApplication](marvel-admin/src/main/java/com/marvel/MarvelApplication.java)。单体监听 8080，前端开发站点使用 9527，`VITE_SERVICE_BASE_URL` 指向 `http://127.0.0.1:8080`。切换时停止旧网关，保留原数据库和文件桶，迁移完成后重新登录。

部署包为 `marvel-admin.jar`，可将 [Windows 脚本](script/bin/marvel.bat) 或 [Linux 脚本](script/bin/marvel.sh) 与 JAR 放在同一目录执行。日志目录为 `./logs/marvel-plus`。

## 资源模块

`marvel-resource` 随 `marvel-admin` 启动，使用同一个数据源。文件、配置、消息盒子和 SSE 继续使用 `/resource/oss`、`/resource/oss/config`、`/resource/message/box` 和 `/resource/message`。

系统通知和工作流通过 `marvel-api` 中的 `com.marvel.resource.api` 接口调用本地 Bean。`MessageService` 负责站内消息，`OssService` 提供文件查询，`MailService` 和 `SmsService` 负责业务通知投递。工作流选择接收人和渠道，资源模块处理具体发送。

- [资源公共配置](marvel-modules/marvel-resource/src/main/resources/resource.yml) 管理 SSE 以及业务短信开关。
- [开发配置](marvel-modules/marvel-resource/src/main/resources/resource-dev.yml) 和 [生产配置](marvel-modules/marvel-resource/src/main/resources/resource-prod.yml) 管理邮件和 SMS4J 供应商参数，由对应的应用配置导入。
- 邮件和短信默认关闭。邮件启用 `mail.enabled` 前配置 SMTP。短信启用 `resource.sms.enabled` 前，将 `config-id` 指向 `sms.blends` 下的供应商，并填写审核通过的 `template-id` 和对应的正文变量名 `message-param`。密钥通过环境变量注入。
- OSS 通过后台文件配置管理。新环境需配置自己的存储端点、桶和限桶凭据。请勿将真实凭据写入初始化脚本。

## 部署示例

本地开发可单独运行 Java 和前端。Linux 主机部署示例位于 `script/docker/docker-compose.yml`，使用 host 网络和单个 8080 实例。先构建镜像，准备对应挂载目录、数据库和应用账号，注入上表变量以及 `MYSQL_ROOT_PASSWORD`、`MINIO_ROOT_USER`、`MINIO_ROOT_PASSWORD`。将示例 Nginx 和 Redis 配置复制到挂载路径。Nginx 将 `/api/` 转发给单体并关闭 SSE 缓冲。对外开放前应配置 HTTPS，并限制数据库、缓存、管理端口与文档的网络访问。
