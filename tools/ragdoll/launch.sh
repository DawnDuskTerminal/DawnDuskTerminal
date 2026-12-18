#!/usr/bin/env bash
set -eu
unset DISPLAY WAYLAND_DISPLAY WAYLAND_SOCKET
cd "${1:?用法：launch.sh <输出目录>}"
export TMPDIR=$PWD HOME=$HOME XDG_CACHE_HOME=$PWD/cache XDG_CONFIG_HOME=$PWD/config XDG_DATA_HOME=$PWD/data XDG_RUNTIME_DIR=$PWD/runtime
mkdir -m700 "$XDG_RUNTIME_DIR"
coproc XV { exec "${RAGDOLL_XVFB:-Xvfb}" -displayfd 1 -screen 0 1280x720x24 -nolisten tcp +extension GLX; }
pid=$XV_PID
pids=()
cleanup(){ for p in "${pids[@]}"; do kill "$p" 2>/dev/null || :; done; kill "$pid" 2>/dev/null || :; wait || :; }
trap cleanup EXIT
trap 'exit 130' TERM INT
# 受限轮次通过专服控制台正常停服，避免并发终止客户端导致连接重置。
reap(){
    local child=$1 name=$2 limit=$3 rc=0
    while kill -0 "$child" 2>/dev/null && (( limit > 0 )); do
        sleep 1
        limit=$((limit - 1))
    done
    if kill -0 "$child" 2>/dev/null; then
        kill -KILL "$child" 2>/dev/null || :
        failed=1
    fi
    wait "$child" || rc=$?
    echo "$rc" > "$name.exit"
    return "$rc"
}
restricted_cleanup(){
    local status=$? i rc
    trap '' TERM INT
    for i in "${!pids[@]}"; do
        kill "${pids[$i]}" 2>/dev/null || failed=1
    done
    for i in "${!pids[@]}"; do
        rc=0; reap "${pids[$i]}" "java-$i" 10 || rc=$?
        [[ $rc == 143 ]] || failed=1
    done
    kill "$pid" 2>/dev/null || failed=1
    rc=0; reap "$pid" Xvfb 10 || rc=$?
    [[ $rc == 0 || $rc == 143 ]] || failed=1
    if (( status == 0 )); then status=$failed; fi
    exit "$status"
}
restricted=${2:-}
if [[ $restricted == --restricted ]]; then
    failed=0
    trap restricted_cleanup EXIT
    mkfifo server/commands
    exec 3<>server/commands
fi
read -rt 15 n <&"${XV[0]}" && [[ $n =~ ^[0-9]+$ ]] || exit 1
export DISPLAY=":$n" LIBGL_ALWAYS_SOFTWARE=1 LP_NUM_THREADS=4 ALSOFT_DRIVERS=null
glxinfo -B
start(){
    (
        cd "$1"; export TMPDIR=$PWD; mkdir -p natives
        if [[ $restricted == --restricted && $1 == server ]]; then exec <&3; fi
        exec java -XX:ActiveProcessorCount=6 -Dtester="$2" -Duser.home="$PWD" \
            -Dorg.lwjgl.system.SharedLibraryExtractPath="$PWD/natives" @launch.args > console.log 2>&1
    ) &
    pids+=("$!"); echo "$1 $!"
}
start server 0
for i in {1..100};do kill -0 "${pids[0]}" || exit 1; if [[ -f server/console.log ]] && grep -q 'Done (' server/console.log;then break;fi;sleep 1;done
grep -q 'Done (' server/console.log || exit 1
start client1 1;start client2 2
# 死亡回归最多包含 17 例，每例的专服观测上限为 960 刻，并须为启动和同步留出余量。
limit=680
if [[ ${3:-} == --death ]]; then limit=1200; fi
for ((i=0; i<limit; i++)); do
    for p in "${pids[@]}"; do kill -0 "$p" || exit 1; done
    if [[ -f server/done ]]; then
        sleep 2
        if [[ $restricted == --restricted ]]; then
            [[ $(<server/done) == ok ]] || exit 1
            for p in "${pids[@]}" "$pid"; do kill -0 "$p" || exit 1; done
            echo stop >&3
            rc=0; reap "${pids[0]}" java-0 60 || rc=$?
            unset 'pids[0]'
            exit "$rc"
        fi
        exit 0
    fi
    sleep 1
done
exit 1
