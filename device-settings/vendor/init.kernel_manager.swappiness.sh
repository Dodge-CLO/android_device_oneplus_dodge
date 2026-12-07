#!/vendor/bin/sh
#
# SPDX-FileCopyrightText: 2026 The PenguinOS Project
# SPDX-License-Identifier: Apache-2.0
#
# Sets vm.swappiness ($1: 0..200, or "keep").

case "$1" in
    ''|keep|*[!0-9]*)
        exit 0
        ;;
esac
[ "$1" -le 200 ] || exit 1
echo "$1" > /proc/sys/vm/swappiness && \
    log -p i -t kernel_manager_tweaks "swappiness=$1" 2>/dev/null
