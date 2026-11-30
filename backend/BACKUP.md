# 本地备份与恢复

这套工具适用于 PostgreSQL 运行在 Docker 容器中的本地环境。备份包含完整数据库（文章、项目、草稿、公开快照及迁移记录）和数据库登记的图片文件；未登记的孤立图片不会打包。备份文件包含未发布内容，请按私人资料保管。校验和用于发现损坏，不证明备份来源可信。

## 备份

1. 停止 Spring Boot 后端和任何其他会写入数据库或图片目录的程序，保持 PostgreSQL 容器运行。工具检查本机 8080 端口，但不能检测其他机器、其他端口或直接连接数据库的写入者；必须人工确保写入已停止。
2. 在 `backend/` 下执行，替换数据库名、容器名、图片目录和备份路径。如果后端使用其他端口，将 `--backend-port` 改成该端口。

```powershell
python scripts/backup_restore.py backup --container just706-blog-test --user just706 --database just706 --media ./data/media --output ../backups/blog-2026-11-26.zip --backend-port 8080 --confirm-stopped
```

目标文件必须不存在；所有数据库登记图片必须存在且大小一致。完成后将备份复制到独立安全位置。命令不包含数据库密码，但数据库需允许容器内该用户连接。没有图片时，媒体目录可以不存在。

## 恢复到独立环境

1. 停止后端和所有写入者。在**目标 PostgreSQL 容器**中创建一个全新的空数据库，使用与源数据库兼容的 PostgreSQL 版本；不要使用现有博客数据库。媒体目标路径必须不存在。
2. 从 `backend/` 执行：

```powershell
python scripts/backup_restore.py restore --container 目标容器名 --user just706 --database 新空数据库名 --media ../restored-media --input ../backups/blog-2026-11-26.zip --backend-port 8080 --confirm-stopped
```

工具先检查备份路径和校验和，再检查目标数据库是否为空，并使用事务恢复数据库。完成后核对恢复的图片元数据和文件清单。恢复失败时保留目标目录供检查；请在确认无需要保留的数据后自行处理，再使用新的空数据库和新目录重试。

3. 在隔离环境启动后端，把 `BLOG_DB_URL` 指向恢复后的数据库，`BLOG_MEDIA_DIRECTORY` 指向恢复后的媒体目录。检查公开文章、项目、图片，以及作者工作台中的草稿。确认恢复结果后再决定如何切换实际环境；不要覆盖原数据。

## 本次验证

已在独立 PostgreSQL 17 容器中验证数据库和图片的备份、恢复以及草稿与公开快照保留；验证了目标非空、缺图和备份损坏时拒绝继续。测试未覆盖非 Docker 数据库、远程对象存储、多节点同时写入或正式环境切换。项目不提供自动备份调度，也未对备份加密。
