# Jolt + raylib 游戏开发练习场

用 **Jolt**（跑在 Chez Scheme 上的原生 Clojure）通过 `jolt.ffi` 直接调用
**raylib 6.0** 的 C ABI：没有 JVM、没有 JNI、没有 C shim。目标是边写边学会两件事：

1. raylib 的游戏循环、绘图、输入、相机、纹理、声音；
2. Jolt 侧 FFI 的形状：`defcfn`、类型映射、结构体如何过边界、内存由谁释放。

## 运行条件

- `jolt`（已安装在 `~/.local/bin/jolt`）
- `native/libraylib.so`（`jolt run` / REPL 用）和 `native/libraylib.a`（发布构建用），都由脚本一次生成
- X11 / Wayland 桌面（本机实测 Xwayland + OpenGL 4.6 可用）；发布出的二进制仍需要系统的 X11 / OpenGL / ALSA 库

## 运行第一课

在**项目根目录**执行（relative native path 是相对 `deps.edn` 所在目录解析的）：

```bash
cd /home/kevin/sandbox/jolt-raylib
jolt -m l01-window
```

会弹出一个 800×450 的窗口，画矩形、圆和文字；按 ESC 或点关闭按钮退出。

## 目录结构

```
jolt-raylib/
├── deps.edn               # :paths + :jolt/native（动态库 + 静态归档）
├── src/raylib/ffi.clj     # 手写的精简 FFI 绑定层（随课程扩充）
├── lessons/               # 每课一个命名空间，jolt -m lNN-xxx 运行
├── native/libraylib.so    # jolt run / nREPL 动态加载
├── native/libraylib.a     # jolt build 静态链进可执行文件
├── dist/jolt-raylib       # 发布产物（构建生成）
├── vendor/raylib-6.0/     # 上游源码（重建用，可删）
├── scripts/build-raylib.sh
├── scripts/cc-raylib      # 给 jolt build 补 raylib 的系统依赖
└── scripts/build-game.sh  # 一条命令出可执行文件
```

重建 raylib（同时产出 `.so` 和 `.a`）：

```bash
bash scripts/build-raylib.sh
```

## 课程表（按顺序解锁）

| 课 | 内容 | 学到的 Jolt/FFI 点 |
| --- | --- | --- |
| L01 ✅ | 窗口、帧循环、背景色、矩形/圆/文字 | `defcfn`、`:string`/`:int`/`:float`/`:uint`、`bool` 返回值、Color 打包成 uint |
| L02 ✅ | 键盘输入 + `get-frame-time` 做匀速移动 | `is-key-down` 状态 vs `is-key-pressed` 边沿、`:float` 返回值、帧率无关运动、REPL 启停 |
| L03 | 文本渲染细节、碰撞检测、计分 | 纯 Clojure 状态（`atom`/map）、把 C 调用包成 Clojure 函数 |
| L04 | `Camera2D`：滚动世界 | `ffi/layout`、`[:by-value ...]` 传结构体 |
| L05 | 纹理/精灵图 | raylib 的大结构体返回走 rlgl 标量接口；`ffi/alloc`/arena |
| L06 | 声音、简单小游戏收尾 | 回调、资源释放；`jolt build` 打包已在下面提前跑通 |

每完成一课，就在 `lessons/` 加一个文件，并在这个表里打勾。

## 关键 FFI 约定

- `deps.edn` 的 `:jolt/native` 让 `jolt run` / REPL 在代码运行前 `dlopen` `native/libraylib.so`；`defcfn` 会在这个库里找符号。`jolt build` 则改走同一条 spec 里的 `:static` 归档，把 raylib 链进二进制。
- `Color` 在 raylib 里是 4 个 `uint8`。x86-64/aarch64 ABI 下它和 `uint32` 一样走一个寄存器，所以 `rgba` 把颜色打包成整数，绑定签名写 `:uint`。这是 raylib-jlt 也在用的技巧。
- 函数签名尽量和 `raylib.h` 一一对应；更顺手的 keyword 参数包装放在上层，不混进 `defcfn`。
- `:float` 是严格的：C 里声明 `float` 的参数必须传 Jolt 的 `Float`，整数字面量会报 `invalid foreign-procedure argument`。写 `(float 60)` 而不是 `60`。`:double` 则可以传普通小数。

## Emacs 工作流（推荐）

