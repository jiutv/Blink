#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
version="${1:-$(sed -n 's/.*gradle-\([0-9.]*\)-bin\.zip.*/\1/p' "$root/gradle/wrapper/gradle-wrapper.properties")}"

if [ -z "$version" ]; then
  echo "无法从 gradle-wrapper.properties 解析 Gradle 版本" >&2
  exit 2
fi

tmp="${RUNNER_TEMP:-/tmp}"
home="$tmp/gradle-$version"

echo "Gradle 版本: $version"
if [ ! -x "$home/bin/gradle" ]; then
  cd "$tmp"
  if ! curl -fL --retry 5 --retry-delay 3 -o gradle.zip \
    "https://services.gradle.org/distributions/gradle-$version-bin.zip"; then
    echo "官方地址失败，改用腾讯镜像" >&2
    curl -fL --retry 5 --retry-delay 3 -o gradle.zip \
      "https://mirrors.cloud.tencent.com/gradle/gradle-$version-bin.zip"
  fi
  rm -rf "$home"
  unzip -q -o gradle.zip
  rm -f gradle.zip
fi

echo "GRADLE_BIN=$home/bin/gradle" >> "${GITHUB_ENV:-/dev/null}"
echo "使用 $home/bin/gradle"
