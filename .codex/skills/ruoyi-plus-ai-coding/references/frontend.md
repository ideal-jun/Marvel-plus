# 配套前端

目标仓库为 marvel-admin-vuetify，使用 Vue 3、Vuetify、Vite、TypeScript 和 Axios。先读其 AGENTS.md、docs/pro-table.md 和 docs/styling-layers.md。

- 列表参考 src/views/system/modules/management.vue，分栏参考 src/views/system/user/index.vue。复用 ListPageLayout、ProTable、ProSearchPanel、EditorDialog。
- 使用菜单的 component 和权限标识。页面类型通过 pnpm gen:types 生成，保留字符串 ID。不要在前端预置私钥。
- 开发站点 9527 代理 /proxy-default 到单体 8080，部署前缀 /api/。工作流设计器和 SSE 使用同源代理。
- 修改存量页时按相同窗口尺寸检查变更前后效果。执行 pnpm typecheck、pnpm exec tsx --test tests/*.test.ts 和静态检查。涉及共享组件还要执行 pnpm build。
