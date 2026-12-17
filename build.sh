#!/usr/bin/env bash
# halloweenfog のビルド（Gradle 不使用。domchat/build.sh を土台にする）
#
# 使い方:
#   bash build.sh
#
# 出力:
#   dist/halloweenfog-proxy-<version>.jar    ← Velocity（proxy）へ入れる
#   dist/halloweenfog-bukkit-<version>.jar   ← hub 等へ入れる
#   version は halloweenfog-bukkit/src/main/resources/plugin.yml から読む
#
# 必要なもの:
#   - JDK 21 以上（javac / jar）、proxy のコンパイルには JDK 25
#   - paper-api / adventure 一式（バックエンド側）
#   - /opt/minecraft/libs/velocity-4.0.0.jar（proxy 側）
#   - /opt/minecraft/libs/geyser-spigot-dev.jar（両側。jar へは同梱しない）
set -e

ROOT="$(cd "$(dirname "$0")" && pwd)"
BUKKIT="$ROOT/halloweenfog-bukkit"
PROXY="$ROOT/halloweenfog-proxy"
OUT="$ROOT/build"
DIST="$ROOT/dist"

# plugin.yml は CRLF で保存されることがある。CR が混ざるとファイル名が壊れる
VERSION="$(grep -E '^version:' "$BUKKIT/src/main/resources/plugin.yml" | head -1 | tr -d '\r' | awk '{print $2}')"
[ -n "$VERSION" ] || { echo "plugin.yml から version を読めませんでした" >&2; exit 1; }

# velocity-plugin.json 側の version がずれていると、proxy の表示だけ古いままになる
grep -q "\"version\": \"$VERSION\"" "$PROXY/src/main/resources/velocity-plugin.json" \
  || { echo "velocity-plugin.json の version が plugin.yml($VERSION) と違います" >&2; exit 1; }

# --- バックエンド側の依存 jar ------------------------------------------------
CP=""
add_dir() {
  [ -d "$1" ] || return 0
  for j in "$1"/*.jar; do
    [ -e "$j" ] || continue
    CP="$CP:$j"
  done
}
add_dir "${LIBS:-}"
add_dir "$ROOT/libs"
add_dir "$ROOT/../NationSystem/libs"
# Geyser API と Velocity の実物はこのフォルダに置いてある。
add_dir "/opt/minecraft/libs"
GEYSER="${GEYSER_JAR:-/opt/minecraft/libs/geyser-spigot-dev.jar}"
[ -f "$GEYSER" ] \
  || { echo "Geyser API が見つかりません。GEYSER_JAR を指定してください" >&2; exit 1; }
CP="$GEYSER:$CP"

# paper-api の Material 等は guava の型に依存する。無いとコンパイルが落ちる
case "$CP" in
  *guava*) ;;
  *)
    GUAVA="$(find "$HOME/.gradle/caches" /opt/minecraft/libraries -iname 'guava-*-jre.jar' 2>/dev/null | sort -V | tail -1)"
    [ -n "$GUAVA" ] && CP="$CP:$GUAVA"
    ;;
esac
CP="${CP#:}"

case "$CP" in
  *paper-api*) ;;
  *) echo "paper-api が見つかりません。libs/ に置くか LIBS を指定してください" >&2; exit 1 ;;
esac

# --- proxy 側の依存 jar ------------------------------------------------------
VELOCITY="${VELOCITY_JAR:-}"
if [ -z "$VELOCITY" ]; then
  for cand in /opt/minecraft/libs/velocity-*.jar "$ROOT"/libs/velocity*.jar; do
    [ -e "$cand" ] && VELOCITY="$cand" && break
  done
fi
[ -n "$VELOCITY" ] && [ -e "$VELOCITY" ] \
  || { echo "velocity.jar が見つかりません。VELOCITY_JAR を指定してください" >&2; exit 1; }

# --- ビルド ------------------------------------------------------------------
rm -rf "$OUT"
mkdir -p "$OUT/bukkit" "$OUT/proxy" "$DIST"
echo "== version: $VERSION"

build_module() {
  name="$1"; src="$2"; res="$3"; classes="$4"; classpath="$5"
  echo "== compile: $name"
  find "$src" -name '*.java' > "$OUT/$name-sources.txt"
  compiler="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
  # Velocity 4.0.0 は Java 25 でないと読めない。出力は --release 21 のまま。
  if [ "$name" = proxy ]; then
    compiler="${HALLOWEENFOG_PROXY_JAVAC:-/usr/lib/jvm/java-25-openjdk-amd64/bin/javac}"
  fi
  "$compiler" -proc:none -nowarn -encoding UTF-8 --release 21 -cp "$classpath" -d "$classes" @"$OUT/$name-sources.txt"
  cp -r "$res/." "$classes/"
  jar_path="$DIST/halloweenfog-$name-$VERSION.jar"
  rm -f "$jar_path"
  (cd "$classes" && jar --create --file "$jar_path" .)
  echo "== built: $jar_path"
}

build_module bukkit "$BUKKIT/src/main/java" "$BUKKIT/src/main/resources" "$OUT/bukkit" "$CP"
build_module proxy  "$PROXY/src/main/java"  "$PROXY/src/main/resources"  "$OUT/proxy"  "$VELOCITY:$GEYSER"

# velocity-plugin.json が jar 直下に無いと proxy がプラグインとして認識しない
unzip -l "$DIST/halloweenfog-proxy-$VERSION.jar" | grep -qE ' velocity-plugin\.json$' \
  || { echo "velocity-plugin.json が jar 直下にありません" >&2; exit 1; }

for resource in plugin.yml config.yml; do
  unzip -l "$DIST/halloweenfog-bukkit-$VERSION.jar" | grep -qE " $resource\$" \
    || { echo "$resource が jar 直下にありません" >&2; exit 1; }
done

echo "OK"
