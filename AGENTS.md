# AI 开发约束
先阅读 PRD.md、CONTEXT.md、ARCHITECTURE.md、UI_DESIGN.md、DEVELOPMENT_PLAN.md、TEST_PLAN.md。
以用户确认的Q1-Q73为冻结设计基线；用户明确启动开发后才实施功能。
项目 D:\Projects\AccessibilityKeeper；使用已有 D 盘编译环境，不迁移工具链。
原生 Java、API26起、离线优先、体积尽量1MB以内。任何权限与守护行为均基于用户明确选择；不得自动授权新服务、隐藏权限失效、绕过系统强制停止或禁用安全控制。
改动按阶段编译和测试；不得提交密钥、构建缓存、日志、设备标识或本地配置。未经许可不推送修改、不公开发布APK，保留原作者署名及upstream。
不得擅自卸载旧版或修改用户设备的关键服务。不要覆盖用户已有文件或未提交改动。

正式名称为无障碍守护 / Accessibility Keeper，applicationId 为 io.github.ouisedrg.accessibilitykeeper。暂限本地开发，取得原作者许可前不推送或公开发布。所有测试结果如实记录，未执行的长期测试不得宣称通过。
