<p align="center"><strong>PhoneTodo</strong> 是一个基于 Kotlin 与 Jetpack Compose 编写的轻量级本地 Android 待办应用。</p>

<p align="center">
  <img src="todolist示意图.png" alt="PhoneTodo preview" width="320" />
</p>

---

## 构建与运行

使用 Android Studio 打开本仓库根目录，或通过 Gradle 构建调试包：

```bash
./gradlew assembleDebug
```

## 结构

- `app/src/main/java/.../MainActivity.kt`：Compose 主界面与交互逻辑
- `app/src/main/java/.../TodoViewModel.kt`：任务状态管理
- `app/src/main/java/.../TodoLocalStore.kt`：本地持久化存储
