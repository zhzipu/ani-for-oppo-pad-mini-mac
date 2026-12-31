#!/bin/zsh
# 从 Animeko 6.5.1 的发行包构建 macOS ARM64 版本。需要 JDK 25 和 Xcode。
# 用法：JAVA_HOME=... ./build-arm64.zsh /path/to/official/Ani.app /path/to/output/Ani.app
set -eu
base=${1:A}
app=${2:A}
here=${0:A:h}
jdk=${JAVA_HOME:-$(/usr/libexec/java_home -v 25)}
cache=${ANIMEKO_BUILD_CACHE:-$HOME/Library/Caches/AnimekoBuild}
[[ ! -e "$app" && "$app" == */Ani.app ]] || { echo "输出路径需要是新的 Ani.app"; exit 1; }
[[ -f "$base/Contents/app/desktop-6.5.1.jar" && -f "$base/Contents/app/mpv-natives-macos-arm64.txt" ]]
[[ "$(lipo -archs "$base/Contents/MacOS/Ani")" == arm64 ]]
grep -qxF 'app.mainclass=me.him188.ani.app.desktop.AniDesktop' "$base/Contents/app/Ani.cfg" || {
    echo "请使用官方 6.5.1 原始应用包作为输入。"
    exit 1
}
mkdir -p "$cache"
tmp=$(mktemp -d "$cache/build-XXXXXX")
trap 'rm -rf "$tmp"' EXIT
# 固定本地编译使用的 MediaMP 源码和原生头文件版本。
checkout() {
    if [[ ! -d "$cache/$1/.git" ]]; then
        git clone --depth 1 --branch "$2" --filter=blob:none --sparse "https://github.com/$3.git" "$cache/$1"
    fi
    [[ "$(git -C "$cache/$1" rev-parse HEAD)" == "$4" ]]
}
if [[ ! -f "$cache/m071.tar.gz" ]]; then
    curl -fsSL --retry 2 https://api.github.com/repos/open-ani/mediamp/tarball/v0.7.1 -o "$tmp/m071.tar.gz"
    mv "$tmp/m071.tar.gz" "$cache/"
fi
echo "ea115911d9d935a1e8e3135a4f18aed2e1a95658dab1ebea3e53b38b0dd166ba  $cache/m071.tar.gz" | shasum -a 256 -c -
checkout mpvsrc v0.41.0 mpv-player/mpv 41f6a645068483470267271e1d09966ca3b9f413
checkout ffmpegsrc n8.0 FFmpeg/FFmpeg 140fd653aed8cad774f991ba083e2d01e86420c7
mkdir -p "$tmp/include/libavcodec"
git -C "$cache/ffmpegsrc" show HEAD:libavcodec/jni.h > "$tmp/include/libavcodec/jni.h"
git -C "$cache/mpvsrc" archive HEAD include/mpv | tar -xf - -C "$tmp"
tar -xzf "$cache/m071.tar.gz" --strip-components 1 -C "$tmp"
cd "$tmp"
git apply "$here/mediamp-0.7.1.patch"
cd mediamp-mpv/src/cpp
dir="$base/Contents/app"
xcrun clang++ -dynamiclib -arch arm64 -std=c++20 -O2 -fobjc-arc -mmacosx-version-min=12.0 \
    -Iinclude -I"$jdk/include" -I"$jdk/include/darwin" -I"$tmp/include" \
    event_listener.cpp handle_registry.cpp jni.cpp jni_utils.cpp log.cpp main.cpp \
    method_cache.cpp mpv_handle_t.cpp render_macos.mm \
    "$dir/libmpv.2.dylib" "$dir/libavcodec.62.dylib" \
    -framework Metal -framework IOSurface -framework OpenGL -framework QuartzCore \
    -framework CoreGraphics -framework ImageIO -framework Foundation \
    -Wl,-install_name,@loader_path/libmediampv.dylib -o "$tmp/libmediampv.dylib"
codesign -f -s - "$tmp/libmediampv.dylib"
"$jdk/bin/javac" --release 17 -proc:none -classpath "$dir/*" -d "$tmp/classes" \
    "$here"/../src/*.java
ditto "$base" "$tmp/Ani.app"
dir="$tmp/Ani.app/Contents/app"
cp "$tmp/libmediampv.dylib" "$dir/"
dataJars=("$dir"/app-data-desktop-6.5.1-*.jar)
mkdir -p "$tmp/data"
(
    cd "$tmp/data"
    "$jdk/bin/jar" xf "$dataJars[1]" \
        me/him188/ani/app/domain/episode/GetSubjectRecommendationUseCaseImpl.class \
        'me/him188/ani/app/data/network/RecommendationRepository$HomeRecommendationPagingSource.class' \
        me/him188/ani/app/data/models/preference/VideoScaffoldConfig.class
    "$jdk/bin/javac" -proc:none -classpath "$dir/*" -d . "$here/LocalRecommendations.java"
    "$jdk/bin/java" -classpath "$dir/*" "$here/PackageFilters.java" .
    "$jdk/bin/jar" uf "$dataJars[1]" me
)
xcrun ibtool --minimum-deployment-target 11.0 --compile "$dir/resources/AnimekoMenu-zh-Hans.nib" \
    "$here/AnimekoMenu-zh-Hans.xib"
"$jdk/bin/jar" --update --file "$dir/desktop-6.5.1.jar" -C "$tmp/classes" me/him188/ani/app/desktop
sed -i '' 's/^app.mainclass=me.him188.ani.app.desktop.AniDesktop$/app.mainclass=me.him188.ani.app.desktop.MacOSLauncher/' "$dir/Ani.cfg"
"$jdk/bin/java" -cp "$dir/*" "$here/VerifyFilters.java"
version=$(cat "$here/../VERSION")
for key in CFBundleVersion CFBundleShortVersionString; do
    plutil -replace "$key" -string "$version" "$tmp/Ani.app/Contents/Info.plist"
done
sed -i '' "s/^java-options=-Djpackage.app-version=.*/java-options=-Djpackage.app-version=$version/" "$dir/Ani.cfg"
patchEntry() {
    local target="$1" entry="me/him188/ani/app/$2.class"
    (
        cd "$tmp/data"
        "$jdk/bin/jar" xf "$target" "$entry"
        "$jdk/bin/java" "$here/PackageUpdates.java" "$entry" "$version"
        "$jdk/bin/jar" uf "$target" "$entry"
    )
}
patchEntry "$dir"/app-platform-desktop-6.5.1-*.jar platform/AniBuildConfigDesktop
patchEntry "$dir"/ui-settings-desktop-6.5.1-*.jar ui/update/UpdateChecker
"$jdk/bin/java" -classpath "$dir/*" "$here/VerifyUpdates.java" "$version"
codesign --force --sign - --timestamp=none "$tmp/Ani.app"
codesign --verify --deep --strict --verbose "$tmp/Ani.app"
mkdir -p "${app:h}"
mv "$tmp/Ani.app" "$app"
