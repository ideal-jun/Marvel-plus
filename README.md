# Marvel-Plus

Marvel-Plus 是基于 [RuoYi-Vue-Plus v6.1.0](https://gitee.com/dromara/RuoYi-Vue-Plus/tree/v6.1.0) 改造的模块化单体后台，配套前端为 `marvel-admin-vuetify`。上游介绍保存在[原版说明](docs/upstream.md)，版权和授权条款见 [LICENSE](LICENSE)。

## 模块

| Maven 模块 | 职责 |
| --- | --- |
| `marvel-admin` | 唯一启动入口、模块装配与应用配置 |
| `marvel-auth` | 密码登录、验证码、账户解锁、在线设备与会话清理 |
| `marvel-api` | 模块间共享接口及数据对象 |
| `marvel-common` | 公共技术组件与依赖管理 |
| `marvel-modules/marvel-system` | 系统管理、通知公告 |
| `marvel-modules/marvel-resource` | OSS、消息中心、邮件和短信投递 |
| `marvel-modules/marvel-workflow` | 工作流 |

## Service 调用约定

普通业务在 `service` 下声明 `XxxService` 接口，在 `service/impl` 下用 `@Service` 标注 `XxxServiceImpl`。Controller 和模块内协作类使用构造器注入 Service 接口。事务、缓存及条件装配注解放在实现类上。框架扩展按框架约定实现。

Controller 负责 HTTP 参数绑定、权限注解、表单校验和响应包装。Service 实现负责数据权限、唯一性、关联检查和业务事件。用户新增和 Excel 导入使用相同的保存规则，普通编辑保留已有密码。用户角色集合变化后，系统在事务提交后清理相关会话。

单删和批量级联删除菜单都检查角色关联。删除菜单树时需包含全部子节点，并先解除角色授权。未满足条件时沿用业务警告码 `601`。

`marvel-api` 是 Maven 聚合工程，调用方按需依赖对应的契约 JAR。共享数据放在各自的 `api.dto` 包，跨模块事件放在 `api.event`。契约模块不引用业务实现。

| 契约 | 提供能力 |
| --- | --- |
| `marvel-api-auth` | `SessionApi` 解锁账号、在线会话 DTO、会话关闭事件，由 `marvel-auth` 提供会话服务 |
| `marvel-api-system` | 认证账户与权限、用户、部门、岗位、角色、任务候选人及会话清理事件 |
| `marvel-api-resource` | 消息、邮件、短信 |

跨模块调用时，提供方的 Service 接口继承 `XxxApi`，实现类只实现 Service 接口。例如 `SysUserService extends UserApi`，`SysUserServiceImpl implements SysUserService`。用户管理注入 `SysUserService`，工作流注入 `UserApi`，两者使用同一个 Spring Bean。无外部调用需求的业务只需本地 Service 接口与实现。工作流的发起、办理和实例查询使用模块内的 FlwTaskService 和 FlwInstanceService。启动返回对象和流程事件归属 marvel-workflow，HTTP 路径和响应字段保持不变。

升级旧环境时，在线会话缓存中的 `UserOnlineDTO` 从 `com.marvel.system.api.domain` 移到 `com.marvel.auth.api.dto`。停服后检查当前应用 Redis 前缀下的 `online_tokens:*`，仅将 JSON 数组首项中的旧类型名替换成新类型名，保留其余内容和原过期时间。回退时反向迁移。新装环境无需处理。

## 事务与通知

- 业务写入由 Service 实现类声明本地事务。公告、审批及其站内信在调用线程中写入，消息保存失败会回滚业务。流程抄送和业务事件仍在事务内同步处理。
- SSE 在提交后投递。工作流邮件、短信按收件人入队，删除文件时在删除元数据的同一事务中写入对象清理任务。任务执行与恢复见[第十阶段运维说明](docs/operations.md)。
- OSS 配置的写入使用同一把 Lock4j 锁。新增配置默认为非默认，编辑保留原状态。使用 `PUT /resource/oss/config/changeStatus` 传入 `ossConfigId` 和 `status=Y` 切换默认项。服务端从数据库读取配置键，提交成功后更新 Redis 和客户端缓存。删除旧配置前需切换默认项，并处理关联文件和未完成的删除任务。文件查询直接调用资源模块内的 `SysOssService`。
- Spring Cache 沿用事务感知的缓存管理器。保留 Redis 键、有效期、序列化类型，以及缓存查询通过代理调用的方式。升级本批无需清空 Redis。

## 公共模块与单体运行

- `marvel-common` 不依赖 `marvel-api`。Sa-Token 会话模型位于 `com.marvel.common.security.model`。当前用户的角色和权限优先从会话读取，查询其他用户时使用本地权限服务。升级后请重新登录。
- 数据权限和字典由系统模块查询并缓存。字段翻译的批量处理框架由 `marvel-common-translation` 提供，用户、部门和字典翻译在系统模块实现，文件地址翻译在资源模块实现。
- `marvel-auth` 随主应用启动，沿用 `/auth` 和 `/monitor/online` 路径。[认证配置](marvel-modules/marvel-auth/src/main/resources/auth.yml) 管理验证码和密码重试策略。认证通过 `AccountApi` 查询账户、加载权限并更新登录记录。密码摘要仅供本地认证，不能直接用作远程接口响应。
- 系统模块发布角色或用户权限变更事件，认证模块在事务内登记清理记录，提交后按登录标识清理旧会话并定时复查。系统模块通过 `SessionApi` 解锁账户。
- 登录日志与操作日志由系统模块异步监听 Spring 事件并写入数据库。跨模块数据库写入使用 Spring 本地事务。
- SSE 由 `marvel-resource` 在当前进程内投递，适用于单实例部署。仅推送来源类型和消息 ID，客户端通过消息接口获取详情。会话退出、被踢或被替换时关闭对应连接。定向发布传入空收件人列表时跳过，广播使用 `publishAll`。关闭 `message.enabled` 后仍保存符合消息盒子条件的消息。

## 架构和业务回归测试

在后端仓库根目录运行 `.\mvnw.cmd -Pdev -DskipTests=false clean verify`。Linux 和 macOS 使用 `./mvnw`。ArchUnit 和 H2 只用于测试。

- [架构测试](marvel-admin/src/test/java/com/marvel/architecture) 检查公共模块、跨模块依赖、循环依赖、Controller 分层、构造器注入和 API 实现。新增业务模块时在 `ProductionClasses.MODULES` 中登记。
- 菜单权限检查对比 Controller 权限标识集合与四种数据库初始化脚本中的 `sys_menu.perms`。未按菜单鉴权的接口在 `ControllerConventionTest` 中逐项列出。检查不代替用户级授权测试。
- [集成测试](marvel-admin/src/test/java/com/marvel/integration) 通过 Spring 和 MyBatis-Plus 在内存 H2 中验证写入、缓存和事务回滚。登录计数与验证码使用模拟的 Redisson 客户端。测试不读写开发库和实际 Redis。

## 版本升级

从第九阶段升级时，先停后端并备份，按[第十阶段运维说明](docs/operations.md)执行三份数据库迁移。首次安装使用最新初始化脚本，无需重复迁移。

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

`init.ps1` 仅首次执行，在当前目录生成独立的 `.env`。`start.ps1` 通过 Docker 启动 MySQL 13306、Redis 16379 和 MinIO 9000/9001，本地运行 Java 8080 和 Vite 9527。修改 Java 后使用 `./restart.ps1 -Build`。脚本将公钥传给 Vite，无需另外复制私钥。开发环境使用独立卷，首次创建自动导入 MySQL 基础与工作流数据。启动前确保端口空闲，已有环境继续使用原来的连接配置和数据卷。MinIO 需在控制台创建私有桶并在系统文件存储配置中添加，管理员用户名为 `marveladmin`。`backup.ps1` 默认备份 MySQL，传入 `-Bucket` 可同时备份指定 MinIO 桶的当前文件。日志在 `.runtime`，备份在 `backups`。

### 从第八阶段前两批升级

停止原服务、备份数据库，在 MySQL 执行 [第三批升级脚本](script/sql/archive/mysql/6.1.0-phase8-batch3.sql)，清理本应用原客户端、参数、字典缓存和旧会话，前后端同步更新。登录只提交用户名、密码、验证码和验证码标识，移除客户端管理和自助注册。默认会话有效期 7 天，空闲超时 30 分钟。保留动态数据源与四种数据库的初始化脚本。其他数据库已有实例需按各自方言迁移。

### 手动启动


使用 JDK 21 或更高版本，准备 MySQL 和 Redis。新建 MySQL 数据库 `marvel-plus` 时，依次导入 [基础数据](script/sql/marvel_plus.sql) 和 [工作流](script/sql/marvel_workflow.sql)。已有数据库无需重复初始化。

启动前在服务端注入以下环境变量，开发和生产应分别配置。不要将真实值提交到仓库。

| 环境变量 | 用途 |
| --- | --- |
| `MARVEL_DB_URL`、`MARVEL_DB_USERNAME`、`MARVEL_DB_PASSWORD` | MySQL JDBC URL 和单体库账号 |
| `MARVEL_REDIS_PASSWORD` | Redis 密码 |
| `MARVEL_JWT_SECRET` | 独立随机会话签名密钥，轮换后重新登录 |
| `MARVEL_API_PRIVATE_KEY`、`MARVEL_API_PUBLIC_KEY` | 按环境生成的 RSA 密钥对，PKCS#8 私钥和 SPKI 公钥使用 Base64 DER。前端只配置同一公钥 |

新库不预置存储凭据。首次使用前在文件配置中添加并启用私有桶，编辑时留空保留原凭据。旧库升级前先备份，核对遗留表和示例数据。仅适用于已完成 Cloud 切换的 MySQL 清理脚本见 [第八阶段迁移](script/sql/archive/mysql/6.1.0-phase8.sql)。该脚本会永久删除旧表，不能用于新库。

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

系统通知和工作流通过 `marvel-api` 中的 `com.marvel.resource.api` 接口调用本地 Bean。`MessageApi` 负责站内消息，`MailApi` 和 `SmsApi` 负责业务通知投递。工作流选择接收人和渠道，资源模块处理具体发送。

- [资源公共配置](marvel-modules/marvel-resource/src/main/resources/resource.yml) 管理 SSE 以及业务短信开关。
- [开发配置](marvel-modules/marvel-resource/src/main/resources/resource-dev.yml) 和 [生产配置](marvel-modules/marvel-resource/src/main/resources/resource-prod.yml) 管理邮件和 SMS4J 供应商参数，由对应的应用配置导入。
- 邮件和短信默认关闭。邮件启用 `mail.enabled` 前配置 SMTP。短信启用 `resource.sms.enabled` 前，将 `config-id` 指向 `sms.blends` 下的供应商，并填写审核通过的 `template-id` 和对应的正文变量名 `message-param`。密钥通过环境变量注入。
- OSS 通过后台文件配置管理。新环境需配置自己的存储端点、桶和限桶凭据。请勿将真实凭据写入初始化脚本。

## 部署示例

本地开发可单独运行 Java 和前端。Linux 主机部署示例位于 `script/docker/docker-compose.yml`，使用 host 网络和单个 8080 实例。先构建镜像，准备对应挂载目录、数据库和应用账号，注入上表变量以及 `MYSQL_ROOT_PASSWORD`、`MINIO_ROOT_USER`、`MINIO_ROOT_PASSWORD`。将示例 Nginx 和 Redis 配置复制到挂载路径。Nginx 将 `/api/` 转发给单体并关闭 SSE 缓冲。对外开放前应配置 HTTPS，并限制数据库、缓存、管理端口与文档的网络访问。
