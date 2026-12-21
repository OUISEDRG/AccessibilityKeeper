# 技术架构草案（待最终确认）
原生 Java，minSdk 26，当前 compile/targetSdk 36，JDK17、Gradle8.13、AGP8.13.2。独立 applicationId：io.github.ouisedrg.accessibilitykeeper。
## 模块
- 服务发现：PackageManager、AccessibilityManager、已启用组件列表，缓存并按事件失效；手动组件校验。
- 授权：ADB 与用户明确授予的 Shizuku 权限，检测能力，不自动提升权限；权限失效停止写入。
- 状态：区分系统启用、可观测运行状态、守护意图及暂停原因。启用不代表健康；证据不足为未知。
- 调度：前台服务、设置变化观察、应用包变化、亮灭屏变化；均衡60/180秒；JobScheduler仅作为15分钟以上的尽力兜底，不保证启动前台服务。强制停止、系统全局禁用、用户撤权必须尊重。
- 修复：串行队列，去重，重读配置并保留非目标组件；暂停/撤权/移除时取消待执行修复；最多3次，成功须重新验证，失败通知。
- 数据：SharedPreferences或等效轻量存储、SQLite日志、版本化JSON导入导出、原子迁移与恢复。禁止自动云备份，文件通过系统文件选择器。
- 展示：四页面、详情、向导、权限中心、通知与磁贴。
- 更新：仅手动联网检查，用户确认系统安装；签名及包名校验。
## 现有实现差距
已有ContentObserver、15秒固定周期、START_STICKY、单次健康重启限制；仍缺持久化重试状态、暂停状态机、可靠健康判断、后台兜底及新UI。现有Manifest allowBackup=true与本地隐私原则冲突。现有服务发现带指定包名兜底，通用发现能力尚须真机验证。
## 参考
https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work
https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
https://developer.android.com/reference/android/view/accessibility/AccessibilityManager
https://shizuku.rikka.app/zh-hans/guide/setup/

## 最终参数（Q66-Q73）
省电、均衡、高可靠的亮屏/锁屏兜底周期分别为120/300、60/180、15/60秒。确认故障及权限条件后首次修复，后两次分别间隔30和120秒；全局关闭、撤权及暂停优先于队列。日志上限默认10MB，可选5/10/20/50MB。系统事件可能不反映用户意图；无法可靠区分主动关闭时须避免误修复并提供明确提示，不声称能识别所有意图。
