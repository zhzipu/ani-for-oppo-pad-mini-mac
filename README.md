# Ani for OPPO Pad Mini Mac

## 安装

### 使用 Codex 部署

在要安装应用的 Apple 芯片 Mac 上，用 Codex 打开一个空文件夹。使用 [Codex CLI](https://developers.openai.com/codex/cli/) 时，在该文件夹的终端里运行 `codex`。登录后，将下面整段文字发给 Codex。

```text
请在这台 Apple 芯片 Mac 上构建并安装 Ani 触屏版。
1. 将以下仓库克隆到当前文件夹，阅读 README 和构建脚本。
   https://github.com/zhzipu/ani-for-oppo-pad-mini-mac.git
2. 检查 Xcode、Git 和 JDK 25，缺少依赖时先告诉我安装方案。
3. 从以下官方发行页下载 ani-6.5.1-macos-aarch64.dmg 并挂载。
   https://github.com/open-ani/animeko/releases/tag/v6.5.1
4. 将 JAVA_HOME 指向 JDK 25，在仓库中运行 ./macos/build-arm64.zsh。
   第一个参数是映像内原版 Ani.app 的路径，第二个参数是尚不存在的 build/Ani.app。
   检查脚本自检和签名验证结果，完成后卸载磁盘映像。
5. 验证通过后将生成的 Ani.app 安装到 /Applications。
   遇到同名应用先询问我。打开安装好的应用，报告路径、版本和启动结果。
```

### 手动安装

在 Apple 芯片 Mac 上安装 Xcode 和 JDK 25。从 [Ani 6.5.1 官方发行页](https://github.com/open-ani/animeko/releases/tag/v6.5.1) 下载 `ani-6.5.1-macos-aarch64.dmg`，打开磁盘映像，把其中未经修改的 `Ani.app` 复制到「下载」文件夹。

```sh
git clone https://github.com/zhzipu/ani-for-oppo-pad-mini-mac.git
cd ani-for-oppo-pad-mini-mac
export JAVA_HOME="$(/usr/libexec/java_home -v 25)"
./macos/build-arm64.zsh "$HOME/Downloads/Ani.app" "$PWD/build/Ani.app"
```

首次构建需要联网。将生成的 `build/Ani.app` 拖入「应用程序」后打开。应用使用本地临时签名，未经 Apple 公证。再次构建时请指定新的输出目录。

## 上游

- [open-ani/animeko v6.5.1](https://github.com/open-ani/animeko/tree/v6.5.1) · [AGPL-3.0](LICENSE)。本仓库仅维护 macOS ARM64 触屏适配源码、补丁与构建脚本，基于官方应用包构建 6.5.2。
- [open-ani/mediamp v0.7.1](https://github.com/open-ani/mediamp/tree/v0.7.1) · [Apache-2.0](macos/MediaMP-LICENSE)。原生播放器构建使用 [mpv v0.41.0](https://github.com/mpv-player/mpv/tree/v0.41.0) 和 [FFmpeg n8.0](https://github.com/FFmpeg/FFmpeg/tree/n8.0) 的头文件。
