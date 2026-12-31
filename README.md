# Ani for OPPO Pad Mini Mac

## 安装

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
