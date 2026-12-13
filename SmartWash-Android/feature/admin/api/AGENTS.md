# AGENTS.md — :feature:admin:api

## 1. 模块身份

- **Gradle 坐标**: `:feature:admin:api`
- **包名**: `com.smartwash.feature.admin.api`
- **职责**: `admin` 域对外契约——`AdminRoute` 路由常量 + `AdminServiceApi` 网络接口 + Gson 载荷模型。

## 2. 包结构

```
com.smartwash.feature.admin.api/
├── AdminRoute.kt                 # AdminHome / AdminCaptchaQuery
├── AdminServiceApi.kt            # meta / step-up / captcha（含权限 code 常量）
└── model/
    ├── MobileAdminMetaVo.kt      # meta 下发（tools）
    ├── MobileAdminToolVo.kt      # 工具项（code/description/stepUpRequired）
    ├── CaptchaVo.kt              # 验证码查询结果（含 CaptchaInfoVo）
    └── StepUpRequest.kt          # step-up 请求体（仅 password）
```

## 3. 依赖关系

- **此模块依赖**: `:common:utils` + `:common:network`（铁律：api 不依赖任何 feature）
- **谁依赖此模块**: `:feature:admin:impl`（域内实现）、`:feature:user:impl`（我的页入口 `AdminRoute`，fullImplementation）

## 4. 内部约定

- 零 Hilt 运行时、零 Compose；仅契约与模型。
- 需登录接口加 `@RequireAuthorization`；返回统一 `ApiResult<T>`。
- 模型字段全可空 + `safeXxx` 兜底（Gson 容错约定）。
- 路径在 `/web/auth/admin` 前缀：ROLE_USER + 细分权限（PERM_XXX），与普通后台 `/admin`（ROLE_ADMIN）分离。

## 5. 已知坑

- `AdminServiceApi` 的 KDoc 不要写 `/web/auth/admin/**` 这类 glob——Kotlin 块注释**嵌套**，`/**` 会被当作嵌套注释起始，导致「Unclosed comment」编译错误。
- 权限 code 与后端 `MobileAdminPerm` 枚举一一对应，新增工具须两端同步。