你机器上的 Emacs 31 已经有 `clojure-ts-mode`、CIDER、paredit、corfu、vertico，外部工具 `clj-kondo` / `clojure-lsp` 也都在。建议这样接：

1. **先起 Jolt 的 nREPL**（在项目根目录）：
   ```bash
   jolt nrepl-server          # 默认 7888，并写 .nrepl-port
   ```
   不要用 `cider-jack-in`——它会启动 JVM Clojure，然后报找不到 `jolt/ffi`。
2. Emacs 里 `M-x cider-connect` → `localhost:7888`（或 `cider-connect-clj`，让它自动读 `.nrepl-port`）。
3. `C-c C-k` 加载当前文件，`C-c C-c` 求值当前顶层 form；重新求值的函数下次调用即生效，不用重启进程。
4. 静态检查交给 clj-kondo，本项目配置在 `.clj-kondo/config.edn`（已把 `jolt.ffi/defcfn` 当作 `def`，并排除了 `jolt.*` 命名空间误报）：`clj-kondo --lint src lessons`。
5. 需要跳转定义/重命名/格式化时，可在 Clojure buffer 里 `M-x eglot`（用系统 `clojure-lsp`）；REPL 求值仍走 CIDER。

从 L02 开始，游戏循环已经放进可启停函数（别在文件顶层开窗口）：

```bash
cd /home/kevin/sandbox/jolt-raylib
jolt -m l02-input        # 普通运行：方向键移动，R 单次重置
```

在 CIDER 里连上 `jolt nrepl-server` 后：

```clojure
(require 'l02-input)
(l02-input/start!)       ; 立即返回 future；后台线程开窗口，重复调用不会开第二个
(l02-input/stop!)        ; 关窗口并 join 线程；可重复调用
```

`start!` 不再阻塞 nREPL 请求线程；不要在 REPL 里 deref 它返回的 future，要停窗口就用 `stop!`。

**不要在 REPL 里 eval `(-main)`**：它会阻塞 nREPL 请求线程，且结尾的 `shutdown-agents` 会关掉服务器线程，只能杀进程收场。REPL 里永远用 `start!` / `stop!`。

注意 Jolt 的 `future` 用真实 OS 线程（FFI 会 pin 住 fiber 的 carrier，所以不要用 fiber 跑游戏循环）。独立运行时 `-main` 结尾调用 `(shutdown-agents)` 才能让进程退出；**REPL 里不要调用它**，会把 nREPL 的线程也关掉。

## 发布可执行文件

一条命令即可（脚本会先确保 `.so` / `.a` 都在）：

```bash
cd /home/kevin/sandbox/jolt-raylib
bash scripts/build-game.sh
# -> dist/jolt-raylib   (18 MB, ELF)
./dist/jolt-raylib       # 和 jolt -m l02-input 行为一致，ESC 退出
```

原理：`jolt build` 把 Chez/Jolt 运行时 + 课程代码 AOT 编译成原生二进制，并按
`deps.edn` 的 `:static {:archive "native/libraylib.a"}` 把 raylib 整个链进去。
目标机器**不需要** `jolt`、源码、`nrepl`，也不需要 `native/libraylib.so`；
实测把 `dist/jolt-raylib` 单独拷到 `/tmp` 仍能开窗运行。

但 raylib 依赖的 `libX11` / `libGLX` / `libGLU` / `libasound` 等仍是普通系统
动态库（用 `ldd dist/jolt-raylib` 查看）。所以：

- 适合发布到同世代 glibc 的 Linux 桌面；跨发行版最好在目标发行版（或容器）里重跑脚本。
- 换入口/输出：`ENTRY=l03-game OUT=dist/my-game bash scripts/build-game.sh`。
- 想再小一点：`bash scripts/build-game.sh --opt --boot small`（实测 12 MB，启动略慢）。
- **不要 `strip dist/jolt-raylib`**：Jolt 把 boot payload 附在 ELF 尾部，strip 后运行会报 `boot payload not found`。

## 进阶参考

社区已有完整绑定（19 个模块、187 个示例）：<https://github.com/jlt-commons/raylib-jlt>
以及示例库：<https://github.com/jlt-commons/raylib-jolt-demo>
本课程先自己写最小绑定以理解 FFI；后面可以直接借它们的实现来扩展。

Jolt FFI 文档：<https://jolt-lang.net/docs/native-interop.html>
raylib API：<https://www.raylib.com/cheatsheet/cheatsheet.html>
