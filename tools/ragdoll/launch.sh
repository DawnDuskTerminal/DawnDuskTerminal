#!/usr/bin/env bash
set -eu
unset DISPLAY WAYLAND_DISPLAY WAYLAND_SOCKET
cd "${1:?用法：launch.sh <输出目录>}"
export TMPDIR=$PWD HOME=$HOME XDG_CACHE_HOME=$PWD/cache XDG_CONFIG_HOME=$PWD/config XDG_DATA_HOME=$PWD/data XDG_RUNTIME_DIR=$PWD/runtime
mkdir -m700 "$XDG_RUNTIME_DIR"
d="$HOME/.local/share/JetBrains/Toolbox/apps/intellij-idea/plugins/remote-dev-server/selfcontained"
coproc XV { exec env LD_PRELOAD="$d/lib/libselinux.so.1:$d/lib/libcrypto.so.10" "$d/bin/Xvfb" -displayfd 1 -screen 0 1280x720x24 -nolisten tcp +extension GLX; }
pid=$XV_PID
pids=()
cleanup(){ for p in "${pids[@]}"; do kill "$p" 2>/dev/null || :; done; kill "$pid" 2>/dev/null || :; wait || :; }
trap cleanup EXIT
trap 'exit 130' TERM INT
read -rt 15 n <&"${XV[0]}" && [[ $n =~ ^[1-9][0-9]*$ ]] || exit 1
export DISPLAY=":$n" LIBGL_ALWAYS_SOFTWARE=1 LP_NUM_THREADS=4 ALSOFT_DRIVERS=null
glxinfo -B
start(){ (cd "$1"; export TMPDIR=$PWD; mkdir -p natives; exec java -XX:ActiveProcessorCount=6 -Dtester="$2" -Duser.home="$PWD" -Dorg.lwjgl.system.SharedLibraryExtractPath="$PWD/natives" @launch.args > console.log 2>&1) & pids+=("$!"); echo "$1 $!"; }
start server 0
for i in {1..100};do kill -0 "${pids[0]}" || exit 1; if [[ -f server/console.log ]] && grep -q 'Done (' server/console.log;then break;fi;sleep 1;done
grep -q 'Done (' server/console.log || exit 1
start client1 1;start client2 2
for i in {1..680}; do for p in "${pids[@]}"; do kill -0 "$p" || exit 1; done; if [[ -f server/done ]];then sleep 2;exit 0;fi;sleep 1;done
exit 1
