# 使用案例

## 案例 1：新增标准单表 CRUD

### 用户提问示例

```text
使用 $marvel-plus-ai-coding 在 system 模块新增一个 地区管理的标准 CRUD。
请参考 现有 system 模块写法，补齐 entity、bo、vo、mapper、service、serviceImpl、controller。
```

### 期望执行方式

- 先读 SysConfigController、SysConfigService、SysConfigServiceImpl 和 SysConfigMapper。
- 再读 `system` 模块里最接近的现有管理模块。
- 先生成骨架，再补权限、日志、校验、导出等细节。

## 案例 2：修改已有复杂模块

### 用户提问示例

```text
使用 $marvel-plus-ai-coding 修改 workflow/category 的查询和导出逻辑，保持现有模块风格，不要简化成模板式单表 CRUD。
```

### 期望执行方式

- 先读当前 workflow 模块同类代码。
- 判断这是“复杂模块增强”，不是“从零生成”。
- 增量修改原逻辑，不要重写整个 service/controller。

## 案例 3：补唯一性校验与删除前校验

### 用户提问示例

```text
使用 $marvel-plus-ai-coding 为 system/post 模块补充新增和修改时的唯一性校验，并补充删除前校验。
```

### 期望执行方式

- 优先修改 `validEntityBeforeSave(...)`。
- 根据模块现有风格补 `ServiceException` 或显式失败返回。
- 删除逻辑只补必要校验，不重构整套 CRUD。

## 案例 4：补数据权限与联表查询

### 用户提问示例

```text
使用 $marvel-plus-ai-coding 为 system 模块某个列表查询增加部门数据权限和联表字段返回，参考现有 user mapper 的 MPJ 与 DataPermission 写法。
```

### 期望执行方式

- 先看 `SysUserMapper` 和相关 service。
- 判断需要 `BaseMapperPlus` 重写还是 MPJ 联表。
- 保持权限注解和联表风格一致。

## 案例 5 同步修改前端

修改文件配置时，同时检查 SysOssConfigController 和前端 src/views/system/modules。确认新增必填、编辑留空保留原值、列表与导出不包含密钥。核对菜单权限和非管理员可见性。
