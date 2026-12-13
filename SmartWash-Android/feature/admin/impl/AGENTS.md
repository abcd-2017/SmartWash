# AGENTS.md — :feature:admin:impl

## 1. 模块身份

- **Gradle 坐标**: `:feature:admin:impl`
- **包名**: `com.smartwash.feature.admin`（与模块路径解耦，同 coupon/points 先例）
- **职责**: `admin` 域实现——移动端管理小工具（当前：验证码查询）仓库 + 页面 + 深链/图贡献。

## 2. 包结构

```
com.smartwash.feature.admin/
├── di/
│   ├── AdminModule.kt            # Hilt 网络供给（AdminServiceApi）
│   ├── AdminDeepLinkModule.kt    # 深链 host "admin" → AdminRoute.Home
│   └── AdminGraphModule.kt       # NavGraphContributor（Home + CaptchaQuery）
├── repository/AdminRepository.kt
└── ui/
    ├── adminGraph.kt
    └── admin/
        ├── AdminPage.kt + AdminViewModel.kt          # 工具入口列表
        └── CaptchaQueryPage.kt + CaptchaQueryViewModel.kt  # 验证码查询（高敏）
```

## 3. 依赖关系

- **此模块依赖**: `:feature:admin:api` + `:common:utils` / `:common:network` / `:common:ui`
- **谁依赖此模块**: `:app`（`fullImplementation`，full 专属；lite 不编译）

## 4. 内部约定

- 路由常量 `AdminRoute` 为单一事实来源；需登录接口加 `@RequireAuthorization`。
- 异步状态统一 `RequestState` + `StateFlow`；用户可见文案一律 `strings.xml`。
- 遵循 `.claude/ui-design-spec.md` 令牌/间距/圆角/动效（含 reduced motion 分支）。
- **full 专属**：改动勿放进 `src/main` 以外的共享域；lite 不应出现任何管理入口。

## 5. 已知坑

- 高敏流程：查看验证码必须先 `stepUp`（密码二次验证，令牌 5 分钟），请求带 `X-Step-Up-Token`；查询失败即清空令牌回验证卡（安全优先）。
- 403 语义：`ResponseInterceptor` 已把 HTTP/业务码 403 转译为「无权限/需重新验证」，**不清会话**（区别于 401）。
- `CaptchaQueryPage` 常驻 `FLAG_SECURE` 禁截屏；验证码默认掩码，点击揭示。
- 页面 R 分两个：`com.smartwash.feature.admin.R`（本域文案）与 `com.smartwash.common.network.R`（通用错误文案），后者已用 `AdminR` 别名区分。
