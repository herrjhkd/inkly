# 墨记 Inkly

一款纯本地的 Android Markdown 笔记 App，个人知识库向：文件夹、标签、双向链接、单篇加密、图片附件。

数据以标准 `.md` 文件保存在应用私有目录，frontmatter 记录元数据，可整体导出，方便迁移到 Obsidian 等工具。

## 功能

- **笔记**：Markdown 源码编辑与预览切换，支持标题、列表、表格、代码块、删除线、任务框
- **组织**：文件夹（抽屉新建 / 编辑页移动）、标签、收藏置顶
- **双链**：`[[标题]]` 引用，编辑页可查看反向链接
- **搜索**：标题与正文全文搜索
- **加密**：单篇笔记 AES-256-GCM 加密，主密码 PBKDF2 派生，不落盘
- **附件**：插入图片，复制到 `attachments/`，预览时直接显示
- **剪藏**：接收系统分享的文字，自动建笔记
- **导出**：一键复制全部笔记到外部目录

## 技术栈

| 层 | 选型 |
| --- | --- |
| 语言 | Kotlin 2.0 |
| UI | Jetpack Compose + Material 3 |
| 索引 | Room（文件为唯一真相源） |
| 渲染 | Markwon + commonmark |
| 加密 | AES-256-GCM / PBKDF2WithHmacSHA256 |
| 最低版本 | Android 8.0（API 26） |

## 项目结构

```
app/src/main/java/com/inkly/
├── InklyApp.kt              # Application，数据库/仓库/加密单例
├── MainActivity.kt          # 入口，处理分享剪藏
├── data/
│   ├── Frontmatter.kt       # YAML frontmatter 解析与生成
│   ├── NoteIndex.kt         # Room 索引实体
│   ├── NoteDao.kt           # 笔记与文件夹 DAO
│   ├── AppDatabase.kt
│   └── NoteRepository.kt    # 文件读写、索引同步、加密保存
├── ui/
│   ├── AppViewModel.kt      # 数据流与操作
│   ├── InklyNav.kt          # 底部 3 tab + 侧边抽屉
│   ├── components/          # Markdown 预览
│   └── screens/             # 笔记 / 搜索 / 设置 / 编辑
└── util/EncryptionManager.kt
```

## 构建

Android Studio 直接打开，或：

```bash
./gradlew :app:assembleDebug
```

需要 JDK 17、Android SDK 35。

### ARM64 Linux 构建（可选）

在 ARM64 Linux（如手机上的 Ubuntu proot）中构建时，Google 的 aapt2 只有 x86_64 版，需要 qemu 包装：

```bash
gradle :app:assembleDebug -Pandroid.aapt2FromMavenOverride=/path/to/aapt2
```

`aapt2` 包装脚本：

```sh
#!/bin/sh
exec qemu-x86_64-static -L /path/to/amd64-root /path/to/build-tools/35.0.0/aapt2 "$@"
```

## License

MIT
