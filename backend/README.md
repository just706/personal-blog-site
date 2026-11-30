# 文章后端（开发中）

使用 Java 17、Maven、PostgreSQL。数据库通过 Flyway 自动初始化；不要将真实密码提交到版本库。

1. 创建 PostgreSQL 数据库和账号，例如数据库及账号均为 `just706`，并授予数据库创建表权限。
2. 在 PowerShell 配置连接与本地作者身份：

```powershell
$env:BLOG_DB_URL = 'jdbc:postgresql://127.0.0.1:5432/just706'
$env:BLOG_DB_USER = 'just706'
$env:BLOG_DB_PASSWORD = '替换为数据库密码'
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:BLOG_LOCAL_AUTH_ENABLED = 'true'
$env:BLOG_LOCAL_PASSWORD = '替换为至少6位的本地密码'
mvn spring-boot:run
```

本地身份必须显式启用，且只能在 `local` 配置下运行；`prod` 配置同时启用时应用会拒绝启动。短密码仅适合本机开发，不适合公网使用。后台默认监听 127.0.0.1:8080，Nuxt 通过同源代理访问。关闭本地身份时，未配置 GitHub OAuth 的管理接口不允许访问。

GitHub OAuth 通过 Spring Security 标准配置提供客户端 ID 和密钥，并设置 `BLOG_GITHUB_USER_ID` 为允许访问的 GitHub 数字用户 ID。正式环境还需配置 HTTPS、Secure Cookie、反向代理与 OAuth 回调，并完成端到端验证；目前不应公网部署。

```powershell
mvn test
```

测试包含内存数据库的发布流程；真实 PostgreSQL 的持久化和前端联调需单独验证。项目与正文图片已支持草稿和发布；归档、图片删除和媒体库、备份恢复及正式 OAuth 部署仍未完成。

## 本地图片存储

正文图片默认存放在后端工作目录下 `data/media`，可用 `BLOG_MEDIA_DIRECTORY` 指定其他目录。上传限制为 5 MB，支持 PNG、JPEG 和 GIF。公开访问取决于已发布文章或项目的引用；撤回所有引用后图片不再公开。备份和恢复时必须同时处理数据库与整个媒体目录。该版本没有图片删除或孤立文件清理功能。

本地 Docker PostgreSQL 的离线备份与恢复步骤见 [BACKUP.md](BACKUP.md)。备份包含草稿和图片，请妥善保存。

## 归档和媒体库

归档文章或项目会撤回公开版本并保留草稿，恢复后需重新发布。媒体库移除会检查所有已保存的草稿和公开引用；未保存的编辑内容无法被服务器检查，请先保存。移除是可恢复的软删除：原始文件及数据库记录仍保留，可以从回收站恢复，当前没有物理清理功能，备份仍包含这些文件。

媒体库提供回收站，可恢复已移除但文件仍完整的图片；恢复不会自动公开图片。物理清理仍未实现。
