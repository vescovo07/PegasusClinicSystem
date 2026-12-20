#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
env_file="${1:-$HOME/fm.env}"
[[ -r "$env_file" ]] || { echo "无法读取配置文件 $env_file" >&2; exit 1; }
# 兼容从 Windows 上传的配置文件。
source <(sed 's/\r$//' "$env_file")
: "${RDS_HOST:?请填写 RDS 内网地址}" "${FM_USER:?}" "${FM_PASS:?}" "${FM_ADMIN:?}"
export FM_USER FM_PASS FM_ADMIN
export FM_URL="jdbc:mysql://${RDS_HOST}:3306/feima?characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&sslMode=REQUIRED&connectTimeout=5000&socketTimeout=30000"
mkdir -p out
javac -encoding UTF-8 -cp 'lib/*' -d out src/*.java
[[ -f out/fm/Server.class ]] || { echo "编译后未找到 out/fm/Server.class" >&2; exit 1; }
case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*) classpath='out;lib/*' ;;
    *) classpath='out:lib/*' ;;
esac
exec java -cp "$classpath" fm.Server
