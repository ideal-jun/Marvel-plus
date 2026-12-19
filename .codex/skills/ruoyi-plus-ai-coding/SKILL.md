---
name: ruoyi-plus-ai-coding
description: 用于 Marvel-Plus 模块化单体的 CRUD、数据权限、查询、缓存、事件、导入导出及配套 Vuetify 页面联调。
---

# Marvel-Plus 开发约定

本项目源自 RuoYi-Vue-Plus。先读目标模块最近似的现有实现和调用方。

- 后端开发先读 [后端约定](references/backend.md)，核对 Maven 依赖、权限注解、事务边界和缓存更新。
- 配套前端先读 [前端约定](references/frontend.md) 及前端仓库 AGENTS.md。
- 需要实例时参考 [使用案例](references/examples.md)。
- 新增工具方法前，在业务模块、marvel-common 和实际依赖中按语义检索，确认边界行为后复用。避免仅包一层同义方法。
- 业务包使用 com.marvel。marvel-admin 是唯一启动入口，系统、资源和工作流分别维护本模块的领域对象、查询和翻译实现。
- 模块内注入 XxxService 接口，业务实现放在 service/impl/XxxServiceImpl。跨模块注入 marvel-api 下对应契约模块的 XxxApi，由提供方 Service 接口继承。保留框架要求的扩展接口。公共模块不依赖业务 API。
- 数据库变更同步检查初始化脚本和现有库的升级路径。删除数据前备份，核对菜单授权、缓存、历史业务引用和文件。
- marvel-auth 负责登录、验证码和在线会话，通过 AccountApi 读取账户与权限。登录通过 Sa-Token，消息由当前实例的 SSE 连接投递。敏感凭据通过外部配置注入，禁止在响应、导出、日志和示例中泄露。
- 按变更范围核对测试，完整后端验证使用 Maven Wrapper 的 -Pdev -DskipTests=false clean verify。涉及前端时按前端仓库约定验证。说明未覆盖场景。
